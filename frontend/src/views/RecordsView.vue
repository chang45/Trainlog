<script setup>
import { computed, defineAsyncComponent, inject, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { deleteRecord, exportTraining, fetchRecords } from '../api/training'
import AppIcon from '../components/AppIcon.vue'
import SelectionGlider from '../components/SelectionGlider.vue'
import RecordDialog from '../components/RecordDialog.vue'
import { matchDateRange, recentDateRange } from '../utils/date'
import { formatLoad, monthDay, weekdayOf } from '../utils/format'
import { TRAINING_GROUPS, typeLabel, isCardio } from '../utils/trainingTypes'
import { askConfirm } from '../utils/confirm'
import { showToast } from '../utils/toast'
import { caloriePending, calorieLabel } from '../utils/workouts'
import { workoutNavigationKey } from '../stores/workoutNavigation'

const route = useRoute()
const router = useRouter()
const { canResume } = inject(workoutNavigationKey)
const WorkoutView = defineAsyncComponent(() => import('./WorkoutView.vue'))
const trainingMode = computed(() => route.query.mode === 'training')
const trainingLoaded = ref(trainingMode.value)
const trainingSaving = ref(false)
watch(trainingMode, active => { if (active) trainingLoaded.value = true })
const knownTypes = new Set(TRAINING_GROUPS.flatMap(group => group.types.map(type => type.value)))
const items = ref([])
const loading = ref(true)
const total = ref(0)
const totalPages = ref(0)
const page = ref(1)
const size = 10

const keyword = ref('')
const typeFilter = ref(typeof route.query.type === 'string' ? route.query.type : '')
const dateQuery = value => typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value) ? value : ''
const from = ref(dateQuery(route.query.from))
const to = ref(dateQuery(route.query.to))
const periods = [
  { days: 0, label: '全部' }, { days: 1, label: '今天' },
  { days: 7, label: '近 7 天' }, { days: 30, label: '近 30 天' }
]
const currentPeriod = computed(() => matchDateRange(from.value, to.value, periods))
const invalidRange = computed(() => Boolean(from.value && to.value && from.value > to.value))
const dateOpen = ref(currentPeriod.value === null)
function selectPeriod(days) {
  const range = recentDateRange(days)
  from.value = range.from
  to.value = range.to
  dateOpen.value = false
}
const hasFilters = computed(() => Boolean(keyword.value.trim() || typeFilter.value || from.value || to.value))

const dialogOpen = ref(false)
const editing = ref(null)
let requestId = 0
let keywordTimer = null
let calorieTimer = null
let disposed = false

function scheduleCalorieRefresh() {
  window.clearTimeout(calorieTimer)
  if (!disposed && items.value.some(caloriePending)) {
    calorieTimer = window.setTimeout(() => load(true), 3500)
  }
}

async function load(silent = false) {
  window.clearTimeout(calorieTimer)
  const id = ++requestId
  if (invalidRange.value) {
    loading.value = false
    dateOpen.value = true
    return
  }
  if (!silent) loading.value = true
  try {
    const data = await fetchRecords({
      page: page.value,
      size,
      keyword: keyword.value.trim() || undefined,
      type: typeFilter.value || undefined,
      from: from.value || undefined,
      to: to.value || undefined
    })
    if (id !== requestId || disposed) return
    items.value = Array.isArray(data.items) ? data.items : []
    total.value = data.total
    totalPages.value = data.totalPages
  } catch (e) {
    if (id === requestId && !disposed && !silent) showToast(e.message, 'error')
  } finally {
    if (id === requestId && !disposed) {
      loading.value = false
      scheduleCalorieRefresh()
    }
  }
}

function reloadFirstPage() {
  page.value = 1
  load()
}

watch(keyword, () => {
  window.clearTimeout(keywordTimer)
  keywordTimer = window.setTimeout(reloadFirstPage, 300)
}, { flush: 'sync' })

watch(() => [route.query.type, route.query.from, route.query.to], ([type, start, end]) => {
  typeFilter.value = typeof type === 'string' ? type : ''
  from.value = dateQuery(start)
  to.value = dateQuery(end)
  if (currentPeriod.value === null) dateOpen.value = true
})
watch([typeFilter, from, to], ([type, start, end]) => {
  window.clearTimeout(keywordTimer)
  reloadFirstPage()
  if (invalidRange.value) return
  if (route.query.type === (type || undefined) && route.query.from === (start || undefined) && route.query.to === (end || undefined)) return
  router.replace({ query: { ...route.query, type: type || undefined, from: start || undefined, to: end || undefined } })
})

function resetFilters() {
  keyword.value = ''
  typeFilter.value = ''
  selectPeriod(0)
}

function openCreate() {
  editing.value = null
  dialogOpen.value = true
}

function changeMode(active) {
  if (trainingSaving.value || active === trainingMode.value) return
  const query = { ...route.query }
  if (active) query.mode = 'training'
  else { delete query.mode; delete query.exercise }
  router.push({ name: 'records', query })
}

function onWorkoutSaved() {
  // 保存整次训练后立即刷新历史记录，用户可以在同页管理所有动作。
  const query = { ...route.query }
  delete query.mode
  delete query.exercise
  router.replace({ name: 'records', query })
  reloadFirstPage()
}

function openEdit(item) {
  editing.value = item
  dialogOpen.value = true
}

function onSaved() {
  load()
}

async function remove(item) {
  const ok = await askConfirm({
    title: '删除训练记录',
    message: `确定删除「${item.title}」这条训练记录吗？删除后无法恢复。`,
    confirmText: '删除记录'
  })
  if (!ok) return
  try {
    await deleteRecord(item.id)
    showToast('记录已删除，可重新添加')
    if (items.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    load()
  } catch (e) {
    showToast(e.message, 'error')
  }
}

function go(delta) {
  const next = page.value + delta
  if (next < 1 || next > totalPages.value) return
  page.value = next
  load()
}

function downloadBlob(blob, filename) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

async function onExport() {
  try {
    const data = await exportTraining(from.value, to.value)
    const blob = data instanceof Blob ? data : new Blob([data], { type: 'text/csv;charset=utf-8' })
    downloadBlob(blob, `训练记录-${new Date().toISOString().slice(0, 10)}.csv`)
    showToast('已导出 CSV')
  } catch (e) {
    showToast(e.message || '导出失败', 'error')
  }
}

onMounted(() => {
  load()
})
onBeforeUnmount(() => {
  disposed = true
  window.clearTimeout(keywordTimer)
  window.clearTimeout(calorieTimer)
})
</script>

<template>
  <div>
    <header class="page-head records-head">
      <div class="page-head-text">
        <h1 class="page-title">{{ trainingMode ? '本次训练' : '训练记录' }}</h1>
        <span v-if="!trainingMode && !invalidRange" class="page-sub" aria-live="polite">{{ total }} 条记录</span>
      </div>
      <div class="page-actions">
        <button v-if="!trainingMode" class="btn btn-ghost export" type="button" :disabled="invalidRange" title="按所选日期导出 CSV" @click="onExport"><AppIcon name="download" :size="17" /> 导出</button>
        <button class="btn btn-ghost" type="button" :disabled="trainingSaving" @click="openCreate"><AppIcon name="plus" :size="16" /> 快速记录</button>
        <button v-if="!trainingMode" class="btn" type="button" @click="changeMode(true)"><AppIcon name="workout" :size="19" /> {{ canResume ? '继续训练' : '开始训练' }}</button>
        <button v-else class="btn" type="button" :disabled="trainingSaving" @click="changeMode(false)"><AppIcon name="list" :size="16" /> 返回记录</button>
      </div>
    </header>

    <WorkoutView v-if="trainingLoaded" v-show="trainingMode" @saved="onWorkoutSaved" @saving="trainingSaving = $event" @show-records="changeMode(false)" />
    <div v-show="!trainingMode" class="records-layout">
      <section class="panel record-filters" aria-label="筛选训练记录">
        <div class="filter-tools">
          <div class="input-wrap">
            <AppIcon name="search" :size="17" />
            <input v-model="keyword" class="input" type="search" aria-label="搜索训练记录" placeholder="搜索训练项目或备注" />
          </div>
          <select v-model="typeFilter" class="input" aria-label="训练类型">
            <option value="">全部项目</option>
            <option v-if="typeFilter && !knownTypes.has(typeFilter)" :value="typeFilter">{{ typeLabel(typeFilter) }}</option>
            <optgroup v-for="group in TRAINING_GROUPS" :key="group.value" :label="group.label">
              <option v-for="item in group.types" :key="item.value" :value="item.value">{{ item.label }}</option>
            </optgroup>
          </select>
          <div class="periods" role="group" aria-label="训练日期">
            <SelectionGlider class="period-marker" :selection="currentPeriod ?? 'custom'" />
            <button v-for="p in periods" :key="p.days" type="button"
                    :aria-pressed="currentPeriod === p.days" @click="selectPeriod(p.days)">{{ p.label }}</button>
            <button type="button" :aria-expanded="dateOpen" :class="{ active: currentPeriod === null }"
                    aria-controls="training-dates" @click="dateOpen = !dateOpen">
              <AppIcon name="calendar" :size="16" /> 自定义
            </button>
          </div>
          <button type="button" class="icon-btn reset" aria-label="重置筛选" title="重置筛选"
                  :disabled="!hasFilters && !dateOpen" @click="resetFilters"><AppIcon name="refresh" :size="17" /></button>
        </div>
        <div v-show="dateOpen" id="training-dates" class="custom-dates">
          <label>开始日期<input v-model="from" :max="to" class="input" type="date" /></label>
          <label>结束日期<input v-model="to" :min="from" class="input" type="date" /></label>
        </div>
        <p v-if="invalidRange" role="alert" class="date-error">开始日期不能晚于结束日期</p>
        <button v-if="!dateOpen && currentPeriod === null" type="button" class="text-button" @click="dateOpen = true">
          {{ from || '不限' }} 至 {{ to || '不限' }}
        </button>
      </section>

      <section v-if="!invalidRange" class="records-main">
        <div v-if="loading" class="panel">
          <div v-for="i in 6" :key="i" class="skeleton-row">
            <div class="skeleton" style="width: 34px; height: 34px; border-radius: 8px"></div>
            <div>
              <div class="skeleton" style="width: 46%; height: 12px"></div>
              <div class="skeleton" style="width: 68%; height: 10px; margin-top: 8px"></div>
            </div>
            <div class="skeleton" style="width: 42px; height: 12px"></div>
            <div class="skeleton" style="width: 52px; height: 12px"></div>
            <div></div>
          </div>
        </div>

        <div v-else-if="!items.length" class="panel">
          <div class="empty">
            <div class="empty-icon" aria-hidden="true"><AppIcon name="dumbbell" :size="22" /></div>
            <h3>{{ hasFilters ? '没有符合条件的记录' : '还没有训练记录' }}</h3>
            <p>{{ hasFilters ? '换个筛选条件试试。' : '记录第一次训练，开始积累你的数据。' }}</p>
            <button v-if="!hasFilters" class="btn btn-sm" type="button" @click="openCreate">记录第一笔</button>
            <button v-else class="btn btn-ghost btn-sm" type="button" @click="resetFilters">清空筛选</button>
          </div>
        </div>

        <div v-else class="panel record-panel">
          <div class="record-head">
            <span>日期</span>
            <span>训练项目</span>
            <span title="主观用力程度，满分 10">强度 RPE</span>
            <span>时长</span>
            <span>热量</span>
            <span style="text-align: right">操作</span>
          </div>

          <div v-for="item in items" :key="item.id" class="record-row">
            <div class="record-date">
              <b>{{ monthDay(item.trainingDate) }}</b>
              <span>{{ weekdayOf(item.trainingDate) }}</span>
            </div>

            <div class="record-title">
              <div class="record-name">
                <span class="badge sport-tag" :class="{ cardio: isCardio(item.type) }">
                  <AppIcon :name="isCardio(item.type) ? 'route' : 'dumbbell'" :size="16" />
                  {{ typeLabel(item.type) }}
                </span>
                <button type="button" :title="item.title" @click="openEdit(item)">{{ item.title }}</button>
              </div>
              <div class="record-meta">
                <span>{{ formatLoad(item) || '未记录训练量' }}</span>
                <span v-if="item.notes" class="meta-notes"> · {{ item.notes }}</span>
              </div>
              <div class="record-mobile-stats">
                <span>RPE {{ item.intensity || '—' }}</span>
                <span>{{ item.durationMinutes }} 分钟</span>
                <span>{{ calorieLabel(item) }}</span>
              </div>
            </div>

            <div class="record-effort">
              <b>{{ item.intensity || '—' }}</b>
              <span v-if="item.intensity" class="effort-scale" aria-hidden="true">
                <i v-for="n in 10" :key="n" :class="{ filled: n <= item.intensity }"></i>
              </span>
            </div>
            <div class="record-num">
              {{ item.durationMinutes }}<small>分钟</small>
            </div>
            <div class="record-num optional">
              <span v-if="caloriePending(item)" class="calorie-pending" role="status">估算中…</span>
              <button v-else-if="item.calorieStatus === 'FAILED'" type="button" class="text-button calorie-failed" title="编辑并保存以重新估算" @click="openEdit(item)">估算失败</button>
              <template v-else>{{ item.calories ?? '—' }}<small v-if="item.calories != null">千卡</small><small v-if="item.calorieSource === 'AI' || item.calorieSource === 'FORMULA'" class="calorie-source">{{ item.calorieSource === 'AI' ? 'AI 估算' : '公式估算' }}</small></template>
            </div>

            <div class="record-actions">
              <button class="icon-btn" type="button" title="编辑" @click="openEdit(item)">
                <AppIcon name="edit" :size="16" />
              </button>
              <button class="icon-btn danger" type="button" title="删除" @click="remove(item)">
                <AppIcon name="trash" :size="16" />
              </button>
            </div>
          </div>

          <div v-if="totalPages > 1" class="pager">
            <span class="pager-info">第 <b>{{ page }}</b> / {{ totalPages }} 页 · 共 <b>{{ total }}</b> 条</span>
            <div class="pager-btns">
              <button class="btn btn-ghost btn-sm" type="button" :disabled="page <= 1" @click="go(-1)">
                <AppIcon name="chevron-left" :size="14" />
                上一页
              </button>
              <button class="btn btn-ghost btn-sm" type="button" :disabled="page >= totalPages" @click="go(1)">
                下一页
                <AppIcon name="chevron-right" :size="14" />
              </button>
            </div>
          </div>
        </div>
      </section>
    </div>

    <RecordDialog v-model:open="dialogOpen" :record="editing" :preset-date="from === to ? from : ''" @saved="onSaved" />
  </div>
</template>

<style scoped>
.records-head,.records-head .page-head-text {align-items:center}
.records-head .page-head-text {display:flex;gap:14px}
.records-head .page-sub {margin:0;font-variant-numeric:tabular-nums}
.record-filters {padding:14px 16px;display:grid;gap:14px;container-type:inline-size}
.filter-tools {display:grid;align-items:center;gap:12px;grid-template-columns:minmax(0,1fr) minmax(130px,19%) auto 36px}
.filter-tools .input {min-width:0;width:100%;background-color:var(--g-50)}
.periods {position:relative;isolation:isolate;display:flex;align-items:center;border-radius:11px;background:var(--g-100);padding:4px}
.period-marker {background:white;box-shadow:0 1px 5px #2330501c;border-radius:8px}
.periods button {padding:0 clamp(9px,1.35cqw,21px);height:36px;display:flex;align-items:center;justify-content:center;gap:6px;border-radius:8px;background:none;border:0;color:var(--text-2);font-size:14px;white-space:nowrap}
.periods button:is(:hover,[aria-expanded=true]) {color:var(--action)}
.periods [aria-pressed=true],.periods .active {color:var(--action);font-weight:650}
.reset:disabled {opacity:.45;cursor:default}
.custom-dates,.custom-dates label {display:flex;align-items:center;gap:12px}
.custom-dates {padding-top:12px;border-top:1px solid var(--border);gap:20px}
.custom-dates label {color:var(--text-2);font-size:14px;white-space:nowrap}
.custom-dates input {min-width:0}
.date-error {font-size:14px;color:var(--danger)}
@container (max-width:750px) {
  .filter-tools {grid-template-columns:minmax(0,1fr) 28% 32px;gap:9px}
  .periods {grid-column:1/-1;grid-row:2}
  .periods button {padding:0 4px;flex:1;font-size:13px}
  .custom-dates {display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}
  .custom-dates label {display:grid;gap:5px;min-width:0}
}
@media (max-width:720px) {
  .records-head {position:relative;align-items:stretch;margin-bottom:14px;gap:12px}
  .records-head .page-head-text {min-height:42px;gap:10px}
  .records-head:has(.export) .page-head-text {padding-right:74px}
  .records-head .page-sub {font-size:13px}
  .records-head .page-actions {display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}
  .records-head .btn {padding:0 8px;gap:6px;font-size:14px;min-height:44px;border-radius:13px}
  .records-head .export {position:absolute;right:0;top:0;width:auto;background:transparent;border:0;box-shadow:none;color:var(--text-2)}
  .records-head .export:active {background:var(--g-200)}
  .record-filters {padding:10px}
  .filter-tools .input {font-size:14px}
  .filter-tools select {padding-left:6px;padding-right:18px;background-position:right 3px center}
  .record-row {padding:14px 10px;gap:8px}
  .record-actions {display:grid;gap:4px}
  .record-actions .icon-btn {width:40px;height:40px}
  .record-name button {line-height:24px}
}
@container (max-width:345px) {
  .periods button {font-size:12px;gap:3px}
  .periods svg {display:none}
  .filter-tools {grid-template-columns:minmax(0,1fr) 90px 30px;gap:6px}
}
.calorie-pending,.calorie-failed,.calorie-source{font-size:12px;font-weight:500;color:var(--text-2)}
.calorie-failed{color:#b45309}
.calorie-source{display:block}
</style>
