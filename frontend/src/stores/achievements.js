import { ref } from 'vue'
import { fetchAchievements } from '../api/achievement'
import { getUser } from '../api/http'

export const unlockedAchievements = ref([])
let owner = ''
let seen = new Set()
let ready = false
let initialization = null
let checks = Promise.resolve()
let generation = 0

function accountKey() {
  const user = getUser()
  return user?.id != null ? String(user.id) : user?.username || ''
}

function persist() {
  try {
    localStorage.setItem('trainlog.achievementSeen.' + owner, JSON.stringify([...seen]))
  } catch (_) {
    // 浏览器禁止存储时，仍在当前会话中去重。
  }
}

export function resetAchievementNotifications() {
  generation += 1
  owner = ''
  ready = false
  initialization = null
  seen = new Set()
  unlockedAchievements.value = []
  checks = Promise.resolve()
}

export function prepareAchievements() {
  const key = accountKey()
  if (!key) return Promise.resolve(false)
  if (owner !== key) {
    resetAchievementNotifications()
    owner = key
    try {
      const cached = JSON.parse(localStorage.getItem('trainlog.achievementSeen.' + key) || '[]')
      seen = new Set(Array.isArray(cached) ? cached : [])
    } catch (_) { seen = new Set() }
  }
  if (ready) return Promise.resolve(true)
  if (initialization) return initialization
  const version = generation
  initialization = fetchAchievements().then(items => {
    if (version !== generation || accountKey() !== key || !Array.isArray(items)) return false
    // 首次进入只建立基线，历史成就不集中弹出。
    items.filter(item => item.unlocked).forEach(item => seen.add(item.code))
    persist()
    ready = true
    return true
  }).catch(() => false).finally(() => {
    if (version === generation) initialization = null
  })
  return initialization
}

export function checkNewAchievements() {
  if (!ready) return Promise.resolve()
  const version = generation
  const key = owner
  // 连续保存时按顺序检查，避免并发响应导致徽章重复入队。
  checks = checks.then(async () => {
    const items = await fetchAchievements()
    if (version !== generation || accountKey() !== key || !Array.isArray(items)) return
    const fresh = items.filter(item => item.unlocked && !seen.has(item.code))
    if (!fresh.length) return
    fresh.forEach(item => seen.add(item.code))
    persist()
    unlockedAchievements.value = [...unlockedAchievements.value, ...fresh]
  }).catch(() => {
    // 成就查询失败不影响已经保存成功的训练，下次保存时继续检查。
  })
  return checks
}

export function dismissAchievements() {
  unlockedAchievements.value = []
}
