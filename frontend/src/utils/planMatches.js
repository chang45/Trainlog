/**
 * 同日同种训练只完成一项计划。先匹配具体项目，再匹配“任意”大类项。
 * 重复计划项需要在不同日期完成该种训练。
 */
export function matchPlanItems(items, records) {
  const matches = new Map()
  const usedDays = new Set()
  const trainingKey = record => record.trainingDate && record.type
    ? `${record.trainingDate}:${record.type}`
    : (record.id ?? record)

  function assign(item, predicate) {
    const record = records.find((candidate) =>
      !usedDays.has(trainingKey(candidate)) && predicate(candidate)
    )
    if (!record) return
    matches.set(item.id, record)
    usedDays.add(trainingKey(record))
  }

  for (const item of items) {
    if (item.type) assign(item, (record) => record.type === item.type)
  }
  for (const item of items) {
    if (!item.type) assign(item, (record) => record.category === item.category)
  }

  return matches
}

/** 合并已筛选的周任务与个人模板。计划项和周任务 ID 分属不同表。 */
export function mergeWeekItems(program, tasks, snapshotMode) {
  const weeklyItem = task => ({ ...task, taskKey: 'task-' + task.id, weeklyTask: true })
  if (snapshotMode) return tasks.map(weeklyItem)
  const personal = (program?.items || []).map(item => {
    const task = tasks.find(row => row.programId === program.id && row.programItemId === item.id)
    return { ...item, taskKey: 'item-' + item.id, recordId: task?.recordId, status: task?.status,
      trainingDate: task?.trainingDate, actualDuration: task?.actualDuration, actualDistance: task?.actualDistance, recordCount: task?.recordCount, actualCalories: task?.actualCalories }
  })
  const extra = tasks.filter(task => task.coachRelationId &&
    !personal.some(item => task.programId === program?.id && item.id === task.programItemId))
    .map(weeklyItem)
  return [...personal, ...extra]
}
