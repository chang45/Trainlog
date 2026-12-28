/**
 * 一条训练记录最多完成一项计划。先匹配具体项目，再匹配“任意”大类项。
 * 同类的重复计划项需要不同的训练记录，按计划项顺序分配。
 */
export function matchPlanItems(items, records) {
  const matches = new Map()
  const usedRecords = new Set()

  function assign(item, predicate) {
    const record = records.find((candidate) =>
      !usedRecords.has(candidate.id ?? candidate) && predicate(candidate)
    )
    if (!record) return
    matches.set(item.id, record)
    usedRecords.add(record.id ?? record)
  }

  for (const item of items) {
    if (item.type) assign(item, (record) => record.type === item.type)
  }
  for (const item of items) {
    if (!item.type) assign(item, (record) => record.category === item.category)
  }

  return matches
}
