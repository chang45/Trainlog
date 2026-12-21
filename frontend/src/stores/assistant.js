import { computed, ref } from 'vue'
import {
  askAssistant,
  clearAssistantHistory,
  fetchAssistantHistory,
  fetchAssistantMessage,
  streamAssistantMessage
} from '../api/assistant'
import { TOKEN_KEY } from '../api/http'
import { createAssistantPlayback } from '../utils/assistantPlayback'

/**
 * AI 助手对话状态（模块级单例）。
 *
 * 放在模块作用域而不是组件里：切换页面导致 AssistantView 卸载时，
 * 提交和流式读取仍在继续，回来能看到进度和最终结果。
 */
const messages = ref([])
const sending = ref(false)
const loaded = ref(false)
const pendingStartedAt = ref(0)

/** 有正文的生成中消息直接显示；尚无正文时才显示等待动画。 */
const visibleMessages = computed(() =>
  messages.value.filter((message) => message.status !== 'PENDING' || Boolean(message.content))
)

let loadingPromise = null
let ownerToken
let sessionVersion = 0
let activeController = null
let activePlayback = null

function ensureSession() {
  const token = localStorage.getItem(TOKEN_KEY)
  if (ownerToken !== token) {
    ownerToken = token
    sessionVersion++
    activeController?.abort()
    activeController = null
    activePlayback?.cancel()
    activePlayback = null
    loadingPromise = null
    messages.value = []
    loaded.value = false
    sending.value = false
    pendingStartedAt.value = 0
  }
  return sessionVersion
}

function isCurrent(version) {
  return version === sessionVersion && ownerToken === localStorage.getItem(TOKEN_KEY)
}

function upsertMessage(message) {
  const index = messages.value.findIndex(item => item.id === message.id)
  if (index < 0) messages.value.push(message)
  else messages.value[index] = message
}

function sleep(ms) {
  return new Promise((resolve) => window.setTimeout(resolve, ms))
}

/**
 * 订阅同一条已持久化的消息；断线后重连获取完整快照，不重复提交问题。
 */
async function followMessage(messageId, version, timeoutMs = 160000) {
  const controller = new AbortController()
  const playback = createAssistantPlayback(
    messages.value.find(message => message.id === messageId),
    upsertMessage,
    () => isCurrent(version)
  )
  activePlayback = playback
  activeController = controller
  const timer = window.setTimeout(() => controller.abort(), timeoutMs)
  try {
    while (!controller.signal.aborted && isCurrent(version)) {
      try {
        const reply = await streamAssistantMessage(messageId, snapshot => {
          if (isCurrent(version) && snapshot.id === messageId) playback.offer(snapshot)
        }, controller.signal)
        await playback.finish(reply)
        return reply
      } catch (error) {
        if (!isCurrent(version) || controller.signal.aborted) break
        if (error.status === 401 || error.status === 403 || error.status === 404) throw error
        // 连接中断后先核对最终状态，再重新订阅，避免漏掉已结束的回复。
        try {
          const snapshot = await fetchAssistantMessage(messageId)
          if (isCurrent(version) && snapshot) {
            playback.offer(snapshot)
            if (snapshot.status === 'DONE' || snapshot.status === 'FAILED') {
              await playback.finish(snapshot)
              return snapshot
            }
          }
        } catch (error) {
          if (error.status === 401 || error.status === 403 || error.status === 404) throw error
        }
        await sleep(1000)
      }
    }
    throw new Error('连接超时，回复仍可在历史对话中恢复')
  } finally {
    window.clearTimeout(timer)
    playback.cancel({ flush: true })
    if (activePlayback === playback) activePlayback = null
    if (activeController === controller) activeController = null
  }
}

async function loadHistory(limit = 50) {
  const version = ensureSession()
  if (loaded.value) {
    return
  }
  if (loadingPromise) {
    return loadingPromise
  }
  const promise = (async () => {
    try {
      const list = await fetchAssistantHistory(limit)
      if (!isCurrent(version)) return
      messages.value = list || []
      loaded.value = true
      const pending = messages.value.find(message => message.status === 'PENDING')
      if (pending && !sending.value) void resumePending(pending, version)
    } finally {
      if (isCurrent(version)) loadingPromise = null
    }
  })()
  loadingPromise = promise
  return promise
}

// 刷新页面后也重新跟踪服务端进行中的任务。
async function resumePending(pending, version) {
  sending.value = true
  pendingStartedAt.value = Date.parse(pending.createdAt) || Date.now()
  try {
    const reply = await followMessage(pending.id, version)
    if (isCurrent(version)) upsertMessage(reply)
  } catch {
    if (isCurrent(version)) loaded.value = false
  } finally {
    if (isCurrent(version)) { sending.value = false; pendingStartedAt.value = 0 }
  }
}

async function send(question) {
  const version = ensureSession()
  const content = (question || '').trim()
  if (!content || sending.value) return null
  if (!loaded.value) await loadHistory()
  if (!isCurrent(version) || sending.value) return null

  sending.value = true
  pendingStartedAt.value = Date.now()

  try {
    const created = await askAssistant(content)
    if (!isCurrent(version)) return null

    // 用户消息立即显示
    if (created?.userMessage) {
      upsertMessage(created.userMessage)
    }

    if (!created?.messageId) {
      return null
    }

    upsertMessage({ id: created.messageId, role: 'ASSISTANT', content: '', status: 'PENDING' })
    const reply = await followMessage(created.messageId, version)
    if (!isCurrent(version)) return null
    upsertMessage(reply)

    if (reply.status === 'FAILED') {
      throw new Error('生成未完成，请查看已返回的内容')
    }
    return reply
  } catch (error) {
    if (isCurrent(version)) loaded.value = false
    throw error
  } finally {
    if (isCurrent(version)) { sending.value = false; pendingStartedAt.value = 0 }
  }
}

async function clear() {
  const version = ensureSession()
  if (sending.value) return
  await clearAssistantHistory()
  if (!isCurrent(version)) return
  messages.value = []
  loaded.value = true
}

export function useAssistant() {
  ensureSession()
  return {
    messages,
    visibleMessages,
    sending,
    loaded,
    pendingStartedAt,
    loadHistory,
    send,
    clear
  }
}
