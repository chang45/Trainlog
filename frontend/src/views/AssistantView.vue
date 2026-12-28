<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { fetchAssistantOverview } from '../api/assistant'
import { getUser } from '../api/http'
import { useAssistant } from '../stores/assistant'
import { showToast } from '../utils/toast'
import { useRoute, useRouter } from 'vue-router'
import { fetchWeeklySummary } from '../api/workouts'

const me = getUser()
const route = useRoute()
const router = useRouter()
const weeklyLoading = ref(false)

// 对话状态放在全局 store：切到别的模块时请求继续跑，回来还能看到进度和结果
const {
  messages,
  visibleMessages,
  sending,
  selectedSending, stopping, pendingId, conversations, selectedId, activeConversationId,
  pendingStartedAt,
  loadHistory,
  selectConversation, newConversation, removeConversation, retry, stop,
  send: sendToAssistant,
  clear: clearMessages
} = useAssistant()

const input = ref('')
const listRef = ref(null)
const overview = ref(null)
const loading = ref(true)
const now = ref(Date.now())
const threadBusy = ref(false)
const currentThread = computed(() => conversations.value.find(c => String(c.id) === String(selectedId.value)))
const lastReply = computed(() => visibleMessages.value.at(-1)?.role === 'ASSISTANT' ? visibleMessages.value.at(-1) : null)
const isPendingThread = c => sending.value && String(c.id) === String(activeConversationId.value)

let tickTimer = null

const QUICK_QUESTIONS = [
  '我最近 7 天练得怎么样？',
  '我想增肌，饮食该怎么调整？',
  '我的蛋白质摄入够吗？',
  '帮我安排一个下周的训练计划',
  '我昨天吃的够不够？'
]

const myInitial = computed(() => {
  const name = me?.nickname || me?.username || '我'
  return name.slice(0, 1)
})

/** 已等待秒数：用全局的 pendingStartedAt 计算，卸载再挂载也不会丢 */
const elapsed = computed(() => {
  if (!selectedSending.value || !pendingStartedAt.value) return 0
  return Math.max(0, Math.floor((now.value - pendingStartedAt.value) / 1000))
})
const hasStreamingContent = computed(() => messages.value.some(message => message.status === 'PENDING' && message.content))

function startTick() {
  stopTick()
  now.value = Date.now()
  tickTimer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
}

function stopTick() {
  if (tickTimer) {
    window.clearInterval(tickTimer)
    tickTimer = null
  }
}

async function scrollToBottom() {
  await nextTick()
  if (listRef.value) {
    listRef.value.scrollTop = listRef.value.scrollHeight
  }
}

async function loadOverview() {
  try {
    overview.value = await fetchAssistantOverview()
  } catch (e) {
    // 概览失败不影响聊天
  }
}

async function send(question) {
  const content = (question ?? input.value).trim()
  if (!content || sending.value) return

  input.value = ''
  startTick()
  try {
    await sendToAssistant(content)
    await scrollToBottom()
  } catch (e) {
    showToast(e.message || '发送失败', 'error')
  } finally {
    stopTick()
  }
}

async function sendWeeklyReport() {
  if (weeklyLoading.value || sending.value) return
  weeklyLoading.value = true
  try {
    const summary = await fetchWeeklySummary()
    await send(summary)
  } catch(e) { showToast(e.message || '周报生成失败','error') }
  finally { weeklyLoading.value=false }
}

// 增量更新时跟随底部，用户向上阅读历史内容时不强制抢占滚动位置。
watch(() => [visibleMessages.value.length, visibleMessages.value.at(-1)?.content, sending.value], () => {
  const list = listRef.value
  if (list && list.scrollHeight - list.scrollTop - list.clientHeight < 100) void scrollToBottom()
})
watch(sending, value => value ? startTick() : stopTick())

async function onClear() {
  if (!window.confirm('确定清空当前会话吗？其他会话不受影响。')) return
  try {
    await clearMessages()
    showToast('已清空对话')
  } catch (e) {
    showToast(e.message || '清空失败', 'error')
  }
}

async function switchThread(id) {
  if (threadBusy.value || String(id) === String(selectedId.value)) return
  threadBusy.value = true; loading.value = true; input.value = ''
  try { await selectConversation(id); await router.replace({path:'/assistant',query:{conversation:id}}); await scrollToBottom() }
  catch(e) { showToast(e.message || '加载会话失败','error') }
  finally { threadBusy.value=false; loading.value=false }
}
async function addThread() {
  if (threadBusy.value) return
  threadBusy.value=true; loading.value=true; input.value=''
  try { await newConversation(); await router.replace({path:'/assistant',query:{conversation:selectedId.value}}); await scrollToBottom() }
  catch(e) { showToast(e.message || '创建会话失败','error') }
  finally { threadBusy.value=false; loading.value=false }
}
async function deleteThread() {
  if (!selectedId.value || selectedSending.value || !window.confirm('确定删除当前会话？历史消息将被删除。')) return
  threadBusy.value=true; loading.value=true
  try { await removeConversation(selectedId.value); await router.replace({path:'/assistant',query:{conversation:selectedId.value}}) }
  catch(e) { showToast(e.message || '删除会话失败','error') }
  finally { threadBusy.value=false; loading.value=false }
}
async function onRetry() {
  if (!lastReply.value || sending.value) return
  try { await retry(lastReply.value.id) } catch(e) { showToast(e.message || '重新生成失败','error') }
}
async function onStop() {
  try { await stop() } catch(e) { showToast(e.message || '停止失败','error') }
}

async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text)
    showToast('已复制')
  } catch (e) {
    showToast('复制失败，请手动选择', 'error')
  }
}

function isMine(message) {
  return message.role === 'USER'
}

/**
 * 轻量 Markdown 渲染：
 * 先转义 HTML，再处理粗体、行内代码、有序/无序列表、换行。
 */
function renderMarkdown(text) {
  if (!text) return ''
  let html = String(text)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')

  html = html.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
  html = html.replace(/`([^`]+)`/g, '<code class="md-code">$1</code>')
  html = html.replace(/^(\s*)(\d+)\.\s+(.+)$/gm, '$1<span class="md-num">$2.</span> $3')
  html = html.replace(/^(\s*)[-*]\s+(.+)$/gm, '$1<span class="md-dot">•</span> $2')
  html = html.replace(/\n/g, '<br>')
  return html
}

onMounted(async () => {
  loading.value = true
  try {
    await Promise.all([loadOverview(), loadHistory(100, route.query.conversation)])
  } catch(e) {
    showToast(e.message || '加载对话失败','error')
  } finally {
    loading.value = false
  }
  // 切走时如果正在生成，回来继续显示计时
  if (sending.value) {
    startTick()
  }
  await scrollToBottom()
  if(route.query.weekly === '1') {
    await router.replace({path:'/assistant',query:route.query.conversation ? {conversation:route.query.conversation} : {}})
    if(!sending.value) void sendWeeklyReport()
  }
})
watch(() => route.query.conversation, id => { if (id && String(id) !== String(selectedId.value)) void switchThread(id) })

onBeforeUnmount(() => {
  stopTick()
})
</script>

<template>
  <div class="assistant-workspace">
    <aside class="conversation-panel">
      <div class="conversation-head"><h2>我的对话</h2><button class="btn btn-sm" type="button" :disabled="threadBusy" @click="addThread">＋ 新对话</button></div>
      <div class="conversation-list">
        <button v-for="c in conversations" :key="c.id" class="conversation-item" :class="{'active':String(c.id)===String(selectedId)}" :disabled="threadBusy" @click="switchThread(c.id)">
          <strong>{{ c.title }}</strong><small v-if="isPendingThread(c)">正在生成…</small><small v-else>{{ String(c.updatedAt || '').replace('T',' ').slice(0,16) }}</small>
        </button>
      </div>
    </aside>
  <section class="assistant">
    <header class="assistant-head">
      <div class="title">
        <span class="bot-avatar">练</span>
        <div class="title-text">
          <b>{{ currentThread?.title || '小练' }}</b>
          <span>健身 AI 助手 · 结合你的训练和饮食数据</span>
        </div>
      </div>
      <button class="clear-btn" type="button" :disabled="selectedSending || loading || !selectedId" @click="onClear">清空</button>
      <button class="clear-btn" type="button" :disabled="selectedSending || loading || !selectedId" @click="deleteThread">删除</button>
      <button class="clear-btn" type="button" :disabled="sending || loading || weeklyLoading" @click="sendWeeklyReport">{{ weeklyLoading ? '生成中…' : '本周训练报告' }}</button>
    </header>
    <div v-if="sending && !selectedSending" class="background-job"><span>其他会话正在后台生成，不影响查看历史对话。</span><button class="btn btn-ghost btn-sm" @click="switchThread(activeConversationId)">查看进度</button></div>

    <div ref="listRef" class="message-list">
      <p v-if="loading" class="empty">加载中…</p>
      <template v-else>
        <div v-if="!visibleMessages.length" class="welcome">
          <p class="welcome-title">你好，我是小练 👋</p>
          <p class="welcome-sub">可以问我训练、饮食、恢复相关的问题，我会结合你的数据回答。</p>

          <!-- 数据概览卡片 -->
          <div v-if="overview" class="overview">
            <div class="ov-card">
              <span class="ov-label">最近 7 天训练</span>
              <b v-if="overview.trainingSessions > 0">{{ overview.trainingSessions }} 次</b>
              <b v-else>暂无记录</b>
              <span v-if="overview.trainingSessions > 0" class="ov-sub">
                {{ overview.trainingMinutes }} 分钟 · {{ overview.trainingCalories }} kcal
              </span>
            </div>
            <div class="ov-card">
              <span class="ov-label">最近 7 天饮食</span>
              <b v-if="overview.dietDays > 0">日均 {{ overview.dietAvgCalories }} kcal</b>
              <b v-else>暂无记录</b>
              <span v-if="overview.dietDays > 0" class="ov-sub">
                蛋白 {{ overview.dietAvgProtein }} g · {{ overview.dietDays }} 天有记录
              </span>
            </div>
            <div v-if="overview.dailyCalories" class="ov-card">
              <span class="ov-label">每日目标</span>
              <b>{{ overview.dailyCalories }} kcal</b>
              <span class="ov-sub">蛋白 {{ overview.proteinNormal }} g</span>
            </div>
          </div>

          <div class="quick-list">
            <button
              v-for="q in QUICK_QUESTIONS"
              :key="q"
              class="quick-item"
              type="button"
              @click="send(q)"
            >
              {{ q }}
            </button>
          </div>
        </div>

        <div
          v-for="message in visibleMessages"
          :key="message.id"
          class="message-row"
          :class="{ mine: isMine(message) }"
        >
          <span v-if="!isMine(message)" class="avatar">练</span>
          <div class="bubble-wrap">
            <div
              v-if="isMine(message)"
              class="bubble plain"
            >{{ message.content }}</div>
            <div
              v-else
              class="bubble rich"
              :class="{ streaming: message.status === 'PENDING' }"
              v-html="renderMarkdown(message.content)"
            ></div>
            <button
              v-if="!isMine(message) && message.status !== 'PENDING'"
              class="copy-btn"
              type="button"
              title="复制回复"
              @click="copyText(message.content)"
            >
              复制
            </button>
            <span v-if="message.status === 'PENDING'" class="thinking-hint streaming-hint">正在输出</span>
            <span v-else-if="message.status === 'FAILED'" class="thinking-hint">回复未完整生成</span>
            <span v-else-if="message.status === 'STOPPED'" class="thinking-hint">已停止生成</span>
            <button v-if="String(message.id)===String(lastReply?.id) && !sending && message.status !== 'PENDING'" class="copy-btn retry-btn" type="button" @click="onRetry">重新生成</button>
          </div>
          <span v-if="isMine(message)" class="avatar me"><img v-if="me?.avatarUrl" :src="me.avatarUrl" alt="" /><template v-else>{{ myInitial }}</template></span>
        </div>

        <div v-if="selectedSending && !hasStreamingContent" class="message-row">
          <span class="avatar">练</span>
          <div class="bubble-wrap">
            <span class="bubble typing"><i></i><i></i><i></i></span>
            <span class="thinking-hint">
              小练正在生成回复… 已等待 {{ elapsed }} 秒（通常 10–30 秒）
            </span>
          </div>
        </div>
      </template>
    </div>

    <footer class="composer">
      <input
        v-model="input"
        type="text"
        placeholder="问我任何健身问题…"
        maxlength="2000"
        @keyup.enter="send()"
      />
      <button v-if="selectedSending" class="send-btn stop-btn" type="button" :disabled="!pendingId || stopping" @click="onStop">{{ stopping ? '停止中…' : '停止生成' }}</button>
      <button v-else class="send-btn" type="button" :disabled="loading || sending || !input.trim() || !selectedId" @click="send()">
        {{ sending ? '生成中…' : '发送' }}
      </button>
    </footer>
  </section>
  </div>
</template>

<style scoped>
.assistant-workspace {
  display: grid;
  grid-template-columns: 245px minmax(0, 1fr);
  grid-template-rows: minmax(0, 1fr);
  gap: 14px;
  min-height: 0;
  height: 100%;
}
.conversation-panel{display:flex;flex-direction:column;min-width:0;min-height:0;background:var(--surface,#fff);border:1px solid var(--border);border-radius:16px;padding:14px;gap:12px}.conversation-head{display:flex;align-items:center;justify-content:space-between;gap:6px}.conversation-head h2{font-size:16px;margin:0}.conversation-list{display:grid;gap:7px;overflow:auto;align-content:start}.conversation-item{display:grid;gap:5px;text-align:left;border:1px solid transparent;background:none;border-radius:10px;padding:11px;color:var(--text-1);cursor:pointer}.conversation-item strong{overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:13px}.conversation-item small{font-size:11px;color:var(--text-2)}.conversation-item.active{background:var(--action-soft,#eaf5ed);border-color:var(--border)}.conversation-item:hover{background:var(--surface-subtle,#f4f6f4)}.background-job{display:flex;align-items:center;justify-content:space-between;gap:10px;background:var(--action-soft,#eaf5ed);padding:7px 14px;font-size:12px;color:var(--text-2)}.retry-btn{margin-left:8px}.stop-btn{background:#b54736!important;white-space:nowrap}.assistant-head .title{flex:1;min-width:0}.title-text{min-width:0}.title-text b{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.assistant-head{flex-wrap:wrap}
@media (max-width: 760px) {
  .assistant-workspace {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: auto minmax(0, 1fr);
    gap: 9px;
  }
  .conversation-panel { padding: 10px; gap: 7px; }
  .conversation-list { display: flex; overflow: auto; scrollbar-width: thin; }
  .conversation-item { min-width: 115px; max-width: 170px; padding: 7px 10px; }
  .conversation-item small { display: none; }
  .assistant-workspace .assistant-head { gap: 7px; padding: 8px 10px; }
  .assistant-head .title { flex-basis: 100%; }
  .assistant-head .title-text span { display: none; }
  .assistant-head .clear-btn { flex: auto; padding-inline: 6px; }
}
@media (max-width: 760px) and (max-height: 575px) {
  .assistant-workspace:focus-within:has(.assistant :is(textarea,input):focus) { grid-template-rows: minmax(0, 1fr); }
  .assistant-workspace:has(.assistant :is(textarea,input):focus) .conversation-panel { display: none; }
  .conversation-panel { display: grid; grid-template-columns: auto minmax(0,1fr); padding: 5px; }
  .conversation-head h2 { display: none; }
  .assistant-head .title { display: none; }
}
.streaming-hint { display: inline-flex; align-items: center; gap: 6px; }
.bubble.streaming::after { content: ''; display: inline-block; width: 2px; height: 1em; margin-left: 3px; vertical-align: -0.12em; border-radius: 1px; background: currentColor; animation: stream-blink .85s steps(2, start) infinite; }
@keyframes stream-blink { to { opacity: 0; } }
@media (prefers-reduced-motion: reduce) { .bubble.streaming::after { animation: none; } }
.assistant {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  border-radius: 16px;
  border: 1px solid var(--border);
  background: #fff;
  overflow: hidden;
}

.assistant-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-bottom: 1px solid var(--border);
}

.title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.bot-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 12px;
  background: var(--action);
  color: #fff;
  font-weight: 700;
  flex-shrink: 0;
}

.title-text {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.title-text b {
  font-size: 15px;
}

.title-text span {
  font-size: 12px;
  color: var(--text-3);
}

.clear-btn {
  height: 32px;
  padding: 0 12px;
  border-radius: 8px;
  border: 1px solid var(--border);
  background: #fff;
  color: var(--text-3);
  font-size: 12.5px;
  cursor: pointer;
  transition: color 0.18s var(--ease-out, ease-out), border-color 0.18s var(--ease-out, ease-out);
}

.clear-btn:hover {
  color: #b42318;
  border-color: #f0c8c0;
}

.message-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 18px 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  background: var(--bg);
  scroll-behavior: smooth;
}

.welcome {
  margin: auto;
  max-width: 560px;
  text-align: center;
  padding: 20px;
}

.welcome-title {
  font-size: 18px;
  font-weight: 700;
  margin-bottom: 6px;
}

.welcome-sub {
  font-size: 13px;
  color: var(--text-3);
  line-height: 1.6;
  margin-bottom: 18px;
}

.overview {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
  gap: 10px;
  margin-bottom: 18px;
  text-align: left;
}

.ov-card {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: #fff;
}

.ov-label {
  font-size: 11.5px;
  color: var(--text-3);
}

.ov-card b {
  font-size: 16px;
}

.ov-sub {
  font-size: 11.5px;
  color: var(--text-3);
}

.quick-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}

.quick-item {
  padding: 8px 12px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: #fff;
  color: var(--text-1);
  font-size: 12.5px;
  cursor: pointer;
  transition: background 0.18s var(--ease-out, ease-out), border-color 0.18s var(--ease-out, ease-out),
    transform 0.14s var(--ease-out, ease-out);
}

.quick-item:hover {
  background: var(--action-soft);
  border-color: var(--p-200);
}

.quick-item:active {
  transform: scale(0.97);
}

.message-row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  animation: messageIn 0.26s var(--ease-out, ease-out) both;
}

@keyframes messageIn {
  from {
    opacity: 0;
    transform: translateY(6px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.message-row.mine {
  justify-content: flex-end;
}

.avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--action);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  flex-shrink: 0;
  margin-top: 2px;
}

.avatar.me {
  background: var(--action);
}

.bubble-wrap {
  position: relative;
  max-width: 76%;
}

.bubble {
  display: inline-block;
  padding: 10px 14px;
  border-radius: 18px 18px 18px 6px;
  background: #fff;
  border: 1px solid var(--border);
  box-shadow: 0 2px 10px -6px rgba(27, 28, 26, 0.2);
  font-size: 14px;
  line-height: 1.65;
  word-break: break-word;
}

.bubble.plain {
  white-space: pre-wrap;
}

.bubble.rich {
  display: block;
  text-align: left;
}

.message-row.mine .bubble {
  border-radius: 18px 18px 6px 18px;
  background: linear-gradient(135deg, #4a74ff 0%, var(--p-500) 48%, #1c46d2 100%);
  border-color: rgba(25, 66, 213, 0.35);
  color: #fff;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.2), 0 8px 20px -12px rgba(25, 66, 213, 0.6);
}

.bubble.rich :deep(strong) {
  font-weight: 700;
}

.bubble.rich :deep(.md-num) {
  color: var(--action);
  font-weight: 700;
}

.bubble.rich :deep(.md-dot) {
  color: var(--action);
  font-weight: 700;
}

.bubble.rich :deep(.md-code) {
  padding: 1px 5px;
  border-radius: 5px;
  background: var(--surface-selected);
  font-size: 12.5px;
}

.copy-btn {
  position: absolute;
  right: 4px;
  bottom: -20px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--text-3);
  font-size: 11px;
  cursor: pointer;
  opacity: 0;
  transition: opacity 0.16s var(--ease-out, ease-out), color 0.16s var(--ease-out, ease-out);
}

.message-row:hover .copy-btn {
  opacity: 1;
}

.copy-btn:hover {
  color: var(--action);
}

.typing {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 12px 14px;
}

.thinking-hint {
  display: block;
  margin-top: 4px;
  padding-left: 2px;
  font-size: 11.5px;
  color: var(--text-3);
}

.typing i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--g-300);
  animation: blink 1.2s infinite ease-in-out;
}

.typing i:nth-child(2) {
  animation-delay: 0.15s;
}

.typing i:nth-child(3) {
  animation-delay: 0.3s;
}

@keyframes blink {
  0%,
  80%,
  100% {
    opacity: 0.3;
    transform: translateY(0);
  }
  40% {
    opacity: 1;
    transform: translateY(-2px);
  }
}

.composer {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 14px;
  border-top: 1px solid var(--border);
}

.composer input {
  flex: 1;
  height: 40px;
  padding: 0 14px;
  border-radius: 12px;
  border: 1px solid var(--border);
  outline: none;
  font-size: 14px;
}

.send-btn {
  height: 40px;
  padding: 0 18px;
  border-radius: 12px;
  border: none;
  background: var(--action);
  color: #fff;
  font-weight: 600;
  cursor: pointer;
  transition: transform 0.14s var(--ease-out, ease-out),
    background 0.18s var(--ease-out, ease-out), opacity 0.18s var(--ease-out, ease-out);
}

.send-btn:active:not(:disabled) {
  transform: scale(0.96);
}

.send-btn:disabled {
  opacity: 0.5;
  cursor: default;
}

.empty {
  margin: auto;
  color: var(--text-3);
  font-size: 13px;
}
</style>
