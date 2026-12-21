import { computed, ref } from 'vue'
import { fetchRecognitionTask, recognizeDietAsync, uploadDietImage } from '../api/diet'
import { getUser } from '../api/http'
import { compressImage } from '../utils/image'
import { showToast } from '../utils/toast'

const STORAGE_KEY = 'trainlog.dietRecognition'
const POLL_INTERVAL = 1500
const BACKGROUND_INTERVAL = 6000
const FAST_CHECKS = 40

function currentUserId() {
  const user = getUser()
  return String(user?.id ?? user?.username ?? '')
}

function restoreTask() {
  try {
    const saved = JSON.parse(sessionStorage.getItem(STORAGE_KEY) || 'null')
    if (saved?.userId === currentUserId() && saved.taskId && saved.date && saved.mealType) {
      return saved
    }
  } catch (_) {
    // 无效缓存不影响饮食页加载。
  }
  sessionStorage.removeItem(STORAGE_KEY)
  return null
}

// 模块状态在路由切换时不会销毁，任务编号同时保存到当前浏览器会话。
const pending = ref(restoreTask())
const completed = ref(null)
let pollPromise = null

function finish(task, status, message) {
  if (pending.value !== task) return
  pending.value = null
  sessionStorage.removeItem(STORAGE_KEY)
  completed.value = { status, date: task.date, mealType: task.mealType, time: Date.now() }
  showToast(message, status === 'SUCCESS' ? 'success' : 'error')
}

function sleep(delay) {
  return new Promise(resolve => window.setTimeout(resolve, delay))
}

/** data URL → Blob，用于上传到 OSS */
function base64ToBlob(dataUrl) {
  const [head, body] = dataUrl.split(',')
  const mime = (head.match(/data:([^;]+)/) || [])[1] || 'image/jpeg'
  const binary = atob(body)
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i)
  }
  return new Blob([bytes], { type: mime })
}

function resumeRecognition() {
  const task = pending.value
  if (!task?.taskId || pollPromise) return pollPromise

  pollPromise = (async () => {
    // 终态由服务端决定，长任务降低轮询频率，避免在退避期间提示失败并重复提交。
    for (let i = 0; pending.value === task; i += 1) {
      await sleep(i < FAST_CHECKS ? POLL_INTERVAL : BACKGROUND_INTERVAL)
      if (pending.value !== task) return
      if (task.userId !== currentUserId()) {
        pending.value = null
        sessionStorage.removeItem(STORAGE_KEY)
        return
      }
      try {
        const result = await fetchRecognitionTask(task.taskId)
        if (pending.value !== task) return
        if (result.status === 'PENDING' && result.attemptCount > 0) {
          task.progress = '识别暂未完成，等待自动重试…'
        } else if (result.status === 'QUEUED' || result.status === 'PENDING') {
          task.progress = '照片已提交，正在排队…'
        } else {
          task.progress = result.attemptCount > 1
            ? '正在进行第 ' + result.attemptCount + ' 次识别…'
            : 'AI 正在识别这张照片…'
        }
        if (result.status === 'SUCCESS') {
          finish(task, 'SUCCESS', '识别完成，已自动加入饮食记录')
          return
        }
        if (result.status === 'FAILED') {
          finish(task, 'FAILED', result.errorMessage || '识别失败，请换一张图重试')
          return
        }
      } catch {
        // 临时断网不代表任务失败，恢复连接后继续查同一任务。
        if (pending.value === task) task.progress = '正在重新连接，识别任务已保留…'
      }
    }
  })().finally(() => {
    pollPromise = null
    if (pending.value?.taskId && pending.value !== task) void resumeRecognition()
  })
  return pollPromise
}

async function startRecognition(file, mealType, date) {
  if (pending.value) return

  const task = { userId: currentUserId(), mealType, date, taskId: null }
  pending.value = task
  const currentTask = pending.value
  completed.value = null
  try {
    const imageBase64 = await compressImage(file)
    // 先上传到 OSS（diet/{mealType}/日期/），识别时用 URL
    const blob = base64ToBlob(imageBase64)
    const imageUrl = await uploadDietImage(blob, mealType)
    const requestId = Array.from(crypto.getRandomValues(new Uint8Array(16)), b => b.toString(16).padStart(2, '0')).join('')
    const payload = { mealType, imageUrl, eatenDate: date, requestId }
    // 网络超时可能是响应丢失，重试必须沿用原请求编号。
    let taskId
    try {
      taskId = await recognizeDietAsync(payload)
    } catch (error) {
      if (!/网络异常|请求超时/.test(error.message)) throw error
      await sleep(1000)
      taskId = await recognizeDietAsync(payload)
    }
    if (!taskId) throw new Error('未收到识别任务编号，请重试')
    currentTask.taskId = taskId
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(currentTask))
    showToast('已提交识别，正在后台处理…')
    void resumeRecognition()
  } catch (error) {
    finish(currentTask, 'FAILED', error.message || '图片识别提交失败')
  }
}

export function useDietRecognition() {
  if (pending.value && pending.value.userId !== currentUserId()) {
    pending.value = null
    sessionStorage.removeItem(STORAGE_KEY)
  }
  return {
    pending,
    completed,
    recognizing: computed(() => Boolean(pending.value)),
    startRecognition,
    resumeRecognition
  }
}
