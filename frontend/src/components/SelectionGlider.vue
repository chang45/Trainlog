<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'

// The highlight lives behind all choices. Only it stretches, never their text.
const props = defineProps({ selection: [String, Number] })
const marker = ref(null)
let observer
let motion
let current

function align(animate = false) {
  const el = marker.value
  if (!el) return
  const track = el.parentElement
  const item = track.querySelector('.is-active, [aria-pressed="true"], .active')
  if (item !== current) {
    if (current) observer?.unobserve(current)
    current = item
    if (item) observer?.observe(item)
  }
  if (!item?.offsetWidth) {
    motion?.cancel()
    el.hidden = true
    return
  }
  if (!animate && !el.hidden && el.offsetLeft === item.offsetLeft && el.offsetTop === item.offsetTop &&
      el.offsetWidth === item.offsetWidth && el.offsetHeight === item.offsetHeight) return
  const old = el.getBoundingClientRect()
  const box = item.getBoundingClientRect()
  motion?.cancel()
  el.hidden = false
  Object.assign(el.style, {
    left: item.offsetLeft + 'px', top: item.offsetTop + 'px',
    width: item.offsetWidth + 'px', height: item.offsetHeight + 'px'
  })
  if (!animate || !old.width || !el.animate || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  const x = old.left - box.left
  const y = old.top - box.top
  if (Math.abs(x) + Math.abs(y) < 1) return
  const stretch = Math.abs(x) > Math.abs(y) ? 'scale(1.23,.91)' : 'scale(.98,1.26)'
  motion = el.animate([
    { transform: `translate(${x}px,${y}px) scale(${old.width / box.width},${old.height / box.height})` },
    { transform: `translate(${x * .45}px,${y * .45}px) ${stretch}`, offset: .34 },
    { transform: `translate(${-Math.sign(x) * 2}px,${-Math.sign(y) * 2}px)`, offset: .78 },
    { transform: 'none' }
  ], { duration: 300, easing: 'cubic-bezier(.2,.65,.35,1)' })
}

watch(() => props.selection, () => align(true), { flush: 'post' })
onMounted(() => {
  observer = new ResizeObserver(() => align())
  observer.observe(marker.value.parentElement)
  align()
})
onBeforeUnmount(() => {
  observer?.disconnect()
  motion?.cancel()
})
</script>

<template>
  <span ref="marker" class="glider" aria-hidden="true" hidden></span>
</template>

<style scoped>
.glider { position: absolute; pointer-events: none; z-index: -1; }
</style>
