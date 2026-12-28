<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import PlanDialog from '../components/PlanDialog.vue'
import ProgramDialog from '../components/ProgramDialog.vue'
import {
  activateProgram,
  deleteProgram,
  deleteProgramItem,
  fetchPrograms
} from '../api/plan'
import { fetchRecords } from '../api/training'
import { formatLoad } from '../utils/format'
import { mergeWeekItems } from '../utils/planMatches'
import { addDays, isoDate, mondayOf } from '../utils/date'
import { fetchMyWeekTasks, fetchMyYearTasks } from '../api/coach'
import { categoryOf, typeLabel } from '../utils/trainingTypes'
import { askConfirm } from '../utils/confirm'
import { showToast } from '../utils/toast'

const programs = ref([])
const selectedId = ref(null)
const loading = ref(true)
const recordsLoading = ref(false)
const mode = ref('week')
const weekOffset = ref(0)
const weekRecords = ref([])
const yearRecords = ref([])
const weekTasks = ref([])
const yearTasks = ref([])
const coachWeekTasks = computed(() => weekTasks.value.filter(task => task.coachRelationId && (!task.programId || task.programId !== selectedId.value)))

const programDialogOpen = ref(false)
const editingProgram = ref(null)
const itemDialogOpen = ref(false)
const editingItem = ref(null)

const selected = computed(() => programs.value.find((program) => program.id === selectedId.value) || null)
const selectedCoachPlan = computed(() => selected.value?.source === 'COACH')
const planDescription = computed(() => {
  const description = selected.value?.description?.trim()
  return selectedCoachPlan.value
    ? ['教练制定', goalLabel(selected.value.goal), description].filter(Boolean).join(' · ')
    : description
})
const snapshotMode = computed(() => selectedCoachPlan.value || weekOffset.value < 0)
// 当前个人计划与教练安排共享一份周任务清单，其他个人模板仍可单独查看。
function includesTask(task) {
  return task.programId === selectedId.value || (mergeCoachTasks.value && Boolean(task.coachRelationId))
}
const mergeCoachTasks = computed(() => Boolean(selected.value?.active || selectedCoachPlan.value))
const selectedItems = computed(() => mergeWeekItems(
  selected.value, weekTasks.value.filter(includesTask), snapshotMode.value
))
const visiblePrograms = computed(() => mode.value === 'year' ? programs.value : programs.value.filter(program =>
  program.source !== 'COACH' || program.id === selectedId.value || weekTasks.value.some(task => task.programId === program.id)))

function programItemCount(program) {
  if (program.source !== 'COACH' && (mode.value === 'year' || weekOffset.value >= 0)) return program.items?.length || 0
  const tasks = mode.value === 'year' ? yearTasks.value : weekTasks.value
  return tasks.filter(task => task.programId === program.id).length
}

function goalLabel(goal) {
  if (goal === 'BULK') return '增肌'
  if (goal === 'CUT') return '减脂'
  return '维持'
}

const weekStart = computed(() => addDays(mondayOf(new Date()), weekOffset.value * 7))
const weekEnd = computed(() => addDays(weekStart.value, 6))
const weekRangeLabel = computed(
  () =>
    `${weekStart.value.getMonth() + 1}月${weekStart.value.getDate()}日 至 ${weekEnd.value.getMonth() + 1}月${weekEnd.value.getDate()}日`
)

const weekMatches = computed(() => {
  const matches = new Map()
  for (const task of weekTasks.value) {
    if (!includesTask(task) || !task.recordId) continue
    const item = selectedItems.value.find(item => item.weeklyTask ? item.id === task.id :
      task.programId === selectedId.value && task.programItemId === item.id)
    const record = weekRecords.value.find(record => record.id === task.recordId)
    if (item && record) matches.set(item.taskKey, record)
  }
  return matches
})

function matchedWeekRecord(item) {
  return weekMatches.value.get(item.taskKey)
}

function isDone(item) {
  return Boolean(item.recordId)
}

function itemStatus(item) {
  if (isDone(item)) return '已完成'
  return item.status === 'MISSED' ? '未完成' : '待完成'
}

function badgeText(item) {
  if (item.type) return typeLabel(item.type)
  return item.category === 'CARDIO' ? '任意有氧' : '任意力量'
}

function planIcon(item) {
  const category = item.type ? categoryOf(item.type) : item.category
  return category === 'CARDIO' ? 'shoe' : 'dumbbell'
}

function planNote(item) {
  const note = item.note?.trim()
  return note && note !== badgeText(item) ? note : ''
}

function recordText(record, task) {
  if (task?.recordCount) return [task.trainingDate, task.recordCount + ' 个动作', task.actualDuration + ' 分钟',
    task.actualDistance ? task.actualDistance + ' 公里' : ''].filter(Boolean).join(' · ')
  if (!record) return [task?.trainingDate, task?.actualDuration ? `${task.actualDuration} 分钟` : '', task?.actualDistance ? `${task.actualDistance} 公里` : ''].filter(Boolean).join(' · ')
  const date = record.trainingDate ? record.trainingDate.slice(5).replace('-', '/') : ''
  const load = formatLoad(record)
  return [date, load].filter(Boolean).join(' · ')
}

const weekDone = computed(() => selectedItems.value.filter(isDone).length)
const weekTotal = computed(() => selectedItems.value.length)
const weekPercent = computed(() =>
  weekTotal.value ? Math.round((weekDone.value / weekTotal.value) * 100) : 0
)
// 计划本身不再让用户填热量，这里统计打卡记录里已经消耗的热量
const weekBurnedCalories = computed(() => {
  let total = 0
  for (const record of weekMatches.value.values()) {
    total += Number(record.calories) || 0
  }
  return total
})

function doneCalories(item) {
  if (item.actualCalories != null) return Number(item.actualCalories)
  const record = matchedWeekRecord(item)
  return record && record.calories ? Number(record.calories) : 0
}

const yearLabel = computed(() => `${new Date().getFullYear()} 年`)

const yearWeeks = computed(() => {
  const weeks = []
  const today = new Date()
  const first = mondayOf(new Date(today.getFullYear(), 0, 1))
  for (let cursor = new Date(first); cursor <= today; cursor = addDays(cursor, 7)) {
    weeks.push({ start: isoDate(cursor), end: isoDate(addDays(cursor, 6)) })
  }
  return weeks
})

function doneInRange(items, records, start, end) {
  return yearTasks.value.filter(task => task.weekStart === start && includesTask(task) && task.recordId).length
}

const yearStats = computed(() => {
  const items = selectedItems.value
  if (!selected.value) {
    return { sessions: 0, done: 0, planned: 0, rate: 0, fullWeeks: 0 }
  }
  const year = new Date().getFullYear()
  const sessions = yearRecords.value.filter((record) =>
    record.trainingDate.startsWith(`${year}-`)
  ).length
  let done = 0
  let fullWeeks = 0
  for (const week of yearWeeks.value) {
    const count = doneInRange(items, yearRecords.value, week.start, week.end)
    done += count
    const scheduled = yearTasks.value.filter(task => task.weekStart === week.start && includesTask(task)).length
    if (scheduled > 0 && count === scheduled) fullWeeks += 1
  }
  const lastWeek = yearWeeks.value.at(-1)?.start
  const planned = yearTasks.value.filter(task => includesTask(task) && task.weekStart <= lastWeek).length
  return {
    sessions,
    done,
    planned,
    rate: planned ? Math.round((done / planned) * 100) : 0,
    fullWeeks
  }
})

const recentWeeks = computed(() =>
  yearWeeks.value
    .slice(-8)
    .reverse()
    .map((week) => {
      const count = doneInRange(selectedItems.value, yearRecords.value, week.start, week.end)
      const scheduled = yearTasks.value.filter(task => task.weekStart === week.start && includesTask(task)).length
      return {
        ...week,
        done: count,
        total: scheduled,
        percent: scheduled
          ? Math.round((count / scheduled) * 100)
          : 0
      }
    })
)

let requestId = 0

async function loadWeek() {
  const id = ++requestId
  recordsLoading.value = true
  try {
    const [data, tasks] = await Promise.all([fetchRecords({
      from: isoDate(weekStart.value),
      to: isoDate(weekEnd.value),
      page: 1,
      size: 100
    }), fetchMyWeekTasks(isoDate(weekStart.value))])
    if (id === requestId) {
      weekRecords.value = Array.isArray(data.items) ? data.items : []
      weekTasks.value = tasks
      // 教练计划是单周发布的；切换周次后优先展示该周有安排的教练计划。
      if (selectedCoachPlan.value && !tasks.some(task => task.programId === selectedId.value)) {
        const current = programs.value.find(program => program.source === 'COACH' && tasks.some(task => task.programId === program.id))
        if (current) selectedId.value = current.id
      }
    }
  } catch (e) {
    if (id === requestId) showToast(e.message, 'error')
  } finally {
    if (id === requestId) recordsLoading.value = false
  }
}

async function loadYear() {
  const id = ++requestId
  recordsLoading.value = true
  try {
    const year = new Date().getFullYear()
    const from = isoDate(mondayOf(new Date(year, 0, 1)))
    const to = isoDate(new Date(year, 11, 31))
    const all = []
    let page = 1
    while (page <= 20) {
      const data = await fetchRecords({ from, to, page, size: 100 })
      all.push(...data.items)
      if (page >= data.totalPages) break
      page += 1
    }
    const tasks = await fetchMyYearTasks(year)
    if (id === requestId) { yearRecords.value = all; yearTasks.value = tasks }
  } catch (e) {
    if (id === requestId) showToast(e.message, 'error')
  } finally {
    if (id === requestId) recordsLoading.value = false
  }
}

function reloadRecords() {
  if (!selectedId.value) { void loadCoachWeek(); return }
  if (mode.value === 'year') loadYear()
  else loadWeek()
}

async function loadCoachWeek() {
  try { weekTasks.value = await fetchMyWeekTasks(isoDate(weekStart.value)) }
  catch (e) { showToast(e.message, 'error') }
}

async function loadPrograms() {
  loading.value = true
  try {
    const data = await fetchPrograms()
    programs.value = Array.isArray(data) ? data : []
    if (!programs.value.some((program) => program.id === selectedId.value)) {
      const active = programs.value.find((program) => program.active)
      selectedId.value = (active || programs.value[0])?.id ?? null
    }
    reloadRecords()
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function selectProgram(id) {
  selectedId.value = id
}

function openCreateProgram() {
  editingProgram.value = null
  programDialogOpen.value = true
}

function openEditProgram(program) {
  editingProgram.value = program
  programDialogOpen.value = true
}

async function onProgramSaved() {
  await loadPrograms()
}

async function onActivate(program) {
  try {
    await activateProgram(program.id)
    showToast('已设为当前计划')
    await loadPrograms()
  } catch (e) {
    showToast(e.message, 'error')
  }
}

async function onDeleteProgram(program) {
  const ok = await askConfirm({
    title: '删除训练计划',
    message: `删除计划「${program.name}」？里面的计划项会一起删除，且无法恢复。`,
    confirmText: '删除计划'
  })
  if (!ok) return
  try {
    await deleteProgram(program.id)
    if (selectedId.value === program.id) selectedId.value = null
    showToast('计划已删除，可重新创建')
    await loadPrograms()
  } catch (e) {
    showToast(e.message, 'error')
  }
}

function openAddItem() {
  if (!selected.value || selected.value.source === 'COACH') return
  editingItem.value = null
  itemDialogOpen.value = true
}

function openEditItem(item) {
  editingItem.value = item
  itemDialogOpen.value = true
}

async function onItemSaved() {
  await loadPrograms()
}

async function onDeleteItem(item) {
  if (!selected.value) return
  const ok = await askConfirm({
    title: '删除计划项',
    message: `删除「${badgeText(item)}」这条计划项吗？删除后无法恢复。`,
    confirmText: '删除计划项'
  })
  if (!ok) return
  try {
    await deleteProgramItem(selected.value.id, item.id)
    showToast('计划项已删除，可重新添加')
    await loadPrograms()
  } catch (e) {
    showToast(e.message, 'error')
  }
}

watch(selectedId, () => {
  weekRecords.value = []
  yearRecords.value = []
  reloadRecords()
})

watch(mode, () => {
  reloadRecords()
})

watch(weekOffset, () => {
  if (mode.value === 'week') {
    if (selectedId.value) loadWeek()
    else loadCoachWeek()
  }
})

onMounted(loadPrograms)
</script>

<template>
  <div class="plan-page">
    <header class="page-head compact-head">
      <div class="page-head-text">
        <h1 class="page-title">训练计划<span v-if="visiblePrograms.length" class="plan-count">{{ visiblePrograms.length }}</span></h1>
        <p class="page-sub">同一天同一训练类型只完成一项周任务，不同动作可分别记录。</p>
      </div>
      <div v-if="programs.length" class="page-actions">
        <button class="btn" type="button" @click="openCreateProgram">
          <AppIcon name="plus" :size="16" />
          新建计划
        </button>
      </div>
    </header>

    <section v-if="mode === 'week' && !mergeCoachTasks && !recordsLoading && coachWeekTasks.length" class="coach-week-strip" aria-label="教练安排">
      <div class="coach-week-intro">
        <span class="coach-week-symbol" aria-hidden="true">C</span>
        <div><span class="coach-week-eyebrow">{{ weekRangeLabel }}</span><h2>{{ weekOffset === 0 ? '本周' : '该周' }}教练安排</h2>
          <p>已完成 {{ coachWeekTasks.filter(item => item.status === 'DONE').length }} / {{ coachWeekTasks.length }} 项 · 记录训练后自动匹配</p></div>
      </div>
      <div class="coach-week-tasks">
        <button v-for="task in coachWeekTasks" :key="task.id" class="coach-week-task" type="button" :disabled="!task.programId || !programs.some(program => program.id === task.programId)" @click="selectProgram(task.programId)">
          <span class="coach-week-dot" :class="task.status.toLowerCase()"></span>
          <div><strong>{{ task.type ? typeLabel(task.type) : task.category }}</strong><small>{{ task.scheduledDate || '本周内' }} · {{ task.programName || '教练计划' }}</small></div>
          <span class="coach-week-status" :class="task.status.toLowerCase()">{{ task.status === 'DONE' ? '已完成' : task.status === 'MISSED' ? '未完成' : '待完成' }}</span>
        </button>
      </div>
      <router-link class="coach-week-action" to="/records">记录训练 <span aria-hidden="true">↗</span></router-link>
    </section>

    <div v-if="loading" class="plan-layout">
      <div class="panel plan-rail" aria-hidden="true">
        <div class="plan-rail-head"><div class="skeleton" style="height: 20px; width: 40%"></div></div>
        <div class="plan-option-list">
          <div v-for="i in 2" :key="i" class="skeleton plan-placeholder"></div>
        </div>
      </div>
      <div class="plan-detail">
        <div class="skeleton" style="height: 28px; width: 40%"></div>
        <div class="skeleton" style="height: 16px; width: 60%; margin-top: 8px"></div>
        <div class="skeleton" style="height: 96px; margin-top: 24px; border-radius: 16px"></div>
        <div class="plan-item-grid" style="margin-top: 16px">
          <div v-for="i in 2" :key="i" class="skeleton" style="height: 132px; border-radius: 12px"></div>
        </div>
      </div>
    </div>

    <div v-else-if="!programs.length" class="panel">
      <div class="empty">
        <div class="empty-icon" aria-hidden="true"><AppIcon name="calendar" :size="22" /></div>
        <h3>还没有训练计划</h3>
        <p>先建一个「一周四练」，再往里面加训练项目。</p>
        <button class="btn" type="button" @click="openCreateProgram">新建计划</button>
      </div>
    </div>

    <div v-else class="plan-layout">
      <aside class="panel plan-rail" aria-label="我的计划">
        <div class="plan-rail-head">
          <h2 class="panel-title">我的计划</h2>
          <span class="caption">{{ visiblePrograms.length }}</span>
        </div>

        <div class="plan-option-list">
          <button
            v-for="program in visiblePrograms"
            :key="program.id"
            class="plan-option"
            :class="{ selected: program.id === selectedId }"
            :aria-pressed="program.id === selectedId"
            :title="program.name"
            type="button"
            @click="selectProgram(program.id)"
          >
            <span class="plan-option-top">
              <span class="plan-option-name">{{ program.name }}</span>
              <span v-if="program.active" class="plan-option-dot" title="当前计划"></span>
            </span>
            <span class="plan-option-meta">{{ program.source === 'COACH' ? '教练制定' : goalLabel(program.goal) }} · {{ programItemCount(program) }} 项</span>
          </button>
        </div>
      </aside>

      <section v-if="selected" class="plan-detail">
        <div class="plan-detail-head">
          <div class="plan-detail-text">
            <h2 class="plan-detail-title">{{ selected.name }}</h2>
            <p v-if="planDescription" class="plan-detail-sub">{{ planDescription }}</p>
          </div>
          <div v-if="!selectedCoachPlan" class="plan-detail-actions">
            <button v-if="!selected.active" class="btn btn-ghost btn-sm" type="button"
                    @click="onActivate(selected)">设为当前</button>
            <button class="icon-btn" type="button" title="编辑计划" aria-label="编辑计划" @click="openEditProgram(selected)">
              <AppIcon name="edit" :size="18" />
            </button>
            <button class="icon-btn danger" type="button" title="删除计划" aria-label="删除计划" @click="onDeleteProgram(selected)">
              <AppIcon name="trash" :size="18" />
            </button>
          </div>
        </div>

        <div class="plan-toolbar">
          <div class="seg">
            <button type="button" :class="{ active: mode === 'week' }" @click="mode = 'week'">按周</button>
            <button type="button" :class="{ active: mode === 'year' }" @click="mode = 'year'">今年</button>
          </div>

          <div v-if="mode === 'week'" class="plan-week-nav">
            <button class="icon-btn" type="button" title="上一周" @click="weekOffset -= 1">
              <AppIcon name="chevron-left" :size="17" />
            </button>
            <span class="plan-week-label">{{ weekRangeLabel }}</span>
            <button class="icon-btn" type="button" title="下一周" @click="weekOffset += 1">
              <AppIcon name="chevron-right" :size="17" />
            </button>
            <button class="text-button" type="button" :disabled="weekOffset === 0"
                    @click="weekOffset = 0">回到本周</button>
          </div>

          <div class="plan-toolbar-end">
            <button class="icon-btn" type="button" title="刷新打卡记录" @click="reloadRecords">
              <AppIcon name="refresh" :size="16" />
            </button>
            <button v-if="selected.source !== 'COACH' && (mode === 'year' || !snapshotMode)" class="btn btn-sm" type="button" @click="openAddItem()">
              <AppIcon name="plus" :size="15" />
              加计划项
            </button>
          </div>
        </div>

        <template v-if="mode === 'week'">
          <div v-if="recordsLoading" class="skeleton progress-loading"></div>
          <section v-else class="panel progress-panel">
            <div class="progress-percent" :style="{ '--progress': weekPercent + '%' }">
              <span>{{ weekPercent }}<small>%</small></span>
            </div>
            <div class="progress-body">
              <div class="progress-title">{{ weekOffset === 0 ? '本周' : '该周' }}计划进度</div>
              <div class="progress-foot">
                <span>已完成 <b>{{ weekDone }}</b> / {{ weekTotal }} 项</span>
                <span v-if="weekBurnedCalories"><AppIcon name="flame" :size="16" />消耗 <b>{{ weekBurnedCalories }}</b> 千卡</span>
                <span v-else>打卡后自动统计消耗</span>
              </div>
            </div>
          </section>

          <div v-if="recordsLoading" class="plan-item-grid">
            <div v-for="i in 2" :key="i" class="skeleton" style="height: 132px; border-radius: 12px"></div>
          </div>

          <div v-else-if="!selectedItems.length" class="panel">
            <div class="empty">
              <div class="empty-icon" aria-hidden="true"><AppIcon name="list" :size="22" /></div>
              <h3>{{ snapshotMode ? '该周没有这套计划的训练安排' : '这个计划还是空的' }}</h3>
              <p>{{ snapshotMode ? '可以切换周次查看其他安排。' : '给这个计划加几个训练项目吧，之后打卡会自动判定完成。' }}</p>
              <button v-if="!snapshotMode" class="btn btn-ghost btn-sm" type="button" @click="openAddItem()">加计划项</button>
            </div>
          </div>

          <div v-else class="plan-item-grid">
            <article v-for="item in selectedItems" :key="item.taskKey" class="plan-item-card"
                 :class="{ done: isDone(item) }">
              <div class="plan-item-top">
                <span class="fitness-icon plan-item-icon" :class="planIcon(item)" aria-hidden="true"></span>
                <div class="plan-item-heading">
                  <h3>{{ badgeText(item) }}</h3>
                  <span v-if="item.coachRelationId" class="plan-item-goal">教练安排 · {{ item.scheduledDate || '本周内' }}</span>
                  <span v-else-if="item.goal" class="plan-item-goal">{{ goalLabel(item.goal) }}</span>
                </div>
                <div v-if="!snapshotMode && !item.weeklyTask" class="plan-item-actions">
                  <button type="button" :aria-label="`编辑${badgeText(item)}`" title="编辑计划项" @click="openEditItem(item)"><AppIcon name="edit" :size="17" /></button>
                  <button type="button" :aria-label="`删除${badgeText(item)}`" title="删除计划项" @click="onDeleteItem(item)"><AppIcon name="trash" :size="17" /></button>
                </div>
              </div>
              <div v-if="item.weeklyTask && (item.targetDuration != null || item.targetDistance != null)" class="plan-item-targets">
                <span v-if="item.targetDuration != null"><AppIcon name="clock" :size="14" /> {{ item.actualDuration || 0 }} / {{ item.targetDuration }} 分钟 · {{ Math.round((item.actualDuration || 0)/item.targetDuration*100) }}%</span>
                <span v-if="item.targetDistance != null && Number(item.targetDistance)>0"><AppIcon name="route" :size="14" /> {{ item.actualDistance || 0 }} / {{ item.targetDistance }} 公里 · {{ Math.round((item.actualDistance || 0)/item.targetDistance*100) }}%</span>
              </div>
              <p v-if="planNote(item)" class="plan-item-note">{{ planNote(item) }}</p>
              <div class="plan-item-footer">
                <span class="plan-state" :class="{ ok: isDone(item), missed: item.status === 'MISSED' }">
                  <AppIcon :name="isDone(item) ? 'check-circle' : 'clock'" :size="13" />
                  {{ itemStatus(item) }}
                </span>
                <div v-if="isDone(item)" class="plan-item-meta">
                  {{ recordText(matchedWeekRecord(item), item) }}
                  <template v-if="doneCalories(item)"> · {{ doneCalories(item) }} 千卡</template>
                </div>
              </div>
            </article>
          </div>
        </template>

        <template v-else>
          <div v-if="recordsLoading" class="panel">
            <div class="panel-body loading"><span class="spinner dark"></span>正在统计今年的打卡…</div>
          </div>
          <template v-else>
            <section class="metric-panel">
              <div class="panel metric">
                <span class="metric-label">今年训练</span>
                <div class="metric-value">{{ yearStats.sessions }}<small>次</small></div>
                <span class="metric-foot">按训练记录统计</span>
              </div>
              <div class="panel metric">
                <span class="metric-label">计划完成</span>
                <div class="metric-value">{{ yearStats.done }}<small>项</small></div>
                <span class="metric-foot">应完成 {{ yearStats.planned }} 项</span>
              </div>
              <div class="panel metric">
                <span class="metric-label">完成率</span>
                <div class="metric-value">{{ yearStats.rate }}<small>%</small></div>
                <span class="metric-foot">已完成项 / 应完成项</span>
              </div>
              <div class="panel metric">
                <span class="metric-label">完整完成</span>
                <div class="metric-value">{{ yearStats.fullWeeks }}<small>周</small></div>
                <span class="metric-foot">这一周计划全部完成</span>
              </div>
            </section>

            <section class="panel">
              <header class="panel-head">
                <div>
                  <h2 class="panel-title">最近 8 周</h2>
                  <p class="panel-sub">每周按当前计划核对的完成情况</p>
                </div>
              </header>
              <div class="panel-body">
                <div v-if="!recentWeeks.length" class="empty compact">
                  <p>今年还没有可统计的周。</p>
                </div>
                <div v-else class="week-list">
                  <div v-for="week in recentWeeks" :key="week.start" class="week-row">
                    <span class="week-date">{{ week.start.slice(5) }} ~ {{ week.end.slice(5) }}</span>
                    <div class="week-track">
                      <div class="week-fill" :style="{ transform: `scaleX(${week.percent / 100})` }"></div>
                    </div>
                    <span class="week-count">{{ week.done }} / {{ week.total }}</span>
                  </div>
                </div>
              </div>
            </section>
          </template>
        </template>
      </section>

      <section v-else class="panel plan-detail">
        <div class="empty">
          <div class="empty-icon" aria-hidden="true"><AppIcon name="calendar" :size="22" /></div>
          <h3>选择一个计划</h3>
          <p>从左侧选择计划，或新建一套训练安排。</p>
        </div>
      </section>
    </div>

    <ProgramDialog v-model:open="programDialogOpen" :program="editingProgram" @saved="onProgramSaved" />
    <PlanDialog
      v-model:open="itemDialogOpen"
      :program-id="selected?.id ?? null"
      :item="editingItem"
      @saved="onItemSaved"
    />
  </div>
</template>

<style scoped>
.plan-page { max-width: 1320px; margin: 0 auto; color: #20372c; }
.plan-page .page-head { margin-bottom: 24px; align-items: center; }
.plan-count { display: none; }
.plan-page .page-title { font-size: clamp(27px, 2.8vw, 36px); letter-spacing: -.04em; }
.plan-page .page-title::before { background: #438f59; box-shadow: .3em 0 #a3cda6; }
.plan-page .page-sub { margin-top: 7px; color: #77887a; font-size: 13px; }
.plan-page .page-actions .btn { border-radius: 10px; }
.plan-page .btn:not(.btn-ghost) { background: #285d3d; border-color: #285d3d; }
.plan-page .btn:not(.btn-ghost):hover:not(:disabled) { background: #1e4c30; border-color: #1e4c30; }
.coach-week-strip { display: grid; grid-template-columns: minmax(210px, .9fr) minmax(0, 1.6fr) auto; align-items: center; gap: 20px; padding: 19px 22px; margin: 0 0 24px; border: 1px solid #dbe7dc; border-left: 4px solid #4c9563; border-radius: 15px; background: #f7faf5; }
.coach-week-intro { display: flex; align-items: center; gap: 12px; min-width: 0; }
.coach-week-symbol { display: grid; place-items: center; flex: none; width: 38px; height: 38px; border-radius: 11px; background: #e4f0e1; color: #39774d; font-weight: 900; font-size: 17px; }
.coach-week-eyebrow { display: block; color: #679373; font-size: 10px; font-weight: 800; letter-spacing: .08em; }
.coach-week-intro h2 { margin: 4px 0 3px; font-size: 16px; letter-spacing: -.02em; }
.coach-week-intro p { margin: 0; color: #798b7d; font-size: 11px; line-height: 1.5; }
.coach-week-tasks { display: flex; gap: 8px; overflow-x: auto; padding: 2px; min-width: 0; }
.coach-week-task { display: flex; align-items: center; gap: 9px; flex: 0 0 auto; max-width: 230px; padding: 9px 11px; border: 1px solid #e1e9df; border-radius: 10px; background: #fff; }
.coach-week-task > div { display: grid; gap: 2px; min-width: 0; }
.coach-week-task strong, .coach-week-task small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.coach-week-task strong { font-size: 12px; }
.coach-week-task small { color: #8a998b; font-size: 10px; }
.coach-week-dot { flex: none; width: 7px; height: 7px; border-radius: 50%; background: #d8a85d; }
.coach-week-dot.done { background: #58a269; }.coach-week-dot.missed { background: #c77c67; }
.coach-week-status { flex: none; color: #aa793f; font-size: 10px; font-weight: 700; }.coach-week-status.done { color: #4b9060; }.coach-week-status.missed { color: #bb725b; }
.coach-week-action { flex: none; text-decoration: none; color: #32694a; font-size: 12px; font-weight: 800; white-space: nowrap; }.coach-week-action:hover { text-decoration: underline; }
.plan-layout { grid-template-columns: 246px minmax(0, 1fr); gap: 24px; }
.plan-rail { top: 22px; padding: 19px 12px; border: 1px solid #e3eae2; border-radius: 17px; box-shadow: none; }
.plan-rail-head { padding: 0 11px 13px; margin-bottom: 5px; border-bottom: 1px solid #eef1eb; }
.plan-rail-head .panel-title { font-size: 15px; }
.plan-option-list { gap: 5px; margin: 9px 0 0; }
.plan-placeholder { height: 68px; }
.plan-option { border: 1px solid transparent; border-radius: 10px; padding: 13px 12px; transition: background .16s, border-color .16s; }
.plan-option:is(:hover, :focus-visible) { transform: none; box-shadow: none; background: #f2f7ef; }
.plan-option.selected { background: #edf5e9; border-color: #cae0cd; box-shadow: inset 3px 0 #4c9563; }
.plan-option-name { font-weight: 650; }.plan-option.selected .plan-option-name { color: #28593c; }
.plan-option-dot { background: #4c9563; }
.plan-detail-head { align-items: center; padding: 2px 0 18px; margin: 0 0 18px; border-bottom: 1px solid #e2e9e0; }
.plan-detail-title { font-size: clamp(21px, 2vw, 28px); line-height: 1.25; font-weight: 750; letter-spacing: -.03em; overflow-wrap: anywhere; }
.plan-detail-sub { color: #617368; font-size: 13px; overflow-wrap: anywhere; }
.plan-detail-actions .icon-btn { width: 34px; height: 34px; border-radius: 8px; }
.plan-toolbar { gap: 12px; padding: 0 0 15px; margin: 0 0 16px; border-bottom: 1px solid #e5ebe3; }
.plan-toolbar .seg { padding: 3px; border-radius: 9px; background: #e9f0e8; }
.plan-toolbar .seg button { border-radius: 7px; }.plan-toolbar .seg .active { background: #285d3d; color: #fff; box-shadow: none; }
.plan-week-nav { gap: 5px; }.plan-week-nav .icon-btn { width: 30px; height: 30px; border-radius: 7px; }
.plan-week-label { color: #526a59; font-size: 12px; font-weight: 650; }
.progress-panel { min-height: 126px; gap: 23px; margin-bottom: 16px; padding: 22px 27px; border: 0; border-radius: 16px; background: #193c2b; box-shadow: none; }
.progress-percent { width: 78px; background: conic-gradient(#a7d889 var(--progress), #ffffff23 0); }
.progress-percent span { background: #193c2b; font-size: 23px; }
.progress-body { max-width: none; }.progress-title { font-size: 18px; letter-spacing: -.02em; }.progress-foot { color: #d1e0d2; font-size: 12px; }.progress-foot svg { color: #cce099; }
.plan-item-grid { grid-template-columns: repeat(auto-fill, minmax(min(100%, 290px), 1fr)); gap: 12px; }
.plan-item-card { gap: 12px; padding: 16px; background: #fff; border: 1px solid #e1e9e0; border-radius: 12px; box-shadow: none; transition: border-color .18s, box-shadow .18s; }
.plan-item-card.done { border-color: #bfdbc7; }
.plan-item-card:hover, .plan-item-card:focus-within { border-color: #a5c6aa; box-shadow: 0 4px 14px #193c2b0a; }
.plan-item-top { flex-wrap: nowrap; align-items: flex-start; gap: 11px; }
.plan-item-top .plan-item-icon { flex: none; width: 44px; height: 44px; background-size: 200% 200%; }
.plan-item-icon.dumbbell { background-position: 0 0; }
.plan-item-icon.shoe { background-position: 0 100%; }
.plan-item-heading { display: grid; justify-items: start; align-content: center; gap: 3px; flex: 1; min-width: 0; min-height: 44px; }
.plan-item-top h3 { margin: 0; color: #20372c; font-size: 16px; line-height: 1.4; font-weight: 700; }
.plan-item-goal { color: #657569; font-size: 12px; line-height: 1.3; }
.plan-item-actions { flex: none; gap: 2px; margin: 0; padding: 0; border: 0; }
.plan-item-actions button { display: grid; place-items: center; width: 32px; height: 32px; padding: 0; color: #68796e; border-radius: 8px; }
.plan-item-actions button:is(:hover, :focus-visible) { color: #285d3d; background: #edf4ee; }
.plan-item-actions button:last-child:is(:hover, :focus-visible) { color: #b43b3b; background: #fceeee; }
.plan-item-note { margin: 0; color: #52675a; font-size: 13px; line-height: 1.5; }
.plan-item-footer { display: flex; align-items: center; flex-wrap: wrap; gap: 6px 12px; margin-top: auto; }
.plan-state { margin: 0; padding: 4px 8px; border-radius: 6px; background: #f0f2f1; color: #56665c; font-size: 12px; font-weight: 600; }
.plan-state.ok { background: #e8f5eb; color: #287044; }
.plan-state.missed { background: #faeee8; color: #a45e46; }
.plan-item-targets { display: flex; flex-wrap: wrap; gap: 8px 14px; color: #52675a; font-size: 12px; }
.plan-item-targets span { display: inline-flex; gap: 4px; align-items: center; }
.coach-week-task { text-align: left; color: inherit; }
.coach-week-task:not(:disabled):hover { border-color: #a5c6aa; }
.coach-week-task:disabled { opacity: 1; cursor: default; }
.plan-item-meta { min-width: 0; color: #657569; overflow-wrap: anywhere; }
@media (max-width: 1050px) { .coach-week-strip { grid-template-columns: 1fr auto; }.coach-week-tasks { grid-column: 1 / -1; grid-row: 2; }.plan-layout { grid-template-columns: 215px minmax(0, 1fr); gap: 17px; } }
@media (max-width: 760px) {
  .plan-page .page-head { margin-bottom: 12px; }
  .plan-page .page-title { font-size: 23px; gap: 8px; }
  .plan-page .page-sub { margin: 0; line-height: 18px; }
  .plan-count {
    display: inline-grid;
    place-items: center;
    height: 22px;
    min-width: 22px;
    padding: 0 6px;
    border-radius: 9px;
    background: #e1eee4;
    color: #285d3d;
    font-size: 13px;
    line-height: 1;
    letter-spacing: 0;
  }
  .plan-layout { grid-template-columns: minmax(0,1fr); gap: 10px; }
  .plan-rail { position: static; padding: 6px; border-radius: 15px; }
  .plan-rail-head { display: none; }
  .plan-option-list { flex-flow: row wrap; gap: 5px; margin: 0; }
  .plan-option, .plan-placeholder { flex: 1 1 128px; min-width: 0; }
  .plan-placeholder { height: 56px; }
  .plan-option { gap: 2px; padding: 8px 10px; }
  .plan-option:only-child { flex-direction: row; align-items: center; gap: 8px; min-height: 44px; }
  .plan-option:only-child .plan-option-meta { margin-left: auto; flex: none; }
  .plan-detail-head {
    display: grid;
    grid-template-columns: minmax(0,1fr) auto;
    gap: 2px 8px;
    margin: 0 0 8px;
    padding: 0;
    border: 0;
  }
  .plan-detail-text { display: contents; }
  .plan-detail-title { font-size: 19px; line-height: 26px; }
  .plan-detail-sub { grid-column: 1 / -1; grid-row: 2; margin: 0; }
  .plan-detail-actions { grid-column: 2; grid-row: 1; gap: 2px; }
  .plan-detail-actions .icon-btn { width: 40px; height: 40px; }
  .plan-detail-actions .btn { padding: 0 9px; height: 38px; }
  .plan-toolbar { gap: 6px 8px; align-items: center; padding: 0; margin-bottom: 10px; border: 0; }
  .plan-toolbar-end { width: auto; margin-left: auto; gap: 4px; }
  .plan-toolbar-end .icon-btn, .plan-week-nav .icon-btn { width: 38px; height: 38px; }
  .plan-toolbar-end .btn { height: 38px; }
  .plan-week-nav { order: 3; width: 100%; gap: 2px; justify-content: space-between; }
  .plan-week-label { padding: 0; }
  .plan-week-nav .text-button { font-size: 12px; min-height: 38px; }
  .progress-panel, .progress-loading { min-height: 96px; margin-bottom: 12px; }
  .progress-panel { padding: 14px 16px; gap: 14px; }
  .progress-percent { width: 64px; }
  .progress-title { font-size: 16px; line-height: 22px; }
  .progress-foot { gap: 2px 12px; margin-top: 4px; }
  .coach-week-strip { margin-bottom: 12px; }
}
@media (max-width: 560px) {
  .coach-week-strip { padding: 16px; gap: 12px; }
  .coach-week-action { grid-column: 2; grid-row: 1; }
  .plan-item-grid { grid-template-columns: 1fr; }
  .plan-item-card { padding: 13px 14px; gap: 8px; }
}
</style>
