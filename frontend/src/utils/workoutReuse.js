import { TRAINING_TYPES, categoryOf, typeLabel } from './trainingTypes.js'
import { MAX_TRAINING_SETS, localDate } from './workouts.js'

export const MAX_WORKOUT_EXERCISES = 30

const numberOrBlank = value => value == null || value === '' || !Number.isFinite(Number(value)) ? '' : Number(value)

export function sessionSource(session) {
  return { kind: 'session', id: session.id, date: session.trainingDate, title: session.title }
}

// The latest saved action determines whether to reuse a full session or a calendar day.
export function latestWorkoutSource(record, sessions = []) {
  if (!record?.trainingDate) return sessions.length ? sessionSource(sessions[0]) : null
  if (record.sessionId != null) {
    const session = sessions.find(s => String(s.id) === String(record.sessionId))
    return session ? sessionSource(session) : { kind: 'session', id: record.sessionId, date: record.trainingDate, title: '最近一次完整训练' }
  }
  return { kind: 'date', date: record.trainingDate, title: '最近训练日' }
}

// Describe the saved data, not the reconstructed draft: missing values must remain visible.
export function describeWorkoutRecord(row) {
  const known = TRAINING_TYPES.find(t => t.value === row.type)
  const category = known?.category || (['STRENGTH', 'CARDIO'].includes(row.category) ? row.category : categoryOf(row.type))
  const duration = numberOrBlank(row.durationMinutes)
  const label = { title: String(row.title || '').trim() || typeLabel(row.type), type: typeLabel(row.type),
    duration: duration === '' ? '时长未记录' : `${duration} 分钟`, details: [], note: '' }
  if (category === 'CARDIO') {
    const distance = numberOrBlank(row.distanceKm)
    label.details = [distance === '' ? '距离未记录' : `${distance} 公里`]
    return label
  }
  const describe = set => {
    const weight = numberOrBlank(set.weightKg), reps = numberOrBlank(set.reps)
    return `${weight === '' ? '自重 / 未记录负重' : `${weight} kg`} × ${reps === '' ? '次数未记录' : `${reps} 次`}`
  }
  if (row.setDetails?.length) {
    label.details = [`${row.setDetails.length} 组`]
    const runs = []
    for (const set of row.setDetails) {
      const value = describe(set)
      if (runs.at(-1)?.value === value) runs.at(-1).count++
      else runs.push({ value, count: 1 })
    }
    label.details.push(...runs.map(({ value, count }) => `${value}${count > 1 ? ` × ${count} 组` : ''}`))
  } else {
    const count = numberOrBlank(row.sets)
    label.details = [count === '' ? '组数未记录' : `${count} 组`, describe(row)]
    label.note = '历史汇总数据，复用后请核对各组'
  }
  return label
}

export function isPristineWorkoutDraft(draft, date = localDate()) {
  if (draft.title !== '本次训练' || draft.trainingDate !== date || draft.records.length !== 1) return false
  const row = draft.records[0]
  const set = row.setDetails?.[0]
  return row.exerciseId == null && row.title === '' && row.category === 'STRENGTH' && row.type === 'CHEST' &&
    row.durationMinutes === 10 && row.distanceKm === '' && row.setDetails?.length === 1 &&
    set.reps === 10 && set.weightKg === '' && set.restSeconds === 60
}

// Only copy editable fields. New client and row keys ensure saving is a new workout.
export function buildWorkoutReuseDraft(source, { makeKey, date = localDate(), exercises = [] }) {
  if (!Array.isArray(source.records) || !source.records.length) throw new Error('该次训练没有可复用的动作')
  if (source.records.length > MAX_WORKOUT_EXERCISES) throw new Error('历史记录超过 30 个动作，请选择单次完整训练或其他日期')
  let needsReview = false
  const records = source.records.map(row => {
    const known = TRAINING_TYPES.find(t => t.value === row.type)
    const category = known?.category || (['STRENGTH', 'CARDIO'].includes(row.category) ? row.category : categoryOf(row.type))
    const type = known?.value || ''
    const exercise = exercises.find(e => row.exerciseId != null && String(e.id) === String(row.exerciseId) && e.category === category)
    if (!type) needsReview = true
    let setDetails = []
    if (category === 'STRENGTH') {
      let original = row.setDetails
      if (!Array.isArray(original) || !original.length) {
        const count = Number(row.sets)
        const validCount = Number.isInteger(count) && count > 0
        if (count > MAX_TRAINING_SETS) throw new Error('历史动作超过 99 组，无法一次复用')
        // Older quick records only have aggregate sets/reps/weight. Unknown rest is zero.
        original = Array.from({ length: validCount ? count : 1 }, () => ({
          reps: validCount ? row.reps : '', weightKg: row.weightKg, restSeconds: 0
        }))
        needsReview = true
      }
      if (original.length > MAX_TRAINING_SETS) throw new Error('历史动作超过 99 组，无法一次复用')
      setDetails = original.map(set => {
        const reps = numberOrBlank(set.reps)
        if (reps === '') needsReview = true
        return { key: makeKey(), reps, weightKg: numberOrBlank(set.weightKg), restSeconds: numberOrBlank(set.restSeconds) || 0 }
      })
    }
    const duration = numberOrBlank(row.durationMinutes)
    const title = String(row.title || exercise?.name || '').trim().slice(0, 80)
    if (!title || duration === '') needsReview = true
    return {
      key: makeKey(), exerciseId: exercise?.id ?? null, title, category, type,
      durationMinutes: duration, distanceKm: category === 'CARDIO' ? numberOrBlank(row.distanceKm) : '', setDetails
    }
  })
  return { draft: { clientId: makeKey(), title: String(source.title || '本次训练').trim().slice(0, 80) || '本次训练', trainingDate: date, records }, needsReview }
}
