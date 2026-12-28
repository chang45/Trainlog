import test from 'node:test'
import assert from 'node:assert/strict'
import { effectScope, nextTick } from 'vue'
import { localDate } from '../src/utils/workouts.js'
import { createWorkoutNavigation, trainingDestination } from '../src/stores/workoutNavigation.js'

const blank = () => ({
  clientId: 'workout-1', title: '本次训练', trainingDate: localDate(),
  records: [{
    exerciseId: null, title: '', category: 'STRENGTH', type: 'CHEST',
    durationMinutes: 10, distanceKm: '', setDetails: [{ reps: 10, weightKg: '', restSeconds: 60 }]
  }]
})

function layout(t, userId = 1, notify = () => {}) {
  const scope = effectScope()
  t.after(() => scope.stop())
  return { scope, ...scope.run(() => createWorkoutNavigation({ id: userId }, notify)) }
}

test('训练入口在其他页面默认进入历史，有草稿时进入训练且不带入其他页面的参数', () => {
  const other = { path: '/diet', query: { date: '2026-12-27' } }
  assert.equal(trainingDestination(other, false), '/records')
  assert.deepEqual(trainingDestination(other, true), { name: 'records', query: { mode: 'training' } })
})

test('重选当前训练页保留筛选条件和训练模式', () => {
  const list = { path: '/records', fullPath: '/records?type=CHEST', query: { type: 'CHEST' } }
  assert.equal(trainingDestination(list, false), list.fullPath)
  assert.deepEqual(trainingDestination(list, true).query, { type: 'CHEST', mode: 'training' })
  const active = { ...list, fullPath: list.fullPath + '&mode=training', query: { ...list.query, mode: 'training' } }
  assert.equal(trainingDestination(active, false), active.fullPath)
  assert.equal(trainingDestination(active, true), active.fullPath)
})

test('草稿按账号隔离，保存后恢复空白训练不会出现继续提示', async t => {
  const saved = new Map()
  const previous = Object.getOwnPropertyDescriptor(globalThis, 'localStorage')
  Object.defineProperty(globalThis, 'localStorage', { configurable: true, value: {
    getItem: key => saved.get(key) ?? null,
    setItem: (key, value) => saved.set(key, value),
    removeItem: key => saved.delete(key)
  } })
  t.after(() => {
    if (previous) Object.defineProperty(globalThis, 'localStorage', previous)
    else delete globalThis.localStorage
  })
  const first = layout(t)
  first.draft.value = blank()
  assert.equal(first.canResume.value, false)
  first.draft.value.records[0].setDetails[0].weightKg = 45
  await nextTick()
  assert.equal(first.canResume.value, true)
  first.scope.stop()
  assert.equal(layout(t, 2).draft.value, null)
  const same = layout(t)
  assert.equal(same.draft.value.records[0].setDetails[0].weightKg, 45)
  same.draft.value = blank()
  await nextTick()
  assert.equal(same.canResume.value, false)
  assert.equal(saved.size, 0)
})

test('切换页面不会重置组间倒计时，到点只提示一次', t => {
  t.mock.timers.enable({ apis: ['setInterval', 'Date'], now: 1000 })
  let notices = 0
  const nav = layout(t, 1, () => notices++)
  nav.startRest('卧推', 61)
  assert.equal(nav.restText.value, '1:01')
  t.mock.timers.tick(3000)
  assert.equal(nav.restText.value, '0:58')
  assert.equal(trainingDestination({ path: '/plan' }, nav.canResume.value).query.mode, 'training')
  t.mock.timers.tick(59000)
  assert.equal(notices, 1)
  assert.equal(nav.remaining.value, 0)
  assert.equal(nav.canResume.value, false)
})

test('重新计时、手动停止和退出账号会取消之前的计时器', t => {
  t.mock.timers.enable({ apis: ['setInterval', 'Date'], now: 1000 })
  let notices = 0
  const nav = layout(t, 1, () => notices++)
  nav.startRest('划船', 5)
  nav.startRest('飞鸟', 20)
  t.mock.timers.tick(6000)
  assert.equal(nav.restLabel.value, '飞鸟')
  assert.equal(nav.remaining.value, 14)
  nav.stopRest()
  assert.equal(nav.remaining.value, 0)
  nav.startRest('卧推', 1)
  nav.scope.stop()
  t.mock.timers.tick(25000)
  assert.equal(notices, 0)
})
