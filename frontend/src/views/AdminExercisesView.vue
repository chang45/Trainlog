<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  createAdminExercise,
  deleteAdminExercise,
  fetchAdminExercises,
  updateAdminExercise,
  uploadAdminVideo
} from '../api/admin'
import { askConfirm } from '../utils/confirm'
import { exerciseMedia, getExerciseVideo, refreshExerciseMedia } from '../utils/exerciseVideo'
import { showToast } from '../utils/toast'
import { EXERCISE_GROUPS } from '../utils/workouts'

const exercises = ref([])
const loading = ref(true)
const dialogOpen = ref(false)
const editingId = ref(null)
const saving = ref(false)
const uploading = ref(false)

const MUSCLES = EXERCISE_GROUPS

const CATEGORIES = [
  { value: 'STRENGTH', label: '力量' },
  { value: 'CARDIO', label: '有氧' }
]

const DIFFICULTIES = [
  { value: 'BEGINNER', label: '入门' },
  { value: 'INTERMEDIATE', label: '进阶' },
  { value: 'ADVANCED', label: '高级' }
]

const MUSCLE_LABEL = Object.fromEntries(MUSCLES.map((m) => [m.value, m.label]))
const DIFFICULTY_LABEL = Object.fromEntries(DIFFICULTIES.map((d) => [d.value, d.label]))

const form = reactive({
  name: '',
  muscleGroup: 'CHEST',
  category: 'STRENGTH',
  difficulty: 'BEGINNER',
  equipment: '',
  description: '',
  tips: '',
  videoUrl: ''
})

watch(() => form.muscleGroup, group => {
  form.category = group === 'CARDIO' ? 'CARDIO' : 'STRENGTH'
}, { flush: 'sync' })
const preview = computed(() => {
  const item = exercises.value.find((row) => row.id === editingId.value)
  return item && (item.videoUrl || '') === form.videoUrl && item.name === form.name
    ? exerciseMedia(item).video
    : getExerciseVideo(form.videoUrl)
})
const withVideo = computed(() => exercises.value.filter(item => exerciseMedia(item).video).length)

async function load() {
  loading.value = true
  try {
    exercises.value = (await fetchAdminExercises()) || []
  } catch (e) {
    showToast(e.message || '加载动作失败', 'error')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    name: '',
    muscleGroup: 'CHEST',
    category: 'STRENGTH',
    difficulty: 'BEGINNER',
    equipment: '',
    description: '',
    tips: '',
    videoUrl: ''
  })
  dialogOpen.value = true
}

function openEdit(item) {
  refreshExerciseMedia(item).catch(() => showToast('预览地址刷新失败', 'error'))
  editingId.value = item.id
  Object.assign(form, {
    name: item.name || '',
    muscleGroup: item.muscleGroup || 'CHEST',
    category: item.category || 'STRENGTH',
    difficulty: item.difficulty || 'BEGINNER',
    equipment: item.equipment || '',
    description: item.description || '',
    tips: item.tips || '',
    videoUrl: item.videoUrl || ''
  })
  dialogOpen.value = true
}

async function save() {
  if (saving.value || uploading.value) return
  const videoUrl = form.videoUrl.trim()
  if (videoUrl && !getExerciseVideo(videoUrl)) {
    showToast('请输入可直接播放的动画文件地址', 'error')
    return
  }
  saving.value = true
  try {
    const payload = { ...form, videoUrl }
    if (editingId.value) {
      await updateAdminExercise(editingId.value, payload)
      showToast('动作已更新')
    } else {
      await createAdminExercise(payload)
      showToast('动作已添加')
    }
    dialogOpen.value = false
    await load()
  } catch (e) {
    showToast(e.message || '保存失败', 'error')
  } finally {
    saving.value = false
  }
}

async function remove(item) {
  const ok = await askConfirm({
    title: '删除动作',
    message: `确定删除「${item.name}」吗？删除后不可恢复。`,
    confirmText: '删除'
  })
  if (!ok) return
  try {
    await deleteAdminExercise(item.id)
    showToast('已删除')
    await load()
  } catch (e) {
    showToast(e.message || '删除失败', 'error')
  }
}

async function onVideoFile(event) {
  const file = event.target.files && event.target.files[0]
  if (!file) return
  uploading.value = true
  try {
    const url = await uploadAdminVideo(file)
    form.videoUrl = url
    showToast('视频已上传至 OSS')
  } catch (e) {
    showToast(e.message || '上传失败', 'error')
  } finally {
    uploading.value = false
    event.target.value = ''
  }
}

onMounted(load)
</script>

<template>
  <section class="admin">
    <header class="page-head">
      <div class="page-head-text">
        <h1 class="page-title">动作 / 视频库管理</h1>
        <p class="page-sub">共 {{ exercises.length }} 个动作 · {{ withVideo }} 个已配视频</p>
      </div>
      <div class="page-actions">
        <router-link class="btn btn-ghost btn-sm" to="/admin/recognition-failures">识别死信</router-link>
        <router-link class="btn btn-ghost btn-sm" to="/admin">用户管理</router-link>
        <button class="btn" type="button" @click="openCreate">新增动作</button>
      </div>
    </header>

    <p v-if="loading" class="empty">加载中…</p>

    <div v-else class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>ID</th>
            <th>动作</th>
            <th>肌群</th>
            <th>分类</th>
            <th>难度</th>
            <th>视频</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in exercises" :key="item.id">
            <td class="mono">{{ item.id }}</td>
            <td>
              <b>{{ item.name }}</b>
              <div v-if="item.equipment" class="sub">{{ item.equipment }}</div>
            </td>
            <td>{{ MUSCLE_LABEL[item.muscleGroup] || item.muscleGroup }}</td>
            <td>{{ item.category === 'CARDIO' ? '有氧' : '力量' }}</td>
            <td>{{ DIFFICULTY_LABEL[item.difficulty] || item.difficulty }}</td>
            <td>
              <span v-if="exerciseMedia(item).video" class="video-ok">{{ exerciseMedia(item).builtIn ? '内置解剖' : item.playbackUrl ? 'OSS' : '已配' }}</span>
              <span v-else class="video-none">无</span>
            </td>
            <td class="ops">
              <button class="text-button" type="button" @click="openEdit(item)">编辑</button>
              <button class="text-button danger" type="button" @click="remove(item)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 新增/编辑弹窗 -->
    <Teleport to="body">
      <div v-if="dialogOpen" class="modal" @click.self="dialogOpen = false">
        <div class="modal-card">
          <h2>{{ editingId ? '编辑动作' : '新增动作' }}</h2>

          <div class="form-grid">
            <label class="field">
              <span>动作名称 *</span>
              <input v-model="form.name" type="text" placeholder="如：杠铃卧推" />
            </label>
            <label class="field">
              <span>目标肌群 *</span>
              <select v-model="form.muscleGroup">
                <option v-for="m in MUSCLES" :key="m.value" :value="m.value">{{ m.label }}</option>
              </select>
            </label>
            <label class="field">
              <span>分类 *</span>
              <select v-model="form.category" disabled>
                <option v-for="c in CATEGORIES" :key="c.value" :value="c.value">{{ c.label }}</option>
              </select>
            </label>
            <label class="field">
              <span>难度 *</span>
              <select v-model="form.difficulty">
                <option v-for="d in DIFFICULTIES" :key="d.value" :value="d.value">{{ d.label }}</option>
              </select>
            </label>
            <label class="field">
              <span>器械</span>
              <input v-model="form.equipment" type="text" placeholder="如：杠铃、卧推凳" />
            </label>
            <div class="field field-full">
              <label for="exercise-video-url">教学动画</label>
              <input id="exercise-video-url" v-model="form.videoUrl" type="text" inputmode="url" placeholder="输入视频地址，或选择文件上传至 OSS" />
              <video v-if="preview" :src="preview" aria-label="教学动画预览" class="video-preview" controls playsinline preload="none"></video>
              <div class="video-upload">
                <input aria-label="上传教学动画到 OSS" type="file" accept="video/*" :disabled="uploading" @change="onVideoFile" />
                <span v-if="uploading" class="uploading">正在上传至 OSS…</span>
              </div>
            </div>
            <label class="field field-full">
              <span>动作简介</span>
              <textarea v-model="form.description" rows="2"></textarea>
            </label>
            <label class="field field-full">
              <span>动作要点（用；分隔）</span>
              <textarea v-model="form.tips" rows="2" placeholder="肩胛骨后收；下放到乳头附近"></textarea>
            </label>
          </div>

          <div class="modal-actions">
            <button class="btn btn-ghost" type="button" @click="dialogOpen = false">取消</button>
            <button class="btn" type="button" :disabled="saving || uploading" @click="save">
              {{ saving ? '保存中…' : '保存' }}
            </button>
          </div>
        </div>
      </div>
    </Teleport>
  </section>
</template>

<style scoped>
.admin {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.admin-table-wrap {
  overflow-x: auto;
  border-radius: 14px;
  border: 1px solid var(--line, #e6e2da);
  background: #fff;
}

.admin-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.admin-table th,
.admin-table td {
  padding: 12px 14px;
  text-align: left;
  border-bottom: 1px solid #f3efe8;
  white-space: nowrap;
}

.admin-table th {
  font-weight: 600;
  color: var(--muted, #8a8a8a);
  background: #faf8f4;
}

.admin-table tr:last-child td {
  border-bottom: none;
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  color: #6b6b6b;
}

.sub {
  font-size: 11.5px;
  color: var(--muted, #8a8a8a);
  font-weight: 400;
}

.video-ok {
  padding: 2px 8px;
  border-radius: 999px;
  background: #eaf7ef;
  color: #2f7d4f;
  font-size: 11.5px;
}

.video-none {
  padding: 2px 8px;
  border-radius: 999px;
  background: #f3f2ef;
  color: #9a9e96;
  font-size: 11.5px;
}

.ops {
  display: flex;
  gap: 12px;
}

.text-button.danger {
  color: #b42318;
}

.empty {
  color: var(--muted, #8a8a8a);
  font-size: 13px;
}

/* 弹窗 */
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
  width: min(680px, 100%);
  max-height: 88vh;
  overflow-y: auto;
  padding: 24px;
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 40px 100px -40px rgba(0, 0, 0, 0.6);
}

.modal-card h2 {
  font-size: 18px;
  margin-bottom: 16px;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12.5px;
  color: var(--muted, #8a8a8a);
}

.field-full {
  grid-column: 1 / -1;
}

.field input,
.field select,
.field textarea {
  padding: 8px 10px;
  border-radius: 9px;
  border: 1px solid var(--line, #e6e2da);
  font-size: 13px;
  font-family: inherit;
  outline: none;
  color: #333;
}

.field input:focus,
.field select:focus,
.field textarea:focus {
  border-color: var(--accent, #de5530);
  box-shadow: 0 0 0 3px rgba(222, 85, 48, 0.1);
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 18px;
}

.video-preview {
  width: min(100%, 320px);
  aspect-ratio: 16 / 9;
  background: #161a22;
  border-radius: 10px;
  margin-top: 6px;
}

.video-upload {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.video-upload input[type="file"] {
  font-size: 12px;
}

.uploading {
  font-size: 12px;
  color: var(--accent, #de5530);
}
</style>
