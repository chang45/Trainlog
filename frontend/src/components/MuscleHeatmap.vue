<script setup>
import { computed, ref, watch } from 'vue'
import { fetchRecords } from '../api/training'
import { fetchExercises } from '../api/exercise'
import { MUSCLE_COLORS, MUSCLE_PERIODS, loadMuscleRows, muscleDateRange, muscleLegend, muscleLevel, summarizeMuscles } from '../utils/muscleHeatmap'
import AppIcon from './AppIcon.vue'
import MuscleFigure from './MuscleFigure.vue'

const props = defineProps({
  end: { type: String, required: true },
  refreshKey: { type: Number, default: 0 }
})
const period = ref(7)
const rows = ref([])
const selected = ref('SHOULDER')
const detail = ref('')
const detailed = ref(true)
const loading = ref(true)
const failed = ref(false)
const retry = ref(0)
let initialSelection = true

const range = computed(() => muscleDateRange(period.value, props.end))
const muscles = computed(() => summarizeMuscles(rows.value, range.value))
const legend = computed(() => muscleLegend(period.value))
const group = computed(() => muscles.value.find(item => item.type === selected.value) || muscles.value[0])
const active = computed(() => group.value.areas.find(item => item.id === detail.value) || group.value)
const unassigned = computed(() => muscles.value.reduce((n, item) => n + item.unassigned, 0))
const hasCompound = computed(() => group.value.areas.reduce((n, area) => n + area.records, 0)
  > group.value.records - group.value.unassigned)
const covered = computed(() => muscles.value.filter(item => item.days > 0).length)
const dateSpan = computed(() => range.value.from + ' 至 ' + range.value.to)
const ready = computed(() => !loading.value && !failed.value)
const recordsLink = computed(() => ({ name: 'records', query: { type: group.value.type, ...range.value } }))
const exercisesLink = computed(() => detail.value
  ? { name: 'training-3d', query: { area: detail.value } }
  : { name: 'exercises', query: { group: group.value.exerciseGroup } })

function setMode(value) {
  detailed.value = value
  if (!value) detail.value = ''
}

function select(type, id = '') {
  if (ready.value) {
    initialSelection = false
    selected.value = type
    detail.value = id
    if (id) detailed.value = true
  }
}

function color(muscle) {
  return MUSCLE_COLORS[muscleLevel(muscle.days, period.value)]
}

watch([range, () => props.refreshKey, retry], async ([dates], _, onCleanup) => {
  let valid = true
  onCleanup(() => { valid = false })
  loading.value = true
  failed.value = false
  rows.value = []
  try {
    const data = await loadMuscleRows(dates, fetchRecords, fetchExercises, () => valid)
    if (!valid) return
    rows.value = data
    if (initialSelection) {
      const mostActive = [...muscles.value].sort((a, b) => b.days - a.days || b.minutes - a.minutes)[0]
      if (mostActive?.days > 0) {
        selected.value = mostActive.type
        // 仅旧版大类记录时，先显示总热度，仍可手动切换至部位图。
        if (!muscles.value.some(m => m.records > m.unassigned)) detailed.value = false
      }
      initialSelection = false
    }
  } catch {
    if (valid) failed.value = true
  } finally {
    if (valid) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <section class="panel muscle-heatmap" aria-labelledby="muscle-title">
    <header class="muscle-header">
      <div>
        <h2 class="panel-title" id="muscle-title">肌群训练热力图</h2>
        <p class="panel-sub">{{ dateSpan }}<span v-if="ready"> · 已覆盖 {{ covered }}/{{ muscles.length }} 个肌群</span></p>
      </div>
      <div class="period-picker" role="group" aria-label="统计周期">
        <button v-for="days in MUSCLE_PERIODS" :key="days" type="button" :class="{ active: period === days }"
                :aria-pressed="period === days" @click="period = days">近{{ days }}天</button>
      </div>
    </header>

    <div class="muscle-layout">
      <div class="muscle-visual" :aria-busy="loading">
        <div class="map-mode" role="group" aria-label="热力图着色方式">
          <button type="button" :aria-pressed="!detailed" @click="setMode(false)">肌群总览</button>
          <button type="button" :aria-pressed="detailed" @click="setMode(true)">细分部位</button>
        </div>
        <div class="body-pair">
          <MuscleFigure v-for="side in ['front', 'back']" :key="side" :side="side"
            :muscles="muscles" :period="period" :detailed="detailed"
            :selected="ready ? selected : ''" :selected-detail="detail" :unavailable="!ready" @select="select" />
        </div>
        <div class="heat-legend" aria-label="颜色对应训练天数">
          <span v-for="item in legend" :key="item.level"><i :style="{ background: MUSCLE_COLORS[item.level] }"></i>{{ item.label }}</span>
        </div>
        <p class="visual-caption">
          <template v-if="ready && unassigned">{{ unassigned }} 条记录未识别到具体部位，仅计入肌群总览</template>
          <template v-else>颜色表示训练天数，点击{{ detailed ? '部位' : '肌群' }}查看详情</template>
        </p>
      </div>

      <div class="muscle-detail" :aria-busy="loading">
        <div v-if="loading" class="muscle-state" role="status">
          <div class="skeleton" style="width:45%;height:20px"></div>
          <div class="skeleton" style="height:60px"></div>
          <div v-for="i in 5" :key="i" class="skeleton" style="height:25px"></div>
          <span>正在统计肌群训练记录…</span>
        </div>
        <div v-else-if="failed" class="muscle-state error" role="status">
          <AppIcon name="info" :size="25" />
          <strong>暂时无法读取肌群数据</strong>
          <button type="button" class="btn btn-ghost btn-sm" @click="retry++">重新加载</button>
        </div>
        <template v-else>
          <div class="selected-head" aria-live="polite">
            <h3><i :style="{ background: color(active) }"></i>{{ active.name || active.label }}训练</h3>
            <span>{{ active.lastDate ? '最近 ' + active.lastDate.slice(5) : '该时段暂无记录' }}</span>
          </div>
          <div class="area-picker" role="group" :aria-label="group.label + '训练部位'">
            <button type="button" :aria-pressed="!detail" @click="select(group.type)">
              <span>整组</span><b>{{ group.days }}天</b>
            </button>
            <button v-for="area in group.areas" :key="area.id" type="button" :aria-pressed="detail === area.id"
              :aria-label="area.name + '，' + area.days + ' 个训练日'" @click="select(group.type, area.id)">
              <span>{{ area.label }}</span><b><i :style="{ background: color(area) }"></i>{{ area.days }}天</b>
            </button>
          </div>
          <div class="selected-metrics">
            <div><span>训练天数</span><strong>{{ active.days }}<small>天</small></strong></div>
            <div><span>动作记录</span><strong>{{ active.records }}<small>条</small></strong></div>
            <div><span>累计时长</span><strong>{{ active.minutes }}<small>分钟</small></strong></div>
          </div>

          <p v-if="group.unassigned" class="area-note">{{ group.label }}有 {{ group.unassigned }} 条记录未细分</p>
          <p v-else-if="hasCompound" class="area-note">复合动作可涉及多个部位，整组只计一次</p>
          <div class="muscle-list" role="group" aria-label="选择肌群">
            <button v-for="muscle in muscles" :key="muscle.type" type="button" class="muscle-row"
                    :class="{ 'is-selected': selected === muscle.type }" :aria-pressed="selected === muscle.type"
                    :aria-label="muscle.label + '，' + muscle.days + ' 个训练日'" @click="select(muscle.type)">
              <span class="muscle-name"><i :style="{ background: color(muscle) }"></i>{{ muscle.label }}</span>
              <span class="frequency-track" aria-hidden="true"><span :style="{ width: muscle.days / period * 100 + '%', background: color(muscle) }"></span></span>
              <b>{{ muscle.days }}天</b>
              <AppIcon name="chevron-right" :size="14" />
            </button>
          </div>
          <nav class="detail-links" aria-label="所选肌群相关功能">
            <router-link class="btn btn-ghost btn-sm" :to="recordsLink">查看{{ group.label }}记录 <AppIcon name="chevron-right" :size="14" /></router-link>
            <router-link class="btn btn-sm" :to="exercisesLink">{{ detail ? '3D 查看动作' : '查看相关动作' }} <AppIcon name="arrow-right" :size="14" /></router-link>
          </nav>
        </template>
      </div>
    </div>
  </section>
</template>

<style scoped>
.muscle-heatmap{container-type:inline-size;margin-bottom:22px;padding:22px;min-width:0}
.muscle-header{display:flex;align-items:flex-start;justify-content:space-between;gap:14px;margin-bottom:18px}
.muscle-header .panel-title{font-size:18px;font-weight:700}
.period-picker{display:flex;gap:3px;background:var(--surface-selected);padding:4px;border-radius:9px;flex:none}
.period-picker button{background:transparent;border:1px solid transparent;border-radius:6px;padding:6px 11px;min-height:32px;font-size:12px;font-weight:600;color:var(--text-2);white-space:nowrap}
.period-picker button.active{background:white;color:var(--action);border-color:var(--border);box-shadow:0 1px 2px #28533b0a}
.muscle-layout{display:grid;grid-template-columns:minmax(0,1.12fr) minmax(0,1fr);gap:22px;align-items:stretch}
.muscle-visual{display:flex;flex-direction:column;justify-content:center;gap:13px;min-width:0;padding:18px 14px 14px;background:#f7f9f5;border:1px solid var(--border);border-radius:13px}
.map-mode{display:flex;align-self:center;padding:3px;background:#e9efe8;border-radius:10px;gap:2px}
.map-mode button{min-height:32px;background:transparent;color:var(--text-2);font-size:12px;font-weight:600;border:none;border-radius:8px;padding:4px 16px}
.map-mode button[aria-pressed=true]{color:var(--p-700);background:white;box-shadow:0 1px 4px #27402a14}
.body-pair{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px;align-items:end;max-width:364px;width:100%;margin:0 auto}
.heat-legend{display:flex;align-items:center;justify-content:center;gap:7px 12px;flex-wrap:wrap}
.heat-legend span{display:inline-flex;gap:5px;align-items:center;font-size:12px;color:var(--text-2);white-space:nowrap}
.heat-legend i,.selected-head i,.muscle-name i,.area-picker i{width:11px;height:11px;border-radius:3px;display:inline-block;flex:none}
.visual-caption{text-align:center;font-size:11px;line-height:1.55;color:var(--text-3);margin:0}
.muscle-detail{min-width:0;display:flex;flex-direction:column;gap:12px}
.selected-head{display:flex;justify-content:space-between;gap:9px;align-items:center;flex-wrap:wrap;min-height:25px}
.selected-head h3{display:flex;align-items:center;gap:7px;font-size:17px}
.selected-head>span{color:var(--text-3);font-size:12px}
.area-picker{display:grid;grid-auto-flow:column;grid-auto-columns:minmax(0,1fr);gap:5px}
.area-picker button{display:grid;justify-items:center;align-content:center;gap:4px;min-height:53px;padding:6px 0;border:1px solid var(--border);border-radius:9px;background:transparent;color:var(--text-2);font-size:13px;font-weight:600;white-space:nowrap;transition:background .16s,border-color .16s}
.area-picker b{display:flex;align-items:center;gap:4px;font-size:11px;font-weight:500;color:var(--text-3);font-variant-numeric:tabular-nums}
.area-picker i{width:8px;height:8px;border-radius:50%}
.area-picker button:hover{border-color:var(--p-300)}
.area-picker button[aria-pressed=true]{background:var(--action-soft);border-color:var(--action);color:var(--p-700)}
.area-picker button[aria-pressed=true] b{color:inherit}
.area-note{color:var(--text-3);font-size:11px;margin:-3px 0 0;line-height:1.4}
.selected-metrics{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:7px}
.selected-metrics>div{display:grid;gap:6px;background:var(--surface-subtle);border:1px solid var(--border);border-radius:9px;padding:10px;min-width:0}
.selected-metrics span{font-size:12px;color:var(--text-3)}
.selected-metrics strong{font-size:23px;font-weight:700;line-height:1.2;letter-spacing:-.02em;overflow-wrap:anywhere;font-variant-numeric:tabular-nums}
.selected-metrics small{font-size:11px;font-weight:500;color:var(--text-2);margin-left:4px;letter-spacing:0}
.muscle-list{display:grid;gap:2px}
.muscle-row{width:100%;min-width:0;display:grid;grid-template-columns:65px minmax(20px,1fr) 40px 14px;align-items:center;gap:9px;padding:8px 9px;min-height:35px;border:1px solid transparent;border-radius:8px;background:none;color:var(--text-2);text-align:left;font-size:13px}
.muscle-row:hover,.muscle-row.is-selected{background:var(--action-soft);border-color:var(--p-100);color:var(--p-700)}
.muscle-name{display:flex;align-items:center;gap:7px;font-weight:600;white-space:nowrap}
.muscle-row b{font-size:12px;text-align:right;font-variant-numeric:tabular-nums}
.frequency-track{height:6px;background:#e7ebe5;border-radius:9px;overflow:hidden}
.frequency-track>span{display:block;height:100%;border-radius:9px;transition:width .18s ease}
.detail-links{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;margin-top:auto}
.detail-links .btn{justify-content:center;white-space:nowrap;font-size:12px;padding-inline:5px}
.muscle-state{min-height:300px;display:grid;gap:12px;align-content:center;text-align:center;color:var(--text-3);font-size:13px;padding:16px}
.muscle-state.error{justify-items:center}
@container(max-width:680px){.muscle-layout{grid-template-columns:1fr;gap:18px}.muscle-visual{padding:14px;gap:10px}.body-pair{max-width:310px}}
@container(max-width:410px){.muscle-header{flex-direction:column;gap:10px}.period-picker{width:100%}.period-picker button{flex:1;padding-inline:5px}.selected-metrics>div{padding:9px 7px}.selected-metrics strong{font-size:20px}.muscle-row{gap:6px}.area-picker{gap:3px}.area-picker button{font-size:12px}}
@media(max-width:600px){.muscle-heatmap{padding:15px}.muscle-header{margin-bottom:12px}.muscle-visual{padding:12px 8px}.heat-legend{gap:5px 9px}.heat-legend span{font-size:11px}}
@media(prefers-reduced-motion:reduce){.frequency-track>span,.area-picker button{transition:none}}
</style>
