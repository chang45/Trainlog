import assert from 'node:assert/strict'
import test from 'node:test'
import { matchPlanItems, mergeWeekItems } from '../src/utils/planMatches.js'

const climb = (id) => ({ id, type: 'INCLINE', category: 'CARDIO' })
const run = (id) => ({ id, type: 'RUNNING', category: 'CARDIO' })

test('一次爬坡只能完成一项，优先匹配具体爬坡计划', () => {
  const items = [
    { id: 1, category: 'CARDIO', type: null },
    { id: 2, category: 'CARDIO', type: 'INCLINE' }
  ]
  const matches = matchPlanItems(items, [climb(101)])
  assert.equal(matches.size, 1)
  assert.equal(matches.get(2)?.id, 101)
  assert.equal(matches.has(1), false)
})

test('两次爬坡可以分别完成具体项目和任意有氧', () => {
  const items = [
    { id: 1, category: 'CARDIO', type: null },
    { id: 2, category: 'CARDIO', type: 'INCLINE' }
  ]
  const matches = matchPlanItems(items, [climb(101), climb(102)])
  assert.equal(matches.size, 2)
  assert.notEqual(matches.get(1)?.id, matches.get(2)?.id)
})

test('重复计划项需要各自的记录，其他类型不会误匹配', () => {
  const items = [
    { id: 1, category: 'CARDIO', type: 'INCLINE' },
    { id: 2, category: 'CARDIO', type: 'INCLINE' },
    { id: 3, category: 'CARDIO', type: null }
  ]
  const matches = matchPlanItems(items, [climb(101), run(102)])
  assert.deepEqual([...matches.keys()], [1, 3])
  assert.equal(matches.get(3)?.id, 102)
})

test('个人计划与教练额外任务共同统计，ID 相同也不会覆盖', () => {
  const program = { id: 10, items: [climb(1), run(2)] }
  const rows = [
    { id: 100, programId: 10, programItemId: 1, recordId: 101 },
    { id: 1, programId: 20, coachRelationId: 3, recordId: 102 }
  ]
  const items = mergeWeekItems(program, rows, false)
  assert.deepEqual(items.map(item => item.taskKey), ['item-1', 'item-2', 'task-1'])
  assert.equal(items.filter(item => item.recordId).length, 2)
  assert.equal(items[2].weeklyTask, true)
  assert.equal(items[0].weeklyTask, undefined)
})
