<script setup>
import { computed, onBeforeUnmount, onMounted, provide, ref, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from './AppIcon.vue'
import MobileNavigation from './MobileNavigation.vue'
import SelectionGlider from './SelectionGlider.vue'
import { createWorkoutNavigation, workoutNavigationKey } from '../stores/workoutNavigation'
import { showToast } from '../utils/toast'
import TrainLogo from './TrainLogo.vue'
import ProfileDialog from './ProfileDialog.vue'
import AchievementUnlock from './AchievementUnlock.vue'
import { prepareAchievements, resetAchievementNotifications } from '../stores/achievements'
import { fetchMe, logout } from '../api/auth'
import { clearToken, getUser, saveUser, TOKEN_KEY } from '../api/http'
import { syncNotifications, fetchUnreadNotifications } from '../api/workouts'
import { useAssistant } from '../stores/assistant'

const router = useRouter()
const route = useRoute()
const user = ref(getUser())
const sessionToken = localStorage.getItem(TOKEN_KEY)
const profileOpen = ref(false)
const sidebarNav = ref(null)
const workout = createWorkoutNavigation(user.value, () => showToast('休息时间结束，可以开始下一组'))
provide(workoutNavigationKey, workout)
const { canResume, remaining, restText } = workout
// Dashboard and history already have a primary training button.
const showShortcut = computed(() => !['/', '/records'].includes(route.path) ||
  (remaining.value > 0 && route.query.mode !== 'training'))
const trainingLabel = computed(() => canResume.value ? '继续训练' : '开始训练')
const trainingLink = computed(() => ({
  name: 'records',
  query: { ...(route.path === '/records' ? route.query : {}), mode: 'training' }
}))
const SIDEBAR_KEY = 'trainlog.sidebarCollapsed'
const collapsed = ref(localStorage.getItem(SIDEBAR_KEY) === 'true')
const unreadNotices = ref(0)
const { sending: assistantSending, recoverBackground } = useAssistant()
let noticeTimer
let syncingNotices = false
async function refreshUnread() {
  try { unreadNotices.value = await fetchUnreadNotifications() || 0 } catch {}
}
async function refreshNotices() {
  if (syncingNotices || document.hidden || !user.value) return
  syncingNotices = true
  try { await syncNotifications(); await refreshUnread() } catch {}
  finally { syncingNotices = false }
}
const toggleLabel = computed(() => collapsed.value ? '展开侧边栏' : '收起侧边栏')

function toggleSidebar() {
  collapsed.value = !collapsed.value
  localStorage.setItem(SIDEBAR_KEY, String(collapsed.value))
}

const NAV_TRAIN = [
  { to: '/', icon: 'home', label: '训练概览', short: '概览' },
  { to: '/plan', icon: 'plan', label: '训练计划', short: '计划' },
  { to: '/records', icon: 'history', label: '训练记录', short: '记录' },
  { to: '/training-3d', icon: 'cube', label: '3D 训练', short: '3D 训练' },
  { to: '/exercises', icon: 'dumbbell', label: '动作库', short: '动作' },
]

const NAV_HEALTH = [
  { to: '/diet', icon: 'nutrition', label: '每日饮食', short: '饮食' },
  { to: '/stats', icon: 'chart', label: '数据统计', short: '统计' },
  { to: '/workout-insights', icon: 'calendar', label: '训练日历', short: '日历' },
  { to: '/achievements', icon: 'trophy', label: '成就', short: '成就' }
]

const NAV_SOCIAL = [
  { to: '/notifications', icon: 'bell', label: '消息通知', short: '通知' },
  { to: '/friends', icon: 'users', label: '好友' },
  { to: '/assistant', icon: 'sparkles', label: 'AI 助手', short: '助手' }
]
const NAV_COACH = [
  { to: '/coach', icon: 'users', label: '教练工作台', short: '教练', coachOnly: true },
  { to: '/coach/invitations', icon: 'mail', label: '教练邀请', short: '邀请' }
]
const NAV_ADMIN = [{ to: '/admin', icon: 'shield', label: '管理后台', short: '管理' }]

const visibleGroups = computed(() => {
  const groups = [
    { label: '训练', items: NAV_TRAIN },
    { label: '健康与数据', items: NAV_HEALTH },
    { label: '社交与协作', items: [...NAV_COACH.filter(item => !item.coachOnly || user.value?.role === 'COACH'), ...NAV_SOCIAL] }
  ]
  if (user.value?.role === 'ADMIN') groups.push({ label: '管理', items: NAV_ADMIN })
  return groups
})
const NAV_ALL = computed(() => visibleGroups.value.flatMap(group => group.items))
const primaryPaths = ['/', '/plan', '/records', '/diet']
const primaryNav = computed(() => primaryPaths.map(path => NAV_ALL.value.find(item => item.to === path)).filter(Boolean))
const moreGroups = computed(() => {
  const [training, health, ...otherGroups] = visibleGroups.value
  return [{ label: '训练与数据', items: [...training.items, ...health.items] }, ...otherGroups]
    .map(group => ({
      label: group.label,
      items: group.items.filter(item => !primaryPaths.includes(item.to))
        .map(item => ({ ...item, active: isActive(item) }))
    }))
})
const roleLabel = computed(() => ({ ADMIN: '管理员', COACH: '教练', USER: '训练者' }[user.value?.role] || '训练者'))

/** 聊天页属于「好友」这一层，导航要保持高亮 */
const isFriendsActive = computed(
  () => route.path === '/friends' || route.path.startsWith('/chat/')
)

function isActive(item) {
  if (item.to === '/friends') return isFriendsActive.value
  if (item.to === '/admin') return route.path === '/admin' || route.path.startsWith('/admin/')
  if (item.to === '/coach') return route.path === '/coach' || route.path.startsWith('/coach/students/')
  return route.path === item.to
}

// 路由切换时让当前入口始终处于导航的可见区域。
async function revealActiveNav() {
  await nextTick()
  const container = sidebarNav.value
  if (!container?.clientHeight) return
  const active = container.querySelector('.is-active')
  if (!active) return
  const frame = container.getBoundingClientRect()
  const item = active.getBoundingClientRect()
  if (item.top < frame.top) container.scrollTop -= frame.top - item.top
  if (item.bottom > frame.bottom) container.scrollTop += item.bottom - frame.bottom
}

watch([() => route.path, () => user.value?.role, collapsed, showShortcut], revealActiveNav, { flush: 'post' })
onMounted(revealActiveNav)

const initial = computed(() => (user.value?.nickname || user.value?.username || 'T').slice(0, 1))

// 把当前用户和打开资料弹窗的方法提供给子页面
provide('currentUser', user)
provide('openProfile', () => {
  profileOpen.value = true
})

// 其他标签页改密、退出或切换账号后，立即卸载旧账号的页面和聊天连接。
function syncSession(event) {
  if (event.key !== TOKEN_KEY && event.key !== null) return
  const current = localStorage.getItem(TOKEN_KEY)
  if (current !== sessionToken) window.location.replace(current ? '/' : '/login')
}

onMounted(async () => {
  window.addEventListener('storage', syncSession)
  window.addEventListener('trainlog-notifications-updated', refreshUnread)
  window.addEventListener('focus', refreshNotices)
  noticeTimer = window.setInterval(refreshNotices, 120000)
  try {
    const me = await fetchMe()
    if (localStorage.getItem(TOKEN_KEY) !== sessionToken) return
    user.value = me
    saveUser(me)
    void prepareAchievements()
    void refreshNotices()
    void recoverBackground().catch(() => {})
    // 资料不全时自动弹一次，保证训练/热量推算有足够信息
    if (!me.heightCm || !me.weightKg || !me.age || !me.gender) {
      profileOpen.value = true
    }
  } catch (e) {
    // 401 已经由 http 拦截器统一跳转登录页
  }
})

function onProfileSaved(updated) {
  user.value = updated
  saveUser(updated)
}

onBeforeUnmount(() => {
  window.removeEventListener('storage', syncSession)
  resetAchievementNotifications()
  window.removeEventListener('trainlog-notifications-updated', refreshUnread)
  window.removeEventListener('focus', refreshNotices)
  window.clearInterval(noticeTimer)
})

async function onLogout() {
  try {
    await logout()
  } catch (e) {
    // 后端失败也清理本地登录态
  }
  endSession()
}

function onPasswordChanged() {
  profileOpen.value = false
  showToast('密码已修改，请用新密码重新登录')
  endSession()
}

function endSession() {
  if (localStorage.getItem(TOKEN_KEY) !== sessionToken) return
  clearToken()
  useAssistant() // Reset the old account's in-memory subscription, not its server job.
  user.value = null
  router.replace('/login')
}
</script>

<template>
  <div class="app">
    <a class="skip-link" href="#main">跳到主要内容</a>

    <aside class="sidebar" :class="{ 'is-collapsed': collapsed }">
      <div class="sidebar-head">
        <router-link to="/" class="brand" aria-label="TrainLog 首页">
          <TrainLogo :mark-only="collapsed" />
        </router-link>
        <button type="button" class="sidebar-toggle" aria-controls="sidebar-nav"
                :aria-expanded="!collapsed" :aria-label="toggleLabel" :title="toggleLabel"
                @click="toggleSidebar">
          <AppIcon :name="collapsed ? 'panel-right' : 'panel-left'" :size="19" />
        </button>
      </div>

      <nav id="sidebar-nav" ref="sidebarNav" class="nav" aria-label="主导航">
        <SelectionGlider class="nav-highlight" :selection="route.path" />
        <div v-for="group in visibleGroups" :key="group.label" class="nav-group" role="group" :aria-label="group.label">
          <span v-if="!collapsed" class="nav-label" aria-hidden="true">{{ group.label }}</span>
          <div class="nav-items">
            <router-link
              v-for="item in group.items"
              :key="item.to"
              :to="item.to"
              class="nav-item"
              :aria-label="item.label"
              :title="collapsed ? item.label : undefined"
              :class="{ 'is-active': isActive(item) }"
              :aria-current="isActive(item) ? 'page' : undefined"
            >
              <span class="nav-symbol"><AppIcon :name="item.icon" :size="21" /></span>
              <span class="nav-item-label">{{ collapsed ? item.short || item.label : item.label }}</span>
              <span v-if="item.to === '/notifications' && unreadNotices" class="notice-count">{{ unreadNotices > 99 ? '99+' : unreadNotices }}</span>
              <span v-if="item.to === '/assistant' && assistantSending" class="assistant-progress-dot" title="AI 助手正在后台生成" aria-label="正在生成"></span>
            </router-link>
          </div>
        </div>
      </nav>

      <router-link v-if="showShortcut" class="training-shortcut" :class="{ ongoing: canResume }"
                   :to="trainingLink" :aria-label="trainingLabel" :title="collapsed ? trainingLabel : undefined">
        <AppIcon v-if="!collapsed || !remaining" name="workout" :size="23" />
        <span v-if="!collapsed">{{ trainingLabel }}</span>
        <strong v-if="remaining">{{ restText }}</strong>
        <AppIcon v-else-if="!collapsed" name="arrow-right" :size="18" class="shortcut-arrow" />
      </router-link>

      <div class="sidebar-user">
        <button class="sidebar-profile" type="button" title="个人资料" aria-label="个人资料" @click="profileOpen = true">
          <span class="avatar"><img v-if="user?.avatarUrl" :src="user.avatarUrl" alt="" /><template v-else>{{ initial }}</template></span>
          <span v-if="!collapsed" class="user-text">
            <b>{{ user?.nickname || user?.username || '…' }}</b>
            <span>{{ roleLabel }} · @{{ user?.username || '…' }}</span>
          </span>
        </button>
        <button class="icon-btn sidebar-logout danger" type="button" title="退出登录" aria-label="退出登录" @click="onLogout">
          <AppIcon name="logout" :size="18" />
        </button>
      </div>
    </aside>

    <div class="shell">
      <header class="topbar">
        <router-link to="/" class="topbar-brand">
          <TrainLogo />
        </router-link>
        <router-link class="icon-btn mobile-notices" to="/notifications" title="消息通知"
                     :aria-label="unreadNotices ? '消息通知，' + unreadNotices + ' 条未读' : '消息通知'">
          <AppIcon name="bell" :size="21" />
          <i v-if="unreadNotices" class="more-dot"></i>
        </router-link>
        <button class="avatar avatar-btn" type="button" title="个人资料" aria-label="个人资料" @click="profileOpen = true">
          <img v-if="user?.avatarUrl" :src="user.avatarUrl" alt="" /><template v-else>{{ initial }}</template>
        </button>
      </header>

      <main id="main" class="main">
        <div class="main-inner">
          <router-view v-slot="{ Component }">
            <transition name="page" mode="out-in">
              <component :is="Component" />
            </transition>
          </router-view>
        </div>
      </main>

      <MobileNavigation :primary="primaryNav" :groups="moreGroups" :unread="unreadNotices"
                        :sending="assistantSending" :user="user" :role-label="roleLabel"
                        @profile="profileOpen = true" @logout="onLogout" />
    </div>
    <ProfileDialog v-model:open="profileOpen" :user="user" @saved="onProfileSaved" @password-changed="onPasswordChanged" />
    <AchievementUnlock />
  </div>
</template>

<style scoped>
.notice-count{font-size:10px;min-width:18px;padding:2px 4px;border-radius:10px;text-align:center;background:#f23e60;color:white;margin-left:auto;line-height:1.2}
.assistant-progress-dot{display:block;flex-shrink:0;width:8px;height:8px;border-radius:50%;background:var(--action,#16864b);margin-left:auto;box-shadow:0 0 0 3px var(--action-soft,#e4f2e9)}
.is-collapsed .nav-item-label{display:none}
.is-collapsed .nav-item .notice-count{position:absolute;right:0;top:0;min-width:16px;font-size:10px;padding:1px 3px}
.mobile-notices{position:relative;margin-left:auto;width:40px;height:40px;color:var(--text-1)}
.mobile-notices.router-link-active{color:var(--action)}
.more-dot{position:absolute;top:7px;left:calc(50% + 9px);width:7px;height:7px;background:var(--danger);border-radius:50%}
.training-shortcut {
  position: relative;
  flex: none;
  min-height: 46px;
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0 0 12px;
  padding: 0 16px;
  overflow: hidden;
  border-radius: 14px;
  color: white;
  font-size: 15px;
  font-weight: 650;
  text-decoration: none;
  background: linear-gradient(110deg,#376eff,#1e50e4);
  box-shadow: 0 5px 12px #285bf124;
  transition: box-shadow .18s ease, transform .18s ease;
}
.training-shortcut::before {
  content: '';
  position: absolute;
  right: 20%;
  width: 13px;
  height: 100%;
  transform: skew(-24deg);
  background: #ffffff0e;
  box-shadow: 19px 0 #ffffff0e;
}
.training-shortcut.ongoing::before { display: none; }
.training-shortcut > * { position: relative; }
.training-shortcut:hover { box-shadow: 0 6px 17px #285bf144; }
.training-shortcut:active { transform: scale(.98); }
.training-shortcut strong, .shortcut-arrow { margin-left: auto; }
.training-shortcut strong { font-size: 14px; font-variant-numeric: tabular-nums; }
.is-collapsed .training-shortcut { padding: 0; margin-inline: 4px; justify-content: center; }
.is-collapsed .training-shortcut strong { margin: 0; }
.is-collapsed .nav-item .assistant-progress-dot { position: absolute; right: 6px; top: 6px; }
@media (max-height: 770px) {
  .training-shortcut { min-height: 40px; margin-bottom: 8px; }
}
@media (prefers-reduced-motion: reduce) {
  .training-shortcut { transform: none; transition: none; }
}
</style>
