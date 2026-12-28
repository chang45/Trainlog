import { test } from 'node:test'
import assert from 'node:assert/strict'
import { matchDateRange, recentDateRange } from '../src/utils/date.js'

const periods = [0, 1, 7, 30].map(days => ({ days }))

for (const [end, seven, thirty] of [
  ['2026-12-27', '2026-12-21', '2026-11-28'],
  ['2027-01-01', '2026-12-26', '2026-12-03'],
  ['2024-03-01', '2024-02-24', '2024-02-01'],
  ['2026-03-10', '2026-03-04', '2026-02-09'],
  ['2026-11-02', '2026-10-27', '2026-10-04'],
  ['2026-03-31', '2026-03-25', '2026-03-02']
]) {
  test('快捷筛选与链接回显使用相同的本地日期 ' + end, () => {
    const now = new Date(end + 'T00:30:00')
    for (const [days, start] of [[0, ''], [1, end], [7, seven], [30, thirty]]) {
      const { from, to } = recentDateRange(days, now)
      assert.deepEqual({ from, to }, { from: start, to: days ? end : '' })
      assert.equal(matchDateRange(from, to, periods, now), days)
    }
    for (const [from, to] of [[seven, seven], ['', end], [seven, ''], [thirty, seven]]) {
      assert.equal(matchDateRange(from, to, periods, now), null)
    }
  })
}
