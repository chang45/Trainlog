<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchHistory, sendMessage, markMessagesRead } from '../api/chat'
import { listFriends } from '../api/friend'
import { fetchMe } from '../api/auth'
import { getUser, TOKEN_KEY } from '../api/http'
import AppIcon from '../components/AppIcon.vue'
import { showToast } from '../utils/toast'

const route = useRoute()
const router = useRouter()
const friendId = computed(() => Number(route.params.friendId))

const me = getUser()

/**
 * 从 JWT 里解析当前用户 ID（base64url 解码 payload，不校验签名）。
 * 不依赖 localStorage 里的 user，刷新/换窗口也能拿到。
 */
function getUserIdFromToken() {
  const token = localStorage.getItem(TOKEN_KEY)
  if (!token) return null
  try {
    const payload = token.split('.')[1]
    if (!payload) return null
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    const json = JSON.parse(window.atob(base64))
    const id = json.userId ?? json.uid ?? json.sub
    return id == null ? null : Number(id)
  } catch (e) {
    return null
  }
}

/** 当前登录用户 ID（判断左右气泡用） */
const myId = ref(getUserIdFromToken() ?? me?.id ?? null)

const friend = ref(null)
const messages = ref([])
const content = ref('')
const loading = ref(true)
const sending = ref(false)
const listRef = ref(null)
const connected = ref(false)

let ws = null
let reconnectTimer = null
let ackTimer = null
let manualClose = false

const friendName = computed(() =>
  friend.value ? friend.value.nickname || friend.value.username : '聊天'
)
const myInitial = computed(() => initial(me?.nickname || me?.username || '我'))

function initial(name) {
  return (name || '?').slice(0, 1)
}

function isImage(message) {
  return message?.messageType === 'IMAGE' || message?.type === 'IMAGE'
}

function dayKey(value) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return 'unknown'
  return `${date.getFullYear()}-${date.getMonth() + 1}-${date.getDate()}`
}

/** 日期分隔标签：今天 / 昨天 / 12月13日 */
function dayLabel(value) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const midnight = (item) =>
    new Date(item.getFullYear(), item.getMonth(), item.getDate()).getTime()
  const today = new Date()
  const diff = Math.round((midnight(today) - midnight(date)) / 86400000)
  if (diff === 0) return '今天'
  if (diff === 1) return '昨天'
  if (date.getFullYear() === today.getFullYear()) {
    return `${date.getMonth() + 1}月${date.getDate()}日`
  }
  return `${date.getFullYear()}年${date.getMonth() + 1}月${date.getDate()}日`
}

/** 同一个人、同一天、三分钟内的消息合并成一组 */
function isSameGroup(prev, next) {
  if (!prev || !next) return false
  if (isMine(prev) !== isMine(next)) return false
  if (dayKey(prev.createdAt) !== dayKey(next.createdAt)) return false
  const a = new Date(prev.createdAt).getTime()
  const b = new Date(next.createdAt).getTime()
  if (Number.isNaN(a) || Number.isNaN(b)) return true
  return Math.abs(b - a) <= 3 * 60 * 1000
}

/** 把消息展开成「日期分隔 + 气泡」的渲染行 */
const messageRows = computed(() => {
  const list = messages.value.filter((item) => item && item.id)
  const rows = []
  list.forEach((message, index) => {
    const prev = list[index - 1]
    const next = list[index + 1]
    if (!prev || dayKey(prev.createdAt) !== dayKey(message.createdAt)) {
      rows.push({
        type: 'day',
        key: `day-${dayKey(message.createdAt)}-${index}`,
        label: dayLabel(message.createdAt)
      })
    }
    const grouped = Boolean(prev && isSameGroup(prev, message))
    rows.push({
      type: 'message',
      key: `msg-${message.id}`,
      message,
      mine: isMine(message),
      grouped,
      showAvatar: !grouped,
      lastInGroup: !(next && isSameGroup(message, next))
    })
  })
  return rows
})

/**
 * 是不是自己发的消息。
 * 优先用服务端给的 mine 字段（最可靠）；没有时退回当前用户 ID 比较。
 */
function isMine(message) {
  if (message?.mine != null) {
    return message.mine === true
  }
  if (myId.value == null || message?.fromUserId == null) {
    return false
  }
  return Number(message.fromUserId) === Number(myId.value)
}

async function scrollToBottom() {
  await nextTick()
  if (listRef.value) listRef.value.scrollTop = listRef.value.scrollHeight
}

async function loadFriend() {
  try {
    const friends = await listFriends()
    friend.value = (friends || []).find((item) => Number(item.id) === friendId.value) || null
  } catch (e) {
    // 好友信息加载失败不阻塞聊天
  }
}

let cursor = null
let syncTask = null
let pollTimer = null
let syncTimer = null
let retryDelay = 1000
let pending = null
let generation = 0

function mergeMessages(items) {
  const byId = new Map(messages.value.map(item => [String(item.id), item]))
  for (const item of items || []) {
    if (!item?.id) continue
    const peer = Number(item.fromUserId) === Number(myId.value) ? item.toUserId : item.fromUserId
    if (Number(peer) !== friendId.value) continue
    byId.set(String(item.id), { ...byId.get(String(item.id)), ...item })
    if (pending && pending.clientMessageId === item.clientMessageId && Number(item.fromUserId) === Number(myId.value)) {
      confirmPending(pending)
    }
  }
  messages.value = [...byId.values()].sort((a, b) => Number(a.id) - Number(b.id))
}

async function acknowledge(throughId, peer, epoch) {
  await nextTick()
  if (!manualClose && epoch === generation && throughId > 0 && document.visibilityState === 'visible') {
    try { await markMessagesRead(peer, throughId) } catch (_) { /* next synchronization retries */ }
  }
}

function syncHistory() {
  if (syncTask || manualClose) return syncTask
  const epoch = generation
  const peer = friendId.value
  const job = (async () => {
    try {
      if (cursor === null) {
        const rows = await fetchHistory(peer, { size: 20 })
        if (epoch !== generation || manualClose) return
        mergeMessages(rows)
        cursor = rows?.length ? Number(rows[rows.length - 1].id) : 0
      }
      let rows
      do {
        rows = await fetchHistory(peer, { afterId: cursor, size: 100 })
        if (epoch !== generation || manualClose) return
        mergeMessages(rows)
        if (rows?.length) cursor = Number(rows[rows.length - 1].id)
      } while (rows?.length === 100)
      await scrollToBottom()
      await acknowledge(cursor, peer, epoch)
    } catch (e) {
      if (epoch === generation && loading.value) showToast(e.message || '消息加载失败', 'error')
    } finally {
      if (epoch === generation) loading.value = false
    }
  })()
  syncTask = job
  job.finally(() => { if (syncTask === job) syncTask = null })
  return job
}

function scheduleSync() {
  if (syncTimer) clearTimeout(syncTimer)
  syncTimer = setTimeout(syncHistory, 250)
}

function confirmPending(item) {
  if (!item || pending !== item) return
  if (ackTimer) clearTimeout(ackTimer)
  ackTimer = null
  pending = null
  sending.value = false
  if (content.value.trim() === item.content) content.value = ''
}

function failPending(item, message, definitive) {
  if (!item || pending !== item) return
  if (ackTimer) clearTimeout(ackTimer)
  ackTimer = null
  sending.value = false
  if (definitive) pending = null
  showToast(message, 'error')
}

async function sendHttp(item) {
  try {
    const saved = await sendMessage(item)
    if (manualClose || pending !== item) return
    mergeMessages([saved])
    confirmPending(item)
    await scrollToBottom()
    scheduleSync()
  } catch (e) {
    failPending(item, e.message || '发送未确认，请重试', e.status >= 400 && e.status < 500 && e.status !== 409)
  }
}

function transmit(item) {
  if (pending !== item) return
  sending.value = true
  if (!ws || ws.readyState !== WebSocket.OPEN) { sendHttp(item); return }
  try {
    ws.send(JSON.stringify({ ...item, type: 'CHAT', messageType: 'TEXT' }))
    if (ackTimer) clearTimeout(ackTimer)
    ackTimer = setTimeout(() => { if (pending === item) sendHttp(item) }, 5000)
  } catch (_) { sendHttp(item) }
}

function connect() {
  if (manualClose) return
  const token = localStorage.getItem(TOKEN_KEY)
  if (!token) return
  const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
  const socket = new WebSocket(`${protocol}://${window.location.host}/ws/chat?token=${encodeURIComponent(token)}`)
  ws = socket
  socket.onopen = () => {
    if (socket !== ws || manualClose) return
    connected.value = true
    retryDelay = 1000
    syncHistory()
    if (pending) transmit(pending)
  }
  socket.onmessage = event => {
    if (socket !== ws || manualClose) return
    let payload
    try { payload = JSON.parse(event.data) } catch (_) { return }
    if (payload.type === 'ACK' || payload.type === 'CHAT') {
      mergeMessages([payload])
      scrollToBottom()
      scheduleSync()
    } else if (payload.type === 'ERROR' && pending && payload.clientMessageId === pending.clientMessageId) {
      failPending(pending, payload.message || '发送未确认，请重试', payload.code < 500 && payload.code !== 409)
    }
  }
  socket.onclose = event => {
    if (socket !== ws || manualClose) return
    connected.value = false
    if (event.code === 1008) return
    if (reconnectTimer) clearTimeout(reconnectTimer)
    reconnectTimer = setTimeout(connect, retryDelay)
    retryDelay = Math.min(retryDelay * 2, 15000)
  }
  socket.onerror = () => { /* onclose schedules recovery */ }
}

function onSend() {
  const value = content.value.trim()
  if (!value || sending.value) return
  if (pending && pending.content !== value) {
    showToast('上一条消息尚未确认，请先恢复原消息并重试', 'error')
    return
  }
  if (!pending) {
    const id = Array.from(crypto.getRandomValues(new Uint8Array(16)), b => b.toString(16).padStart(2, '0')).join('')
    pending = { toUserId: friendId.value, content: value, type: 'TEXT', clientMessageId: id }
  }
  transmit(pending)
}

function formatTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}

function fullTime(value) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '' : date.toLocaleString('zh-CN', { hour12: false })
}

async function resetConversation() {
  generation++
  const epoch = generation
  if (ackTimer) clearTimeout(ackTimer)
  pending = null
  sending.value = false
  cursor = null
  syncTask = null
  messages.value = []
  content.value = ''
  friend.value = null
  loading.value = true
  await loadFriend()
  if (epoch === generation) await syncHistory()
}

onMounted(async () => {
  try {
    const current = await fetchMe()
    if (current?.id != null) myId.value = current.id
  } catch (_) { /* keep cached user ID */ }
  if (manualClose) return
  await resetConversation()
  if (manualClose) return
  connect()
  pollTimer = setInterval(syncHistory, 15000)
  document.addEventListener('visibilitychange', scheduleSync)
})
watch(friendId, resetConversation)

onBeforeUnmount(() => {
  manualClose = true
  generation++
  clearTimeout(reconnectTimer)
  clearTimeout(ackTimer)
  clearTimeout(syncTimer)
  clearInterval(pollTimer)
  document.removeEventListener('visibilitychange', scheduleSync)
  if (ws) ws.close()
})
</script>

<template>
  <section class="chat">
    <header class="chat-head">
      <button class="back-btn" type="button" title="返回好友" @click="router.push({ name: 'friends' })">
        <AppIcon name="chevron-left" :size="20" />
      </button>
      <span class="avatar head-avatar" aria-hidden="true">{{ initial(friendName) }}</span>
      <div class="head-info">
        <b>{{ friendName }}</b>
        <span>{{ friend ? '@' + friend.username : '好友' }}</span>
      </div>
      <span class="conn-chip" :class="{ on: connected }" :title="connected ? '连接正常' : '正在连接'">
        <i aria-hidden="true"></i>{{ connected ? '已连接' : '连接中' }}
      </span>
    </header>

    <div ref="listRef" class="message-list" role="log" aria-live="polite">
      <p v-if="loading" class="state">加载中…</p>
      <div v-else-if="!messages.length" class="state empty-state">
        <span class="empty-orb" aria-hidden="true"><AppIcon name="message" :size="22" /></span>
        <b>还没有消息</b>
        <span>和 {{ friendName }} 打个招呼，开始今天的训练交流。</span>
      </div>
      <template v-else>
        <template v-for="row in messageRows" :key="row.key">
          <div v-if="row.type === 'day'" class="day-divider">
            <span>{{ row.label }}</span>
          </div>
          <div v-else class="message-row" :class="{ mine: row.mine, grouped: row.grouped }">
            <span
              v-if="!row.mine"
              class="avatar sm"
              :class="{ ghost: !row.showAvatar }"
              aria-hidden="true"
            >
              {{ initial(friendName) }}
            </span>
            <div class="bubble-wrap">
              <div v-if="isImage(row.message)" class="bubble image">
                <img :src="row.message.content" alt="图片消息" loading="lazy" />
              </div>
              <p v-else class="bubble">{{ row.message.content }}</p>
              <time
                v-if="row.lastInGroup"
                class="stamp"
                :title="fullTime(row.message.createdAt)"
              >
                {{ formatTime(row.message.createdAt) }}
              </time>
            </div>
            <span
              v-if="row.mine"
              class="avatar sm me"
              :class="{ ghost: !row.showAvatar }"
              aria-hidden="true"
            >
                <img v-if="me?.avatarUrl" :src="me.avatarUrl" alt="" /><template v-else>{{ myInitial }}</template>
            </span>
          </div>
        </template>
      </template>
    </div>

    <footer class="composer">
      <div class="composer-field">
        <input
          v-model="content"
          type="text"
          placeholder="输入消息…"
          aria-label="输入消息"
          maxlength="2000"
          @keyup.enter="onSend"
        />
      </div>
      <button
        class="send-btn"
        type="button"
        title="发送"
        aria-label="发送消息"
        :disabled="sending || !content.trim()"
        @click="onSend"
      >
        <AppIcon name="send" :size="19" />
      </button>
    </footer>
  </section>
</template>

<style scoped>
.chat {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 480px;
  border-radius: 20px;
  border: 1px solid var(--border);
  background: var(--surface);
  box-shadow: var(--shadow-card);
  overflow: hidden;
  isolation: isolate;
}

.chat-head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.98), rgba(249, 250, 255, 0.92));
  border-bottom: 1px solid var(--border);
}

.back-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 12px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--text-2);
  cursor: pointer;
  transition: background-color var(--motion-color) var(--ease),
    color var(--motion-color) var(--ease);
}

.back-btn:hover {
  background: var(--surface-selected);
  color: var(--text-1);
}

.back-btn:focus-visible,
.send-btn:focus-visible {
  outline: 2px solid var(--focus);
  outline-offset: 2px;
}

.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border-radius: 50%;
  background: linear-gradient(145deg, var(--p-400) 0%, var(--p-600) 100%);
  color: var(--text-inverse);
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 0;
  box-shadow: 0 0 0 3px var(--p-50), inset 0 1px 0 rgba(255, 255, 255, 0.28);
}

.head-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.head-info b {
  font-size: 15px;
  font-weight: 600;
  line-height: 1.3;
  color: var(--text-1);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.head-info span {
  font-size: 12px;
  line-height: 1.3;
  color: var(--text-3);
}

.conn-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 0 10px;
  flex-shrink: 0;
  border-radius: var(--radius-full);
  background: var(--surface-selected);
  color: var(--text-3);
  font-size: 11.5px;
  font-weight: 500;
  line-height: 1;
  transition: background-color var(--motion-color) var(--ease),
    color var(--motion-color) var(--ease);
}

.conn-chip i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--g-400);
  transition: background-color var(--motion-color) var(--ease),
    box-shadow var(--motion-color) var(--ease);
}

.conn-chip.on {
  background: var(--success-soft);
  color: var(--success);
}

.conn-chip.on i {
  background: var(--success);
  box-shadow: 0 0 0 3px rgba(47, 125, 79, 0.12);
}

.message-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px 20px 24px;
  background:
    radial-gradient(120% 85% at 100% 0%, rgba(40, 85, 237, 0.06), transparent 58%),
    radial-gradient(90% 70% at 0% 100%, rgba(40, 85, 237, 0.035), transparent 62%),
    var(--g-50);
  scroll-behavior: smooth;
  scrollbar-width: thin;
  scrollbar-color: var(--g-300) transparent;
}

.message-list::-webkit-scrollbar {
  width: 8px;
}

.message-list::-webkit-scrollbar-thumb {
  border-radius: var(--radius-full);
  background: var(--g-300);
}

.message-list::-webkit-scrollbar-track {
  background: transparent;
}

.message-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  animation: messageIn 0.3s var(--ease) both;
}

.message-row.grouped {
  margin-top: -6px;
}

.message-row.mine {
  justify-content: flex-end;
}

@keyframes messageIn {
  from {
    opacity: 0;
    transform: translateY(8px) scale(0.985);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

.avatar.sm {
  width: 30px;
  height: 30px;
  margin-top: 2px;
  border-radius: 50%;
  background: linear-gradient(150deg, var(--p-50) 0%, var(--p-100) 100%);
  color: var(--p-700);
  font-size: 12px;
  font-weight: 600;
  box-shadow: inset 0 0 0 1px rgba(40, 85, 237, 0.1);
}

.avatar.sm.me {
  background: linear-gradient(150deg, var(--p-400) 0%, var(--p-600) 100%);
  color: var(--text-inverse);
  box-shadow: 0 4px 10px -8px rgba(25, 66, 213, 0.9);
}

.avatar.ghost {
  visibility: hidden;
}

.bubble-wrap {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  max-width: min(74%, 560px);
  min-width: 0;
}

.message-row.mine .bubble-wrap {
  align-items: flex-end;
}

.bubble {
  margin: 0;
  padding: 10px 15px;
  border-radius: 18px 18px 18px 6px;
  background: var(--surface);
  border: 1px solid rgba(22, 43, 85, 0.07);
  box-shadow: 0 1px 2px rgba(20, 44, 90, 0.04), 0 8px 20px -16px rgba(20, 44, 90, 0.45);
  color: var(--text-1);
  font-size: 14px;
  line-height: 1.62;
  overflow-wrap: anywhere;
  word-break: break-word;
  transition: box-shadow var(--motion-layout) var(--ease);
}

.message-row:hover .bubble {
  box-shadow: 0 2px 4px rgba(20, 44, 90, 0.05), 0 14px 28px -20px rgba(20, 44, 90, 0.55);
}

.message-row.mine .bubble {
  border-radius: 18px 18px 6px 18px;
  border-color: rgba(25, 66, 213, 0.35);
  background: linear-gradient(135deg, #4a74ff 0%, var(--p-500) 48%, #1c46d2 100%);
  color: var(--text-inverse);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.2), 0 8px 20px -12px rgba(25, 66, 213, 0.6);
}

.message-row.mine:hover .bubble {
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.2), 0 12px 26px -14px rgba(25, 66, 213, 0.72);
}

.bubble.image {
  padding: 3px;
  line-height: 0;
  overflow: hidden;
}

.bubble.image img {
  display: block;
  max-width: 220px;
  max-height: 260px;
  border-radius: 15px;
  object-fit: cover;
}

.stamp {
  padding: 5px 4px 0;
  font-size: 11px;
  line-height: 1;
  color: var(--text-3);
  opacity: 0.85;
}

.day-divider {
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 6px 0 2px;
}

.day-divider span {
  padding: 4px 12px;
  border-radius: var(--radius-full);
  border: 1px solid var(--border);
  background: rgba(255, 255, 255, 0.74);
  color: var(--text-3);
  font-size: 11px;
  line-height: 1.4;
  letter-spacing: 0.02em;
  backdrop-filter: blur(6px);
}

.composer {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px 14px;
  background: rgba(255, 255, 255, 0.94);
  border-top: 1px solid var(--border);
}

.composer-field {
  display: flex;
  align-items: center;
  flex: 1;
  height: 44px;
  padding: 0 16px;
  border-radius: var(--radius-full);
  border: 1px solid var(--border);
  background: var(--g-50);
  transition: background-color var(--motion-color) var(--ease),
    border-color var(--motion-color) var(--ease), box-shadow var(--motion-color) var(--ease);
}

.composer-field:focus-within {
  background: var(--surface);
  border-color: var(--focus);
  box-shadow: 0 0 0 3px rgba(40, 85, 237, 0.12);
}

.composer input {
  width: 100%;
  height: 100%;
  padding: 0;
  border: none;
  outline: none;
  background: transparent;
  color: var(--text-1);
  font: inherit;
  font-size: 14px;
}

.composer input::placeholder {
  color: var(--g-500);
}

.send-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border: none;
  border-radius: 50%;
  background: var(--action);
  color: var(--text-inverse);
  cursor: pointer;
  box-shadow: 0 8px 18px -12px rgba(40, 85, 237, 0.9);
  transition: background-color var(--motion-color) var(--ease), transform var(--motion-fast) var(--ease),
    opacity var(--motion-color) var(--ease), box-shadow var(--motion-color) var(--ease);
}

.send-btn:hover:not(:disabled) {
  background: var(--action-hover);
}

.send-btn:active:not(:disabled) {
  transform: scale(0.94);
}

.send-btn:disabled {
  background: var(--g-300);
  box-shadow: none;
  opacity: 0.7;
  cursor: default;
}

.state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  margin: auto;
  padding: 32px 16px;
  color: var(--text-3);
  font-size: 13px;
  text-align: center;
  line-height: 1.6;
}

.empty-state b {
  color: var(--text-1);
  font-size: 14px;
  font-weight: 600;
}

.empty-state > span:last-child {
  max-width: 270px;
}

.empty-orb {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: 16px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--action);
  box-shadow: var(--shadow-card);
}

@media (max-width: 720px) {
  .chat {
    border-radius: 16px;
  }

  .chat-head {
    padding: 12px 14px;
  }

  .message-list {
    padding: 16px 14px 20px;
  }

  .bubble-wrap {
    max-width: 80%;
  }

  .avatar.sm {
    width: 26px;
    height: 26px;
  }

  .composer {
    padding: 10px 12px 12px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .message-row {
    animation: none;
  }

  .message-list {
    scroll-behavior: auto;
  }

  .bubble,
  .send-btn,
  .composer-field {
    transition: none;
  }
}
</style>
