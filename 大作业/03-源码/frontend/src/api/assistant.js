import { http } from './http'

/**
 * 提交提问（异步）：立即返回 { messageId, userMessage }。
 * 前端拿 messageId 轮询 fetchAssistantMessage，直到 status 变成 DONE / FAILED。
 */
export function askAssistant(message) {
  return http.post('/assistant/chat', { message }, { timeout: 15000 }).then((res) => res.data)
}

/** 查单条消息（轮询生成结果） */
export function fetchAssistantMessage(id) {
  return http.get(`/assistant/message/${id}`).then((res) => res.data)
}

/** 最近对话（正序） */
export function fetchAssistantHistory(limit = 20) {
  return http.get('/assistant/history', { params: { limit } }).then((res) => res.data)
}

/** 清空对话 */
export function clearAssistantHistory() {
  return http.delete('/assistant/history').then((res) => res.data)
}

/** 数据概览（欢迎页卡片） */
export function fetchAssistantOverview() {
  return http.get('/assistant/overview').then((res) => res.data)
}
