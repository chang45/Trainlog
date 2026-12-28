<script setup>
import { computed, inject, nextTick, onMounted, ref } from 'vue'
import { fetchRecords, fetchStats } from '../api/training'
import { fetchPrograms } from '../api/plan'
import { fetchDietRecords } from '../api/diet'
import AppIcon from '../components/AppIcon.vue'
import DashboardHero from '../components/DashboardHero.vue'
import TrainingMetrics from '../components/TrainingMetrics.vue'
import RecordDialog from '../components/RecordDialog.vue'
import { formatLoad, monthDay, weekdayOf } from '../utils/format'
import { typeLabel, isCardio } from '../utils/trainingTypes'
import TrainingInsights from '../components/TrainingInsights.vue'
import { showToast } from '../utils/toast'

const currentUser = inject('currentUser', null)

const stats = ref(null)
const heatmapScroll = ref(null)
const statsYear = ref(null)
const recent = ref([])
const activeProgram = ref(null)
const todayDiet = ref([])
const loading = ref(true)
const dialogOpen = ref(false)
const selectedDate = ref('')
const editingRecord = ref(null)

const recommendedProtein = computed(() => {
  const user = currentUser?.value
  if (!user) return null
  const goal = activeProgram.value?.goal || 'MAINTAIN'
  if (goal === 'BULK') return user.proteinBulk ? Number(user.proteinBulk) : null
  if (goal === 'CUT') return user.proteinCut ? Number(user.proteinCut) : null
  return user.proteinNormal ? Number(user.proteinNormal) : null
})

const todayProtein = computed(() =>
  todayDiet.value.reduce((sum, item) => sum + (Number(item.protein) || 0), 0)
)

const dailyCalories = computed(() => {
  const value = currentUser?.value?.dailyCalories
  return value ? Number(value) : null
})

const totalCalories = computed(() => {
  if (dailyCalories.value == null) return null
  return dailyCalories.value + todayRecord.value.calories
})

const proteinPercent = computed(() => {
  if (!recommendedProtein.value) return 0
  return Math.min(100, Math.round((todayProtein.value / recommendedProtein.value) * 100))
})

function isoDate(date) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return date.getFullYear() + '-' + month + '-' + day
}

const todayStr = isoDate(new Date())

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

const todayRecord = computed(() => {
  const today = statsYear.value?.daily?.find((d) => d.date === todayStr)
  return {
    sessions: today?.sessions || 0,
    minutes: today?.minutes || 0,
    calories: today?.calories || 0
  }
})

async function load() {
  loading.value = true
  try {
    const [statsData, yearData, page, programList, dietList] = await Promise.all([
      fetchStats(7),
      fetchStats(365),
      fetchRecords({ page: 1, size: 5 }),
      fetchPrograms(),
      fetchDietRecords(todayStr)
    ])
    stats.value = statsData
    statsYear.value = yearData
    recent.value = Array.isArray(page?.items) ? page.items : []
    const programListSafe = Array.isArray(programList) ? programList : []
    activeProgram.value = programListSafe.find((program) => program.active) || null
    todayDiet.value = Array.isArray(dietList) ? dietList : []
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

onMounted(load)
</script>

<template>
  <div class="dashboard">
    <DashboardHero :date="todayLabel" :program="activeProgram" :goal="goalLabel(activeProgram?.goal)"
                   :loading="loading" @record="openNew" />

    <div class="overview-grid">
      <TrainingMetrics :stats="stats" :loading="loading" weekly />

      <section class="panel overview-today">
        <header class="panel-head">
          <h2 class="panel-title">今日训练</h2>
          <span v-if="todayRecord.sessions" class="checkin-pill">
            <AppIcon name="check" :size="14" />已打卡
          </span>
          <button v-else-if="!loading" class="text-button" type="button" @click="openForDate(todayStr)">
            今日打卡
          </button>
        </header>
        <div v-if="loading" class="panel-body"><div class="skeleton" style="height: 130px"></div></div>
        <div v-else class="panel-body">
          <div class="today-stats">
            <div><span>次数</span><b>{{ todayRecord.sessions }}</b> 次</div>
            <div><span>时长</span><b>{{ todayRecord.minutes }}</b> 分钟</div>
            <div><span>消耗</span><b>{{ todayRecord.calories }}</b> 千卡</div>
          </div>
          <div class="today-status">
            <span class="today-status-icon"><AppIcon :name="todayRecord.sessions ? 'check' : 'dumbbell'" :size="18" /></span>
            <div>
              <strong>{{ todayRecord.sessions ? '今天已完成训练' : '从今天的第一笔开始' }}</strong>
              <span>{{ todayRecord.sessions ? '训练已记录，保持自己的节奏。' : '记录一次训练，点亮今天的打卡。' }}</span>
            </div>
            <router-link v-if="todayRecord.sessions" to="/records" class="today-status-action" aria-label="查看训练记录">
              <AppIcon name="arrow-right" :size="18" />
            </router-link>
            <button v-else class="today-status-action" type="button" aria-label="记录今日训练" @click="openForDate(todayStr)">
              <AppIcon name="plus" :size="18" />
            </button>
          </div>
          <p v-if="dailyCalories" class="today-energy">
            基础消耗 {{ dailyCalories }} 千卡 · 今日总消耗 {{ totalCalories }} 千卡
          </p>
          <router-link class="today-protein" to="/diet">
            <span class="progress-label">
              <span>蛋白质摄入</span>
              <b>{{ todayProtein.toFixed(0) }}<template v-if="recommendedProtein"> / {{ recommendedProtein }}</template> g</b>
              <AppIcon name="chevron-right" :size="15" />
            </span>
            <div v-if="recommendedProtein" class="progress-track">
              <div class="progress-fill" :style="{ transform: `scaleX(${proteinPercent / 100})` }"></div>
            </div>
          </router-link>
        </div>
      </section>
    </div>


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
                <template v-if="item.calories">{{ item.calories }} 千卡 · </template>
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
