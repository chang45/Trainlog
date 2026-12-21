<script setup>
import { computed, onBeforeUnmount, onMounted, provide, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from './AppIcon.vue'
import TrainLogo from './TrainLogo.vue'
import ProfileDialog from './ProfileDialog.vue'
import AchievementUnlock from './AchievementUnlock.vue'
import { prepareAchievements, resetAchievementNotifications } from '../stores/achievements'
import { fetchMe, logout } from '../api/auth'
import { clearToken, getUser, saveUser } from '../api/http'

const router = useRouter()
const route = useRoute()
const user = ref(getUser())
const profileOpen = ref(false)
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
  { to: '/coach', icon: 'users', label: '教练工作台', short: '教练', coachOnly: true },
  { to: '/coach/invitations', icon: 'calendar', label: '教练邀请', short: '邀请' },
  { to: '/records', icon: 'list', label: '训练记录', short: '记录' },
  { to: '/exercises', icon: 'dumbbell', label: '动作库', short: '动作' },
  { to: '/diet', icon: 'bowl', label: '每日饮食', short: '饮食' },
  { to: '/stats', icon: 'chart', label: '数据统计', short: '统计' },
  { to: '/achievements', icon: 'flame', label: '成就', short: '成就' }
]

const NAV_SOCIAL = [
  { to: '/friends', icon: 'users', label: '好友' },
  { to: '/assistant', icon: 'sparkles', label: 'AI 助手', short: '助手' }
]
const NAV_GROUPS = [
  { label: '训练', items: NAV_TRAIN },
  { label: '社区', items: NAV_SOCIAL }
]
const visibleGroups = computed(() => NAV_GROUPS.map(group => ({
  ...group, items: group.items.filter(item => !item.coachOnly || user.value?.role === 'COACH')
})))
const NAV_ALL = computed(() => visibleGroups.value.flatMap(group => group.items))

/** 聊天页属于「好友」这一层，导航要保持高亮 */
const isFriendsActive = computed(
  () => route.path === '/friends' || route.path.startsWith('/chat/')
)

function isActive(item) {
  return item.to === '/friends' ? isFriendsActive.value : route.path === item.to
}

const initial = computed(() => (user.value?.nickname || user.value?.username || 'T').slice(0, 1))

// 把当前用户和打开资料弹窗的方法提供给子页面
provide('currentUser', user)
provide('openProfile', () => {
  profileOpen.value = true
})

onMounted(async () => {
  try {
    const me = await fetchMe()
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

onBeforeUnmount(resetAchievementNotifications)

async function onLogout() {
  try {
    await logout()
  } catch (e) {
    // 后端失败也清理本地登录态
  }
  clearToken()
  user.value = null
  router.replace('/login')
}
</script>

<template>
  <div class="app">
    <a class="skip-link" href="#main">跳到主要内容</a>

    <aside class="sidebar" :class="{ 'is-collapsed': collapsed }">
      <router-link to="/" class="brand" aria-label="TrainLog 首页">
        <TrainLogo :mark-only="collapsed" />
      </router-link>

      <nav id="sidebar-nav" class="nav" aria-label="主导航">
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
            >
              <AppIcon :name="item.icon" :size="22" />
              <span>{{ collapsed ? item.short || item.label : item.label }}</span>
            </router-link>
          </div>
        </div>
      </nav>

      <button
        type="button"
        class="sidebar-toggle"
        aria-controls="sidebar-nav"
        :aria-expanded="!collapsed"
        :aria-label="toggleLabel"
        :title="collapsed ? toggleLabel : undefined"
        @click="toggleSidebar"
      >
        <AppIcon :name="collapsed ? 'panel-right' : 'panel-left'" :size="22" />
        <span v-if="!collapsed">{{ toggleLabel }}</span>
      </button>

      <div class="sidebar-user">
        <button class="sidebar-profile" type="button" title="个人资料" aria-label="个人资料" @click="profileOpen = true">
          <span class="avatar"><img v-if="user?.avatarUrl" :src="user.avatarUrl" alt="" /><template v-else>{{ initial }}</template></span>
          <span v-if="!collapsed" class="user-text">
            <b>{{ user?.nickname || user?.username || '…' }}</b>
            <span>@{{ user?.username || 'loading' }}</span>
          </span>
        </button>
        <router-link v-if="user?.role === 'ADMIN'" to="/admin" class="icon-btn" title="用户管理">
          <AppIcon name="shield" :size="18" />
        </router-link>
        <button class="icon-btn danger" type="button" title="退出登录" aria-label="退出登录" @click="onLogout">
          <AppIcon name="logout" :size="18" />
        </button>
      </div>
    </aside>

    <div class="shell">
      <header class="topbar">
        <router-link to="/" class="topbar-brand">
          <TrainLogo />
        </router-link>
        <button class="icon-btn mobile-logout" type="button" title="退出登录" @click="onLogout">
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

      <nav class="tabbar" aria-label="底部导航">
        <router-link
          v-for="item in NAV_ALL"
          :key="item.to"
          :to="item.to"
          class="tab-item"
          :class="{ 'is-active': isActive(item) }"
        >
          <AppIcon :name="item.icon" :size="20" />
          <span>{{ item.short || item.label }}</span>
        </router-link>
      </nav>
    </div>

    <ProfileDialog v-model:open="profileOpen" :user="user" @saved="onProfileSaved" />
    <AchievementUnlock />
  </div>
</template>
