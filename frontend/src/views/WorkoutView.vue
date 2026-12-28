<script setup>
import { computed, inject, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { fetchExercises } from '../api/exercise'
import { fetchWorkouts, fetchWorkout, saveWorkout } from '../api/workouts'
import { fetchRecords } from '../api/training'
import { makeDraft, makeExercise, makeSet, uuid } from '../utils/workoutDraft'
import { workoutNavigationKey } from '../stores/workoutNavigation'
import { TRAINING_CATEGORIES, typesOfCategory, typeLabel } from '../utils/trainingTypes'
import { defaultExerciseType, localDate, repeatSets, setVolume } from '../utils/workouts'
import { buildWorkoutReuseDraft, describeWorkoutRecord, isPristineWorkoutDraft, latestWorkoutSource, sessionSource, MAX_WORKOUT_EXERCISES } from '../utils/workoutReuse'
import { prepareAchievements, checkNewAchievements } from '../stores/achievements'
import { showToast } from '../utils/toast'
import { askConfirm } from '../utils/confirm'
import AppIcon from '../components/AppIcon.vue'
import ExerciseSearchSelect from '../components/ExerciseSearchSelect.vue'
import SetRepeatControls from '../components/SetRepeatControls.vue'

const emit = defineEmits(['saved', 'saving', 'show-records'])
const route = useRoute()
const router = useRouter()
const { draft, remaining, restLabel, restText, startRest, stopRest } = inject(workoutNavigationKey)
if (!draft.value) draft.value = makeDraft()
const exercises = ref([])
const sessions = ref([])
const opened = ref(null)
const saving = ref(false)
const reusing = ref(false)
const busy = computed(() => saving.value || reusing.value)
const latestSource = ref(null)
const historyLoading = ref(true)
const historyFailed = ref(false)
const reuseOpen = ref(false)
const reuseDate = ref(localDate())
const reuseQuery = ref('')
const reuseNotice = ref('')
const reusePanel = ref(null)
const previewAnchor = ref(null)
const previewSource = ref(null)
const previewHistory = ref(null)
const previewLoading = ref(false)
const expanded = ref(false)
const previewError = ref('')
const previewRecords = computed(() => (previewHistory.value?.records || []).map(describeWorkoutRecord))
const previewTypes = computed(() => [...new Set(previewRecords.value.map(row => row.type))].join('、'))
let previewRequest = 0
const filteredSessions = computed(() => {
  const query = reuseQuery.value.trim().toLowerCase()
  return sessions.value.filter(s => `${s.title} ${s.trainingDate}`.toLowerCase().includes(query))
})
let historyRequest = 0
let disposed = false
const error = ref('')
const loading = ref(true)
watch(busy, value => emit('saving', value))
onBeforeRouteLeave(to => {
  if (saving.value && to.name !== 'login') {
    showToast('训练正在保存，请稍候', 'warning')
    return false
  }
})

const totals = computed(() => ({
  minutes: draft.value.records.reduce((sum, r) => sum + (Number(r.durationMinutes) || 0), 0),
  sets: draft.value.records.reduce((sum, r) => sum + (r.category === 'STRENGTH' ? r.setDetails.length : 0), 0),
  volume: draft.value.records.reduce((sum, r) => sum + (r.category === 'STRENGTH' ? setVolume(r.setDetails) : 0), 0)
}))

function selectExercise(row, id) {
  const exercise = exercises.value.find(item => String(item.id) === String(id))
  if (!exercise) { row.exerciseId = null; return }
  row.exerciseId = exercise.id
  row.title = exercise.name
  row.category = exercise.category
  row.type = defaultExerciseType(exercise)
}
function changeCategory(row) {
  row.exerciseId = null
  row.type = typesOfCategory(row.category)[0]?.value
}
const scrollMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
async function addExercise() {
  if (draft.value.records.length >= MAX_WORKOUT_EXERCISES) return showToast('一次最多记录 30 个动作', 'error')
  const row = makeExercise()
  draft.value.records.push(row)
  await nextTick()
  const search = document.getElementById('exercise-' + row.key)
  search?.closest('.exercise-card')?.scrollIntoView({ block: 'start', behavior: scrollMotion() })
  if (window.matchMedia('(pointer:fine)').matches) search?.focus({ preventScroll: true })
}
function addSets(row, target) {
  row.setDetails.push(...repeatSets(row.setDetails, target, makeSet(), uuid))
}
async function loadHistory() {
  const request = ++historyRequest
  historyLoading.value = true
  const [full, records] = await Promise.allSettled([fetchWorkouts(), fetchRecords({ page: 1, size: 1 })])
  if (disposed || request !== historyRequest) return
  sessions.value = full.status === 'fulfilled' ? (full.value || []) : []
  latestSource.value = latestWorkoutSource(records.status === 'fulfilled' ? records.value?.items?.[0] : null, sessions.value)
  historyFailed.value = full.status === 'rejected' || records.status === 'rejected'
  historyLoading.value = false
  if (latestSource.value) void previewFrom(latestSource.value)
  else { ++previewRequest; previewSource.value = null; previewHistory.value = null; previewLoading.value = false; previewError.value = '' }
}
async function previewFrom(source, scroll = false) {
  if (!source) return
  const request = ++previewRequest
  expanded.value = scroll
  previewSource.value = source
  previewHistory.value = null
  previewError.value = ''
  previewLoading.value = true
  try {
    let historical
    if (source.kind === 'session') {
      historical = await fetchWorkout(source.id)
    } else {
      const page = await fetchRecords({ from: source.date, to: source.date, page: 1, size: 100 })
      if (page.total > MAX_WORKOUT_EXERCISES || page.totalPages > 1) throw new Error('该日超过 30 个动作，请选择单次完整训练或其他日期')
      historical = { title: '本次训练', records: [...(page.items || [])].reverse() }
    }
    if (disposed || request !== previewRequest) return
    if (!historical?.records?.length) throw new Error('该次训练没有可复用的动作')
    previewHistory.value = historical
    if (scroll) { await nextTick(); if (request === previewRequest && !disposed) previewAnchor.value?.scrollIntoView({ block: 'start', behavior: scrollMotion() }) }
  } catch (e) {
    if (!disposed && request === previewRequest) previewError.value = e.message || '训练详情加载失败，请重试'
  } finally {
    if (!disposed && request === previewRequest) previewLoading.value = false
  }
}
async function reuseFromPreview() {
  const source = previewSource.value
  const historical = previewHistory.value
  if (!source || !historical || previewLoading.value || busy.value || loading.value) return
  reusing.value = true
  try {
    const copied = buildWorkoutReuseDraft(historical, { makeKey: uuid, exercises: exercises.value })
    if (!isPristineWorkoutDraft(draft.value) && !await askConfirm({
      title: '替换当前训练草稿？', message: '复用将替换当前未保存的动作和组次，原历史记录不会改变。', confirmText: '替换草稿'
    })) return
    if (disposed || route.query.mode !== 'training') return
    draft.value = copied.draft
    stopRest()
    error.value = ''
    reuseOpen.value = false
    expanded.value = false
    reuseNotice.value = `已复制 ${source.date} 的 ${copied.draft.records.length} 个动作，训练日期已设为今天。` + (copied.needsReview ? ' 部分旧记录只有汇总数据，请核对组次、类型和休息时间。' : ' 请根据本次实际训练调整后保存。')
    showToast('已复制到当前训练草稿')
    reusePanel.value?.scrollIntoView({ block: 'start', behavior: scrollMotion() })
  } catch (e) { if (!disposed) showToast(e.message || '复用训练失败，请重试', 'error') }
  finally { reusing.value = false }
}
async function openSession(id) {
  if (opened.value?.id === id) { opened.value = null; return }
  try { opened.value = await fetchWorkout(id) } catch (e) { showToast(e.message, 'error') }
}
async function submit() {
  if (busy.value) return
  error.value = ''
  if (!draft.value.title.trim() || !draft.value.trainingDate || !draft.value.records.length) { error.value = '请填写会话名称、日期与训练动作'; return }
  const payload = { ...draft.value, title: draft.value.title.trim(), records: [] }
  for (const row of draft.value.records) {
    if (!typesOfCategory(row.category).some(t => t.value === row.type)) { error.value = '请选择每个动作的训练类型'; return }
    const durationMinutes = Number(row.durationMinutes)
    if (!row.title.trim() || !Number.isInteger(durationMinutes) || durationMinutes < 1 || durationMinutes > 1440) { error.value = '请填写每个动作的名称与训练时长'; return }
    const strength = row.category === 'STRENGTH'
    const details = strength ? row.setDetails.map(s => ({ reps: Number(s.reps), weightKg: s.weightKg === '' ? null : Number(s.weightKg), restSeconds: Number(s.restSeconds) || 0 })) : []
    if (strength && (!details.length || details.some(s => !Number.isInteger(s.reps) || s.reps < 1 || s.reps > 200 || (s.weightKg != null && (!Number.isFinite(s.weightKg) || s.weightKg < 0 || s.weightKg > 999)) || !Number.isInteger(s.restSeconds) || s.restSeconds < 0 || s.restSeconds > 3600))) { error.value = '请填写有效的组数、次数、负重和休息时长'; return }
    if (!strength && row.distanceKm !== '' && (!Number.isFinite(Number(row.distanceKm)) || Number(row.distanceKm) < 0)) { error.value = '距离不能为负数'; return }
    payload.records.push({ title: row.title.trim(), exerciseId: row.exerciseId, category: row.category, type: row.type, durationMinutes, distanceKm: !strength && row.distanceKm !== '' ? Number(row.distanceKm) : null, setDetails: details })
  }
  saving.value = true
  try {
    await prepareAchievements()
    opened.value = await saveWorkout(payload)
    draft.value = makeDraft()
    reuseNotice.value = ''
    stopRest()
    showToast('整次训练已保存，正在后台估算热量')
    await loadHistory()
    void checkNewAchievements()
    emit('saved')
  } catch (e) { error.value = e.message || '保存失败，草稿已保留' }
  finally { saving.value = false }
}
async function applyPreset() {
  if (loading.value || busy.value || route.query.mode !== 'training' || !route.query.exercise) return
  const preset = route.query.exercise
  const row = draft.value.records.length === 1 && !draft.value.records[0].title ? draft.value.records[0] : makeExercise()
  if (!draft.value.records.includes(row) && draft.value.records.length >= 30) {
    showToast('一次最多记录 30 个动作', 'error')
  } else {
    selectExercise(row, preset)
    if (row.title && !draft.value.records.includes(row)) draft.value.records.push(row)
  }
  const query = { ...route.query }
  delete query.exercise
  await router.replace({ name: 'records', query })
}
watch(() => route.query.exercise, applyPreset)
watch(() => route.query.mode, mode => {
  if (mode === 'training' && !loading.value) {
    opened.value = null
    void loadHistory()
  }
})
onMounted(async () => {
  try {
    const [library] = await Promise.all([fetchExercises(), loadHistory()])
    exercises.value = library || []
  } catch (e) { showToast(e.message, 'error') }
  finally { loading.value = false; await applyPreset() }
})
onBeforeUnmount(() => { disposed = true; emit('saving', false) })
</script>

<template>
  <div class="workout-page">
    <section ref="reusePanel" class="panel reuse-panel">
      <div class="reuse-header">
        <div class="reuse-icon"><AppIcon name="refresh" :size="21" /></div>
        <div class="reuse-heading">
          <h2>复用历史训练</h2>
          <p v-if="historyLoading || previewLoading">读取中…</p>
          <p v-else-if="previewSource">
            {{ previewSource.date }} · {{ previewHistory?.title || previewSource.title }}
            <template v-if="previewRecords.length"> · {{ previewRecords.length }} 个动作</template>
          </p>
          <p v-else-if="!historyFailed">保存首次训练后即可复用</p>
        </div>
        <div class="reuse-actions">
          <button v-if="previewHistory" class="text-button preview-switch" type="button" :aria-expanded="expanded"
                  @click="expanded = !expanded">
            {{ expanded ? '收起明细' : '动作明细' }} <AppIcon name="chevron-down" :size="15" />
          </button>
          <button type="button" class="btn btn-ghost" :disabled="busy || loading || historyLoading"
                  :aria-expanded="reuseOpen" @click="reuseOpen = !reuseOpen">
            {{ reuseOpen ? '收起历史' : '选择其他训练' }}
          </button>
          <button v-if="previewSource" class="btn use-history" type="button"
                  :disabled="busy || loading || previewLoading || !previewHistory" @click="reuseFromPreview">
            {{ reusing ? '复制中…' : '复用这次训练' }}
          </button>
        </div>
      </div>
      <p v-if="historyFailed" class="reuse-notice" role="status">部分历史记录加载失败。<button type="button" class="btn btn-ghost btn-sm" :disabled="busy || historyLoading" @click="loadHistory">重新加载</button></p>
      <p v-if="reuseNotice" class="reuse-notice" role="status">{{ reuseNotice }}</p>
      <div v-if="reuseOpen" class="reuse-chooser">
        <button v-if="latestSource && (previewSource?.kind !== latestSource.kind || previewSource?.date !== latestSource.date || previewSource?.id !== latestSource.id)"
                type="button" class="text-button" :disabled="busy || loading || historyLoading" @click="previewFrom(latestSource, true)">查看上次训练</button>
        <div class="reuse-date"><div class="field"><label for="reuse-date">按训练日期查看（含快速记录）</label><input id="reuse-date" class="input" type="date" :max="localDate()" v-model="reuseDate" :disabled="busy" /></div><button class="btn btn-ghost" type="button" :disabled="busy || historyLoading || !reuseDate || reuseDate > localDate()" @click="previewFrom({kind:'date', date:reuseDate, title:'当日训练'}, true)">查看当日动作</button></div>
        <label for="reuse-search" class="reuse-list-label">选择完整训练</label><input id="reuse-search" class="input" v-model="reuseQuery" :disabled="busy" placeholder="搜索训练名称或日期" />
        <div class="reuse-list"><p v-if="!filteredSessions.length" class="page-sub">{{ historyLoading ? '加载中…' : '没有匹配的完整训练' }}</p>
          <button v-for="s in filteredSessions" :key="s.id" type="button" class="session-row" :class="{ 'session-selected': previewSource?.kind === 'session' && String(previewSource.id) === String(s.id) }" :disabled="busy || historyLoading" @click="previewFrom(sessionSource(s), true)"><span><strong>{{ s.title }}</strong><small>{{ s.trainingDate }} · {{ s.recordCount }} 个动作 · {{ s.totalMinutes }} 分钟</small></span><span>查看动作</span></button>
        </div>
      </div>
      <div v-if="previewSource && (expanded || previewError)" ref="previewAnchor" class="reuse-preview" aria-live="polite">
        <div v-if="previewHistory" class="preview-heading">
          <div>
            <small>{{ previewSource.date }}</small>
            <h3>{{ previewSource.kind === 'date' ? '当日训练' : previewHistory.title }}</h3>
            <p>{{ previewRecords.length }} 个动作 · {{ previewTypes }}</p>
          </div>
          <button class="btn" type="button" :disabled="busy || loading" @click="reuseFromPreview">复制到本次训练</button>
        </div>
        <p v-if="previewLoading" class="page-sub">正在读取动作明细…</p>
        <div v-else-if="previewError" class="preview-error"><span>{{ previewError }}</span><button type="button" class="btn btn-ghost btn-sm" :disabled="busy" @click="previewFrom(previewSource)">重新加载</button></div>
        <ol v-else class="preview-records">
          <li v-for="(row, index) in previewRecords" :key="index" class="preview-record">
            <span class="preview-index">{{ index + 1 }}</span>
            <div class="preview-record-content"><div class="preview-record-head"><strong>{{ row.title }}</strong><small>{{ row.type }} · {{ row.duration }}</small></div><div class="preview-sets"><span v-for="(detail, detailIndex) in row.details" :key="detailIndex">{{ detail }}</span></div><small v-if="row.note" class="preview-note">{{ row.note }}</small></div>
          </li>
        </ol>
      </div>
    </section>
    <section class="panel workout-summary">
      <div class="field"><label for="workout-title">本次训练名称</label><input id="workout-title" class="input" maxlength="80" v-model="draft.title" :disabled="busy" /></div>
      <div class="field"><label for="workout-date">训练日期</label><input id="workout-date" class="input" type="date" v-model="draft.trainingDate" :disabled="busy" /></div>
      <div class="workout-metrics"><div><small>动作</small><strong>{{ draft.records.length }}</strong></div><div><small>时长</small><strong>{{ totals.minutes }} 分钟</strong></div><div><small>总组数</small><strong>{{ totals.sets }}</strong></div><div><small>负重容量</small><strong>{{ totals.volume.toLocaleString(undefined,{maximumFractionDigits:2}) }} kg</strong></div></div>
    </section>
    <div v-if="remaining" class="rest-banner"><AppIcon name="clock" :size="24"/><div><small>{{ restLabel }} · 组间休息</small><strong>{{ restText }}</strong></div><button type="button" class="btn btn-ghost" @click="stopRest">结束休息</button></div>
    <section v-for="(row,index) in draft.records" :key="row.key" class="panel exercise-card">
      <div class="exercise-head"><h2><span class="exercise-index">{{ String(index + 1).padStart(2, '0') }}</span>{{ row.title || '新动作' }}</h2><button v-if="draft.records.length > 1" class="btn btn-ghost btn-sm" :disabled="busy" @click="draft.records.splice(index,1)">移除</button></div>
      <div :class="['exercise-grid', { cardio:row.category === 'CARDIO' }]">
        <div class="field"><label :for="'exercise-' + row.key">从动作库选择</label><ExerciseSearchSelect :id="'exercise-' + row.key" :exercises="exercises" :model-value="row.exerciseId" :disabled="busy" :loading="loading" @update:model-value="selectExercise(row,$event)" /></div>
        <div class="field"><label :for="row.key + '动作名称'">动作名称</label><input :id="row.key + '动作名称'" class="input" v-model="row.title" maxlength="80" placeholder="例如 杠铃卧推" :disabled="busy"/></div>
        <div class="field"><label :for="row.key + '训练大类'">训练大类</label><select :id="row.key + '训练大类'" class="input" v-model="row.category" :disabled="busy" @change="changeCategory(row)"><option v-for="c in TRAINING_CATEGORIES" :value="c.value" :key="c.value">{{ c.label }}</option></select></div>
        <div class="field"><label :for="row.key + '训练类型'">训练类型</label><select :id="row.key + '训练类型'" class="input" v-model="row.type" :disabled="busy"><option value="" disabled>请选择训练类型</option><option v-for="t in typesOfCategory(row.category)" :value="t.value" :key="t.value">{{t.label}}</option></select></div>
        <div class="field"><label :for="row.key + '时长（分钟）'">时长（分钟）</label><input :id="row.key + '时长（分钟）'" class="input" type="number" min="1" max="1440" v-model.number="row.durationMinutes" :disabled="busy"/></div>
        <div v-if="row.category==='CARDIO'" class="field"><label :for="row.key + '距离（公里）'">距离（公里）</label><input :id="row.key + '距离（公里）'" class="input" type="number" min="0" step="0.01" v-model.number="row.distanceKm" :disabled="busy"/></div>
      </div>
      <div v-if="row.category==='STRENGTH'" class="sets-list">
        <SetRepeatControls :count="row.setDetails.length" :disabled="busy" @repeat="addSets(row,$event)" />
        <div class="sets-row sets-label"><span>组次</span><span>负重 (kg)</span><span>次数</span><span>休息 (秒)</span><span>操作</span></div>
        <div v-for="(set,i) in row.setDetails" :key="set.key" class="sets-row">
          <strong>{{ i+1 }}</strong><input class="input" type="number" step="0.5" min="0" max="999" aria-label="负重" v-model.number="set.weightKg" :disabled="busy" placeholder="自重"/>
          <input class="input" type="number" min="1" max="200" aria-label="次数" v-model.number="set.reps" :disabled="busy"/>
          <input class="input" type="number" min="0" max="3600" aria-label="休息秒数" v-model.number="set.restSeconds" :disabled="busy"/>
          <div class="set-actions"><button class="btn btn-ghost set-timer" :disabled="busy || !Number(set.restSeconds)" @click="startRest(row.title || typeLabel(row.type), set.restSeconds)"><AppIcon name="clock" :size="16" />计时</button><button class="icon-btn danger" title="删除该组" :aria-label="'删除第 ' + (i + 1) + ' 组'" :disabled="busy || row.setDetails.length<=1" @click="row.setDetails.splice(i,1)"><AppIcon name="trash" :size="16" /></button></div>
        </div>
      </div>
    </section>
    <section class="workout-submit">
      <p v-if="error" class="error-text" role="alert">{{ error }}</p>
      <button class="btn btn-ghost" :disabled="busy" @click="addExercise"><AppIcon name="plus" :size="17" /> 添加动作</button>
      <span class="submit-count">{{ draft.records.length }} 个动作 · {{ totals.sets }} 组 · {{ totals.minutes }} 分钟</span>
      <button class="btn" :disabled="busy" @click="submit">
        <AppIcon name="check-circle" :size="18" /> {{ saving ? '保存中…' : '结束训练并保存' }}
      </button>
    </section>
    <section class="panel history"><h2>近期完整训练</h2><p v-if="!sessions.length" class="page-sub">暂无完整训练记录。</p>
      <button v-for="s in sessions" :key="s.id" class="session-row" @click="openSession(s.id)"><span><strong>{{ s.title }}</strong><small>{{ s.trainingDate }}</small></span><span>{{ s.recordCount }} 个动作 · {{ s.totalMinutes }} 分钟</span><span>查看详情</span></button>
      <div v-if="opened" class="session-detail"><h3>{{ opened.title }} · {{ opened.trainingDate }}</h3><div v-for="r in opened.records" :key="r.id" class="detail-row"><strong>{{ r.title }}</strong><span>{{ r.durationMinutes }} 分钟 · {{ typeLabel(r.type) }}</span><small>{{ describeWorkoutRecord(r).details.join(' · ') }}</small></div><div class="reuse-actions"><button class="btn" type="button" :disabled="busy || loading" @click="previewFrom(sessionSource(opened), true)">查看复用详情</button><button class="btn btn-ghost" :disabled="busy" @click="emit('show-records')">管理动作记录</button></div></div>
    </section>
  </div>
</template>

<style scoped>
.reuse-panel{padding:18px 22px;display:grid;gap:14px;scroll-margin-top:18px}
.reuse-header{display:flex;align-items:center;gap:14px;flex-wrap:wrap}
.reuse-icon{display:grid;place-items:center;width:44px;height:44px;border-radius:12px;background:var(--action-soft,#edf5f0);color:var(--action,#267758);flex-shrink:0}
.reuse-heading{flex:1;min-width:160px}.reuse-heading h2{font-size:17px;margin:0 0 5px}.reuse-heading p{font-size:13px;color:var(--text-2,#64748b);margin:0;overflow-wrap:anywhere}
.reuse-actions{display:flex;align-items:center;gap:9px;flex-wrap:wrap}.reuse-actions .btn{white-space:nowrap}
.reuse-notice{font-size:13px;color:var(--text-2,#64748b);background:var(--action-soft,#edf5f0);padding:10px 12px;margin:0;border-radius:8px;line-height:1.6}
.reuse-chooser{display:grid;gap:10px;border-top:1px solid var(--border,#e6e9ed);padding-top:14px}.reuse-date{display:flex;align-items:flex-end;gap:12px}.reuse-date .field{flex:1;min-width:0}.reuse-list-label{font-size:13px;font-weight:600;color:var(--text-2,#64748b)}
.reuse-list{display:grid;gap:8px;max-height:280px;overflow:auto}.reuse-list .session-row>span:last-child{font-size:13px;color:var(--action,#267758);flex-shrink:0}.reuse-list .session-row:disabled{cursor:not-allowed;opacity:.6}
.reuse-list .session-selected{border-color:var(--action,#267758);background:var(--action-soft,#edf5f0)}
.reuse-preview{border:1px solid var(--border,#e6e9ed);border-radius:12px;padding:16px;background:var(--surface-subtle,#f6f8f7);display:grid;gap:14px;scroll-margin-top:18px}
.preview-heading{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}.preview-heading h3{margin:3px 0;font-size:18px;overflow-wrap:anywhere}.preview-heading small,.preview-heading p{font-size:12px;color:var(--text-2,#64748b);margin:0}.preview-heading>.btn{white-space:nowrap}
.preview-records{list-style:none;margin:0;padding:0;display:grid;gap:8px}.preview-record{display:flex;align-items:flex-start;gap:12px;padding:12px;background:var(--surface,#fff);border:1px solid var(--border,#e6e9ed);border-radius:9px}.preview-index{flex:0 0 28px;height:28px;display:grid;place-items:center;background:var(--action-soft,#edf5f0);color:var(--action,#267758);border-radius:7px;font-size:13px;font-weight:650}.preview-record-content{flex:1;min-width:0;display:grid;gap:7px}.preview-record-head{display:flex;align-items:baseline;justify-content:space-between;gap:6px 12px;flex-wrap:wrap}.preview-record-head strong{font-size:15px;overflow-wrap:anywhere}.preview-record-head small,.preview-note{font-size:12px;color:var(--text-2,#64748b)}.preview-sets{display:flex;gap:6px;flex-wrap:wrap}.preview-sets span{font-size:12px;line-height:1.5;padding:4px 8px;border-radius:6px;background:var(--surface-subtle,#f6f8f7);color:var(--text-2,#64748b)}.preview-sets span:first-child{font-weight:650;color:var(--action,#267758)}.preview-error{display:flex;align-items:center;justify-content:space-between;gap:10px;font-size:13px;color:var(--text-2,#64748b)}
@media(max-width:560px){.reuse-preview{padding:12px}.preview-heading>.btn{width:100%;justify-content:center}.preview-record{padding:10px;gap:8px}}
@media(max-width:560px){.reuse-panel{padding:14px}.reuse-header>.reuse-actions{width:100%}.reuse-header>.reuse-actions .btn{flex:1;justify-content:center}.reuse-date{flex-wrap:wrap}.reuse-date .field{min-width:160px}}
.workout-page {display:grid;grid-template-columns:minmax(0,1fr);gap:16px;container:workout / inline-size}
.reuse-panel {padding:14px 20px;grid-template-columns:minmax(0,1fr)}
.reuse-header {gap:12px}
.reuse-heading h2 {font-size:16px;margin:0 0 3px}
.preview-switch {display:inline-flex;align-items:center;gap:4px;margin-right:8px;min-height:36px}
.preview-switch[aria-expanded=true] svg {transform:rotate(180deg)}
.use-history {color:var(--action);background:var(--action-soft);box-shadow:none;border-color:transparent}
.use-history:hover:not(:disabled) {color:white}
.workout-summary,.exercise-card,.history {padding:18px 20px;display:grid;gap:16px;grid-template-columns:minmax(0,1fr)}
.workout-summary {grid-template-columns:minmax(140px,1.2fr) minmax(154px,1fr) minmax(0,3.1fr);align-items:center}
.field,.workout-metrics > div {min-width:0}
.workout-metrics {display:grid;grid-template-columns:.72fr 1fr .76fr 1.38fr;align-items:start}
.workout-metrics > div {display:grid;gap:6px;border-left:1px solid var(--border);padding-left:clamp(12px,1.85cqw,30px)}
.workout-metrics small,.session-row small,.sets-label {color:var(--text-2);font-size:13px}
.workout-metrics strong {font-size:clamp(18px,2cqw,24px);line-height:1.25;font-variant-numeric:tabular-nums;overflow-wrap:anywhere}
.exercise-head,.rest-banner {display:flex;align-items:center;justify-content:space-between;gap:12px}
.exercise-head h2,.history h2 {font-size:18px;margin:0}
.exercise-card {scroll-margin-top:95px}
.exercise-head {padding-bottom:14px;border-bottom:1px solid var(--border)}
.exercise-head h2 {display:flex;align-items:center;gap:10px;min-width:0;overflow-wrap:anywhere}
.exercise-index {display:grid;place-items:center;min-width:32px;height:32px;padding:0 5px;background:var(--action-soft);color:var(--action);border-radius:8px;font-size:13px;font-weight:700}
.exercise-grid {display:grid;grid-template-columns:minmax(185px,1.5fr) minmax(140px,1.2fr) 1fr 1fr minmax(105px,.72fr);gap:12px}
.exercise-grid.cardio {grid-template-columns:minmax(180px,1.5fr) minmax(120px,1.2fr) 1fr 1fr repeat(2,minmax(105px,.8fr))}
.exercise-card .sets-list {background:var(--surface-subtle);border:1px solid var(--border);padding:14px;border-radius:12px;display:grid;gap:9px}
.sets-row {display:grid;grid-template-columns:42px repeat(3,minmax(0,1fr)) 115px;gap:12px;align-items:center;text-align:center}
.sets-row .input {min-width:0;width:100%;text-align:center}
.sets-row strong {font-variant-numeric:tabular-nums;color:var(--action)}
.set-actions {display:flex;align-items:center;gap:6px}
.set-actions .btn {padding:7px 10px;height:38px;font-size:14px;gap:5px}
.set-actions :disabled {opacity:.45}
.sets-list :deep(.repeat-controls) {padding:0 0 10px;border-bottom:1px solid var(--border)}
.rest-banner {position:sticky;top:8px;z-index:5;padding:10px 20px;border-radius:14px;background:#122a65;color:white}
.rest-banner>div {min-width:0;margin-right:auto;display:flex;align-items:center;gap:14px}
.rest-banner small {overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.rest-banner strong {font-size:26px;font-variant-numeric:tabular-nums}
.workout-submit {
  position:sticky;bottom:12px;z-index:4;display:grid;grid-template-columns:auto 1fr auto;
  gap:12px;align-items:center;padding:12px 16px;background:rgb(255 255 255 / .95);
  border:1px solid var(--border);border-radius:16px;box-shadow:0 5px 24px #18306214;backdrop-filter:blur(14px)
}
.submit-count {justify-self:end;color:var(--text-2);font-size:14px;font-variant-numeric:tabular-nums}
.error-text {color:#b91c1c;grid-column:1/-1}
.session-row {width:100%;padding:12px;border:1px solid var(--border);border-radius:10px;background:transparent;color:inherit;text-align:left;display:flex;justify-content:space-between;align-items:center;gap:12px;cursor:pointer;overflow-wrap:anywhere}
.session-row:is(:hover,:focus-visible) {background:var(--action-soft);border-color:var(--p-200)}
.session-row>span:first-child,.detail-row {display:grid;gap:5px}
.session-detail {display:grid;gap:10px;background:var(--surface-subtle);padding:16px;border-radius:10px}
.detail-row {border-bottom:1px solid var(--border);padding:10px 0}
.detail-row small {line-height:1.5}
@container workout (max-width:925px) {
  .exercise-grid.cardio {grid-template-columns:repeat(3,minmax(0,1fr))}
}
@container workout (max-width:790px) {
  .workout-summary {grid-template-columns:1fr 1fr}
  .workout-metrics {grid-column:1/-1}
  .workout-metrics>div:first-child {padding:0;border:none}
  .exercise-grid {grid-template-columns:repeat(6,minmax(0,1fr))}
  .exercise-grid:not(.cardio) .field {grid-column:span 2}
  .exercise-grid:not(.cardio) .field:nth-child(-n+2) {grid-column:span 3}
}
@media(max-width:960px) {
  .workout-submit {bottom:var(--nav-clearance)}
  .rest-banner {top:62px}
  .exercise-card {scroll-margin-top:150px}
}
@container workout (max-width:600px) {
  .workout-summary,.exercise-card,.history,.reuse-panel {padding:14px;gap:12px}
  .workout-summary {grid-template-columns:minmax(0,1fr) minmax(135px,1fr)}
  .workout-metrics strong {font-size:16px}
  .workout-metrics small {font-size:12px}
  .workout-metrics > div {padding-left:8px}
  .exercise-grid,.exercise-grid.cardio {grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}
  .exercise-grid:not(.cardio) .field:nth-child(n) {grid-column:auto}
  .exercise-grid:not(.cardio) .field:first-child,.exercise-grid.cardio .field:nth-child(-n+2) {grid-column:1/-1}
  .exercise-grid:not(.cardio) .field:last-child {grid-area:2/2}
  .sets-row {grid-template-columns:22px repeat(3,minmax(0,1fr)) 75px;gap:4px}
  .sets-row .input {padding:4px 1px}
  .exercise-card .sets-list {padding:9px 6px}
  .sets-label {font-size:11px}
  .set-actions {gap:2px}
  .set-actions .btn {padding:0;width:38px;font-size:0;gap:0}
  .set-actions .icon-btn {width:34px;height:38px}
  .workout-submit {grid-template-columns:1fr 1.3fr;padding:9px;gap:8px}
  .workout-submit .btn,.reuse-header .btn {font-size:14px;gap:5px;padding:0 6px}
  .submit-count {display:none}
  .preview-switch {margin:0;font-size:13px}
  .reuse-actions {gap:6px}
  .reuse-header>.reuse-actions {width:100%}
  .reuse-header>.reuse-actions .btn {flex:1;justify-content:center}
  .rest-banner {padding:8px 12px}
  .rest-banner>div {display:grid;gap:2px}
  .rest-banner strong {font-size:20px}
  .session-row {flex-wrap:wrap}
}
</style>
