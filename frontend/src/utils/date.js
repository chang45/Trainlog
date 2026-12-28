export const WEEKDAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']

export function isoDate(date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function addDays(date, days) {
  const result = new Date(date)
  result.setDate(result.getDate() + days)
  return result
}

/** 按本地日历计算，起止两天均计入范围。 */
export function recentDateRange(days, today = new Date()) {
  if (!days) return { from: '', to: '' }
  return { from: isoDate(addDays(today, 1 - days)), to: isoDate(today) }
}

export function matchDateRange(from, to, periods, today = new Date()) {
  if (!from && !to) return 0
  if (!from || to !== isoDate(today)) return null
  return periods.find(p => p.days && recentDateRange(p.days, today).from === from)?.days ?? null
}

/** 某天所在周的周一（0 点） */
export function mondayOf(date = new Date()) {
  const result = new Date(date)
  result.setHours(0, 0, 0, 0)
  result.setDate(result.getDate() - ((result.getDay() + 6) % 7))
  return result
}
