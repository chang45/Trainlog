<script setup>
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  title: { type: String, default: '' },
  subtitle: { type: String, default: '' },
  icon: { type: String, default: '' },
  tone: { type: String, default: '' },
  wide: { type: Boolean, default: false },
  busy: { type: Boolean, default: false }
})

const emit = defineEmits(['update:open'])

const panel = ref(null)
let previousActive = null
let previousOverflow = ''
let previousPaddingRight = ''
const titleId = `dialog-title-${Math.random().toString(36).slice(2, 8)}`

function close() {
  if (props.busy) return
  emit('update:open', false)
}

function focusableElements() {
  if (!panel.value) return []
  const selector =
    'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'
  return Array.from(panel.value.querySelectorAll(selector)).filter(
    (element) => element.offsetParent !== null || element === document.activeElement
  )
}

function onKeydown(event) {
  if (!props.open) return
  if (event.key === 'Escape') {
    event.preventDefault()
    close()
    return
  }
  if (event.key !== 'Tab') return

  const list = focusableElements()
  if (!list.length) {
    event.preventDefault()
    panel.value?.focus()
    return
  }

  const first = list[0]
  const last = list[list.length - 1]
  if (event.shiftKey && (document.activeElement === first || document.activeElement === panel.value)) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault()
    first.focus()
  }
}

function lockPage() {
  previousActive = document.activeElement
  previousOverflow = document.body.style.overflow
  previousPaddingRight = document.body.style.paddingRight
  const gap = window.innerWidth - document.documentElement.clientWidth
  document.body.style.overflow = 'hidden'
  if (gap > 0) document.body.style.paddingRight = `${gap}px`
  document.addEventListener('keydown', onKeydown)
}

function unlockPage() {
  document.removeEventListener('keydown', onKeydown)
  document.body.style.overflow = previousOverflow
  document.body.style.paddingRight = previousPaddingRight
  if (previousActive && typeof previousActive.focus === 'function') {
    previousActive.focus()
  }
  previousActive = null
}

watch(
  () => props.open,
  async (open) => {
    if (open) {
      lockPage()
      await nextTick()
      panel.value?.focus()
    } else {
      unlockPage()
    }
  }
)

onBeforeUnmount(() => {
  unlockPage()
})
</script>

<template>
  <Teleport to="body">
    <Transition name="modal">
      <div v-if="open" class="overlay" @click.self="close">
        <section
          ref="panel"
          class="dialog"
          :class="{ wide }"
          role="dialog"
          aria-modal="true"
          :aria-labelledby="titleId"
          tabindex="-1"
        >
          <header class="dialog-head">
            <span v-if="icon" class="dialog-icon" :class="tone" aria-hidden="true">
              <AppIcon :name="icon" :size="18" />
            </span>
            <div class="dialog-head-main">
              <h2 :id="titleId">{{ title }}</h2>
              <p v-if="subtitle">{{ subtitle }}</p>
            </div>
            <button class="icon-btn" type="button" title="关闭" :disabled="busy" @click="close">
              <AppIcon name="close" :size="18" />
            </button>
          </header>

          <div class="dialog-body">
            <slot></slot>
          </div>

          <footer v-if="$slots.footer" class="dialog-foot">
            <slot name="footer"></slot>
          </footer>
        </section>
      </div>
    </Transition>
  </Teleport>
</template>
