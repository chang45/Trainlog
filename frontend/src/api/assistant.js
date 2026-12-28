import { http, TOKEN_KEY, TOKEN_NAME_KEY, clearToken } from './http'
import { readSseMessages } from '../utils/sse'

/**
 * 提交提问（异步）：立即返回 { messageId, userMessage }。
 * 前端拿 messageId 订阅 SSE，直到 status 变成 DONE / FAILED。
 */
export function askAssistant(message, conversationId) {
  return http.post('/assistant/chat', { message, conversationId }, { timeout: 15000 }).then((res) => res.data)
}

export const fetchAssistantConversations = () => http.get('/assistant/conversations').then(res => res.data)
export const createAssistantConversation = () => http.post('/assistant/conversations').then(res => res.data)
export const deleteAssistantConversation = id => http.delete(`/assistant/conversations/${id}`).then(res => res.data)
export const stopAssistantMessage = id => http.post(`/assistant/message/${id}/stop`).then(res => res.data)
export const retryAssistantMessage = id => http.post(`/assistant/message/${id}/retry`).then(res => res.data)

/** 查单条消息（轮询生成结果） */
export function fetchAssistantMessage(id) {
  return http.get(`/assistant/message/${id}`).then((res) => res.data)
}

/** 使用 fetch 而非 EventSource，以支持项目自定义 JWT 请求头。 */
export async function streamAssistantMessage(id, onSnapshot, signal) {
  const token = localStorage.getItem(TOKEN_KEY)
  const tokenName = localStorage.getItem(TOKEN_NAME_KEY) || 'admin-token'
  const response = await fetch(`/api/assistant/stream/${encodeURIComponent(id)}`, {
    headers: { Accept: 'text/event-stream, application/json', ...(token ? { [tokenName]: token } : {}) },
    cache: 'no-store', signal
  })
  if (!response.ok || !response.headers.get('content-type')?.includes('text/event-stream')) {
    const error = await response.json().catch(() => ({}))
    if (response.status === 401 && localStorage.getItem(TOKEN_KEY) === token) {
      clearToken()
      window.location.replace('/login')
    }
    throw Object.assign(new Error(error.message || '流式连接失败'), { status: response.status })
  }
  if (!response.body) throw new Error('浏览器不支持流式响应')
  let terminal = null
  await readSseMessages(response.body, ({ event, data }) => {
    if (event !== 'message') return
    const message = JSON.parse(data)
    onSnapshot(message)
    if (['DONE', 'FAILED', 'STOPPED', 'SUPERSEDED'].includes(message.status)) {
      terminal = message
      return false
    }
  })
  if (!terminal) throw new Error('流式连接已断开')
  return terminal
}

/** 最近对话（正序） */
export function fetchAssistantHistory(limit = 20, conversationId) {
  return http.get('/assistant/history', { params: { limit, conversationId } }).then((res) => res.data)
}

/** 清空对话 */
export function clearAssistantHistory(conversationId) {
  return http.delete('/assistant/history', { params: { conversationId } }).then((res) => res.data)
}

/** 数据概览（欢迎页卡片） */
export function fetchAssistantOverview() {
  return http.get('/assistant/overview').then((res) => res.data)
}
