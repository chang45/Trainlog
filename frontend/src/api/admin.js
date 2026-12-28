import { http } from './http'

export function fetchOperationLogMetrics() {
  return http.get('/admin/operation-logs/metrics').then(res => res.data)
}

/** 管理员：用户列表 */
export function fetchUsers(keyword) {
  return http.get('/admin/users', { params: { keyword: keyword || undefined } }).then((res) => res.data)
}

/** 确认密码仅用于页面校验。 */
export function resetUserPassword(id, newPassword) {
  return http.put('/admin/users/' + id + '/password', { newPassword })
}

/** 管理员：启用/禁用用户 */
export function setUserEnabled(id, enabled) {
  return http
    .put(`/admin/users/${id}/enabled`, null, { params: { enabled } })
    .then((res) => res.data)
}
export function setCoachEnabled(id, enabled) {
  return http.put(`/admin/users/${id}/coach`, null, { params: { enabled } }).then(res => res.data)
}

/** 授予管理员资格 */
export function grantAdminRole(id) {
  return http.put('/admin/users/' + id + '/admin').then(res => res.data)
}

// ==================== 动作 / 视频库 ====================

/** 管理员：动作列表（含视频） */
export function fetchAdminExercises() {
  return http.get('/admin/exercises').then((res) => res.data)
}

/** 管理员：新增动作 */
export function createAdminExercise(payload) {
  return http.post('/admin/exercises', payload).then((res) => res.data)
}

/** 管理员：编辑动作 */
export function updateAdminExercise(id, payload) {
  return http.put(`/admin/exercises/${id}`, payload).then((res) => res.data)
}

/** 管理员：删除动作 */
export function deleteAdminExercise(id) {
  return http.delete(`/admin/exercises/${id}`).then((res) => res.data)
}

/** 管理员：上传教学视频到 OSS */
export function uploadAdminVideo(file) {
  const formData = new FormData()
  formData.append('file', file)
  return http
    .post('/admin/upload/video', formData, { timeout: 180000 })
    .then((res) => res.data)
}

// 识别失败记录来自持久化任务，重试时校验当前人工重试次数。
export function fetchRecognitionFailures(page = 1) {
  return http.get('/admin/recognition-failures', { params: { page } }).then(res => res.data)
}

export function retryRecognition(task) {
  return http.post('/admin/recognition-failures/' + encodeURIComponent(task.taskId) + '/retry', null, {
    params: { manualRetries: task.manualRetries }
  })
}

/** 管理员代上传：选用户 + 餐次 + 日期 + 图片，创建该用户的识别任务 */
export function uploadRecognitionForUser(userId, mealType, eatenDate, file) {
  const formData = new FormData()
  formData.append('file', file)
  return http
    .post(
      `/admin/recognition-failures/upload?userId=${encodeURIComponent(userId)}&mealType=${encodeURIComponent(mealType)}&eatenDate=${encodeURIComponent(eatenDate)}`,
      formData,
      { timeout: 60000 }
    )
    .then((res) => res.data)
}

/** 识别成功任务列表 */
export function fetchRecognitionQueue() {
  return http.get('/admin/recognition-failures/queue').then(res => res.data)
}

export function fetchRecognitionSuccesses(page = 1) {
  return http.get('/admin/recognition-failures/successes', { params: { page } }).then((res) => res.data)
}
