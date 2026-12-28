<script setup>
import { computed, nextTick, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchExercises, updateExerciseVideo } from '../api/exercise'
import { exerciseMedia, getExerciseVideo, refreshExerciseMedia } from '../utils/exerciseVideo'
import { showToast } from '../utils/toast'
import { EXERCISE_GROUPS, EXERCISE_DIFFICULTIES, exerciseGroupOf, exerciseGroupLabel, filterExercises, defaultExerciseType } from '../utils/workouts'
import { typeLabel } from '../utils/trainingTypes'

const exercises = ref([])
const loading = ref(true)
const route = useRoute()
const router = useRouter()
const detail = ref(null)
const dialog = ref(null)
const showAngles = ref(true)
const hasAngles = computed(() => Boolean(detail.value?.anglesPlaybackUrl))
const viewingAngles = computed(() => hasAngles.value && showAngles.value)
const media = computed(() => exerciseMedia(detail.value))
const video = computed(() => viewingAngles.value
  ? detail.value.anglesPlaybackUrl
  : media.value.video)
const poster = computed(() => viewingAngles.value
  ? detail.value.anglesPosterUrl
  : media.value.poster)
const autoplayDemo = computed(() => Boolean(detail.value?.playbackUrl || media.value.builtIn))
const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)')
const playbackFailed = ref(false)
const videoStatus = computed(() => playbackFailed.value ? '动画加载失败，请稍后再试。' : '这个动作暂无教学动画。')

// 设置视频
const editingVideo = ref(false)
const videoInput = ref('')
const videoError = ref('')
const savingVideo = ref(false)

const GROUPS = [{ value: '', label: '全部' }, ...EXERCISE_GROUPS]
const query = ref('')
const layoutKey = 'trainlog.exerciseLayout'
const compact = ref(localStorage.getItem(layoutKey) === 'list')
function setLayout(list) {
  stopPreview()
  compact.value = list
  localStorage.setItem(layoutKey, list ? 'list' : 'grid')
}
const previewId = ref(null)
let openingId = null
let hoverTimer
function stopPreview() {
  clearTimeout(hoverTimer)
  previewId.value = null
}
function preview(item, cover, event) {
  stopPreview()
  if (!(cover.builtIn || item.playbackUrl || item.anglesPlaybackUrl) || navigator.connection?.saveData ||
      reducedMotion.matches || event.pointerType !== 'mouse' || openingId !== null || detail.value) return
  hoverTimer = setTimeout(() => {
    if (!document.hidden && !detail.value) previewId.value = item.id
  }, 320)
}
const equipment = ref('')
const difficulty = ref('')
const group = computed({
  get: () => EXERCISE_GROUPS.some(item => item.value === route.query.group) ? route.query.group : '',
  set: value => {
    const next = { ...route.query }
    if (value) next.group = value
    else delete next.group
    router.replace({ query: next })
  }
})
const DIFFICULTY_LABEL = Object.fromEntries(EXERCISE_DIFFICULTIES.map(item => [item.value, item.label]))
const equipmentOptions = computed(() => [...new Set(exercises.value.flatMap(item =>
  String(item.equipment || '自重').split(/[、或，,\/]/).map(value => value.trim()).filter(Boolean)
))].sort((a,b) => a.localeCompare(b, 'zh-CN')))
const searchMatches = computed(() => filterExercises(exercises.value, query.value).filter(item =>
  (!difficulty.value || item.difficulty === difficulty.value) &&
  (!equipment.value || String(item.equipment || '自重').split(/[、或，,\/]/).map(value => value.trim()).includes(equipment.value))
))
const filtered = computed(() => group.value
  ? searchMatches.value.filter(item => exerciseGroupOf(item) === group.value)
  : searchMatches.value)
const cards = computed(() => filtered.value.map(item => ({ item, cover: exerciseMedia(item) })))
const counts = computed(() => Object.fromEntries(GROUPS.map(item => [
  item.value, item.value ? searchMatches.value.filter(exercise => exerciseGroupOf(exercise) === item.value).length : searchMatches.value.length
])))
function displayGroup(item) {
  return item.category === 'CARDIO' ? typeLabel(defaultExerciseType(item)) : exerciseGroupLabel(item)
}
function resetFilters() {
  query.value = ''
  equipment.value = ''
  difficulty.value = ''
  group.value = ''
  groupTabs.value?.scrollTo({ left: 0 })
}
const groupTabs = ref(null)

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
  stopPreview()
  if (openingId === item.id) return
  openingId = item.id
  try {
    await refreshExerciseMedia(item)
  } catch (e) {
    if (openingId === item.id) {
      openingId = null
      showToast(e.message || '教学动画加载失败', 'error')
    }
    return
  }
  if (openingId !== item.id) return
  openingId = null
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

onMounted(() => {
  document.addEventListener('visibilitychange', stopPreview)
  load()
})
onBeforeUnmount(() => {
  openingId = null
  document.removeEventListener('visibilitychange', stopPreview)
  stopPreview()
})
watch(filtered, stopPreview)
</script>

<template>
  <section class="exercises">
    <header class="page-head">
      <div class="page-head-text">
        <h1 class="page-title">动作库</h1>
        <p class="page-sub">{{ filtered.length === exercises.length ? exercises.length : filtered.length + ' / ' + exercises.length }} 个动作</p>
      </div>
      <div class="layout-switch" role="group" aria-label="动作展示方式">
        <button type="button" aria-label="卡片视图" title="卡片视图" :aria-pressed="!compact" @click="setLayout(false)"><AppIcon name="grid" /></button>
        <button type="button" aria-label="列表视图" title="列表视图" :aria-pressed="compact" @click="setLayout(true)"><AppIcon name="rows" /></button>
      </div>
    </header>

    <div class="catalog-controls panel">
      <div class="catalog-filter">
        <div class="catalog-search input-wrap">
          <AppIcon name="search" />
          <input v-model="query" class="input" type="search" aria-label="搜索动作" placeholder="搜索动作、肌群或器械" />
        </div>
        <select v-model="equipment" class="input" aria-label="器械筛选">
          <option value="">全部器械</option>
          <option v-for="item in equipmentOptions" :key="item" :value="item">{{ item }}</option>
        </select>
        <select v-model="difficulty" class="input" aria-label="难度筛选">
          <option value="">全部难度</option>
          <option v-for="item in EXERCISE_DIFFICULTIES" :key="item.value" :value="item.value">{{ item.label }}</option>
        </select>
        <button type="button" class="icon-btn clear-all" :disabled="!query && !difficulty && !group && !equipment"
                aria-label="重置筛选" title="重置筛选" @click="resetFilters"><AppIcon name="refresh" :size="17" /></button>
      </div>
      <div ref="groupTabs" class="group-tabs" role="group" aria-label="按肌群筛选">
        <button v-for="item in GROUPS" :key="item.value" type="button" class="group-tab"
                :class="{ active: group === item.value }" :aria-pressed="group === item.value" @click="group = item.value">
          {{ item.label }} <span class="tab-count">{{ counts[item.value] }}</span>
        </button>
      </div>
    </div>
    <div v-if="loading" class="exercise-grid" role="status" aria-label="加载动作">
      <div v-for="n in 8" :key="n" class="skeleton" style="aspect-ratio:1.3;border-radius:16px"></div>
    </div>
    <div v-else-if="!filtered.length" class="empty">没有找到动作 <button type="button" class="btn btn-sm" @click="resetFilters">清除筛选</button></div>

    <div v-else class="exercise-grid" :class="{compact}">
      <button
        v-for="{ item, cover } in cards"
        :key="item.id"
        type="button"
        class="exercise-card"
        @click="openDetail(item)"
        @pointerenter="preview(item,cover,$event)" @pointerleave="stopPreview" @pointercancel="stopPreview"
      >
        <div v-if="cover.poster || cover.video || item.anglesPlaybackUrl" class="ex-cover">
          <img
            v-if="item.anglesPosterUrl || cover.poster"
            :src="item.anglesPosterUrl || cover.poster"
            alt=""
            loading="lazy"
            @error="refreshExerciseMedia(item).catch(() => {})"
          />
          <video v-if="previewId === item.id" class="peek" :src="item.anglesPlaybackUrl || cover.video" :poster="item.anglesPosterUrl || cover.poster" muted autoplay loop playsinline @error="stopPreview" aria-hidden="true"></video>
          <span v-else-if="cover.video || item.anglesPlaybackUrl" class="ex-play" role="img" aria-label="播放教学视频"></span>
        </div>
        <div class="ex-body">
          <div class="ex-card-title">
            <b>{{ item.name }}</b>
            <span class="ex-diff" :class="'diff-' + item.difficulty">
              {{ DIFFICULTY_LABEL[item.difficulty] }}
            </span>
          </div>
          <span class="ex-meta">{{ displayGroup(item) }} · {{ item.equipment || '自重' }}</span>
          <span v-if="!cover.video && !item.anglesPlaybackUrl" class="ex-media-status">暂无教学视频</span>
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
              {{ displayGroup(detail) }} · {{ DIFFICULTY_LABEL[detail.difficulty] }} ·
              {{ detail.equipment || '自重' }}
            </p>
            <router-link class="btn btn-sm" :to="{name:'records',query:{mode:'training',exercise:detail.id}}">加入本次训练</router-link>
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
                  :autoplay="autoplayDemo && !reducedMotion.matches"
                  :muted="autoplayDemo"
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

            <div v-if="viewingAngles || media.builtIn || detail.description || tipList(detail).length" class="ex-detail-info">
              <p v-if="media.builtIn && !viewingAngles && !playbackFailed" class="ex-angle-note">
                {{ media.note }}
                <a v-if="media.sourcePage" :href="media.sourcePage" target="_blank" rel="noopener noreferrer">GymVisual · Lyfta ↗</a>
              </p>
              <p v-else-if="viewingAngles" class="ex-angle-note">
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
.catalog-filter { display:grid; grid-template-columns:minmax(200px, 1fr) minmax(130px, 180px) minmax(120px, 150px) 38px; gap:10px; align-items:center; }
.catalog-filter .input { width:100%; min-width:0; }
.tab-count { font-size:11px; margin-left:4px; opacity:.8; }
.ex-media-status { font-size:11px; color:var(--text-2,#777); margin-top:5px; }
@media(max-width:680px) { .catalog-filter { grid-template-columns:repeat(2,minmax(0,1fr)) 38px; } .catalog-search { grid-column:1/-1; } }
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
  border: 1px solid var(--border);
  background: #fff;
  color: var(--muted, #8a8a8a);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.18s var(--ease-out, ease-out);
}

.group-tab:hover {
  border-color: var(--p-300);
  color: var(--action);
}

.group-tab.active {
  background: var(--action);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px -10px rgba(40, 91, 241, 0.6);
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
  border: 1px solid var(--border);
  background: #fff;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.18s var(--ease-out, ease-out), box-shadow 0.18s var(--ease-out, ease-out),
    border-color 0.18s var(--ease-out, ease-out);
}

.exercise-card:hover {
  transform: translateY(-3px);
  border-color: var(--p-300);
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
  border: 1px solid var(--border);
  background: #fff;
  color: var(--muted, #8a8a8a);
  font-size: 12.5px;
  cursor: pointer;
  transition: all 0.16s var(--ease-out, ease-out);
}

.ex-btn-ghost:hover {
  border-color: var(--p-300);
  color: var(--action);
}

.ex-btn-primary {
  padding: 7px 14px;
  border-radius: 999px;
  border: none;
  background: var(--action);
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
  border: 1px solid var(--border);
  font-size: 13px;
  outline: none;
}

.ex-video-form input:focus {
  border-color: var(--action);
  box-shadow: 0 0 0 3px rgba(40, 91, 241, 0.12);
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

.exercises .page-head {margin:0;align-items:center;flex-direction:row}
.exercises .page-head-text {display:flex;align-items:center;gap:14px}
.exercises .page-sub{margin:0;font-variant-numeric:tabular-nums}
.layout-switch{display:flex;gap:3px;padding:4px;background:var(--g-150);border-radius:12px}
.layout-switch button{display:grid;place-items:center;color:var(--text-3);border:0;background:transparent;border-radius:9px;width:38px;height:33px}
.layout-switch [aria-pressed=true]{background:white;color:var(--action);box-shadow:0 2px 5px #172d5517}
.catalog-controls{padding:16px;display:grid;gap:14px}
.catalog-filter .input{background-color:var(--g-50)}
.group-tabs{align-items:center;gap:6px}
.group-tab{border:0;background:var(--g-100);color:var(--text-2);border-radius:10px;padding:8px 12px}
.group-tab:hover:not(.active){background:var(--action-soft)}
.group-tab.active{background:var(--action);color:white}
.clear-all{width:38px;height:38px;color:var(--action)}
.clear-all:disabled{opacity:.45;cursor:default;color:var(--text-3)}
.peek{position:absolute;inset:0;width:100%;height:100%;object-fit:contain}
.exercise-grid{gap:16px;grid-template-columns:repeat(auto-fill,minmax(min(227px,100%),1fr))}
.exercise-card{position:relative;box-shadow:var(--shadow-card);min-width:0;align-items:stretch}
.ex-body b{font-size:15px;overflow-wrap:anywhere}
.ex-body{gap:6px}
.ex-diff{background:var(--surface-selected);padding:2px 7px;border-radius:6px;line-height:17px}
.diff-BEGINNER{background:var(--success-soft)}
.diff-INTERMEDIATE{background:var(--warning-soft);color:#935a04}
.diff-ADVANCED{background:var(--danger-soft)}
.compact{grid-template-columns:repeat(auto-fit,minmax(min(410px,100%),1fr));gap:10px}
.compact .exercise-card{flex-direction:row;align-items:center;padding:8px;border-radius:14px}
.compact .ex-cover{width:110px;flex:none;overflow:hidden;border-radius:9px}
.compact .ex-body{padding:4px 8px 4px 14px;min-width:0}
.compact .ex-play{bottom:4px;right:4px;width:22px;height:22px}
.ex-head{display:grid;grid-template-columns:minmax(0,1fr) auto;align-items:center;margin-bottom:16px;column-gap:14px;padding-right:44px}
.ex-head .btn{grid-area:1/2/3/3}
.ex-modal-meta{margin-bottom:0}
.ex-close{width:36px;height:36px;background:var(--g-100)}
.ex-close:hover{background:var(--g-200)}
@media(max-width:680px){
  .exercise-grid:not(.compact){grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}
  .catalog-controls{padding:12px}
  .group-tabs{flex-wrap:nowrap;overflow-x:auto;scrollbar-width:thin;white-space:nowrap;padding:3px}
  .ex-body{padding:10px}
  .ex-card-title{flex-wrap:wrap;gap:5px}
  .ex-body b{font-size:14px}
  .exercise-grid:not(.compact) .ex-diff{position:absolute;top:6px;left:6px;line-height:15px;font-size:10px;padding:1px 5px;background:#0b1224a6;color:#fff}
  .ex-head{display:block;padding:0 38px 0 0}
  .ex-head .btn{margin-top:10px}
  .exercises .page-sub{font-size:12px}
  .exercises{gap:14px;min-width:0}
  .catalog-controls{position:sticky;top:54px;z-index:4;gap:10px;border-radius:16px;box-shadow:0 5px 14px #1424510c}
  .catalog-filter {gap:7px}
  .catalog-filter .input{height:38px;font-size:14px}
  .catalog-filter select.input{padding-left:10px}
  .catalog-controls .group-tabs{scrollbar-width:none;margin:0 -12px;padding:1px 12px}
  .group-tab{flex:none;min-height:36px}
  .exercises .page-head-text{gap:9px}
  .exercises .layout-switch button{width:36px}
  .ex-meta{font-size:11px;line-height:1.45;overflow-wrap:anywhere}
  .ex-card-title{line-height:1.4}
  .ex-play,.compact .ex-play{width:24px;height:24px;right:6px;bottom:6px}
  .ex-cover{aspect-ratio:1.58}
  .ex-cover img{object-fit:cover}
  .ex-modal{width:100%;max-width:100%;margin:auto 0 0;max-height:92dvh;border-radius:22px 22px 0 0;overscroll-behavior:contain}
  .ex-modal-card{padding-bottom:calc(22px + env(safe-area-inset-bottom))}
  .ex-close{height:40px;width:40px}
  .ex-detail{gap:14px}
}
@media(max-width:680px) and (max-height:680px){
  .catalog-controls{position:static}
}
</style>
