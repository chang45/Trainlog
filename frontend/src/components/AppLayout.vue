<script setup>
import { computed, onBeforeUnmount, onMounted, provide, ref, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from './AppIcon.vue'
import { showToast } from '../utils/toast'
import TrainLogo from './TrainLogo.vue'
import ProfileDialog from './ProfileDialog.vue'
import AchievementUnlock from './AchievementUnlock.vue'
import { prepareAchievements, resetAchievementNotifications } from '../stores/achievements'
import { fetchMe, logout } from '../api/auth'
import { clearToken, getUser, saveUser, TOKEN_KEY } from '../api/http'
import { useAssistant } from '../stores/assistant'

const router = useRouter()
const route = useRoute()
const user = ref(getUser())
const sessionToken = localStorage.getItem(TOKEN_KEY)
const profileOpen = ref(false)
const sidebarNav = ref(null)
const mobileNav = ref(null)
const SIDEBAR_KEY = 'trainlog.sidebarCollapsed'
const collapsed = ref(localStorage.getItem(SIDEBAR_KEY) === 'true')
const toggleLabel = computed(() => collapsed.value ? '展开侧边栏' : '收起侧边栏')

function toggleSidebar() {
  collapsed.value = !collapsed.value
  localStorage.setItem(SIDEBAR_KEY, String(collapsed.value))
}

const NAV_TRAIN = [
  { to: '/', icon: 'grid', label: '训练概览', short: '概览' },
  { to: '/plan', icon: 'calendar', label: '训练计划', short: '计划' },
  { to: '/records', icon: 'list', label: '训练记录', short: '记录' },
  { to: '/exercises', icon: 'dumbbell', label: '动作库', short: '动作' },
]

const NAV_HEALTH = [
  { to: '/diet', icon: 'bowl', label: '每日饮食', short: '饮食' },
  { to: '/stats', icon: 'chart', label: '数据统计', short: '统计' },
  { to: '/achievements', icon: 'flame', label: '成就', short: '成就' }
]

const NAV_SOCIAL = [
  { to: '/friends', icon: 'users', label: '好友' },
  { to: '/assistant', icon: 'sparkles', label: 'AI 助手', short: '助手' }
]
const NAV_COACH = [
  { to: '/coach', icon: 'users', label: '教练工作台', short: '教练', coachOnly: true },
  { to: '/coach/invitations', icon: 'calendar', label: '教练邀请', short: '邀请' }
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
  for (const container of [sidebarNav.value, mobileNav.value]) {
    if (!container?.clientWidth || !container?.clientHeight) continue
    const active = container.querySelector('.is-active')
    if (!active) continue
    const frame = container.getBoundingClientRect()
    const item = active.getBoundingClientRect()
    if (item.top < frame.top) container.scrollTop -= frame.top - item.top
    if (item.bottom > frame.bottom) container.scrollTop += item.bottom - frame.bottom
    if (item.left < frame.left) container.scrollLeft -= frame.left - item.left
    if (item.right > frame.right) container.scrollLeft += item.right - frame.right
  }
}

watch([() => route.path, () => user.value?.role, collapsed], revealActiveNav, { flush: 'post' })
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
  try {
    const me = await fetchMe()
    if (localStorage.getItem(TOKEN_KEY) !== sessionToken) return
    user.value = me
    saveUser(me)
    void prepareAchievements()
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
  useAssistant()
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
            </router-link>
          </div>
        </div>
      </nav>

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
        <button class="icon-btn mobile-logout" type="button" title="退出登录" aria-label="退出登录" @click="onLogout">
          <AppIcon name="logout" :size="19" />
        </button>
        <button class="avatar avatar-btn" type="button" title="个人资料" @click="profileOpen = true">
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

      <nav ref="mobileNav" class="tabbar" aria-label="底部导航">
        <router-link
          v-for="item in NAV_ALL"
          :key="item.to"
          :to="item.to"
          class="tab-item"
          :class="{ 'is-active': isActive(item) }"
          :aria-current="isActive(item) ? 'page' : undefined"
        >
          <AppIcon :name="item.icon" :size="20" />
          <span>{{ item.short || item.label }}</span>
        </router-link>
      </nav>
    </div>
    <ProfileDialog v-model:open="profileOpen" :user="user" @saved="onProfileSaved" @password-changed="onPasswordChanged" />
    <AchievementUnlock />
  </div>
</template>
