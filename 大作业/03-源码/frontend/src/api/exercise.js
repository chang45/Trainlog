import { http } from './http'

/** 动作列表（可按肌群/类型筛选） */
export function fetchExercises(params = {}) {
  return http.get('/exercises', { params }).then((res) => res.data)
}

/** 动作详情 */
export function fetchExerciseDetail(id) {
  return http.get(`/exercises/${id}`).then((res) => res.data)
}

/** 设置教学视频（传空字符串表示清除） */
export function updateExerciseVideo(id, videoUrl) {
  return http.put(`/exercises/${id}/video`, { videoUrl }).then((res) => res.data)
}
