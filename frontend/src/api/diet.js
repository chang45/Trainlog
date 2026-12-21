import { http } from './http'

export function fetchDietRecords(date) {
  return http.get('/diet/records', { params: { date } }).then((res) => res.data)
}

export function createDietRecord(payload) {
  return http.post('/diet/records', payload).then((res) => res.data)
}

export function deleteDietRecord(id) {
  return http.delete(`/diet/records/${id}`)
}

export function updateDietRecord(id, payload) {
  return http.put(`/diet/records/${id}`, payload).then((res) => res.data)
}

/** 上传饮食图片到 OSS（diet/{mealType}/日期/） */
export function uploadDietImage(blob, mealType) {
  const formData = new FormData()
  formData.append('file', blob, 'diet.jpg')
  return http
    .post(`/diet/upload?mealType=${encodeURIComponent(mealType)}`, formData, { timeout: 60000 })
    .then((res) => res.data)
}

/** 异步识别：返回 taskId，前端轮询 /diet/tasks/{taskId} */
export function recognizeDietAsync(payload) {
  return http.post('/diet/recognize/async', payload, { timeout: 30000 }).then((res) => res.data)
}

export function fetchRecognitionTask(taskId) {
  return http.get(`/diet/tasks/${taskId}`).then((res) => res.data)
}

/** 图片识别：{ mealType, imageBase64 }。视觉模型耗时可能超过默认 10s，单独放宽 */
export function recognizeDiet(payload) {
  return http.post('/diet/recognize', payload, { timeout: 60000 }).then((res) => res.data)
}
