import { computed, onScopeDispose, ref, watch } from 'vue'
import { isPristineWorkoutDraft } from '../utils/workoutReuse.js'

export const workoutNavigationKey = Symbol('workoutNavigation')

// Keep the timer and in-progress sets alive while the signed-in layout is mounted.
export function createWorkoutNavigation(user, onRestComplete) {
  const key = 'trainlog.workoutDraft.' + (user?.id || user?.username || 'user')
  const draft = ref(null)
  try {
    const saved = JSON.parse(localStorage.getItem(key))
    if (saved?.clientId && Array.isArray(saved.records) && saved.records.length &&
        saved.records.every(row => row && Array.isArray(row.setDetails))) {
      draft.value = saved
    }
  } catch { /* Storage can be unavailable in private mode. */ }

  const hasDraft = computed(() => !!draft.value && !isPristineWorkoutDraft(draft.value))
  watch(draft, value => {
    try {
      if (hasDraft.value) localStorage.setItem(key, JSON.stringify(value))
      else localStorage.removeItem(key)
    } catch { /* The in-memory draft still survives a tab change. */ }
  }, { deep: true })

  const remaining = ref(0)
  const restLabel = ref('')
  const restText = computed(() => Math.floor(remaining.value / 60) + ':' + String(remaining.value % 60).padStart(2, '0'))
  const canResume = computed(() => remaining.value > 0 || hasDraft.value)
  let timer
  function stopRest() {
    clearInterval(timer)
    remaining.value = 0
    restLabel.value = ''
  }
  function startRest(label, duration) {
    const seconds = Math.max(0, Math.min(3600, Number(duration) || 0))
    if (!seconds) return
    stopRest()
    restLabel.value = label
    const until = Date.now() + seconds * 1000
    remaining.value = Math.ceil(seconds)
    timer = setInterval(() => {
      remaining.value = Math.max(0, Math.ceil((until - Date.now()) / 1000))
      if (!remaining.value) {
        stopRest()
        onRestComplete()
      }
    }, 250)
  }
  onScopeDispose(stopRest)
  return { draft, canResume, remaining, restLabel, restText, startRest, stopRest }
}

export function trainingDestination(route, resume) {
  const onRecords = route.path === '/records'
  if (onRecords && (!resume || route.query.mode === 'training')) return route.fullPath
  if (!resume) return '/records'
  return { name: 'records', query: { ...(onRecords ? route.query : {}), mode: 'training' } }
}
