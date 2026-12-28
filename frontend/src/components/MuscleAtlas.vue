<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { fetchRecords } from '../api/training'
import { fetchExercises } from '../api/exercise'
import { addDays, isoDate, recentDateRange } from '../utils/date'
import { MUSCLE_GROUPS, loadMuscleRows, summarizeMuscles } from '../utils/muscleHeatmap'
import { TARGET_BY_ID } from '../utils/trainingTargets'
import MuscleFigure from './MuscleFigure.vue'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  group: { type: String, required: true },
  detail: { type: String, default: '' },
  preview: { type: String, default: '' },
  groups: { type: Array, required: true },
  counts: { type: Object, required: true }
})
const emit = defineEmits(['select'])
const canvas = ref(null)
const state = ref('loading')
const back = ref(false)
const zoom = ref(1)
const dragging = ref(false)
const tooltip = ref(null)
const range = recentDateRange(7)
const history = ref(null)
const selected = computed(() => MUSCLE_GROUPS.find(g => g.exerciseGroup === props.group))
const area = computed(() => TARGET_BY_ID[props.detail])
const muscles = computed(() => summarizeMuscles(history.value, range))
const days = Array.from({ length: 7 }, (_, i) => isoDate(addDays(new Date(range.from + 'T00:00:00'), i)))
const week = computed(() => {
  if (!history.value || props.group === 'CARDIO') return []
  const rows = history.value.filter(row => (!selected.value || selected.value.type === row.type)
    && (!area.value || row.areaIds.includes(area.value.id)))
  return days.map(day => {
    const entries = rows.filter(row => row.trainingDate === day)
    const minutes = entries.reduce((sum, row) => sum + (Number(row.minutes) || 0), 0)
    return { day, minutes, trained: entries.some(row => row.recordCount > 0) }
  })
})
const peak = computed(() => Math.max(1, ...week.value.map(item => item.minutes)))
const activeDays = computed(() => week.value.filter(item => item.trained).length)
const totalMinutes = computed(() => week.value.reduce((sum, item) => sum + item.minutes, 0))

let viewer, gesture, hoverFrame, deadline
const controller = new AbortController()
const motion = window.matchMedia('(prefers-reduced-motion: reduce)')
function face(value) {
  back.value = value
  viewer?.face(value)
}
function magnify(value) {
  zoom.value = Math.max(1, Math.min(2.5, value))
  viewer?.zoom(zoom.value)
}
function reset() {
  magnify(1)
  if (area.value && viewer) viewer.focus(props.group, false, props.detail)
  else face(['BACK', 'HIPS'].includes(props.group))
}
function highlight(value = '') {
  if (hoverFrame) cancelAnimationFrame(hoverFrame)
  hoverFrame = 0
  tooltip.value = null
  viewer?.highlight(value)
}
function choose(value, id = '') {
  highlight()
  if (value === props.group && id === props.detail) {
    if (id && viewer && zoom.value === 1) magnify(1.5)
    else reset()
  }
  emit('select', value, id)
}
watch(() => props.preview, id => viewer?.highlight(id ? props.group : '', id))
watch([() => props.group, () => props.detail], ([value, id]) => {
  highlight()
  magnify(id ? 1.5 : 1)
  if (viewer) viewer.focus(value, false, id)
  else back.value = id ? Math.cos(area.value.yaw) < 0 : ['BACK', 'HIPS'].includes(value)
}, { immediate: true })

function down(event) {
  if (!viewer || !event.isPrimary || event.button !== 0) return
  highlight()
  gesture = { id: event.pointerId, x: event.clientX, y: event.clientY }
  canvas.value.setPointerCapture(event.pointerId)
}
function move(event) {
  if (!viewer || !event.isPrimary) return
  const { clientX: x, clientY: y } = event
  const el = canvas.value
  if (gesture?.id === event.pointerId) {
    const dx = x - gesture.x, dy = y - gesture.y
    if (!dragging.value && Math.hypot(dx, dy) < 6) return
    dragging.value = true
    viewer.rotate(dx * Math.PI / Math.min(320, el.clientWidth * .72), dy / el.clientHeight, true)
    gesture.x = x
    gesture.y = y
    return
  }
  if (event.pointerType !== 'mouse' || gesture) return
  cancelAnimationFrame(hoverFrame)
  hoverFrame = requestAnimationFrame(() => {
    hoverFrame = 0
    const region = viewer.pick(x, y)
    viewer.highlight(region?.group || '', region?.detail)
    const box = el.getBoundingClientRect()
    tooltip.value = region && {
      label: region.label || props.groups.find(item => item.value === region.group)?.label,
      x: Math.max(64, Math.min(box.width - 64, x - box.left)),
      y: Math.max(42, y - box.top)
    }
  })
}
function end(event) {
  if (gesture?.id !== event.pointerId) return
  gesture = null
  if (event.type === 'pointerup' && !dragging.value) {
    const region = viewer?.pick(event.clientX, event.clientY)
    if (region) choose(region.group, region.detail)
  }
  dragging.value = false
}
function fallback() {
  highlight()
  viewer?.dispose()
  viewer = null
  state.value = 'fallback'
}
onMounted(async () => {
  loadMuscleRows(range, fetchRecords, fetchExercises, () => !controller.signal.aborted).then(data => {
    if (!controller.signal.aborted && Array.isArray(data)) history.value = data
  }).catch(() => { /* History is optional for browsing. */ })
  let body, engine
  try {
    deadline = setTimeout(() => controller.abort(), 15000)
    const request = fetch(import.meta.env.BASE_URL + 'anatomy.glb?v=4', { signal: controller.signal })
      .then(response => {
        if (!response.ok) throw new Error('Model unavailable')
        return response.arrayBuffer()
      })
    const [module, bytes] = await Promise.all([import('../three/muscleAtlas'), request])
    if (!canvas.value) return
    engine = module
    body = await engine.parseAtlas(bytes)
    if (!canvas.value || controller.signal.aborted) {
      engine.disposeAtlas(body)
      if (canvas.value) fallback()
      return
    }
    viewer = engine.createAtlas(canvas.value, body, { motion, onFace: value => { back.value = value } })
    viewer.focus(props.group, true, props.detail)
    viewer.zoom(zoom.value)
    state.value = 'ready'
  } catch {
    if (body && !viewer) engine.disposeAtlas(body)
    if (canvas.value) fallback()
  } finally {
    clearTimeout(deadline)
  }
})
onBeforeUnmount(() => {
  clearTimeout(deadline)
  controller.abort()
  cancelAnimationFrame(hoverFrame)
  viewer?.dispose()
})
</script>

<template>
  <section class="atlas" aria-label="按身体部位选动作">
    <div class="stage">
      <div class="orbit" :class="{ hidden: zoom > 1 }" aria-hidden="true"></div>
      <div class="model" :class="{ dragging, zoomed: zoom > 1, picking: tooltip }">
        <canvas v-if="state !== 'fallback'" ref="canvas" :tabindex="state === 'ready' ? 0 : -1"
          aria-label="拖动旋转，点击肌群筛选。键盘左右旋转，加减键缩放，Home 复位"
          @pointerdown="down" @pointermove="move" @pointerup="end" @lostpointercapture="end"
          @pointercancel="end" @pointerleave="highlight()" @webglcontextlost="fallback"
          @keydown.left.prevent="viewer?.rotate(-Math.PI / 6)" @keydown.right.prevent="viewer?.rotate(Math.PI / 6)"
          @keydown.home.prevent="reset" @keydown.+.prevent="magnify(zoom + .5)" @keydown.-.prevent="magnify(zoom - .5)"
        ></canvas>
        <MuscleFigure v-else :side="back ? 'back' : 'front'" :muscles="muscles" :selected="selected?.type"
          :period="7" detailed :selected-detail="detail" @select="(type, id) => choose(type === 'ABS' ? 'CORE' : type, id)" />
        <span v-if="tooltip" class="hint" :style="{ left: tooltip.x + 'px', top: tooltip.y + 'px' }">{{ tooltip.label }}</span>
        <div v-if="state === 'loading'" class="atlas-spinner" role="status" aria-label="载入肌群模型"></div>
      </div>
      <div class="rail" role="group" aria-label="按肌群筛选">
        <button v-for="g in groups" :key="g.value" type="button" :aria-pressed="group === g.value"
          @pointerenter="highlight(g.value)" @pointerleave="highlight()" @click="choose(g.value)">
          <i></i>{{ g.value === 'CORE' ? '核心' : g.label }}<small>{{ counts[g.value] }}</small>
        </button>
      </div>
      <div class="faces" role="group" aria-label="人体视角">
        <button type="button" :aria-pressed="!back" @click="face(false)">正面</button>
        <button type="button" :aria-pressed="back" @click="face(true)">背面</button>
      </div>
      <div v-if="state === 'ready'" class="tools">
        <button type="button" title="放大" aria-label="放大" :disabled="zoom >= 2.5" @click="magnify(zoom + .5)"><AppIcon name="plus"/></button>
        <button type="button" title="缩小" aria-label="缩小" :disabled="zoom <= 1" @click="magnify(zoom - .5)"><AppIcon name="minus"/></button>
        <button type="button" title="视角复位" aria-label="视角复位" @click="reset"><AppIcon name="refresh" :size="16"/></button>
      </div>
      <button v-if="area" type="button" class="area-tag" :aria-label="area.name + '，返回整组'" @click="choose(group)">
        <i></i>{{ area.name }}<AppIcon name="close" :size="14"/>
      </button>
      <div v-else-if="state === 'ready'" class="guide">
        <svg viewBox="0 0 28 14" width="25" fill="none" stroke="currentColor" stroke-width="1.4" aria-hidden="true"><path d="M6 4C-3 7 3 12 14 12S30 7 22 4M6 1v5H1"/></svg>
        {{ zoom > 1 ? '拖动调整视角' : '拖动旋转 · 点选肌群' }}
      </div>
      <a class="credit" href="/anatomy-license.txt" target="_blank" rel="noopener" title="Z-Anatomy · 模型署名及授权" aria-label="模型署名及授权"><AppIcon name="info" :size="16"/></a>
    </div>
    <RouterLink v-if="week.length" class="week" :to="{name:'records',query:{...range,type:selected?.type}}">
      <span>近 7 天{{ selected ? ' · ' + (area?.label || selected.label) : '' }}</span>
      <strong>{{ activeDays }} <small>天</small>　{{ totalMinutes }} <small>分钟</small></strong>
      <span class="bars" aria-hidden="true">
        <i v-for="day in week" :key="day.day" :class="{ trained: day.trained }"
          :style="{height: (day.trained ? 22 * day.minutes / peak + 5 : 4) + 'px'}"
          :title="day.day + ' · ' + day.minutes + ' 分钟'"></i>
      </span>
      <span>›</span>
    </RouterLink>
  </section>
</template>

<style scoped>
.atlas{--coral:#ff805f;overflow:hidden;border-radius:22px;display:flex;flex-direction:column;min-width:0;background:#101827;color:#fff;isolation:isolate}
.stage{position:relative;flex:1;min-height:0;--edge:clamp(12px,1.6vw,25px);--inset:60px;--foot:36px;
  background:radial-gradient(ellipse at 55% 37%,#394b63 0%,#1c293d 40%,#101927 75%,#0d1421)}
.stage::before{content:'';position:absolute;inset:0;background-image:linear-gradient(#dfeaff0c 1px,transparent 1px),linear-gradient(90deg,#dfeaff0c 1px,transparent 1px);background-size:40px 40px;mask-image:radial-gradient(ellipse,#000 25%,transparent 82%);pointer-events:none}
.model{position:absolute;inset:8px 0 var(--foot) var(--inset)}
.model canvas{width:100%;height:100%;display:block;touch-action:pan-y pinch-zoom;cursor:grab;outline-offset:-4px}
.picking canvas{cursor:pointer}
.dragging canvas{cursor:grabbing}
.zoomed canvas{touch-action:pinch-zoom}
.orbit{position:absolute;left:calc(50% + var(--inset) / 2);bottom:calc(var(--foot) - 2px);width:44%;height:7%;transform:translateX(-50%);border-radius:50%;border:1px solid #c2d7ff44;box-shadow:0 0 25px #80b1ff12,inset 0 0 25px #8fbfff12;background:radial-gradient(ellipse,#070f1c98,transparent 57%);transition:opacity .2s}
.orbit::after{content:'';position:absolute;inset:16% 10%;border-radius:50%;border:1px dashed #c2d7ff33}
.orbit.hidden{opacity:0}
.rail,.tools,.faces,.guide,.credit{position:absolute;display:flex;align-items:center}
.atlas button{background:none;border:0;color:#cad5e5;cursor:pointer;padding:0;display:flex;align-items:center;justify-content:center;transition:color .16s,background .16s,transform .18s}
.atlas button:disabled{opacity:.35;cursor:default}
.atlas button:not(:disabled):active{transform:scale(.94)}
.atlas .area-tag{position:absolute;bottom:6px;left:calc(50% + var(--inset) / 2);translate:-50% 0;white-space:nowrap;gap:8px;padding:0 12px;height:32px;background:#141e2fe8;border:1px solid #ffffff36;border-radius:20px;color:#fff;font-size:13px;font-weight:600}
.area-tag i{width:7px;height:7px;border-radius:50%;background:var(--coral);box-shadow:0 0 9px #ff805f8c}
.area-tag svg{color:#c5d4e5}
.rail{left:var(--edge);top:48%;transform:translateY(-50%);flex-direction:column;gap:clamp(2px,.62vh,8px)}
.rail button{gap:9px;justify-content:flex-start;width:99px;font-size:14px;height:clamp(36px,4.6vh,46px);border-radius:12px;padding:0 11px;font-weight:550}
.rail button i{height:6px;width:6px;box-shadow:inset 0 0 0 1px #8394af;border-radius:50%}
.rail small{font-size:11px;color:#a9b9d0;margin-left:auto;font-variant-numeric:tabular-nums}
.rail button[aria-pressed=true]{background:#ff805f22;color:#ff997d;box-shadow:inset 0 0 0 1px #ff805f40}
.rail button[aria-pressed=true] i{background:var(--coral);box-shadow:0 0 10px #ff805faa}
.rail button[aria-pressed=true] small{color:inherit}
.faces,.tools{background:#0b132282;padding:4px;border-radius:14px;border:1px solid #edf4ff21;backdrop-filter:blur(10px);right:var(--edge)}
.faces{top:var(--edge)}
.faces button{font-size:12px;border-radius:10px;width:49px;height:30px;font-weight:600}
.faces [aria-pressed=true]{background:#f4f7ff;color:#172239}
.tools{bottom:var(--edge);flex-direction:column;gap:2px}
.tools button{height:35px;width:35px;border-radius:9px}
.tools button+button{border-top:1px solid #ffffff14}
.guide{bottom:12px;left:calc(50% + var(--inset) / 2);transform:translateX(-50%);color:#c2cfe2;letter-spacing:.25px;gap:6px;pointer-events:none;font-size:12px;white-space:nowrap}
.credit{bottom:6px;left:var(--edge);width:34px;height:34px;color:#a9b9d0;justify-content:center}
.hint{position:absolute;z-index:1;pointer-events:none;padding:6px 11px;transform:translate(-50%,calc(-100% - 10px));border-radius:9px;background:#fff;color:#13233a;box-shadow:0 5px 25px #0003;font-size:13px;font-weight:650;white-space:nowrap}
.atlas-spinner{position:absolute;inset:0;margin:auto;width:38px;height:38px;border:3px solid #b6cbef40;border-top-color:var(--coral);border-radius:50%;animation:spin .9s linear infinite}
@keyframes spin{to{transform:rotate(360deg)}}
.model :deep(figure){height:94%;margin-top:3%}
.model :deep(.body-figure){height:100%;max-width:60%}
.model :deep(.muscle-region){fill:#afbed5;stroke:#dde5f0}
.model :deep(.muscle-region:is(.is-selected,:hover)){fill:var(--coral);stroke:#ffe6dd}
.model :deep(figcaption){display:none}
.week{color:#c3cede;display:flex;gap:15px;align-items:center;text-decoration:none;background:#ffffff08;border-top:1px solid #ffffff14;padding:13px 22px;font-size:13px}
.week strong{font-size:17px;color:white;font-variant-numeric:tabular-nums}
.week small{font-weight:500;color:#c3cede;font-size:12px}
.week span:last-child{font-size:21px}
.bars{display:flex;gap:5px;align-items:end;margin-left:auto}
.bars i{background:#42516a;width:7px;border-radius:3px}
.bars i.trained{background:var(--coral)}
@media(hover:hover){
  .atlas button:not(:disabled,[aria-pressed=true]):hover,.week:hover{background:#ffffff12;color:white}
}
@media(max-width:1250px){
  .rail button{width:69px;gap:7px}
  .rail small{display:none}
  .week{gap:10px;padding:11px 15px}
}
@media(min-width:781px) and (max-width:1100px){
  .stage{--inset:34px;--edge:10px}
  .faces{flex-direction:column}
  .faces button{width:42px;height:34px}
  .rail button{width:60px;gap:7px;padding:0 8px;font-size:13px}
  .week{gap:8px;font-size:12px}
  .week strong{font-size:14px}
  .bars{gap:3px}
  .bars i{width:5px}
}
@media(max-width:780px){
  .stage{--inset:32px;--edge:10px;--foot:30px}
  .rail{gap:2px;top:46%}
  .rail button{height:clamp(32px,4dvh,39px);font-size:13px;width:58px;padding:0 7px;gap:6px}
  .rail button i{width:5px;height:5px}
  .tools{padding:2px;bottom:11px}
  .tools button{width:32px;height:34px}
  .faces{right:9px;top:9px;flex-direction:column;padding:3px;border-radius:12px}
  .faces button{width:40px;height:32px}
  .guide{font-size:11px;bottom:8px}
  .credit{bottom:2px}
  .week{font-size:12px;gap:8px;padding:8px 13px}
  .week strong{font-size:14px}
  .bars{gap:3px}
  .bars i{width:5px}
}
@media(prefers-reduced-motion:reduce){.atlas *{animation:none;transition:none}}
</style>
