import test from 'node:test'
import assert from 'node:assert/strict'
import { buildWorkoutReuseDraft, describeWorkoutRecord, isPristineWorkoutDraft, latestWorkoutSource } from '../src/utils/workoutReuse.js'

const date = '2026-12-26'
const library = [{ id: 7, name: '卧推', category: 'STRENGTH' }]
const options = () => { let sequence = 0; return { date, exercises: library, makeKey: () => `new-key-${++sequence}` } }
const historical = () => ({ id: 5, title: '胸部训练', trainingDate: '2026-12-20', records: [{
  id: 9, sessionId: 5, taskId: 11, exerciseId: '7', title: '卧推', category: 'STRENGTH', type: 'CHEST', durationMinutes: 15,
  calories: 100, calorieStatus: 'SUCCESS', setDetails: [
    { recordId: 9, setNumber: 1, weightKg: '50.5', reps: 12, restSeconds: 75 },
    { recordId: 9, setNumber: 2, weightKg: 60, reps: 8, restSeconds: 90 },
    { recordId: 9, setNumber: 3, weightKg: 0, reps: 15, restSeconds: 0 },
    { recordId: 9, setNumber: 4, weightKg: null, reps: 12, restSeconds: 0 }
  ]
}] })

test('copies every set into a fresh editable session and excludes history metadata', () => {
  const source = historical()
  const { draft, needsReview } = buildWorkoutReuseDraft(source, options())
  assert.equal(draft.title, source.title)
  assert.equal(draft.trainingDate, date)
  assert.notEqual(draft.clientId, source.id)
  assert.equal(needsReview, false)
  const row = draft.records[0]
  assert.equal(row.exerciseId, 7)
  assert.deepEqual(row.setDetails.map(({ weightKg, reps, restSeconds }) => [weightKg, reps, restSeconds]), [[50.5,12,75],[60,8,90],[0,15,0],['',12,0]])
  assert.equal(new Set([draft.clientId, row.key, ...row.setDetails.map(s => s.key)]).size, 6)
  for (const k of ['id', 'sessionId', 'taskId', 'calories', 'calorieStatus']) assert.equal(k in row, false)
  for (const set of row.setDetails) assert.equal('recordId' in set || 'setNumber' in set, false)
  row.setDetails[0].weightKg = 80
  assert.equal(source.records[0].setDetails[0].weightKg, '50.5')
  assert.equal(row.setDetails[1].weightKg, 60)
})

test('quick records expand aggregate strength sets with unknown rest time flagged', () => {
  const { draft, needsReview } = buildWorkoutReuseDraft({ records: [{ title: '深蹲', category: 'STRENGTH', type: 'LEG', durationMinutes: 20, sets: 4, reps: 10, weightKg: 60 }] }, options())
  assert.equal(needsReview, true)
  assert.equal(draft.records[0].setDetails.length, 4)
  assert.deepEqual(draft.records[0].setDetails.map(s => [s.weightKg,s.reps,s.restSeconds]), Array.from({length:4}, () => [60,10,0]))
})

test('cardio distance and duration are copied without inventing strength sets', () => {
  const { draft } = buildWorkoutReuseDraft({ records: [{ title: '跑步', type: 'RUNNING', durationMinutes: 25, distanceKm: '3.25', sets: 4 }] }, options())
  assert.deepEqual(draft.records[0].setDetails, [])
  assert.equal(draft.records[0].distanceKm, 3.25)
  assert.equal(draft.records[0].category, 'CARDIO')
  assert.equal(draft.records[0].durationMinutes, 25)
})

test('unknown type or missing groups require review; deleted exercises become manual entries', () => {
  const { draft, needsReview } = buildWorkoutReuseDraft({ records: [{ title: '旧动作', exerciseId: 999, type: 'STRENGTH', reps: 8, durationMinutes: 5 }] }, options())
  assert.equal(needsReview, true)
  assert.equal(draft.records[0].exerciseId, null)
  assert.equal(draft.records[0].title, '旧动作')
  assert.equal(draft.records[0].type, '')
  assert.equal(draft.records[0].setDetails[0].reps, '')
})

test('rejects empty and oversized histories instead of silently dropping data', () => {
  assert.throws(() => buildWorkoutReuseDraft({ records: [] }, options()), /没有可复用/)
  assert.throws(() => buildWorkoutReuseDraft({ records: Array.from({ length: 31 }, () => historical().records[0]) }, options()), /超过 30/)
  assert.throws(() => buildWorkoutReuseDraft({ records: [{ type: 'CHEST', sets: 100, reps: 10 }] }, options()), /超过 99/)
})

test('latest source uses the last saved session or the most recent quick-record day', () => {
  const session = { id: 5, title: '胸部训练', trainingDate: '2026-12-20' }
  assert.deepEqual(latestWorkoutSource({ sessionId: 5, trainingDate: session.trainingDate }, [session]), { kind: 'session', id: 5, date: session.trainingDate, title: session.title })
  assert.deepEqual(latestWorkoutSource({ sessionId: null, trainingDate: '2026-12-25' }, [session]), { kind: 'date', date: '2026-12-25', title: '最近训练日' })
  assert.equal(latestWorkoutSource(null, [session]).id, 5)
  assert.equal(latestWorkoutSource(null, []), null)
})

test('a non-default draft needs explicit confirmation before replacement', () => {
  const draft = { title: '本次训练', trainingDate: date, records: [{ title: '', exerciseId: null, category: 'STRENGTH', type: 'CHEST', durationMinutes: 10, distanceKm: '', setDetails: [{ reps: 10, weightKg: '', restSeconds: 60 }] }] }
  assert.equal(isPristineWorkoutDraft(draft, date), true)
  draft.records[0].setDetails[0].weightKg = 0
  assert.equal(isPristineWorkoutDraft(draft, date), false)
  draft.records[0].setDetails[0].weightKg = ''
  draft.trainingDate = '2026-12-25'
  assert.equal(isPristineWorkoutDraft(draft, date), false)
})

test('reuse preview shows exercise name, muscle type and actual set details without merging different sets', () => {
  const preview = describeWorkoutRecord(historical().records[0])
  assert.equal(preview.title, '卧推')
  assert.equal(preview.type, '胸部训练')
  assert.equal(preview.duration, '15 分钟')
  assert.deepEqual(preview.details, ['4 组', '50.5 kg × 12 次', '60 kg × 8 次', '0 kg × 15 次', '自重 / 未记录负重 × 12 次'])
  const repeated = describeWorkoutRecord({ type: 'CHEST', setDetails: [{weightKg: 50, reps: 10}, {weightKg: 50, reps: 10}, {weightKg: 60, reps: 8}] })
  assert.deepEqual(repeated.details, ['3 组', '50 kg × 10 次 × 2 组', '60 kg × 8 次'])
})

test('reuse preview distinguishes quick-record aggregates, missing data and cardio distance', () => {
  const old = describeWorkoutRecord({ type: 'LEG', title: '深蹲', sets: 4, reps: 10, weightKg: 60 })
  assert.deepEqual(old.details, ['4 组', '60 kg × 10 次'])
  assert.match(old.note, /汇总/)
  assert.equal(old.duration, '时长未记录')
  assert.deepEqual(describeWorkoutRecord({type: 'RUNNING', distanceKm: 3.25, durationMinutes: 25}).details, ['3.25 公里'])
  assert.deepEqual(describeWorkoutRecord({type: 'RUNNING'}).details, ['距离未记录'])
})
