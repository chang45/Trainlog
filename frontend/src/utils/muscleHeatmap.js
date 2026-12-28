import { addDays, isoDate } from './date.js'
import { matchTrainingTargets, TRAINING_TARGETS } from './trainingTargets.js'

// 保持与训练记录类型一致；臀部独立分类，腹部归入核心。
export const MUSCLE_GROUPS = [
  { type: 'CHEST', label: '胸部', exerciseGroup: 'CHEST' },
  { type: 'BACK', label: '背部', exerciseGroup: 'BACK' },
  { type: 'SHOULDER', label: '肩部', exerciseGroup: 'SHOULDER' },
  { type: 'ARM', label: '手臂', exerciseGroup: 'ARM' },
  { type: 'ABS', label: '腹部', exerciseGroup: 'CORE' },
  { type: 'HIPS', label: '臀部', exerciseGroup: 'HIPS' },
  { type: 'LEG', label: '腿部', exerciseGroup: 'LEG' }
]

export const MUSCLE_PERIODS = [7, 14, 30]
export const MUSCLE_COLORS = ['#dce3dd', '#f1cc85', '#88b79a', '#307553']

export function muscleDateRange(days, end) {
  const period = MUSCLE_PERIODS.includes(days) ? days : 7
  const date = new Date(end + 'T00:00:00')
  return { from: isoDate(addDays(date, 1 - period)), to: end }
}

// 以实际训练天数作为颜色依据，不代表肌肉恢复情况、强度或训练质量。
export function muscleThresholds(days) {
  return [Math.max(1, Math.floor(days / 7)), Math.max(3, Math.floor(days * 3 / 7))]
}

export function muscleLevel(count, days) {
  const [low, medium] = muscleThresholds(days)
  if (count <= 0) return 0
  if (count <= low) return 1
  if (count <= medium) return 2
  return 3
}

export function muscleLegend(days) {
  const [low, medium] = muscleThresholds(days)
  return [
    { level: 0, label: '0天' },
    { level: 1, label: low === 1 ? '1天' : '1–' + low + '天' },
    { level: 2, label: (low + 1) + '–' + medium + '天' },
    { level: 3, label: (medium + 1) + '天及以上' }
  ]
}

const groupByType = new Map(MUSCLE_GROUPS.map(group => [group.type, group.exerciseGroup]))

// 日历按天和大类聚合，已经丢失了动作名。热力图和 3D 页共用同一份明细口径。
export async function loadMuscleRows(range, fetchPage, fetchCatalog, isCurrent = () => true) {
  const rows = []
  const seen = new Set()
  const unresolved = []
  let pages = 1
  for (let page = 1; page <= pages; page++) {
    const data = await fetchPage({ ...range, page, size: 100 })
    if (!isCurrent()) return []
    if (!Array.isArray(data?.items) || !Number.isSafeInteger(data.totalPages) || data.totalPages < 0) {
      throw new Error('Invalid training records page')
    }
    if (page === 1) pages = data.totalPages
    for (const item of data.items) {
      if (!item || (item.id != null && seen.has(item.id))) continue
      if (item.id != null) seen.add(item.id)
      const { type, trainingDate, durationMinutes, exerciseId, title } = item
      const group = groupByType.get(type)
      const row = {
        type, trainingDate, minutes: durationMinutes, recordCount: 1,
        areaIds: group ? matchTrainingTargets(group, title) : []
      }
      rows.push(row)
      if (group && !row.areaIds.length && exerciseId != null) unresolved.push({ row, group, exerciseId })
    }
  }
  // 只有用户修改过项目标题等无法直接定位的记录，才需要补查动作库。
  if (unresolved.length) {
    const catalog = await fetchCatalog().catch(() => [])
    if (!isCurrent()) return []
    const names = new Map((Array.isArray(catalog) ? catalog : []).map(item => [String(item.id), item.name]))
    for (const { row, group, exerciseId } of unresolved) {
      row.areaIds = matchTrainingTargets(group, names.get(String(exerciseId)))
    }
  }
  return rows
}

function stats() {
  return { dates: new Set(), records: 0, minutes: 0, lastDate: null }
}

function accumulate(target, date, records, minutes) {
  target.dates.add(date)
  target.records += records
  if (Number.isFinite(minutes) && minutes >= 0) target.minutes += minutes
  if (!target.lastDate || date > target.lastDate) target.lastDate = date
}

function summarize({ dates, ...item }) {
  return { ...item, days: dates.size }
}

export function summarizeMuscles(rows, { from, to }) {
  const summaries = new Map(MUSCLE_GROUPS.map(group => [group.type, {
    ...group, ...stats(), unassigned: 0,
    areas: TRAINING_TARGETS.filter(t => t.group === group.exerciseGroup)
      .map(({ id, name, label }) => ({ id, name, label, ...stats() }))
  }]))
  for (const row of Array.isArray(rows) ? rows : []) {
    const muscle = summaries.get(row?.type)
    const date = row?.trainingDate
    const records = Number(row?.recordCount)
    if (!muscle || typeof date !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(date)
        || date < from || date > to || !Number.isFinite(records) || records <= 0) continue
    const minutes = Number(row.minutes)
    // 复合动作可以关联多个部位，大类仍只计一次。
    accumulate(muscle, date, records, minutes)
    const matches = muscle.areas.filter(area => row.areaIds?.includes(area.id))
    if (!matches.length) muscle.unassigned += records
    for (const area of matches) accumulate(area, date, records, minutes)
  }
  return [...summaries.values()].map(({ areas, ...muscle }) => ({
    ...summarize(muscle), areas: areas.map(summarize)
  }))
}
