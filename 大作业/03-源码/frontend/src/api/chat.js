import { http } from './http'

/** 发送消息 */
export function sendMessage(payload) {
  return http.post('/chat/send', payload).then((res) => res.data)
}

/**
 * 会话消息（旧 -> 新）。
 * - 翻历史：传 beforeId
 * - 轮询新消息：传 afterId（上一次最后一条的 id）
 */
export function fetchHistory(friendId, { beforeId, afterId, size = 20 } = {}) {
  return http
    .get('/chat/history', { params: { friendId, beforeId, afterId, size } })
    .then((res) => res.data)
}

/** 未读消息数 */
export function markMessagesRead(friendId, throughId) {
  return http.post('/chat/read', null, { params: { friendId, throughId } }).then(res => res.data)
}

export function fetchUnreadCount() {
  return http.get('/chat/unread').then((res) => res.data)
}
