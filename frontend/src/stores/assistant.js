import { computed, ref } from 'vue'
import { askAssistant, clearAssistantHistory, fetchAssistantHistory, fetchAssistantMessage, streamAssistantMessage,
  fetchAssistantConversations, createAssistantConversation, deleteAssistantConversation, stopAssistantMessage, retryAssistantMessage } from '../api/assistant'
import { TOKEN_KEY } from '../api/http'
import { createAssistantPlayback } from '../utils/assistantPlayback'
import { showToast } from '../utils/toast'

// Module-level state survives route changes; the server owns the generation job.
const conversations = ref([])
const selectedId = ref(null)
const cache = ref({})
const sending = ref(false)
const stopping = ref(false)
const loaded = ref(false)
const pendingStartedAt = ref(0)
const pendingId = ref(null)
const activeConversationId = ref(null)
const messages = computed(() => cache.value[selectedId.value] || [])
const visibleMessages = computed(() => messages.value.filter(m => m.status !== 'SUPERSEDED' && (m.status !== 'PENDING' || Boolean(m.content))))
const selectedSending = computed(() => sending.value && String(activeConversationId.value) === String(selectedId.value))
const terminal = status => ['DONE', 'FAILED', 'STOPPED', 'SUPERSEDED'].includes(status)
let ownerToken, version = 0, initPromise = null, activeController = null, activePlayback = null
let initialized = false, historyRequest = 0

function ensureSession() {
  const token = localStorage.getItem(TOKEN_KEY)
  if (ownerToken !== token) {
    ownerToken = token; version++; historyRequest++
    activeController?.abort(); activePlayback?.cancel()
    activeController = null; activePlayback = null; initPromise = null; initialized = false
    conversations.value = []; selectedId.value = null; cache.value = {}; sending.value = false; stopping.value = false
    loaded.value = false; pendingStartedAt.value = 0; pendingId.value = null; activeConversationId.value = null
  }
  return version
}
const isCurrent = v => v === version && ownerToken === localStorage.getItem(TOKEN_KEY)
const same = (a, b) => a != null && b != null && String(a) === String(b)
function upsert(thread, message) {
  const rows = cache.value[thread] || []
  const index = rows.findIndex(m => same(m.id, message.id))
  if (index < 0) cache.value[thread] = [...rows, message].sort((a,b) => Number(a.id)-Number(b.id))
  else cache.value[thread] = rows.map((m,i) => i === index ? message : m)
}
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

async function followMessage(id, thread, v) {
  const controller = new AbortController()
  const playback = createAssistantPlayback((cache.value[thread] || []).find(m => same(m.id,id)), m => upsert(thread,m), () => isCurrent(v))
  activeController = controller; activePlayback = playback
  const timer = setTimeout(() => controller.abort(),160000)
  try {
    while (!controller.signal.aborted && isCurrent(v)) {
      try {
        const reply = await streamAssistantMessage(id, m => { if (isCurrent(v) && same(m.id,id)) playback.offer(m) }, controller.signal)
        await playback.finish(reply); return reply
      } catch (e) {
        if (!isCurrent(v) || controller.signal.aborted) break
        if ([401,403,404].includes(e.status)) throw e
        try {
          const snapshot = await fetchAssistantMessage(id)
          if (isCurrent(v) && snapshot) {
            playback.offer(snapshot)
            if (terminal(snapshot.status)) { await playback.finish(snapshot); return snapshot }
          }
        } catch(e) { if ([401,403,404].includes(e.status)) throw e }
        await sleep(1000)
      }
    }
    throw new Error('连接超时，回复仍可在历史对话中恢复')
  } finally {
    clearTimeout(timer); playback.cancel({flush:true})
    if (activeController === controller) activeController = null
    if (activePlayback === playback) activePlayback = null
  }
}

async function refreshConversations(v = ensureSession()) {
  const rows = await fetchAssistantConversations()
  if (isCurrent(v)) conversations.value = rows || []
}
async function recoverBackground() {
  const v = ensureSession()
  if (initialized) return
  if (initPromise) return initPromise
  const promise = (async () => {
    try {
      await refreshConversations(v)
      if (!isCurrent(v)) return
      initialized = true
      const current = conversations.value.find(c => c.pendingMessageId != null)
      if (current && !sending.value) {
        sending.value = true; activeConversationId.value = current.id; pendingId.value = current.pendingMessageId; pendingStartedAt.value = Date.now()
        void track(current.pendingMessageId,current.id,v)
      }
    } finally { if (isCurrent(v)) initPromise = null }
  })()
  initPromise = promise
  return promise
}
async function selectConversation(id, limit=100) {
  const v = ensureSession(), request = ++historyRequest
  selectedId.value = id; loaded.value = false
  try {
    const list = await fetchAssistantHistory(limit,id)
    if (!isCurrent(v) || request !== historyRequest) return
    const existing = new Map((cache.value[id] || []).map(m => [String(m.id),m]))
    const rows = (list || []).map(row => {
      const old = existing.get(String(row.id)); existing.delete(String(row.id))
      return old && row.status === 'PENDING' && (terminal(old.status) || (old.content || '').length > (row.content || '').length) ? old : row
    })
    // Keep newer placeholder/deltas if the history snapshot arrived before them.
    const maxId = Math.max(0,...rows.map(m => Number(m.id)))
    for (const row of existing.values()) if (Number(row.id) > maxId) rows.push(row)
    cache.value[id] = rows.sort((a,b)=>Number(a.id)-Number(b.id)); loaded.value = true
    const pending = rows.find(m => m.status === 'PENDING')
    if (pending && !sending.value) {
      sending.value = true; activeConversationId.value = id; pendingId.value = pending.id
      pendingStartedAt.value = Date.parse(pending.createdAt) || Date.now()
      void track(pending.id,id,v)
    }
  } catch(e) { if (isCurrent(v) && request === historyRequest) { loaded.value = false; throw e } }
}
async function newConversation() {
  const v = ensureSession(), created = await createAssistantConversation()
  if (!isCurrent(v)) return
  conversations.value = [created,...conversations.value.filter(c => !same(c.id,created.id))]
  await selectConversation(created.id)
}
async function loadHistory(_limit=100, preferredId=null) {
  const v = ensureSession()
  await recoverBackground()
  if (!isCurrent(v)) return
  const chosen = conversations.value.find(c => same(c.id,preferredId)) || conversations.value.find(c => same(c.id,selectedId.value)) || conversations.value[0]
  if (chosen) await selectConversation(chosen.id)
  else await newConversation()
}

async function track(id,thread,v) {
  try {
    const reply = await followMessage(id,thread,v)
    if (!isCurrent(v)) return null
    upsert(thread,reply)
    if (reply.status === 'DONE') {
      if (window.location.pathname !== '/assistant' || !same(selectedId.value,thread)) showToast('AI 助手已完成回复，返回助手即可查看')
      window.dispatchEvent(new Event('trainlog-notifications-updated'))
    }
    return reply
  } catch(error) {
    if (isCurrent(v)) {
      // A reconnect on the next visit is safe; never submit the question twice.
      initialized = false
      if (same(selectedId.value,thread)) loaded.value = false
      if (window.location.pathname === '/assistant') showToast(error.message || '连接中断，返回会话可继续查看','error')
    }
    return null
  } finally {
    if (isCurrent(v)) {
      sending.value = false; stopping.value = false; pendingId.value = null; activeConversationId.value = null; pendingStartedAt.value = 0
      void refreshConversations(v).catch(()=>{})
    }
  }
}
async function submit(question, retryId=null) {
  const v = ensureSession()
  if (sending.value || !selectedId.value) return null
  const thread = selectedId.value
  sending.value = true; activeConversationId.value = thread; pendingStartedAt.value = Date.now()
  try {
    const created = retryId != null ? await retryAssistantMessage(retryId) : await askAssistant(question,thread)
    if (!isCurrent(v)) return null
    if (retryId != null) {
      const old = (cache.value[thread] || []).find(m => same(m.id,retryId))
      if (old) upsert(thread,{...old,status:'SUPERSEDED'})
    }
    if (created?.userMessage) upsert(thread,created.userMessage)
    if (!created?.messageId) throw new Error('未收到生成任务编号')
    pendingId.value = created.messageId
    upsert(thread,{id:created.messageId,conversationId:thread,role:'ASSISTANT',content:'',status:'PENDING'})
    void refreshConversations(v).catch(()=>{})
    return await track(created.messageId,thread,v)
  } catch(e) {
    if (isCurrent(v)) { sending.value=false; activeConversationId.value=null; pendingId.value=null; pendingStartedAt.value=0; initialized=false }
    throw e
  }
}
async function send(question) {
  const content = String(question || '').trim()
  if (!content || sending.value) return null
  if (!selectedId.value) await loadHistory()
  return submit(content)
}
const retry = id => submit(null,id)
async function stop() {
  const v = ensureSession()
  if (!sending.value || !pendingId.value || stopping.value) return
  stopping.value=true
  try { await stopAssistantMessage(pendingId.value) } finally { if (isCurrent(v)) stopping.value=false }
}
async function clear() {
  const v=ensureSession(), id=selectedId.value
  if (selectedSending.value || !id) return
  await clearAssistantHistory(id)
  if (isCurrent(v)) cache.value[id]=[]
}
async function removeConversation(id) {
  const v=ensureSession()
  await deleteAssistantConversation(id)
  if (!isCurrent(v)) return
  delete cache.value[id]; conversations.value=conversations.value.filter(c=>!same(c.id,id))
  if (same(selectedId.value,id)) {
    selectedId.value=null
    if (conversations.value.length) await selectConversation(conversations.value[0].id)
    else await newConversation()
  }
}

export function useAssistant() {
  ensureSession()
  return { conversations, selectedId, messages, visibleMessages, sending, selectedSending, stopping, pendingId,
    activeConversationId, loaded, pendingStartedAt, loadHistory, recoverBackground, selectConversation, newConversation,
    send, retry, stop, clear, removeConversation }
}