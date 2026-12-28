import { test } from 'node:test'
import assert from 'node:assert/strict'
import { matchTrainingTargets, TRAINING_TARGETS } from '../src/utils/trainingTargets.js'
import { loadMuscleRows, muscleDateRange, muscleLegend, muscleLevel, summarizeMuscles } from '../src/utils/muscleHeatmap.js'

test('肌群统计日期范围包含当天且跨月、跨年正确', () => {
  assert.deepEqual(muscleDateRange(7, '2027-01-03'), { from: '2026-12-28', to: '2027-01-03' })
  assert.deepEqual(muscleDateRange(14, '2026-12-26'), { from: '2026-12-13', to: '2026-12-26' })
  assert.deepEqual(muscleDateRange(30, '2024-03-01'), { from: '2024-02-01', to: '2024-03-01' })
})

test('同一肌群同一天只统计一个训练日，保留不同动作及累计时长', () => {
  const range = muscleDateRange(7, '2026-12-26')
  const data = [
    { trainingDate: '2026-12-25', type: 'CHEST', recordCount: 3, minutes: 45 },
    { trainingDate: '2026-12-25', type: 'CHEST', recordCount: 2, minutes: 20 },
    { trainingDate: '2026-12-26', type: 'CHEST', recordCount: '1', minutes: '25' },
    { trainingDate: '2026-12-25', type: 'BACK', recordCount: 1, minutes: 20 },
    { trainingDate: '2026-12-26', type: 'HIPS', recordCount: 1, minutes: 15 },
    { trainingDate: '2026-12-26', type: 'LEG', recordCount: 4, minutes: 40 },
    { trainingDate: '2026-12-26', type: 'RUNNING', recordCount: 10, minutes: 200 },
    { trainingDate: '2026-12-19', type: 'CHEST', recordCount: 1, minutes: 100 },
    { trainingDate: '2026-12-27', type: 'CHEST', recordCount: 1, minutes: 100 }
  ]
  const byType = Object.fromEntries(summarizeMuscles(data, range).map(muscle => [muscle.type, muscle]))
  assert.equal(byType.CHEST.days, 2)
  assert.equal(byType.CHEST.records, 6)
  assert.equal(byType.CHEST.minutes, 90)
  assert.equal(byType.CHEST.lastDate, '2026-12-26')
  assert.equal(byType.BACK.days, 1)
  assert.equal(byType.HIPS.records, 1)
  assert.equal(byType.LEG.records, 4)
  assert.equal(byType.ABS.days, 0)
  assert.equal(byType.ABS.lastDate, null)
  assert.equal(Object.keys(byType).length, 7)
})

test('无记录、无效类型、无效记录量不产生训练热度', () => {
  const range = muscleDateRange(7, '2026-12-26')
  const results = summarizeMuscles([
    null,
    { trainingDate: '2026-12-25', type: 'OTHER', recordCount: 1 },
    { trainingDate: '2026-12-25', type: 'ARM', recordCount: 0 },
    { trainingDate: '2026-12-25', type: 'CHEST', recordCount: 'x' },
    { trainingDate: 'bad', type: 'BACK', recordCount: 1 }
  ], range)
  assert.ok(results.every(item => item.days === 0 && item.records === 0 && item.minutes === 0))
})

test('热度图例与周期阈值一致，未训练颜色不受统计周期影响', () => {
  for (const period of [7, 14, 30]) assert.equal(muscleLevel(0, period), 0)
  assert.deepEqual([0, 1, 2, 3, 4].map(n => muscleLevel(n, 7)), [0, 1, 2, 2, 3])
  assert.deepEqual([0, 2, 3, 6, 7].map(n => muscleLevel(n, 14)), [0, 1, 2, 2, 3])
  assert.deepEqual([0, 4, 5, 12, 13].map(n => muscleLevel(n, 30)), [0, 1, 2, 2, 3])
  assert.deepEqual(muscleLegend(7).map(item => item.label), ['0天', '1天', '2–3天', '4天及以上'])
})

const week = muscleDateRange(7, '2026-12-26')
const shoulder = (id, title, trainingDate = week.to) => ({ id, title, type: 'SHOULDER', trainingDate, durationMinutes: 10 })
const pageOf = items => ({ items, totalPages: 1 })

test('前束、中束和后束独立计数，同一天多个后束动作只算一天，泛称不点亮细分部位', async () => {
  const rows = await loadMuscleRows(week, async () => pageOf([
    shoulder(1, '哑铃前平举 4 组'),
    shoulder(2, '单臂绳索侧平举', '2026-12-25'),
    shoulder(3, '面拉'),
    shoulder(4, '反向蝴蝶机飞鸟'),
    shoulder(5, '肩后束训练', '2026-12-24'),
    shoulder(6, '肩部训练', '2026-12-21'),
    shoulder(7, '侧平举', '2026-12-19')
  ]))
  const groups = summarizeMuscles(rows, week)
  const group = groups.find(m => m.type === 'SHOULDER')
  assert.deepEqual([group.records, group.days, group.minutes, group.unassigned], [6, 4, 60, 1])
  assert.deepEqual(group.areas.map(a => [a.id, a.days, a.records, a.minutes, a.lastDate]), [
    ['anterior', 1, 1, 10, week.to], ['lateral', 1, 1, 10, '2026-12-25'], ['rear', 2, 3, 30, week.to]
  ])
  assert.equal(groups.find(m => m.type === 'BACK').days, 0)
  const onlyRear = summarizeMuscles([rows[2]], week).find(m => m.type === 'SHOULDER')
  assert.deepEqual(onlyRear.areas.map(a => muscleLevel(a.days, 7)), [0, 0, 1])
})

test('推举前中束共享动作，整组统计不翻倍，所有部位沿用 3D 动作映射', async () => {
  const rows = await loadMuscleRows(week, async () => pageOf([shoulder(1, '坐姿哑铃推举')]))
  const groups = summarizeMuscles(rows, week)
  const group = groups.find(m => m.type === 'SHOULDER')
  assert.deepEqual(group.areas.map(a => a.minutes), [10, 10, 0])
  assert.deepEqual([group.days, group.records, group.minutes], [1, 1, 10])
  assert.deepEqual(new Set(groups.flatMap(m => m.areas.map(a => a.id))), new Set(TRAINING_TARGETS.map(t => t.id)))
  for (const target of TRAINING_TARGETS) {
    for (const name of target.exercises) assert.ok(matchTrainingTargets(target.group, name).includes(target.id), name)
  }
  assert.deepEqual(matchTrainingTargets('SHOULDER', ' 俯身哑铃侧平举 ４×１２ '), ['rear'])
  assert.deepEqual(matchTrainingTargets('SHOULDER', '肩部训练'), [])
  assert.deepEqual(matchTrainingTargets('CHEST', '上斜卧推'), ['upper'])
  assert.deepEqual(matchTrainingTargets('CHEST', '反向飞鸟'), [])
})

test('翻页去重，项目改名后从动作库定位，动作库不可用时保留整组训练量', async () => {
  const calls = []
  const custom = { ...shoulder(17, '练肩日'), exerciseId: 181 }
  const fetchPage = async params => {
    calls.push(params)
    const core = { ...shoulder(18, '卷腹'), type: 'ABS' }
    return { items: params.page === 1 ? [custom] : [custom, core], totalPages: 2 }
  }
  const rows = await loadMuscleRows(week, fetchPage, async () => [{ id: '181', name: '俯身哑铃反向飞鸟' }])
  assert.deepEqual(calls, [1, 2].map(page => ({ ...week, size: 100, page })))
  assert.deepEqual(rows.map(r => r.areaIds), [['rear'], ['abs']])
  const unresolved = await loadMuscleRows(week, fetchPage, async () => { throw new Error('offline') })
  const group = summarizeMuscles(unresolved, week).find(m => m.type === 'SHOULDER')
  assert.deepEqual([group.records, group.unassigned, group.minutes], [1, 1, 10])
})

test('切换周期后停止翻页，缺页或异常不能展示部分统计', async () => {
  let calls = 0
  const rows = await loadMuscleRows(week, async () => {
    calls++
    return { items: [shoulder(1, '侧平举')], totalPages: 3 }
  }, null, () => false)
  assert.equal(calls, 1)
  assert.deepEqual(rows, [])
  await assert.rejects(loadMuscleRows(week, async ({ page }) => page === 1
    ? { items: [shoulder(1, '侧平举')], totalPages: 2 } : null), /Invalid training/)
})
