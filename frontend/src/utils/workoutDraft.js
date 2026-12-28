import { defaultExerciseType, localDate } from './workouts.js'
import { isPristineWorkoutDraft, MAX_WORKOUT_EXERCISES } from './workoutReuse.js'

export const uuid = () => globalThis.crypto?.randomUUID?.() || ('session-' + Date.now() + '-' + Math.random().toString(36).slice(2))
export const makeSet = () => ({ key: uuid(), reps: 10, weightKg: '', restSeconds: 60 })
export const makeExercise = () => ({ key: uuid(), exerciseId: null, title: '', category: 'STRENGTH', type: 'CHEST', durationMinutes: 10, distanceKm: '', setDetails: [makeSet()] })
export const makeDraft = () => ({ clientId: uuid(), title: '本次训练', trainingDate: localDate(), records: [makeExercise()] })

export function workoutSlots(draft) {
  return MAX_WORKOUT_EXERCISES - (draft && !isPristineWorkoutDraft(draft) ? draft.records.length : 0)
}

// Validate the whole selection before touching the active session or its rest timer.
export function withExercises(draft, selection) {
  if (!selection.length) throw new Error('请先选择动作')
  if (selection.length > workoutSlots(draft)) throw new Error('一次最多记录 30 个动作')
  const current = draft || makeDraft()
  const rows = selection.map(exercise => ({
    ...makeExercise(),
    exerciseId: exercise.id,
    title: exercise.name,
    category: exercise.category,
    type: defaultExerciseType(exercise)
  }))
  const previous = isPristineWorkoutDraft(current) ? [] : current.records
  return { ...current, records: [...previous, ...rows] }
}
