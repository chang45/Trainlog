import { computed, onBeforeUnmount, ref, toValue, watch } from 'vue'
import { fetchRecords } from '../api/training'
import { summarizeTrainingEnergy } from './nutrition'

// 按指定日期读取完整记录，而不是只统计首页的最近五条。
export function useDailyTrainingEnergy(date) {
  const records = ref([])
  const loading = ref(true)
  const failed = ref(false)
  const summary = computed(() => summarizeTrainingEnergy(records.value))
  let requestId = 0
  let timer = null
  let disposed = false

  async function refresh(silent = false) {
    window.clearTimeout(timer)
    const id = ++requestId
    const day = toValue(date)
    if (!silent) { loading.value = true; failed.value = false; records.value = [] }
    try {
      const byId = new Map()
      let page = 1
      let totalPages = 1
      if (day) {
        do {
          const response = await fetchRecords({ from: day, to: day, page, size: 100 })
          if (disposed || id !== requestId) return
          for (const row of response?.items || []) byId.set(row.id, row)
          totalPages = Number(response?.totalPages) || 0
          page++
        } while (page <= totalPages)
      }
      if (disposed || id !== requestId) return
      records.value = [...byId.values()]
      failed.value = false
    } catch {
      if (disposed || id !== requestId) return
      failed.value = true
    } finally {
      if (!disposed && id === requestId) {
        loading.value = false
        if (summary.value.pending) timer = window.setTimeout(() => refresh(true), 3500)
      }
    }
  }
  watch(() => toValue(date), () => refresh(), { immediate: true })
  onBeforeUnmount(() => { disposed = true; requestId++; window.clearTimeout(timer) })
  return { records, summary, loading, failed, refresh }
}
