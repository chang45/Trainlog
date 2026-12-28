<script setup>
import { computed, nextTick, ref, useId, watch } from 'vue'
import { exerciseSearchLabel, filterExercises, groupExercises, exerciseGroupLabel } from '../utils/workouts'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  exercises: { type: Array, default: () => [] },
  modelValue: { type: [Number, String], default: null },
  disabled: Boolean,
  loading: Boolean,
  id: String
})
const emit = defineEmits(['update:modelValue'])
const uid = useId()
const inputId = computed(() => props.id || uid)
const listId = uid + '-options'
const input = ref(null)
const root = ref(null)
const open = ref(false)
const query = ref('')
const active = ref(0)
const selected = computed(() => props.exercises.find(item => String(item.id) === String(props.modelValue)))
const matches = computed(() => groupExercises(filterExercises(props.exercises, query.value)).flatMap(group => group.items))
const options = computed(() => [{ id: null, name: '自定义动作' }, ...matches.value])
function startsGroup(item, index) {
  return item.id != null && (index === 1 || exerciseGroupLabel(item) !== exerciseGroupLabel(options.value[index - 1]))
}
const display = computed(() => open.value ? query.value : (selected.value?.name || ''))

watch(query, value => { active.value = value.trim() && matches.value.length ? 1 : 0 })
watch(() => props.disabled, value => { if (value) close() })

function show() {
  if (props.disabled || open.value) return
  query.value = ''
  active.value = 0
  open.value = true
}
function close() { open.value = false; query.value = '' }
function select(item) {
  emit('update:modelValue', item.id)
  close()
}
function onBlur(event) {
  if (!root.value?.contains(event.relatedTarget)) close()
}
function onInput(event) {
  show()
  query.value = event.target.value
}
function toggle() {
  if (open.value) close()
  else { show(); input.value?.focus() }
}
async function onKey(event) {
  if (event.key === 'Escape' && open.value) {
    event.preventDefault(); close()
  } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    if (!open.value) show()
    else active.value = (active.value + (event.key === 'ArrowDown' ? 1 : -1) + options.value.length) % options.value.length
    await nextTick()
    root.value?.querySelector('[data-active="true"]')?.scrollIntoView({ block: 'nearest' })
  } else if (event.key === 'Enter' && open.value) {
    event.preventDefault()
    if (options.value[active.value]) select(options.value[active.value])
  }
}
</script>

<template>
  <div ref="root" class="exercise-select" @focusout="onBlur">
    <div class="search-trigger">
      <input :id="inputId" ref="input" class="input" type="text" role="combobox"
             autocomplete="off" aria-autocomplete="list" :aria-controls="listId"
             :aria-expanded="open" :aria-activedescendant="open ? listId + '-' + active : undefined"
             :value="display" :disabled="disabled" :placeholder="loading ? '动作库加载中…' : (open && selected ? selected.name : '搜索动作或自定义')"
             @focus="show" @click="show" @input="onInput" @keydown="onKey" />
      <button type="button" class="toggle" tabindex="-1" :disabled="disabled" :aria-label="open ? '关闭动作列表' : '打开动作列表'"
              @mousedown.prevent @click="toggle">
        <AppIcon :name="open ? 'chevron-down' : 'search'" :size="17" />
      </button>
    </div>
    <div v-if="open" class="search-popup">
      <ul :id="listId" role="listbox" aria-label="动作库">
        <template v-for="(item, index) in options" :key="item.id ?? 'custom'">
        <li v-if="startsGroup(item, index)" role="presentation" class="exercise-group-heading">{{ exerciseGroupLabel(item) }}</li>
        <li :id="listId + '-' + index"
            role="option" :aria-selected="String(item.id) === String(modelValue)"
            :data-active="active === index" @mouseenter="active = index" @mousedown.prevent @click="select(item)">
          <span><strong>{{ item.name }}</strong><small v-if="item.id != null">{{ exerciseSearchLabel(item) }}</small></span>
          <AppIcon v-if="String(item.id) === String(modelValue)" name="check" :size="16" />
        </li>
        </template>
      </ul>
      <p v-if="!matches.length" class="search-empty">{{ loading ? '正在加载动作库' : '没有匹配的动作，可以选择自定义动作' }}</p>
    </div>
  </div>
</template>

<style scoped>
.exercise-select{position:relative;min-width:0}
.search-trigger{position:relative}
.search-trigger .input{padding-right:38px}
.toggle{position:absolute;right:5px;top:50%;transform:translateY(-50%);display:grid;place-items:center;width:31px;height:31px;border:0;background:transparent;color:var(--text-2);cursor:pointer;border-radius:7px}
.toggle:hover{background:var(--surface-selected)}
.search-popup{position:absolute;top:calc(100% + 6px);left:0;right:0;z-index:20;max-height:280px;overflow-y:auto;overscroll-behavior:contain;background:var(--surface,#fff);border:1px solid var(--border);border-radius:10px;box-shadow:0 8px 24px #172b4d24;padding:5px}
.search-popup ul{list-style:none;margin:0;padding:0}
.search-popup li{display:flex;align-items:center;justify-content:space-between;gap:8px;padding:9px 10px;border-radius:7px;cursor:pointer;font-size:14px;line-height:1.4;color:var(--text-1)}
.search-popup li.exercise-group-heading{padding:7px 10px 3px;color:var(--text-2);font-size:11px;font-weight:650;cursor:default;border-top:1px solid var(--border);margin-top:4px}.search-popup li[data-active="true"]{background:var(--surface-selected,#edf3ff)}
.search-popup li[aria-selected="true"]{color:var(--action)}
.search-popup li span{min-width:0;display:grid;gap:3px}
.search-popup li strong{font-weight:500;overflow-wrap:anywhere}
.search-popup li small,.search-empty{font-size:12px;color:var(--text-2)}
.search-empty{padding:8px;margin:0}
</style>
