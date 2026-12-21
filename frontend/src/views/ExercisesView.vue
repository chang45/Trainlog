<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { fetchExercises, updateExerciseVideo } from '../api/exercise'
import { getExerciseVideo, refreshExerciseMedia } from '../utils/exerciseVideo'
import { showToast } from '../utils/toast'

const exercises = ref([])
const loading = ref(true)
const group = ref('')
const detail = ref(null)
const dialog = ref(null)
const showAngles = ref(true)
const hasAngles = computed(() => Boolean(detail.value?.anglesPlaybackUrl))
const viewingAngles = computed(() => hasAngles.value && showAngles.value)
const video = computed(() => viewingAngles.value
  ? detail.value.anglesPlaybackUrl
  : getExerciseVideo(detail.value?.playbackUrl || detail.value?.videoUrl))
const poster = computed(() => viewingAngles.value
  ? detail.value.anglesPosterUrl
  : detail.value?.posterUrl || detail.value?.coverUrl)
const ossAnimation = computed(() => Boolean(detail.value?.playbackUrl))
const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)')
const playbackFailed = ref(false)
const videoStatus = computed(() => playbackFailed.value ? '动画加载失败，请稍后再试。' : '这个动作暂无教学动画。')

// 设置视频
const editingVideo = ref(false)
const videoInput = ref('')
const videoError = ref('')
const savingVideo = ref(false)

const GROUPS = [
  { value: '', label: '全部' },
  { value: 'CHEST', label: '胸' },
  { value: 'BACK', label: '背' },
  { value: 'LEG', label: '腿' },
  { value: 'SHOULDER', label: '肩' },
  { value: 'ARM', label: '手臂' },
  { value: 'CORE', label: '核心' },
  { value: 'CARDIO', label: '有氧' }
]

const MUSCLE_LABEL = {
  CHEST: '胸',
  BACK: '背',
  LEG: '腿',
  SHOULDER: '肩',
  ARM: '手臂',
  CORE: '核心',
  CARDIO: '有氧'
}

const DIFFICULTY_LABEL = {
  BEGINNER: '入门',
  INTERMEDIATE: '进阶',
  ADVANCED: '高级'
}

const filtered = computed(() =>
  group.value ? exercises.value.filter((item) => item.muscleGroup === group.value) : exercises.value
)

async function load() {
  loading.value = true
  try {
    exercises.value = (await fetchExercises()) || []
  } catch (e) {
    showToast(e.message || '加载动作失败', 'error')
  } finally {
    loading.value = false
  }
}

/** 要点用；分隔 */
function tipList(item) {
  if (!item || !item.tips) return []
  return item.tips.split('；').filter(Boolean)
}

async function openDetail(item) {
  try {
    await refreshExerciseMedia(item)
  } catch (e) {
    showToast(e.message || '教学动画加载失败', 'error')
    return
  }
  showAngles.value = true
  detail.value = item
  editingVideo.value = false
  await nextTick()
  dialog.value?.showModal()
}

async function onPlaybackError() {
  const item = detail.value
  const failedUrl = video.value
  try {
    await refreshExerciseMedia(item)
  } catch {
    // 获取新地址失败时沿用播放器的错误提示。
  }
  if (item === detail.value && video.value === failedUrl) playbackFailed.value = true
}

function closeDetail() {
  detail.value = null
  editingVideo.value = false
}

function startEditVideo() {
  videoInput.value = detail.value?.videoUrl || ''
  videoError.value = ''
  editingVideo.value = true
}

async function saveVideo() {
  if (savingVideo.value || !detail.value) return
  const id = detail.value.id
  const url = videoInput.value.trim()
  if (url && !getExerciseVideo(url)) {
    videoError.value = '请输入可直接播放的动画文件地址'
    return
  }
  videoError.value = ''
  savingVideo.value = true
  try {
    const updated = await updateExerciseVideo(id, url)
    const index = exercises.value.findIndex((item) => item.id === updated.id)
    if (index >= 0) {
      exercises.value[index] = updated
    }
    if (detail.value?.id === id) {
      detail.value = updated
      editingVideo.value = false
    }
    showToast('视频已保存')
  } catch (e) {
    if (detail.value?.id === id) {
      videoError.value = e.message || '保存失败'
    }
  } finally {
    savingVideo.value = false
  }
}

watch(video, () => {
  playbackFailed.value = false
})

onMounted(load)
</script>

<template>
  <section class="exercises">
    <header class="page-head">
      <div class="page-head-text">
        <h1 class="page-title">动作库</h1>
        <p class="page-sub">共 {{ exercises.length }} 个动作 · 点击卡片观看教学动画</p>
      </div>
    </header>

    <div class="group-tabs">
      <button
        v-for="item in GROUPS"
        :key="item.value"
        type="button"
        class="group-tab"
        :class="{ active: group === item.value }"
        @click="group = item.value"
      >
        {{ item.label }}
      </button>
    </div>

    <p v-if="loading" class="empty">加载中…</p>
    <p v-else-if="!filtered.length" class="empty">没有找到动作</p>

    <div v-else class="exercise-grid">
      <button
        v-for="item in filtered"
        :key="item.id"
        type="button"
        class="exercise-card"
        @click="openDetail(item)"
      >
        <div v-if="item.coverUrl || getExerciseVideo(item.videoUrl)" class="ex-cover">
          <img
            v-if="item.anglesPosterUrl || item.posterUrl || item.coverUrl"
            :src="item.anglesPosterUrl || item.posterUrl || item.coverUrl"
            alt=""
            loading="lazy"
            @error="refreshExerciseMedia(item).catch(() => {})"
          />
          <span v-if="getExerciseVideo(item.videoUrl)" class="ex-play" role="img" aria-label="有教学动画"></span>
        </div>
        <div class="ex-body">
          <div class="ex-card-title">
            <b>{{ item.name }}</b>
            <span class="ex-diff" :class="'diff-' + item.difficulty">
              {{ DIFFICULTY_LABEL[item.difficulty] }}
            </span>
          </div>
          <span class="ex-meta">{{ MUSCLE_LABEL[item.muscleGroup] }} · {{ item.equipment || '自重' }}</span>
        </div>
      </button>
    </div>

    <!-- 详情弹窗 -->
    <Teleport to="body">
      <dialog
        v-if="detail"
        ref="dialog"
        class="ex-modal"
        aria-labelledby="exercise-title"
        @click.self="dialog?.close()"
        @close="closeDetail"
      >
        <article class="ex-modal-card">
          <header class="ex-head">
            <h2 id="exercise-title" class="ex-title">{{ detail.name }}</h2>
            <p class="ex-modal-meta">
              {{ MUSCLE_LABEL[detail.muscleGroup] }} · {{ DIFFICULTY_LABEL[detail.difficulty] }} ·
              {{ detail.equipment || '自重' }}
            </p>
            <button class="ex-close" type="button" aria-label="关闭" @click="dialog?.close()">×</button>
          </header>

          <div class="ex-detail">
            <div class="ex-detail-main">
              <div v-if="video && !playbackFailed" class="ex-video">
                <video
                  :key="video"
                  :src="video"
                  :poster="poster || undefined"
                  :aria-label="`${detail.name}教学动画`"
                  :autoplay="ossAnimation && !reducedMotion.matches"
                  :muted="ossAnimation"
                  controls
                  playsinline
                  loop
                  preload="metadata"
                  @error="onPlaybackError"
                ></video>
              </div>
              <p v-else class="ex-video-status">{{ videoStatus }}</p>

              <div class="ex-video-actions">
                <div v-if="hasAngles && !editingVideo" class="ex-angle-options" role="group" aria-label="深蹲演示">
                  <button type="button" :aria-pressed="showAngles" @click="showAngles = true">双视角对照</button>
                  <button type="button" :aria-pressed="!showAngles" @click="showAngles = false">三视角解剖</button>
                </div>
                <button v-if="!editingVideo" type="button" class="ex-btn-ghost" @click="startEditVideo">
                  {{ video ? '更换动画' : '添加教学动画' }}
                </button>
                <form v-else class="ex-video-form" @submit.prevent="saveVideo">
                  <input
                    v-model="videoInput"
                    type="text"
                    inputmode="url"
                    aria-label="教学动画地址"
                    placeholder="粘贴 MP4 动画文件地址"
                  />
                  <button type="submit" class="ex-btn-primary" :disabled="savingVideo">
                    {{ savingVideo ? '保存中…' : '保存' }}
                  </button>
                  <button type="button" class="ex-btn-ghost" @click="editingVideo = false">取消</button>
                  <p v-if="videoError" class="ex-video-error" role="alert">{{ videoError }}</p>
                </form>
              </div>
            </div>

            <div v-if="viewingAngles || detail.description || tipList(detail).length" class="ex-detail-info">
              <p v-if="viewingAngles" class="ex-angle-note">
                左侧为斜前方，右侧为正面。两段演示的站距略有不同，可对照观察膝盖与脚尖的方向。
                <a href="https://www.bilibili.com/video/BV1pio3B2EhT/" target="_blank" rel="noopener noreferrer">查看原片 ↗</a>
              </p>
              <p v-else-if="hasAngles" class="ex-angle-note">
                视频依次展示斜前方、侧面和背面。橙红色标出主要发力肌群。
              </p>
              <p v-if="detail.description" class="ex-modal-desc">{{ detail.description }}</p>

              <div v-if="tipList(detail).length" class="ex-tips">
                <h3>动作要点</h3>
                <ul>
                  <li v-for="(tip, index) in tipList(detail)" :key="index">{{ tip }}</li>
                </ul>
              </div>
            </div>
          </div>
        </article>
      </dialog>
    </Teleport>
  </section>
</template>

<style scoped>
.exercises {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.group-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.group-tab {
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--line, #e6e2da);
  background: #fff;
  color: var(--muted, #8a8a8a);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.18s var(--ease-out, ease-out);
}

.group-tab:hover {
  border-color: #f3c8ba;
  color: var(--accent, #de5530);
}

.group-tab.active {
  background: linear-gradient(135deg, #f2542d, #de5530);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px -10px rgba(222, 85, 48, 0.6);
}

.exercise-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 14px;
}

.exercise-card {
  display: flex;
  flex-direction: column;
  padding: 0;
  text-align: left;
  border-radius: 16px;
  border: 1px solid var(--line, #e6e2da);
  background: #fff;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.18s var(--ease-out, ease-out), box-shadow 0.18s var(--ease-out, ease-out),
    border-color 0.18s var(--ease-out, ease-out);
}

.exercise-card:hover {
  transform: translateY(-3px);
  border-color: #f3c8ba;
  box-shadow: 0 16px 34px -24px rgba(27, 28, 26, 0.45);
}

.ex-cover {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  aspect-ratio: 16 / 9;
  background: #151922;
}

.ex-cover img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.ex-play {
  position: absolute;
  right: 10px;
  bottom: 10px;
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: rgba(12, 15, 22, 0.6);
  border: 1px solid rgba(255, 255, 255, 0.45);
  color: #fff;
}

.ex-play::before {
  content: '';
  margin-left: 3px;
  border-block: 5px solid transparent;
  border-left: 8px solid currentColor;
}

.ex-diff {
  font-size: 11px;
  flex-shrink: 0;
  color: var(--muted, #8a8a8a);
}

.ex-diff.diff-BEGINNER {
  color: #2f7d4f;
}

.ex-diff.diff-INTERMEDIATE {
  color: #b7791f;
}

.ex-diff.diff-ADVANCED {
  color: #b42318;
}

.ex-body {
  display: flex;
  flex-direction: column;
  gap: 3px;
  width: 100%;
  padding: 12px 14px 14px;
}

.ex-card-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.ex-body b {
  font-size: 14px;
}

.ex-meta {
  font-size: 12px;
  color: var(--muted, #8a8a8a);
}

.empty {
  color: var(--muted, #8a8a8a);
  font-size: 13px;
  padding: 20px 0;
}

/* 弹窗 */
.ex-modal {
  width: min(1120px, calc(100% - 32px));
  max-height: 88dvh;
  margin: auto;
  padding: 0;
  border: none;
  border-radius: 20px;
  color: inherit;
  background: #fff;
  box-shadow: 0 40px 100px -40px rgba(0, 0, 0, 0.6);
}

.ex-modal::backdrop {
  background: rgba(10, 10, 10, 0.55);
  backdrop-filter: blur(4px);
}

.ex-modal-card {
  position: relative;
  padding: 24px;
}

.ex-close {
  position: absolute;
  top: 14px;
  right: 14px;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  border: none;
  background: #f3efe8;
  color: #6b6b6b;
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  transition: background 0.16s ease-out;
}

.ex-close:hover {
  background: #eae4da;
}

.ex-title {
  font-size: 20px;
  margin-bottom: 6px;
}

.ex-detail {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 286px);
  gap: 18px 22px;
  align-items: start;
}

.ex-detail-main {
  min-width: 0;
}

.ex-head {
  padding-right: 34px;
}

.ex-modal-meta {
  font-size: 12.5px;
  color: var(--muted, #8a8a8a);
  margin-bottom: 12px;
}

.ex-modal-desc {
  font-size: 13.5px;
  line-height: 1.7;
  color: #4a4a4a;
  margin-bottom: 16px;
}

.ex-video {
  border-radius: 14px;
  overflow: hidden;
  background: #0f0f0f;
  aspect-ratio: 16 / 9;
  display: flex;
  align-items: center;
  justify-content: center;
}

.ex-video video {
  width: 100%;
  height: 100%;
  border: none;
}

.ex-video-status {
  padding: 24px 16px;
  border-radius: 14px;
  background: #f7f1ea;
  color: #6b6158;
  font-size: 13px;
  text-align: center;
}

/* 设置视频 */
.ex-video-actions {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.ex-angle-options {
  display: inline-flex;
  padding: 3px;
  border-radius: 12px;
  background: #f3f3f1;
}

.ex-angle-options button {
  padding: 7px 12px;
  border: 0;
  background: transparent;
  border-radius: 9px;
  color: #595957;
  font-size: 13px;
  cursor: pointer;
}

.ex-angle-options button[aria-pressed="true"] {
  background: #fff;
  color: #bd421d;
  font-weight: 600;
  box-shadow: 0 1px 4px #15151515;
}

.ex-angle-note {
  margin: 0 0 14px;
  padding: 12px 14px;
  background: #fff5ef;
  border-radius: 12px;
  font-size: 13px;
  line-height: 1.7;
  color: #584038;
}

.ex-angle-note a {
  white-space: nowrap;
  color: #ab3918;
}

.ex-btn-ghost {
  margin-left: auto;
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid var(--line, #e6e2da);
  background: #fff;
  color: var(--muted, #8a8a8a);
  font-size: 12.5px;
  cursor: pointer;
  transition: all 0.16s var(--ease-out, ease-out);
}

.ex-btn-ghost:hover {
  border-color: #f3c8ba;
  color: var(--accent, #de5530);
}

.ex-btn-primary {
  padding: 7px 14px;
  border-radius: 999px;
  border: none;
  background: linear-gradient(135deg, #f2542d, #de5530);
  color: #fff;
  font-size: 12.5px;
  cursor: pointer;
  transition: opacity 0.16s ease-out;
}

.ex-btn-primary:disabled {
  opacity: 0.6;
  cursor: default;
}

.ex-video-form {
  display: flex;
  flex: 1 1 100%;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.ex-video-form input {
  flex: 1;
  min-width: min(220px, 100%);
  height: 36px;
  padding: 0 12px;
  border-radius: 10px;
  border: 1px solid var(--line, #e6e2da);
  font-size: 13px;
  outline: none;
}

.ex-video-form input:focus {
  border-color: var(--accent, #de5530);
  box-shadow: 0 0 0 3px rgba(222, 85, 48, 0.12);
}

.ex-video-error {
  flex-basis: 100%;
  color: #b42318;
  font-size: 13px;
}

.ex-tips {
  margin-top: 18px;
}

.ex-tips h3 {
  font-size: 14px;
  margin-bottom: 8px;
}

.ex-tips ul {
  margin: 0;
  padding-left: 18px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.ex-tips li {
  font-size: 13px;
  line-height: 1.6;
  color: #4a4a4a;
}

@media (max-width: 860px) {
  .ex-detail {
    grid-template-columns: minmax(0, 1fr);
  }

  .ex-modal-card {
    padding: 20px 16px 18px;
  }
}
</style>
