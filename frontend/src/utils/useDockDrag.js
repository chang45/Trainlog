import { computed, ref } from 'vue'

// Each destination is one unit wide. Slow down near the centres without
// changing which tab owns either side of a boundary.
export function dockPosition(x, left, width, count) {
  const raw = Math.min(count - 1, Math.max(0, (x - left) * count / width - 0.5))
  return raw - 0.1 * Math.sin(2 * Math.PI * raw)
}

export function useDockDrag(selected, count, select) {
  const preview = ref(null)
  const position = computed(() => preview.value ?? selected.value)
  const highlighted = computed(() => Math.round(position.value))
  const tracking = computed(() => preview.value !== null)
  let start
  let ignoreClick = false

  function down(event) {
    if (!event.isPrimary || event.button !== 0 || event.ctrlKey || event.metaKey || event.altKey || event.shiftKey) return
    ignoreClick = false
    start = { id: event.pointerId, x: event.clientX, y: event.clientY }
  }

  function move(event) {
    if (!start || start.id !== event.pointerId) return
    const dx = Math.abs(event.clientX - start.x)
    const dy = Math.abs(event.clientY - start.y)
    if (!tracking.value) {
      if (Math.max(dx, dy) < 9) return
      ignoreClick = true
      if (dy >= dx) return cancel()
      start.box = event.currentTarget.getBoundingClientRect()
      event.currentTarget.setPointerCapture(event.pointerId)
    }
    const { left, width, top, bottom } = start.box
    if (event.clientY < top - 32 || event.clientY > bottom + 32) return cancel()
    preview.value = dockPosition(event.clientX, left, width, count.value)
  }

  function release(event) {
    if (!start || start.id !== event.pointerId) return
    if (tracking.value) {
      move(event)
      if (tracking.value) select(highlighted.value)
    }
    cancel()
  }

  function cancel() {
    start = null
    preview.value = null
  }

  function guardClick(event) {
    // Some touch browsers synthesize a click after pointerup. Keyboard clicks
    // have detail 0 and must always go through.
    if (!ignoreClick || !event.detail) return
    event.preventDefault()
    event.stopPropagation()
    ignoreClick = false
  }

  return { position, highlighted, tracking, down, move, release, cancel, guardClick }
}
