import { TRAINING_TYPES, typeLabel, categoryLabel } from './trainingTypes.js'

export const MAX_TRAINING_SETS = 99

export function caloriePending(record) {
  return record?.calorieStatus === 'PENDING' || record?.calorieStatus === 'PROCESSING'
}

export function calorieLabel(record) {
  if (caloriePending(record)) return '估算中…'
  if (record?.calorieStatus === 'FAILED') return '估算失败'
  return record?.calories != null ? record.calories + ' 千卡' : '未记录热量'
}

// 只追加，不覆盖已有组；每个副本都是独立对象。
export function repeatSets(sets, target, fallback = {}, makeKey) {
  const count = Math.max(0, Math.min(MAX_TRAINING_SETS, Math.floor(Number(target) || 0)) - sets.length)
  const last = sets.at(-1) || fallback
  return Array.from({ length: count }, () => ({
    reps: last.reps ?? 10,
    weightKg: last.weightKg ?? '',
    restSeconds: last.restSeconds ?? 60,
    ...(makeKey ? { key: makeKey() } : {})
  }))
}

export const EXERCISE_GROUPS = Object.freeze([
  { value: 'CHEST', label: '胸部' },
  { value: 'BACK', label: '背部' },
  { value: 'SHOULDER', label: '肩部' },
  { value: 'ARM', label: '手臂' },
  { value: 'LEG', label: '腿部' },
  { value: 'HIPS', label: '臀部' },
  { value: 'CORE', label: '核心 / 腹部' },
  { value: 'CARDIO', label: '有氧' }
])

export const EXERCISE_DIFFICULTIES = Object.freeze([
  { value: 'BEGINNER', label: '入门' },
  { value: 'INTERMEDIATE', label: '进阶' },
  { value: 'ADVANCED', label: '高级' }
])

export function exerciseGroupOf(exercise) {
  if (exercise.category === 'CARDIO') return 'CARDIO'
  const raw = String(exercise.muscleGroup || '').toUpperCase()
  const aliases = { ABS: 'CORE', ABDOMEN: 'CORE', GLUTES: 'HIPS', ARMS: 'ARM', BICEPS: 'ARM', TRICEPS: 'ARM' }
  return aliases[raw] || raw
}

export function exerciseGroupLabel(exercise) {
  const value = exerciseGroupOf(exercise)
  return EXERCISE_GROUPS.find(group => group.value === value)?.label || '其他'
}

export function groupExercises(exercises) {
  const known = new Map(EXERCISE_GROUPS.map(group => [group.value, { ...group, items: [] }]))
  const other = { value: 'OTHER', label: '其他', items: [] }
  for (const item of exercises) (known.get(exerciseGroupOf(item)) || other).items.push(item)
  return [...known.values(), other].filter(group => group.items.length)
}

export function exerciseSearchLabel(exercise) {
  const groupLabel = exerciseGroupLabel(exercise)
  const trainingLabel = typeLabel(defaultExerciseType(exercise))
  const difficulty = EXERCISE_DIFFICULTIES.find(item => item.value === exercise.difficulty)?.label
  return [...new Set([groupLabel, trainingLabel, exercise.equipment || '自重', difficulty].filter(Boolean))].join(' · ')
}

export function filterExercises(exercises, query) {
  const words = String(query || '').trim().toLowerCase().split(/\s+/).filter(Boolean)
  return exercises.filter(exercise => {
    const text = [exercise.name, exercise.muscleGroup, exercise.category, exercise.description,
      exerciseSearchLabel(exercise), categoryLabel(exercise.category)].join(' ').toLowerCase()
    return words.every(word => text.includes(word))
  })
}
export function localDate(date = new Date()) {
  return [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-')
}

export function defaultExerciseType(exercise) {
  if (exercise.category === 'CARDIO') {
    const name = String(exercise.name || '')
    if (/间歇|hiit/i.test(name)) return 'HIIT'
    if (/跳绳|jump.?rope/i.test(name)) return 'JUMP_ROPE'
    if (/椭圆|elliptical/i.test(name)) return 'ELLIPTICAL'
    if (/划船|rowing/i.test(name)) return 'ROWING'
    if (/泳|swim/i.test(name)) return 'SWIMMING'
    if (/骑|单车|bike|cycl/i.test(name)) return 'CYCLING'
    if (/爬坡|登阶|楼梯|incline/i.test(name)) return 'INCLINE'
    if (/步行|快走|慢走|walking/i.test(name)) return 'WALKING'
    if (/开合|登山跑|波比|有氧操|aerobic/i.test(name)) return 'AEROBICS'
    return 'RUNNING'
  }
  const group = exerciseGroupOf(exercise)
  const muscle = group === 'CORE' ? 'ABS' : group
  return TRAINING_TYPES.some(type => type.value === muscle && type.category === 'STRENGTH') ? muscle : 'CHEST'
}
export function setVolume(sets = []) {
  return sets.reduce((total, set) => total + (Number(set.weightKg) || 0) * (Number(set.reps) || 0), 0)
}

export function calendarCells(firstDate) {
  const year = firstDate.getFullYear()
  const month = firstDate.getMonth()
  const first = new Date(year, month, 1)
  const start = (first.getDay() + 6) % 7
  const length = new Date(year, month + 1, 0).getDate()
  return Array.from({ length: Math.ceil((start + length) / 7) * 7 }, (_, i) => {
    const date = new Date(year, month, i - start + 1)
    return { date: localDate(date), day: date.getDate(), inMonth: date.getMonth() === month }
  })
}

export function targetStatus(actual, target) {
  if (target == null || Number(target) <= 0) return null
  return { actual: Number(actual) || 0, target: Number(target), percent: Math.round((Number(actual) || 0) / Number(target) * 100) }
}
