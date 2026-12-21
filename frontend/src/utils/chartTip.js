import { computed, ref, watch } from 'vue'

// 鼠标、触控和键盘共用同一个日期索引，切换统计周期时清空选中项。
export function useChartTip(chart) {
  const index = ref(null)
  const tip = computed(() => {
    const day = chart.value[index.value]
    if (!day) return null
    return { day, index: index.value, left: (index.value + 0.5) / chart.value.length * 100 }
  })

  function select(next) {
    index.value = Math.min(chart.value.length - 1, Math.max(0, next))
  }

  function hide() {
    index.value = null
  }

  function move(event) {
    const current = index.value ?? chart.value.length - 1
    switch (event.key) {
      case 'ArrowLeft':
      case 'ArrowDown': select(current - 1); break
      case 'ArrowRight':
      case 'ArrowUp': select(current + 1); break
      case 'Home': select(0); break
      case 'End': select(chart.value.length - 1); break
      case 'Escape': hide(); break
      default: return
    }
    event.preventDefault()
  }

  watch(chart, hide)
  return { tip, select, hide, move }
}
