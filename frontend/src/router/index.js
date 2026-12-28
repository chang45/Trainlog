import { createRouter, createWebHistory } from 'vue-router'
import LoginView from '../views/LoginView.vue'
import RegisterView from '../views/RegisterView.vue'
import AppLayout from '../components/AppLayout.vue'
import DashboardView from '../views/DashboardView.vue'
import PlanView from '../views/PlanView.vue'
import RecordsView from '../views/RecordsView.vue'
import StatsView from '../views/StatsView.vue'
import DietView from '../views/DietView.vue'
import FriendsView from '../views/FriendsView.vue'
import ChatView from '../views/ChatView.vue'
import AssistantView from '../views/AssistantView.vue'
import AchievementsView from '../views/AchievementsView.vue'
import ExercisesView from '../views/ExercisesView.vue'
import AdminView from '../views/AdminView.vue'
import AdminExercisesView from '../views/AdminExercisesView.vue'
import CoachView from '../views/CoachView.vue'
import CoachStudentView from '../views/CoachStudentView.vue'
import CoachInvitationsView from '../views/CoachInvitationsView.vue'
import { fetchMe } from '../api/auth'
import { clearToken, getUser, saveUser, TOKEN_KEY } from '../api/http'

let verifiedToken = null

async function hasValidSession() {
  const token = localStorage.getItem(TOKEN_KEY)
  if (!token) {
    verifiedToken = null
    return false
  }
  if (token === verifiedToken) return true
  try {
    const me = await fetchMe()
    if (localStorage.getItem(TOKEN_KEY) !== token) return false
    saveUser(me)
    verifiedToken = token
    return true
  } catch {
    if (localStorage.getItem(TOKEN_KEY) !== token) return false
    verifiedToken = null
    clearToken()
    return false
  }
}

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.path !== from.path || to.query.mode !== from.query.mode) return { top: 0 }
    return false
  },
  routes: [
    { path: '/login', name: 'login', component: LoginView, meta: { guestOnly: true } },
    { path: '/register', name: 'register', component: RegisterView, meta: { guestOnly: true } },
    {
      path: '/',
      component: AppLayout,
      meta: { requiresAuth: true },
      children: [
        { path: '', name: 'dashboard', component: DashboardView },
        { path: 'plan', name: 'plan', component: PlanView },
        { path: 'coach', name: 'coach', component: CoachView, meta: { coachOnly: true } },
        { path: 'coach/students/:id', name: 'coach-student', component: CoachStudentView, meta: { coachOnly: true } },
        { path: 'coach/invitations', name: 'coach-invitations', component: CoachInvitationsView },
        { path: 'records', name: 'records', component: RecordsView },
        { path: 'workouts', name: 'workouts', redirect: to => ({ name: 'records', query: { ...to.query, mode: 'training' } }) },
        { path: 'workout-insights', name: 'workout-insights', component: () => import('../views/WorkoutInsightsView.vue') },
        { path: 'notifications', name: 'notifications', component: () => import('../views/NotificationsView.vue') },
        { path: 'diet', name: 'diet', component: DietView },
        { path: 'stats', name: 'stats', component: StatsView },
        { path: 'achievements', name: 'achievements', component: AchievementsView },
        { path: 'training-3d', name: 'training-3d', component: () => import('../views/Training3DView.vue') },
        { path: 'exercises', name: 'exercises', component: ExercisesView },
        { path: 'admin', name: 'admin', component: AdminView, meta: { adminOnly: true } },
        {
          path: 'admin/recognition-failures',
          name: 'admin-recognition-failures',
          component: () => import('../views/AdminRecognitionFailuresView.vue'),
          meta: { adminOnly: true }
        },
        { path: 'admin/exercises', name: 'admin-exercises', component: AdminExercisesView, meta: { adminOnly: true } },
        { path: 'friends', name: 'friends', component: FriendsView },
        { path: 'chat/:friendId', name: 'chat', component: ChatView },
        { path: 'assistant', name: 'assistant', component: AssistantView }
      ]
    },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})

router.beforeEach(async (to) => {
  const loggedIn = await hasValidSession()
  if (to.matched.some(record => record.meta.requiresAuth) && !loggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.guestOnly && loggedIn) {
    return { name: 'dashboard' }
  }
  // 管理员模块：非 ADMIN 直接回首页（后端仍会 403 兜底）
  if (to.matched.some(record => record.meta.adminOnly)) {
    const user = getUser()
    if (user?.role !== 'ADMIN') {
      return { name: 'dashboard' }
    }
  }
  if (to.matched.some(record => record.meta.coachOnly) && getUser()?.role !== 'COACH') {
    return { name: 'dashboard' }
  }
  return true
})

export default router
