import { computed, ref } from 'vue'
import {
  askAssistant,
  clearAssistantHistory,
  fetchAssistantHistory,
  fetchAssistantMessage
} from '../api/assistant'

/**
 * AI 助手对话状态（模块级单例）。
 *
 * 放在模块作用域而不是组件里：切换页面导致 AssistantView 卸载时，
 * 提交和轮询仍在继续，回来能看到进度和最终结果。
 */
const messages = ref([])
const sending = ref(false)
const loaded = ref(false)
const pendingStartedAt = ref(0)

/** 过滤掉 PENDING 占位消息，界面上用 typing 动画表示生成中 */
const visibleMessages = computed(() =>
  messages.value.filter((message) => message.status !== 'PENDING')
)

let loadingPromise = null

function sleep(ms) {
  return new Promise((resolve) => window.setTimeout(resolve, ms))
}

/**
 * 轮询助手回复，直到 DONE / FAILED。
 */
async function pollMessage(messageId, timeoutMs = 150000) {
  const start = Date.now()
  while (Date.now() - start < timeoutMs) {
    try {
      const message = await fetchAssistantMessage(messageId)
      if (message && (message.status === 'DONE' || message.status === 'FAILED')) return message
    } catch (error) {
      if (!/网络异常|请求超时/.test(error.message)) throw error
    }
    await sleep(1000)
  }
  throw new Error('生成超时，请稍后重试')
}

async function loadHistory(limit = 50) {
  if (loaded.value) {
    return
  }
  if (loadingPromise) {
    return loadingPromise
  }
  loadingPromise = (async () => {
    try {
      const list = await fetchAssistantHistory(limit)
      messages.value = list || []
      loaded.value = true
      const pending = messages.value.find(message => message.status === 'PENDING')
      if (pending && !sending.value) void resumePending(pending)
    } finally {
      loadingPromise = null
    }
  })()
  return loadingPromise
}

// 刷新页面后也重新跟踪服务端进行中的任务。
async function resumePending(pending) {
  sending.value = true
  pendingStartedAt.value = Date.parse(pending.createdAt) || Date.now()
  try {
    const reply = await pollMessage(pending.id)
    messages.value = messages.value.map(message => message.id === pending.id ? reply : message)
  } catch {
    loaded.value = false
  } finally {
    sending.value = false
    pendingStartedAt.value = 0
  }
}

async function send(question) {
  const content = (question || '').trim()
  if (!content || sending.value) return null

  sending.value = true
  pendingStartedAt.value = Date.now()

  try {
    const created = await askAssistant(content)

    // 用户消息立即显示
    if (created?.userMessage) {
      messages.value = messages.value.concat([created.userMessage])
    }

    if (!created?.messageId) {
      return null
    }

    // 助手占位（PENDING），界面上由 typing 动画表示
    messages.value = messages.value.concat([
      { id: created.messageId, role: 'ASSISTANT', content: '', status: 'PENDING' }
    ])

    const reply = await pollMessage(created.messageId)

    // 用真实回复替换占位消息
    const index = messages.value.findIndex((m) => m.id === created.messageId)
    if (index >= 0) {
      const next = messages.value.slice()
      next[index] = reply
      messages.value = next
    } else {
      messages.value = messages.value.concat([reply])
    }

    if (reply.status === 'FAILED') {
      throw new Error(reply.content || '生成失败')
    }
    return reply
  } finally {
    sending.value = false
    pendingStartedAt.value = 0
  }
}

async function clear() {
  await clearAssistantHistory()
  messages.value = []
  loaded.value = true
}

export function useAssistant() {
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
