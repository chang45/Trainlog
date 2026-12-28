<script setup>
import { computed, inject, nextTick, onMounted, ref, watch } from 'vue'
import { fetchRecords, fetchStats } from '../api/training'
import { fetchPrograms } from '../api/plan'
import { fetchDietRecords } from '../api/diet'
import AppIcon from '../components/AppIcon.vue'
import TrainingWeek from '../components/TrainingWeek.vue'
import DashboardHero from '../components/DashboardHero.vue'
import TrainingMetrics from '../components/TrainingMetrics.vue'
import RecordDialog from '../components/RecordDialog.vue'
import { formatLoad, monthDay, weekdayOf } from '../utils/format'
import { typeLabel, isCardio } from '../utils/trainingTypes'
import TrainingInsights from '../components/TrainingInsights.vue'
import DailyNutritionSummary from '../components/DailyNutritionSummary.vue'
import MuscleHeatmap from '../components/MuscleHeatmap.vue'
import { showToast } from '../utils/toast'
import { proteinTargetForGoal, summarizeDiet } from '../utils/nutrition'
import { useDailyTrainingEnergy } from '../utils/useDailyTrainingEnergy'
import { useDietRecognition } from '../stores/dietRecognition'
import { caloriePending } from '../utils/workouts'
import { workoutNavigationKey } from '../stores/workoutNavigation'

const currentUser = inject('currentUser', null)
const { canResume } = inject(workoutNavigationKey)

const stats = ref(null)
const heatmapScroll = ref(null)
const statsYear = ref(null)
const recent = ref([])
const activeProgram = ref(null)
const todayDiet = ref([])
const dietLoading = ref(true)
const dietFailed = ref(false)
const programFailed = ref(false)
const loading = ref(true)
const dialogOpen = ref(false)
const selectedDate = ref('')
const editingRecord = ref(null)
const muscleRefresh = ref(0)

const recommendedProtein = computed(() => proteinTargetForGoal(currentUser?.value, activeProgram.value?.goal))
const todayNutrition = computed(() => summarizeDiet(todayDiet.value))

const dailyCalories = computed(() => {
  const value = currentUser?.value?.dailyCalories
  return value ? Number(value) : null
})

function isoDate(date) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return date.getFullYear() + '-' + month + '-' + day
}

const todayStr = isoDate(new Date())
const trainingEnergy = useDailyTrainingEnergy(todayStr)
const { completed, resumeRecognition } = useDietRecognition()
let dietRequestId = 0
async function loadDiet() {
  const id = ++dietRequestId
  dietLoading.value = true
  dietFailed.value = false
  try {
    const data = await fetchDietRecords(todayStr)
    if (id === dietRequestId) todayDiet.value = Array.isArray(data) ? data : []
  } catch {
    if (id === dietRequestId) dietFailed.value = true
  } finally {
    if (id === dietRequestId) dietLoading.value = false
  }
}
watch(completed, result => {
  if (result?.status === 'SUCCESS' && result.date === todayStr) void loadDiet()
})
watch(trainingEnergy.records, rows => {
  // 同步首页最近训练中的估算状态，避免卡片与列表的热量结果不一致。
  const byId = new Map(rows.map(row => [row.id, row]))
  recent.value = recent.value.map(item => byId.get(item.id) || item)
})

const todayLabel = computed(() => {
  const now = new Date()
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return `${now.getMonth() + 1}月${now.getDate()}日 ${weekdays[now.getDay()]}`
})

function goalLabel(goal) {
  if (goal === 'BULK') return '增肌'
  if (goal === 'CUT') return '减脂'
  return '维持'
}

const activeDays = computed(() => (statsYear.value?.daily || []).filter((d) => d.minutes > 0).length)

const heatmap = computed(() => {
  const daily = statsYear.value?.daily || []
  const byDate = new Map(daily.map((d) => [d.date, d]))
  const end = new Date()
  end.setHours(0, 0, 0, 0)
  const start = new Date(end)
  start.setDate(end.getDate() - 364)
  start.setDate(start.getDate() - start.getDay())

  const weeks = []
  const labels = []
  const cursor = new Date(start)
  let lastMonth = -1
  while (cursor <= end) {
    const week = []
    for (let i = 0; i < 7; i += 1) {
      const date = new Date(cursor)
      const iso = isoDate(date)
      const info = byDate.get(iso)
      const minutes = info?.minutes || 0
      week.push({
        date: iso,
        minutes,
        sessions: info?.sessions || 0,
        level: minutes <= 0 ? 0 : minutes <= 30 ? 1 : minutes <= 60 ? 2 : minutes <= 120 ? 3 : 4,
        future: date.getTime() > end.getTime(),
        today: iso === todayStr
      })
      cursor.setDate(cursor.getDate() + 1)
    }
    weeks.push(week)
    // 用一周中间那天判断属于哪个月，避免月初只有一两天的半周把标签带偏
    const month = new Date(week[3].date + 'T00:00:00').getMonth()
    if (month !== lastMonth) {
      const weekIndex = weeks.length - 1
      if (!labels.length || weekIndex - labels[labels.length - 1].week >= 3) {
        labels.push({ label: (month + 1) + '月', week: weekIndex })
      }
      lastMonth = month
    }
  }
  return { weeks, monthLabels: labels.filter((item) => item.week <= weeks.length - 3) }
})

async function load() {
  loading.value = true
  programFailed.value = false
  try {
    const [statsResult, yearResult, pageResult, programResult] = await Promise.allSettled([
      fetchStats(7),
      fetchStats(365),
      fetchRecords({ page: 1, size: 5 }),
      fetchPrograms()
    ])
    stats.value = statsResult.status === 'fulfilled' ? statsResult.value : null
    statsYear.value = yearResult.status === 'fulfilled' ? yearResult.value : null
    const page = pageResult.status === 'fulfilled' ? pageResult.value : null
    const byId = new Map(trainingEnergy.records.value.map(row => [row.id, row]))
    recent.value = Array.isArray(page?.items) ? page.items.map(row => byId.get(row.id) || row) : []
    programFailed.value = programResult.status !== 'fulfilled'
    const programListSafe = Array.isArray(programResult.value) ? programResult.value : []
    activeProgram.value = programListSafe.find((program) => program.active) || null
    const rejected = [statsResult, yearResult, pageResult, programResult].find(result => result.status === 'rejected')
    if (rejected) showToast(rejected.reason?.message || '部分数据读取失败', 'error')
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    loading.value = false
    // 窄屏优先展示最近的训练日期
    await nextTick()
    const scroll = heatmapScroll.value
    if (scroll) scroll.scrollLeft = scroll.scrollWidth
  }
}

function onSaved() {
  selectedDate.value = ''
  editingRecord.value = null
  load()
  muscleRefresh.value++
  void trainingEnergy.refresh()
}

function openForDate(date) {
  editingRecord.value = null
  selectedDate.value = date
  dialogOpen.value = true
}

function openNew() {
  editingRecord.value = null
  selectedDate.value = ''
  dialogOpen.value = true
}

function openEdit(record) {
  editingRecord.value = record
  selectedDate.value = ''
  dialogOpen.value = true
}

onMounted(() => {
  void load()
  void loadDiet()
  void resumeRecognition()
})
</script>

<template>
  <div class="dashboard">
    <header class="page-head dashboard-head">
      <div class="page-head-text">
        <h1 class="page-title">训练概览</h1>
        <p class="page-sub"><AppIcon name="calendar" :size="16" /> {{ todayLabel }}</p>
      </div>
      <div class="dashboard-actions">
        <button class="btn btn-ghost" type="button" @click="openNew"><AppIcon name="plus" :size="18" /> 快速记录</button>
        <router-link class="btn" :to="{name:'records',query:{mode:'training'}}"><AppIcon name="workout" :size="19" /> {{ canResume ? '继续训练' : '开始训练' }}</router-link>
      </div>
    </header>
    <div class="today-layout">
      <DashboardHero :program="activeProgram" :goal="goalLabel(activeProgram?.goal)" :loading="loading" :failed="programFailed" />
      <TrainingWeek :today="todayStr" :daily="statsYear?.daily" :loading="loading" @record="openForDate" />
    </div>

    <DailyNutritionSummary :date="todayStr" :date-label="todayLabel" :diet="todayNutrition" :diet-record-count="todayDiet.length"
                           :diet-loading="dietLoading" :diet-failed="dietFailed" :training="trainingEnergy.summary.value"
                           :training-loading="trainingEnergy.loading.value" :training-failed="trainingEnergy.failed.value"
                           :protein-target="recommendedProtein" :goal-label="goalLabel(activeProgram?.goal)" :target-loading="loading"
                           :target-failed="programFailed" :energy-reference="dailyCalories" show-diet-link />

    <section class="training-overview" aria-labelledby="training-title">
      <h2 class="training-heading" id="training-title">训练回顾</h2>
      <div class="week-summary">
        <TrainingMetrics :stats="stats" :loading="loading" weekly />
      </div>
    </section>

    <MuscleHeatmap :end="todayStr" :refresh-key="muscleRefresh" />

    <TrainingInsights :stats="stats" :loading="loading" overview @record="openNew" />

    <section class="panel heatmap-panel">
      <header class="panel-head heatmap-head">
        <div>
          <h2 class="panel-title">训练打卡</h2>
          <p class="panel-sub">过去一年 · 点击日期可补记训练</p>
        </div>
        <div class="heatmap-actions">
          <div class="heatmap-summary">
            <b>{{ activeDays }}</b>
            <span>天有训练</span>
          </div>
          <div class="legend" aria-label="颜色越深训练时间越长">
            <span>少</span>
            <i class="cell-l0"></i><i class="cell-l1"></i><i class="cell-l2"></i><i class="cell-l3"></i><i class="cell-l4"></i>
            <span>多</span>
          </div>
        </div>
      </header>
      <div class="panel-body">
        <div v-if="loading" class="skeleton" style="height: 120px; border-radius: 8px"></div>
        <div v-else ref="heatmapScroll" class="heatmap-scroll">
          <div class="heatmap">
            <div class="heatmap-weekdays" aria-hidden="true">
              <span></span><span>一</span><span></span><span>三</span><span></span><span>五</span><span></span>
            </div>
            <div class="heatmap-main">
              <div class="heatmap-months" aria-hidden="true">
                <span v-for="item in heatmap.monthLabels" :key="item.week" class="heatmap-month"
                      :style="{ left: `calc(${item.week} * (var(--cell-size) + var(--cell-gap)))` }">{{ item.label }}</span>
              </div>
              <div class="heatmap-weeks">
                <div v-for="(week, wi) in heatmap.weeks" :key="wi" class="heatmap-week">
                  <button v-for="day in week" :key="day.date" type="button"
                          class="heatmap-cell"
                          :class="[{ future: day.future, today: day.today }, 'cell-l' + day.level]"
                          :disabled="day.future"
                          :title="day.future ? '' : day.date + ' · ' + day.sessions + ' 次训练 · ' + day.minutes + ' 分钟'"
                          :aria-label="day.date + '，' + day.sessions + ' 次训练，' + day.minutes + ' 分钟'"
                          @click="openForDate(day.date)"></button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section class="panel">
      <header class="panel-head">
        <div>
          <h2 class="panel-title">最近训练</h2>
          <p class="panel-sub">最新 5 条记录</p>
        </div>
        <router-link class="text-link" to="/records">查看全部</router-link>
      </header>
        <div class="panel-body">
          <div v-if="loading" class="skeleton-stack">
            <div v-for="i in 3" :key="i" class="skeleton" style="height: 40px; width: 100%"></div>
          </div>
          <div v-else-if="!recent.length" class="empty">
          <div class="empty-icon" aria-hidden="true"><AppIcon name="dumbbell" :size="22" /></div>
          <h3>还没有训练记录</h3>
          <p>记录训练项目、组数和用时，方便下次对照。</p>
          <button class="btn btn-sm" type="button" @click="openNew">记录第一笔</button>
        </div>
        <div v-else class="recent-list">
          <button v-for="item in recent" :key="item.id" class="recent-item" type="button" @click="openEdit(item)">
            <div class="recent-date">
              {{ monthDay(item.trainingDate) }}
              <b>{{ weekdayOf(item.trainingDate).replace('周', '') }}</b>
            </div>
            <span class="badge sport-tag" :class="{ cardio: isCardio(item.type) }">
              <AppIcon :name="isCardio(item.type) ? 'route' : 'dumbbell'" :size="16" />
              {{ typeLabel(item.type) }}
            </span>
            <div class="recent-main">
              <div class="recent-title">{{ item.title }}</div>
              <div class="recent-meta">
                <template v-if="formatLoad(item)">{{ formatLoad(item) }} · </template>
                <template v-if="caloriePending(item)">热量估算中 · </template>
                <template v-else-if="item.calories != null">{{ item.calories }} 千卡 · </template>
                RPE {{ item.intensity || '—' }}
              </div>
            </div>
            <span class="recent-dur">{{ item.durationMinutes }} 分钟</span>
            <span class="recent-arrow" aria-hidden="true"><AppIcon name="chevron-right" :size="16" /></span>
          </button>
        </div>
      </div>
    </section>

    <RecordDialog v-model:open="dialogOpen" :record="editingRecord" :preset-date="selectedDate" @saved="onSaved" />
  </div>
</template>

<style scoped>
.dashboard {container-type:inline-size}
.dashboard-head {align-items:center; margin-bottom:22px}
.page-head-text,.dashboard-actions,.dashboard-head .page-sub {display:flex;align-items:center;gap:10px}
.page-head-text {gap:18px}
.dashboard-head .page-sub {margin:0; color:var(--text-3); gap:6px; font-size:13px}
.today-layout {display:grid;grid-template-columns:minmax(0,1.48fr) minmax(330px,1fr);gap:20px;margin-bottom:26px}
.dashboard :deep(.nutrition-heading>span) {display:none}
.training-heading {font-size:18px;line-height:1.4;margin:0 0 14px}
.training-overview {container: review / inline-size; margin-bottom:22px}
.week-summary {background:var(--surface);border:1px solid var(--border);border-radius:18px;padding:6px;box-shadow:var(--shadow-card)}
.week-summary :deep(.metric-panel){display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:0;margin:0}
.week-summary :deep(.metric){padding:14px clamp(14px,2cqw,30px);border:0;border-radius:12px;box-shadow:none;background:none;min-height:0;backdrop-filter:none}
.week-summary :deep(.metric+.metric::before){content:"";position:absolute;left:0;top:16%;height:68%;width:1px;background:var(--border)}
.week-summary :deep(.metric-top){align-items:center;justify-content:flex-start;gap:8px}
.week-summary :deep(.metric-label){padding:0;color:var(--text-2);font-size:14px}
.week-summary :deep(.metric-symbol){position:absolute;top:17px;right:9%;width:42px;height:42px;background: url('../assets/fitness-icons.webp') no-repeat 0 0 / 200% 200%;border-radius:0}
.week-summary :deep(.metric:nth-child(2) .metric-symbol){background-position:100% 0}
.week-summary :deep(.metric:nth-child(3) .metric-symbol){background-position:0 100%}
.week-summary :deep(.metric:nth-child(4) .metric-symbol){background-position:100% 100%}
.week-summary :deep(.metric-symbol svg){display:none}
.week-summary :deep(.metric-value){font-size:30px;color:var(--text-1);margin:8px 0 3px;line-height:1.25;animation:none;font-variant-numeric:tabular-nums}
.week-summary :deep(.metric-value small){margin-left:6px;font-size:13px}
.week-summary :deep(.metric-foot){border:0;padding:0;color:var(--text-3);font-size:12px;line-height:20px}
.week-summary :deep(.metric-link:is(:hover,:focus-visible)){background-color:var(--action-soft)}
.week-summary :deep(.metric-link:hover .metric-foot){color:var(--action)}
@media(prefers-reduced-motion:no-preference){
  .today-layout,.dashboard :deep(.nutrition-section),.training-overview {animation:dashboard-rise .4s backwards}
  .dashboard :deep(.nutrition-section){animation-delay:60ms}
  .training-overview{animation-delay:110ms}
}
@container (max-width:795px){
  .today-layout{gap:14px}
  .week-summary :deep(.metric-panel){grid-template-columns:repeat(2,minmax(0,1fr));row-gap:8px}
  .week-summary :deep(.metric:nth-child(3)::before){display:none}
}
@container (max-width:715px){
  .today-layout{grid-template-columns:1fr;margin-bottom:20px}
  .today-layout :deep(.plan-hero){min-height:196px}
}
@container (max-width:620px){
  .dashboard-head{align-items:stretch;flex-direction:column;gap:14px;margin-bottom:16px}
  .page-head-text{justify-content:space-between;gap:5px}
  .dashboard-actions{display:grid;grid-template-columns:1fr 1fr}
}
@container review (max-width:460px){
  .week-summary :deep(.metric){padding:10px}
  .week-summary :deep(.metric-symbol){width:28px;height:28px;top:10px;right:6%}
  .week-summary :deep(.metric-label){font-size:12px}
  .week-summary :deep(.metric-foot){font-size:11px;gap:2px}
  .week-summary :deep(.metric-value){font-size:25px}
}
</style>
