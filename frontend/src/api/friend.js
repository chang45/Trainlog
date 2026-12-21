import { http } from './http'

/** 按用户名 / 昵称搜索用户 */
export function searchUsers(keyword) {
  return http.get('/friends/search', { params: { keyword } }).then((res) => res.data)
}

/** 发送好友申请 */
export function sendFriendRequest(friendId) {
  return http.post('/friends/request', { friendId }).then((res) => res.data)
}

/** 接受好友申请 */
export function acceptFriend(friendId) {
  return http.post('/friends/accept', { friendId }).then((res) => res.data)
}

/** 拒绝好友申请 */
export function rejectFriend(friendId) {
  return http.post('/friends/reject', { friendId }).then((res) => res.data)
}

/** 好友列表 */
export function listFriends() {
  return http.get('/friends').then((res) => res.data)
}

/** 我收到的待处理申请 */
export function listFriendRequests() {
  return http.get('/friends/requests').then((res) => res.data)
}

/** 删除好友 */
export function deleteFriend(friendId) {
  return http.delete(`/friends/${friendId}`).then((res) => res.data)
}
