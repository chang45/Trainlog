<script setup>
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { fetchRecognitionFailures, fetchRecognitionSuccesses, fetchRecognitionQueue, fetchUsers, retryRecognition, uploadRecognitionForUser } from '../api/admin'
import AppIcon from '../components/AppIcon.vue'
import { askConfirm } from '../utils/confirm'
import { showToast } from '../utils/toast'

const meals = { BREAKFAST: '早餐', LUNCH: '午餐', DINNER: '晚餐' }
const rows = ref([])
const total = ref(0)
const pages = ref(0)
const page = ref(1)
const loading = ref(true)
const retrying = ref('')
const error = ref('')
const tab = ref('FAILED')
const queue = ref(null)
let queueTimer = null
let queueLoading = false

async function loadQueue() {
  if (queueLoading) return
  queueLoading = true
  try { queue.value = await fetchRecognitionQueue() }
  catch { queue.value = null }
  finally { queueLoading = false }
}

// ==================== 代上传 ====================
const uploadOpen = ref(false)
const uploading = ref(false)
const uploadResult = ref('')
const users = ref([])
const uploadForm = reactive({ userId: '', mealType: 'LUNCH', eatenDate: todayStr(), file: null })

function todayStr() {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

async function openUpload() {
  uploadForm.file = null
  uploadForm.userId = ''
  uploadForm.mealType = 'LUNCH'
  uploadForm.eatenDate = todayStr()
  uploadResult.value = ''
  uploadOpen.value = true
  try {
    users.value = (await fetchUsers()) || []
    if (!uploadForm.userId && users.value.length) {
      uploadForm.userId = users.value[0].id
    }
  } catch (e) {
    showToast(e.message || '加载用户失败', 'error')
  }
}

function onUploadFile(event) {
  uploadForm.file = event.target.files?.[0] || null
}

async function submitUpload() {
  if (uploading.value) return
  if (!uploadForm.userId) {
    showToast('请选择用户', 'error')
    return
  }
  if (!uploadForm.file) {
    showToast('请选择图片', 'error')
    return
  }
  uploading.value = true
  try {
    const taskId = await uploadRecognitionForUser(
      uploadForm.userId,
      uploadForm.mealType,
      uploadForm.eatenDate,
      uploadForm.file
    )
    uploadResult.value = taskId || '已受理'
    showToast('上传成功，任务已受理')
    await load()
  } catch (e) {
    showToast(e.message || '上传失败', 'error')
  } finally {
    uploading.value = false
  }
}

function closeUpload() {
  uploadOpen.value = false
  uploadResult.value = ''
}

async function load(target = page.value) {
  void loadQueue()
  loading.value = true
  error.value = ''
  try {
    const result = tab.value === 'SUCCESS'
      ? await fetchRecognitionSuccesses(target)
      : await fetchRecognitionFailures(target)
    if (target > 1 && target > result.totalPages) return await load(Math.max(1, result.totalPages))
    page.value = target
    rows.value = result.items
    pages.value = result.totalPages
    total.value = result.total
  } catch (e) {
    error.value = e.message || '无法读取任务，请稍后刷新。'
  } finally {
    loading.value = false
  }
}

function switchTab(next) {
  if (tab.value === next) return
  tab.value = next
  page.value = 1
  load(1)
}

async function retry(task) {
  if (retrying.value || !task.retryable) return
  if (!await askConfirm({
    title: '重新识别这张照片？',
    message: '将使用原任务的图片和餐次重新识别，成功后自动写入该用户原日期的饮食记录。',
    confirmText: '重新识别'
  })) return
  retrying.value = task.taskId
  try {
    await retryRecognition(task)
    showToast('已重新排队，识别成功后会自动写入饮食记录')
  } catch (e) {
    showToast(e.message || '重试提交失败，请刷新后再试', 'error')
  } finally {
    await load()
    retrying.value = ''
  }
}

onMounted(() => {
  load()
  queueTimer = window.setInterval(loadQueue, 15000)
})
onUnmounted(() => window.clearInterval(queueTimer))
</script>

<template>
  <section class="failures">
    <header class="page-head">
      <div class="page-head-text">
        <h1 class="page-title">饮食识别死信管理</h1>
        <p class="page-sub">仅显示已停止自动重试的失败任务。重新排队后，任务会从列表移除。</p>
      </div>
      <div class="page-actions">
        <router-link class="btn btn-ghost btn-sm" to="/admin">用户管理</router-link>
        <button class="btn btn-sm" type="button" @click="openUpload">代上传</button>
        <button class="btn btn-sm" :disabled="loading || !!retrying" @click="load()">
          <AppIcon name="refresh" :size="15" /> 刷新
        </button>
      </div>
    </header>

    <div v-if="queue" class="queue-summary" aria-label="识别任务积压">
      <span>待投递 <strong>{{ queue.pending }}</strong></span>
      <span>已排队 <strong>{{ queue.queued }}</strong></span>
      <span>识别中 <strong>{{ queue.processing }}</strong></span>
      <span>最早待处理 <strong>{{ queue.oldestWaitingSeconds }} 秒</strong></span>
    </div>

    <div class="tabs">
      <button class="tab" :class="{ active: tab === 'FAILED' }" type="button" @click="switchTab('FAILED')">待处理</button>
      <button class="tab" :class="{ active: tab === 'SUCCESS' }" type="button" @click="switchTab('SUCCESS')">处理成功</button>
    </div>

    <article class="inbox" :aria-busy="loading">
      <div class="summary">
        <strong>{{ tab === 'SUCCESS' ? '处理成功' : '待处理' }} <span v-if="!error">{{ total }}</span></strong>
        <small>{{ tab === 'SUCCESS' ? '识别成功并已写入饮食记录的任务' : '收到 RabbitMQ 死信的任务会标记为“已收死信”' }}</small>
      </div>
      <p v-if="error" role="alert" class="empty">{{ error }}</p>
      <p v-else-if="loading && !rows.length" class="empty" role="status">正在读取任务…</p>
      <p v-else-if="!rows.length" class="empty" role="status">
        <AppIcon name="check-circle" :size="22" />
        {{ tab === 'SUCCESS' ? '还没有识别成功的任务' : '当前没有待处理的失败任务' }}
      </p>
      <template v-else>
        <div class="scroll">
          <table>
            <thead>
              <tr><th>任务 / 时间</th><th>用户 / 餐次</th><th>{{ tab === 'SUCCESS' ? '结果' : '失败原因' }}</th><th>本轮尝试</th><th>人工重试</th><th>操作</th></tr>
            </thead>
            <tbody>
              <tr v-for="item in rows" :key="item.taskId">
                <td>
                  <code :title="item.taskId">{{ item.taskId.slice(0, 8) }}…{{ item.taskId.slice(-4) }}</code>
                  <small>{{ item.updatedAt?.replace('T', ' ').slice(0, 19) }}</small>
                </td>
                <td>#{{ item.userId }}<small>{{ meals[item.mealType] || item.mealType }}</small></td>
                <td class="reason">
                  <template v-if="tab === 'SUCCESS'">
                    <span class="badge success">识别成功</span>
                    已写入饮食记录 #{{ item.recordId || '—' }}
                  </template>
                  <template v-else>
                    <span v-if="item.dlqReceivedAt" class="badge">已收死信</span>
                    {{ item.errorMessage || (item.retryable ? '识别未完成' : '历史任务未保存图片来源') }}
                  </template>
                </td>
                <td>{{ item.attemptCount || '—' }}</td>
                <td>{{ item.manualRetries }}</td>
                <td>
                  <template v-if="tab === 'FAILED'">
                    <button v-if="item.retryable" class="btn btn-ghost btn-sm"
                            :disabled="loading || !!retrying" @click="retry(item)">
                      {{ retrying === item.taskId ? '提交中…' : '重新识别' }}
                    </button>
                    <small v-else>需重新上传</small>
                  </template>
                  <template v-else>—</template>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <footer v-if="pages > 1">
          <button class="btn btn-ghost btn-sm" :disabled="page <= 1 || loading || !!retrying" @click="load(page - 1)">上一页</button>
          {{ page }} / {{ pages }}
          <button class="btn btn-ghost btn-sm" :disabled="page >= pages || loading || !!retrying" @click="load(page + 1)">下一页</button>
        </footer>
      </template>
    </article>

    <Teleport to="body">
      <div v-if="uploadOpen" class="modal" @click.self="closeUpload">
        <div class="modal-card">
          <template v-if="uploadResult">
            <div class="upload-success">
              <span class="success-icon">✓</span>
              <h2>上传成功，任务已受理</h2>
              <p class="modal-sub">任务 ID：<code>{{ uploadResult }}</code></p>
              <p class="modal-sub">
                识别完成后会自动写入该用户对应日期的饮食记录，可在饮食记录中查看。
              </p>
              <div class="modal-actions">
                <button class="btn" type="button" @click="closeUpload">完成</button>
              </div>
            </div>
          </template>
          <template v-else>
            <h2>代用户上传识别</h2>
            <p class="modal-sub">以指定用户身份创建一个新的识别任务，图片按餐次存入 OSS。</p>
            <label class="field">
              用户
              <select v-model="uploadForm.userId">
                <option v-for="u in users" :key="u.id" :value="u.id">
                  {{ u.username }}（#{{ u.id }}）
                </option>
              </select>
            </label>
            <label class="field">
              餐次
              <select v-model="uploadForm.mealType">
                <option value="BREAKFAST">早餐</option>
                <option value="LUNCH">午餐</option>
                <option value="DINNER">晚餐</option>
              </select>
            </label>
            <label class="field">
              日期
              <input v-model="uploadForm.eatenDate" type="date" />
            </label>
            <label class="field">
              图片
              <input type="file" accept="image/*" @change="onUploadFile" />
            </label>
            <div class="modal-actions">
              <button class="btn btn-ghost" type="button" @click="closeUpload">取消</button>
              <button
                class="btn"
                type="button"
                :disabled="uploading || !uploadForm.file || !uploadForm.userId"
                @click="submitUpload"
              >
                {{ uploading ? '上传中…' : '上传并识别' }}
              </button>
            </div>
          </template>
        </div>
      </div>
    </Teleport>
  </section>
</template>

<style scoped>
.queue-summary { display: flex; flex-wrap: wrap; gap: 10px 24px; padding: 12px 0; font-size: 13px; }
.queue-summary strong { margin-left: 4px; font-variant-numeric: tabular-nums; }
.failures { display: grid; gap: 20px; grid-template-columns: minmax(0, 1fr); }
.inbox { background: #fff; border: 1px solid var(--line, #ece8e2); border-radius: 18px; overflow: hidden; }
.summary, footer, .empty { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; padding: 18px 22px; }
.summary { justify-content: space-between; }

.tabs { display: flex; gap: 8px; flex-wrap: wrap; }
.tab {
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--line, #e6e2da);
  background: #fff;
  color: #8a8a8a;
  font-size: 13px;
  cursor: pointer;
}
.tab.active {
  background: linear-gradient(135deg, #f2542d, #de5530);
  border-color: transparent;
  color: #fff;
}
.badge.success { color: #2f7d5f; background: #eaf7ef; }
.summary span, .badge { color: #a93b17; background: #fff0e6; border-radius: 7px; padding: 3px 8px; font-size: 12px; }
.scroll { overflow: auto; }
table { width: 100%; border-collapse: collapse; font-size: 13px; text-align: left; white-space: nowrap; }
th, td { padding: 14px 20px; border-top: 1px solid #f0ede7; }
th { background: #faf9f6; color: #685f55; font-weight: 500; }
small { display: block; color: #776f66; font-size: 12px; line-height: 1.75; }
code { font-size: 13px; }
.reason { min-width: 210px; white-space: normal; line-height: 1.9; overflow-wrap: anywhere; }
.badge { margin-right: 4px; white-space: nowrap; }
footer { justify-content: flex-end; font-size: 13px; }
.empty { justify-content: center; padding: 56px 16px; color: #6d665d; }

.modal {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: rgba(10, 10, 10, 0.5);
  backdrop-filter: blur(3px);
}

.modal-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  width: min(460px, 100%);
  padding: 24px;
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 40px 100px -40px rgba(0, 0, 0, 0.6);
}

.modal-card h2 {
  font-size: 17px;
}

.modal-sub {
  font-size: 12.5px;
  color: #8a8a8a;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12.5px;
  color: #8a8a8a;
}

.field select,
.field input {
  padding: 8px 10px;
  border-radius: 9px;
  border: 1px solid #e6e2da;
  font-size: 13px;
  font-family: inherit;
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 6px;
}

.upload-success {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
  text-align: center;
}

.success-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: #eaf7ef;
  color: #2f7d5f;
  font-size: 22px;
  font-weight: 700;
}

.upload-success code {
  font-size: 12px;
  color: #6b6b6b;
  word-break: break-all;
}
</style>
