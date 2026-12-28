<script setup>
import { computed, onMounted, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { fetchAchievements } from '../api/achievement'
import { showToast } from '../utils/toast'

const items = ref([])
const loading = ref(true)
const error = ref('')
const activeFilter = ref('all')
const unlockedCount = computed(() => items.value.filter((item) => item.unlocked).length)
const lockedCount = computed(() => items.value.length - unlockedCount.value)
const completionPercent = computed(() => items.value.length
  ? Math.round((unlockedCount.value / items.value.length) * 100)
  : 0)
const filters = computed(() => [
  { key: 'all', label: '全部', count: items.value.length },
  { key: 'unlocked', label: '已解锁', count: unlockedCount.value },
  { key: 'locked', label: '待解锁', count: lockedCount.value }
])
const visibleItems = computed(() => items.value.filter((item) => {
  if (activeFilter.value === 'unlocked') return item.unlocked
  if (activeFilter.value === 'locked') return !item.unlocked
  return true
}))

const categories = [
  { key: 'sessions', title: '训练次数', icon: 'dumbbell' },
  { key: 'streak', title: '连续打卡', icon: 'flame' },
  { key: 'duration', title: '训练时长', icon: 'clock' },
  { key: 'types', title: '训练类型', icon: 'target' }
]
function categoryFor(code) {
  if (code?.includes('STREAK')) return 'streak'
  if (code?.includes('MINUTES') || code === 'LONG_SESSION') return 'duration'
  if (code === 'TYPE_MASTER') return 'types'
  return 'sessions'
}
function unitFor(item) {
  const category = categoryFor(item.code)
  return { sessions: '次', streak: '天', duration: '分钟', types: '种' }[category]
}
function progressOf(item) {
  return Math.min(Math.max(0, Number(item.progress) || 0), Math.max(0, Number(item.target) || 0))
}
const groups = computed(() => categories.map(category => ({
  ...category,
  items: visibleItems.value.filter(item => categoryFor(item.code) === category.key)
})).filter(group => group.items.length))
const nextAchievement = computed(() => [...items.value]
  .filter(item => !item.unlocked && Number(item.target) > 0)
  .sort((a, b) => Number(b.progress) / Number(b.target) - Number(a.progress) / Number(a.target))[0])

function percent(item) {
  const target = Number(item.target) || 0
  const progress = Number(item.progress) || 0
  return target > 0 ? Math.min(100, Math.max(0, Math.round((progress / target) * 100))) : 0
}

function iconFor(code) {
  if (code?.includes('STREAK')) return 'flame'
  if (code?.includes('MINUTES') || code === 'LONG_SESSION') return 'clock'
  if (code === 'TYPE_MASTER') return 'dumbbell'
  return 'trophy'
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await fetchAchievements()
    items.value = Array.isArray(data) ? data : []
  } catch (e) {
    error.value = e.message || '加载成就失败'
    showToast(error.value, 'error')
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<template>
  <section class="achievements">
    <header class="page-head">
      <div class="page-head-text">
        <h1 class="page-title">训练成就</h1>
        <p class="page-sub">记录你的坚持，见证每一步进步。</p>
      </div>
      <router-link class="btn btn-ghost" to="/records"><AppIcon name="plus" :size="16" />记录训练</router-link>
    </header>

    <div v-if="loading" class="achievement-loading" aria-label="正在加载成就" role="status">
      <div class="skeleton achievement-summary-placeholder"></div>
      <div class="achievement-grid">
        <div v-for="i in 6" :key="i" class="skeleton achievement-placeholder"></div>
      </div>
    </div>
    <div v-else-if="error" class="achievement-state" role="alert">
      <AppIcon name="info" :size="28" /><h2>暂时无法加载成就</h2>
      <p>{{ error }}</p><button class="btn btn-sm" @click="load">重新加载</button>
    </div>
    <template v-else>
      <div class="achievement-summary">
        <div class="achievement-total">
          <div class="total-caption"><AppIcon name="trophy" :size="21" />我的徽章</div>
          <div class="total-number">{{ unlockedCount }}<span>/ {{ items.length }} 枚</span></div>
          <div class="total-foot"><span>已解锁</span><span>{{ completionPercent }}% 已完成</span></div>
          <div class="total-track" role="progressbar" aria-label="成就解锁进度"
               :aria-valuenow="completionPercent" aria-valuemin="0" aria-valuemax="100">
            <span :style="{ width: completionPercent + '%' }"></span>
          </div>
        </div>
        <div class="achievement-next">
          <template v-if="nextAchievement">
            <div class="next-label"><AppIcon name="target" :size="16" />最接近完成</div>
            <h2>{{ nextAchievement.title }}</h2>
            <p>{{ nextAchievement.description }}</p>
            <div class="next-bottom">
              <span>还差 <b>{{ Number(nextAchievement.target) - progressOf(nextAchievement) }}</b> {{ unitFor(nextAchievement) }}</span>
              <button type="button" class="text-link" @click="activeFilter = 'locked'">
                查看待解锁<AppIcon name="arrow-right" :size="16" />
              </button>
            </div>
          </template>
          <template v-else>
            <div class="next-label"><AppIcon name="check-circle" :size="16" />{{ items.length ? '全部达成' : '从这里开始' }}</div>
            <h2>{{ items.length ? '每一枚徽章，都是坚持的证明。' : '你的成就记录即将开始' }}</h2>
            <p>{{ items.length ? '已解锁当前所有成就，继续记录你的训练。' : '暂无成就数据，稍后再来看看。' }}</p>
          </template>
        </div>
      </div>

      <div class="achievement-toolbar">
        <h2>成就徽章</h2>
        <div class="achievement-filters" role="group" aria-label="筛选成就">
          <button v-for="filter in filters" :key="filter.key" type="button"
                  :class="{ active: activeFilter === filter.key }" :aria-pressed="activeFilter === filter.key"
                  @click="activeFilter = filter.key">
            {{ filter.label }}<span>{{ filter.count }}</span>
          </button>
        </div>
      </div>

      <div v-if="!visibleItems.length" class="achievement-state">
        <AppIcon :name="activeFilter === 'unlocked' ? 'trophy' : 'check-circle'" :size="28" />
        <h2>{{ activeFilter === 'unlocked' ? '第一枚徽章，等你解锁' : items.length ? '所有成就都已解锁' : '暂无成就数据' }}</h2>
        <p>{{ activeFilter === 'unlocked' ? '完成一次训练并记录下来，开始积累你的成就。' : '保持自己的训练节奏，继续记录进步。' }}</p>
        <router-link v-if="activeFilter === 'unlocked'" to="/records" class="btn btn-sm">记录训练</router-link>
      </div>
      <section v-for="group in groups" :key="group.key" class="achievement-group" :aria-label="group.title">
        <header class="group-heading"><AppIcon :name="group.icon" :size="17" /><h3>{{ group.title }}</h3><span>{{ group.items.length }} 枚</span></header>
        <div class="achievement-grid">
          <article v-for="item in group.items" :key="item.code" class="achievement-card" :class="{ 'is-unlocked': item.unlocked }">
            <div class="achievement-icon" aria-hidden="true"><AppIcon :name="iconFor(item.code)" :size="26" /></div>
            <div class="achievement-content">
              <div class="achievement-card-heading">
                <h4>{{ item.title }}</h4>
                <span class="achievement-status"><AppIcon :name="item.unlocked ? 'check-circle' : 'lock'" :size="13" />{{ item.unlocked ? '已解锁' : '待解锁' }}</span>
              </div>
              <p>{{ item.description }}</p>
              <div v-if="item.unlocked" class="achievement-earned"><AppIcon name="check" :size="14" />已达成 {{ item.target }} {{ unitFor(item) }}</div>
              <div v-else class="achievement-progress">
                <div class="achievement-track" role="progressbar" :aria-label="item.title + '完成进度'" :aria-valuenow="percent(item)" aria-valuemin="0" aria-valuemax="100">
                  <span :style="{ width: percent(item) + '%' }"></span>
                </div>
                <span class="achievement-progress-value"><b>{{ progressOf(item) }}</b> / {{ item.target }} {{ unitFor(item) }}</span>
              </div>
            </div>
          </article>
        </div>
      </section>
    </template>
  </section>
</template>

<style scoped>
.achievements { display: flex; flex-direction: column; gap: 24px; max-width: 1100px; margin: 0 auto; }
.achievements .page-head { margin-bottom: 0; align-items: center; }
.achievement-summary { display: grid; grid-template-columns: minmax(240px, .85fr) minmax(0, 1.5fr); border: 1px solid var(--border); border-radius: 18px; overflow: hidden; background: white; }
.achievement-total { padding: 24px 28px; background: #18243a; color: white; }
.total-caption { display: flex; align-items: center; gap: 10px; font-size: 13px; color: #d3def1; }
.total-caption svg { color: #e6bb70; }
.total-number { font-size: 44px; font-weight: 700; line-height: 56px; font-variant-numeric: tabular-nums; margin: 8px 0; }
.total-number span { font-size: 14px; color: #b6c5dd; font-weight: 400; margin-left: 10px; }
.total-foot { display: flex; justify-content: space-between; font-size: 12px; color: #c0cee3; }
.total-track { height: 4px; background: #ffffff20; margin-top: 9px; border-radius: 4px; overflow: hidden; }
.total-track span { display: block; height: 100%; background: #82aaff; }
.achievement-next { display: flex; flex-direction: column; padding: 26px 32px; min-width: 0; }
.next-label { display: flex; align-items: center; gap: 7px; color: var(--text-3); font-size: 12px; }
.achievement-next h2 { font-size: 22px; line-height: 30px; font-weight: 650; margin: 10px 0 5px; }
.achievement-next p { font-size: 13px; color: var(--text-3); }
.next-bottom { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px; padding-top: 20px; margin-top: auto; font-size: 13px; color: var(--text-2); }
.next-bottom b { color: var(--text-1); }
.next-bottom button { border: 0; background: none; padding: 0; font-size: 13px; }
.achievement-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.achievement-toolbar h2 { font-size: 18px; font-weight: 650; }
.achievement-filters { display: flex; gap: 4px; padding: 4px; background: var(--g-150); border-radius: 10px; }
.achievement-filters button { display: flex; align-items: center; gap: 7px; padding: 7px 12px; border: 0; border-radius: 7px; color: var(--text-2); background: transparent; font-size: 13px; }
.achievement-filters button:hover { background: #ffffff80; }
.achievement-filters button.active { color: white; background: #18243a; }
.achievement-filters button span { opacity: .75; font-size: 12px; font-variant-numeric: tabular-nums; }
.group-heading { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; color: var(--text-3); }
.group-heading h3 { font-size: 14px; font-weight: 600; color: var(--text-2); }
.group-heading > span { font-size: 12px; margin-left: 2px; }
.group-heading::after { content: ""; height: 1px; background: var(--border); flex: 1; margin-left: 4px; }
.achievement-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.achievement-card { display: flex; align-items: center; gap: 18px; padding: 20px; background: #fff; border: 1px solid var(--border); border-radius: 14px; min-width: 0; }
.achievement-icon { flex: none; display: grid; place-items: center; width: 58px; height: 58px; border: 1px solid var(--g-200); border-radius: 50%; background: var(--g-100); color: #8793a8; }
.is-unlocked .achievement-icon { background: #fff7e8; color: #a97119; border-color: #eddbb7; box-shadow: inset 0 0 0 4px #fff; }
.achievement-content { flex: 1; min-width: 0; }
.achievement-card-heading { display: flex; justify-content: space-between; align-items: center; gap: 8px; flex-wrap: wrap; }
.achievement-card h4 { font-size: 16px; line-height: 23px; font-weight: 600; }
.achievement-status { display: inline-flex; gap: 4px; align-items: center; font-size: 11px; white-space: nowrap; color: var(--text-3); }
.is-unlocked .achievement-status { color: var(--success); }
.achievement-content > p { margin: 5px 0 14px; font-size: 12px; line-height: 18px; color: var(--text-3); }
.achievement-progress { display: flex; align-items: center; gap: 12px; min-height: 18px; }
.achievement-track { height: 4px; flex: 1; overflow: hidden; background: var(--g-150); border-radius: 4px; }
.achievement-track span { display: block; height: 100%; background: var(--action); border-radius: inherit; transition: width .2s; }
.achievement-progress-value { font-size: 11px; color: var(--text-3); white-space: nowrap; font-variant-numeric: tabular-nums; }
.achievement-progress-value b { font-weight: 600; color: var(--text-2); }
.achievement-earned { display: flex; gap: 5px; align-items: center; color: var(--success); font-size: 12px; line-height: 18px; }
.achievement-state { display: flex; align-items: center; flex-direction: column; gap: 12px; padding: 40px 20px; background: white; border: 1px solid var(--border); border-radius: 16px; color: var(--text-3); text-align: center; }
.achievement-state h2 { font-size: 17px; color: var(--text-1); }
.achievement-state p { font-size: 13px; }
.achievement-loading { display: grid; gap: 24px; }
.achievement-summary-placeholder { height: 200px; border-radius: 16px; }
.achievement-placeholder { height: 132px; border-radius: 14px; }
@media (max-width: 1100px) and (min-width: 961px) {
  .achievement-card { gap: 12px; padding: 16px; }
  .achievement-icon { width: 46px; height: 46px; }
}
@media (max-width: 640px) {
  .achievements { gap: 20px; }
  .achievements .page-head { align-items: flex-start; }
  .achievement-summary { grid-template-columns: 1fr; }
  .achievement-total { padding: 20px; }
  .total-number { font-size: 36px; line-height: 42px; }
  .achievement-next { padding: 20px; }
  .achievement-next h2 { font-size: 20px; }
  .achievement-grid { grid-template-columns: 1fr; }
  .achievement-filters { width: 100%; }
  .achievement-filters button { justify-content: center; flex: 1; padding-inline: 8px; }
  .achievement-card { gap: 14px; padding: 16px; }
  .achievement-icon { width: 48px; height: 48px; }
}
@media (prefers-reduced-motion: reduce) {
  .achievement-track span { transition: none; }
}
</style>
