<script setup>
import { computed, inject, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchExercises } from '../api/exercise'
import AppIcon from '../components/AppIcon.vue'
import MuscleAtlas from '../components/MuscleAtlas.vue'
import { workoutNavigationKey } from '../stores/workoutNavigation'
import { withExercises, workoutSlots } from '../utils/workoutDraft'
import { exerciseMedia, refreshExerciseMedia } from '../utils/exerciseVideo'
import { EXERCISE_GROUPS, EXERCISE_DIFFICULTIES, exerciseGroupLabel } from '../utils/workouts'
import { TRAINING_TARGETS, TARGET_BY_ID, indexTargets, searchTargets } from '../utils/trainingTargets'
import { showToast } from '../utils/toast'

const router = useRouter()
const route = useRoute()
const { draft, hasDraft } = inject(workoutNavigationKey)
const groups = [{ value: '', label: '全部' }, ...EXERCISE_GROUPS]
const difficulties = Object.fromEntries(EXERCISE_DIFFICULTIES.map(d => [d.value, d.label]))
const exercises = ref([])
const loading = ref(true)
const failed = ref(false)
const group = ref('')
const areaId = ref('')
const previewArea = ref('')
const areas = computed(() => TRAINING_TARGETS.filter(area => area.group === group.value))
const index = computed(() => indexTargets(exercises.value))
const query = ref('')
const listEl = ref(null)
const picks = ref([])
const review = ref(false)
const starting = ref(false)
const slots = computed(() => workoutSlots(draft.value))
const pickedIds = computed(() => new Set(picks.value.map(item => item.id)))
const counts = computed(() => Object.fromEntries(groups.map(({ value }) => [value, index.value.group(value).length])))
const activeLabel = computed(() => groups.find(item => item.value === group.value)?.label)
const title = computed(() => review.value ? '本次已选' : (TARGET_BY_ID[areaId.value]?.name || activeLabel.value) + '动作')
const cards = computed(() => {
  const source = review.value ? picks.value
    : areaId.value ? index.value.area(areaId.value) : index.value.group(group.value)
  return searchTargets(source, query.value, index.value).map(item => ({ item, cover: exerciseMedia(item) }))
})
async function load() {
  loading.value = true
  failed.value = false
  try { exercises.value = await fetchExercises() || [] }
  catch { failed.value = true }
  finally { loading.value = false }
}
onMounted(load)

function selectGroup(value, id = '') {
  review.value = false
  previewArea.value = ''
  group.value = value
  areaId.value = id
  query.value = ''
}
watch(() => route.query.area, id => {
  const target = TRAINING_TARGETS.find(item => item.id === id)
  selectGroup(target?.group || '', target?.id)
}, { immediate: true })
function toggleReview() {
  review.value = !review.value
  previewArea.value = ''
  query.value = ''
  if (review.value && window.matchMedia('(max-width: 780px)').matches) {
    nextTick(() => panel.value?.scrollIntoView({ block: 'start', behavior: motion.matches ? 'instant' : 'smooth' }))
  }
}
function togglePick(item) {
  const index = picks.value.findIndex(entry => entry.id === item.id)
  if (index >= 0) picks.value.splice(index, 1)
  else if (picks.value.length < slots.value) picks.value.push(item)
  else {
    showToast('本次训练最多 30 个动作，已有草稿也计入上限', 'error')
    return
  }
  if (!picks.value.length && review.value) selectGroup(group.value, areaId.value)
  dialog.value?.close()
}
async function startWorkout() {
  if (starting.value || !picks.value.length) return
  starting.value = true
  const previous = draft.value
  try {
    draft.value = withExercises(previous, picks.value)
    const failure = await router.push({ name: 'records', query: { mode: 'training' } })
    if (failure) draft.value = previous
  } catch (error) {
    draft.value = previous
    showToast(error.message || '暂时无法开始训练', 'error')
  } finally {
    starting.value = false
  }
}

const panel = ref(null)
const dialog = ref(null)
const detail = ref(null)
const media = computed(() => exerciseMedia(detail.value))
const video = computed(() => detail.value?.anglesPlaybackUrl || media.value.video)
const poster = computed(() => detail.value?.anglesPosterUrl || media.value.poster)
const playbackFailed = ref(false)
const previewId = ref(null)
const motion = window.matchMedia('(prefers-reduced-motion: reduce)')
let timer, opening
function stopPreview() {
  clearTimeout(timer)
  previewId.value = null
}
function preview(item, cover, event) {
  stopPreview()
  if (event.pointerType !== 'mouse' || motion.matches || navigator.connection?.saveData ||
      !(item.anglesPlaybackUrl || cover.video)) return
  timer = setTimeout(() => {
    if (!document.hidden && !detail.value && !opening) previewId.value = item.id
  }, 340)
}
async function openDetail(item) {
  stopPreview()
  opening = item
  try { await refreshExerciseMedia(item) }
  catch { /* A local demo or the training tips may still be available. */ }
  if (opening !== item) return
  opening = null
  playbackFailed.value = false
  detail.value = item
  await nextTick()
  dialog.value?.showModal()
}
async function playbackError() {
  const item = detail.value, old = video.value
  try { await refreshExerciseMedia(item) } catch { /* Keep tips visible. */ }
  if (item === detail.value && old === video.value) playbackFailed.value = true
}
watch([group, areaId, query, review], () => {
  opening = null
  stopPreview()
  if (listEl.value) listEl.value.scrollTop = 0
})
onMounted(() => document.addEventListener('visibilitychange', stopPreview))
onBeforeUnmount(() => {
  opening = null
  stopPreview()
  document.removeEventListener('visibilitychange', stopPreview)
})
</script>

<template>
  <section class="studio">
    <header class="studio-head">
      <h1 class="page-title">3D 训练</h1>
      <div class="actions">
        <button class="review" type="button" :disabled="!picks.length" :aria-pressed="review" @click="toggleReview">
          <AppIcon name="list" :size="17"/>{{ review ? '返回' : '已选' }}<b :key="picks.length">{{ picks.length }}</b>
        </button>
        <button type="button" class="btn begin" :disabled="!picks.length || starting" @click="startWorkout">
          {{ hasDraft ? '加入训练' : '开始训练' }}
          <svg viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2" width="17" aria-hidden="true"><path d="M2 10h15m-6-6 6 6-6 6"/></svg>
        </button>
      </div>
    </header>

    <div class="workbench">
      <MuscleAtlas :group="group" :groups="groups" :counts="counts" :detail="areaId" :preview="previewArea" @select="selectGroup"/>
      <section ref="panel" class="catalog panel" aria-label="训练动作">
        <div class="catalog-head">
          <div class="catalog-title">
            <h2 aria-live="polite">{{ title }} <small>{{ cards.length }}</small></h2>
            <button v-if="review" class="link" type="button" @click="toggleReview">继续挑选</button>
            <button v-else-if="group" class="link" type="button" @click="selectGroup('')">查看全部</button>
          </div>
          <div v-if="areas.length && !review" class="areas" role="group" :aria-label="activeLabel + '细分部位'">
            <button type="button" :aria-pressed="!areaId" @click="selectGroup(group)">整组</button>
            <button v-for="target in areas" :key="target.id" type="button"
              :aria-pressed="areaId === target.id" :aria-label="target.name" :title="target.name"
              @pointerenter="e => { if (e.pointerType === 'mouse') previewArea = target.id }"
              @pointerleave="previewArea = ''" @focus="previewArea = target.id" @blur="previewArea = ''"
              @click="selectGroup(group, areaId === target.id ? '' : target.id)">
              {{ target.label }}
            </button>
          </div>
          <div class="input-wrap">
            <AppIcon name="search" :size="17" />
            <input v-model="query" class="input" type="search" aria-label="搜索当前动作" placeholder="搜索动作、肌肉或器械" />
          </div>
        </div>
        <div v-if="loading" class="rows" role="status" aria-label="正在加载动作">
          <div v-for="i in 5" :key="i" class="skeleton"></div>
        </div>
        <div v-else-if="failed" class="notice">动作加载失败<button type="button" class="link" @click="load">重新加载</button></div>
        <div v-else-if="!cards.length" class="notice">
          暂无匹配动作
          <button v-if="areaId && !review" type="button" class="link" @click="selectGroup(group)">返回{{ activeLabel }}</button>
          <button v-else type="button" class="link" @click="selectGroup('')">查看全部</button>
        </div>
        <div v-else ref="listEl" class="rows">
          <div v-for="{ item, cover } in cards" :key="item.id" class="row" :class="{ picked: pickedIds.has(item.id) }">
            <button type="button" class="demo" @click="openDetail(item)" @pointerenter="preview(item, cover, $event)"
              @pointerleave="stopPreview" @pointercancel="stopPreview">
              <span class="thumb">
                <img v-if="item.anglesPosterUrl || cover.poster" :src="item.anglesPosterUrl || cover.poster" loading="lazy" alt=""
                  @error="refreshExerciseMedia(item).catch(() => {})"/>
                <AppIcon v-else name="dumbbell" :size="22" />
                <video v-if="item.id === previewId" :src="item.anglesPlaybackUrl || cover.video"
                  :poster="item.anglesPosterUrl || cover.poster" muted autoplay loop playsinline aria-hidden="true" @error="stopPreview"></video>
                <span v-else-if="item.anglesPlaybackUrl || cover.video" class="play" role="img" aria-label="播放教学视频"></span>
              </span>
              <span class="info">
                <b>{{ item.name }}</b>
                <small>{{ review || !group ? exerciseGroupLabel(item) : difficulties[item.difficulty] || '训练' }} · {{ item.equipment || '自重' }}</small>
              </span>
            </button>
            <button class="pick" type="button" :aria-pressed="pickedIds.has(item.id)"
              :aria-label="(pickedIds.has(item.id) ? '移除' : '选取') + item.name" @click="togglePick(item)">
              <AppIcon :key="pickedIds.has(item.id)" :name="pickedIds.has(item.id) ? 'check' : 'plus'" :size="19"/>
            </button>
          </div>
        </div>
      </section>
    </div>

    <Teleport to="body">
      <dialog v-if="detail" ref="dialog" aria-labelledby="demo-title" class="studio-dialog" @click.self="dialog.close()" @close="detail = null">
        <article>
          <header>
            <h2 id="demo-title">{{ detail.name }}</h2>
            <button class="icon-btn" type="button" aria-label="关闭" @click="dialog.close()"><AppIcon name="close"/></button>
          </header>
          <video v-if="video && !playbackFailed" :src="video" :poster="poster" controls :autoplay="!motion.matches" muted playsinline loop
            :aria-label="detail.name + '教学动画'" @error="playbackError"></video>
          <p v-else>{{ playbackFailed ? '视频暂时无法播放' : '暂无教学视频' }}</p>
          <p v-if="media.builtIn && !detail.anglesPlaybackUrl && media.sourcePage" class="source">
            <a :href="media.sourcePage" target="_blank" rel="noopener noreferrer">GymVisual · Lyfta ↗</a>
          </p>
          <p v-else-if="detail.anglesPlaybackUrl" class="source">
            <a href="https://www.bilibili.com/video/BV1pio3B2EhT/" target="_blank" rel="noopener noreferrer">查看原片 ↗</a>
          </p>
          <p v-if="detail.description">{{ detail.description }}</p>
          <ul v-if="detail.tips"><li v-for="(tip,i) in detail.tips.split('；').filter(Boolean)" :key="i">{{ tip }}</li></ul>
          <button type="button" class="btn" @click="togglePick(detail)">
            <AppIcon :name="pickedIds.has(detail.id) ? 'minus' : 'plus'" :size="16"/>
            {{ pickedIds.has(detail.id) ? '从已选移除' : '加入已选' }}
          </button>
        </article>
      </dialog>
    </Teleport>
  </section>
</template>

<style scoped>
.studio{min-width:0;max-width:1440px;margin-inline:auto;--gap:clamp(14px,1.5vw,24px)}
.studio-head,.actions,.review,.catalog-title,.row,.demo,.studio-dialog header,.notice{display:flex;align-items:center}
.studio-head,.catalog-title,.studio-dialog header{justify-content:space-between}
.studio-head{margin-bottom:var(--gap);gap:8px}
.studio-head .page-title{margin:0;white-space:nowrap}
.actions{gap:12px}
.review,.link,.demo,.pick{background:none;padding:0;border:0;color:inherit;cursor:pointer}
.review{gap:7px;border-radius:12px;padding:0 10px;min-height:40px;color:var(--text-2);font-weight:600;font-size:14px}
.review[aria-pressed=true]{background:var(--action-soft);color:var(--action)}
.review:disabled{cursor:default;color:var(--text-3)}
.review b{border-radius:50px;min-width:22px;line-height:22px;background:var(--action);color:white;font-size:12px;animation:pop .25s ease-out}
.review:disabled b{background:var(--g-150);color:var(--text-2)}
.begin{display:inline-flex;gap:10px;align-items:center;min-height:42px}
.begin:disabled{box-shadow:none;background:var(--g-150);color:var(--text-3);opacity:1;cursor:default}
.workbench{display:grid;grid-template-columns:minmax(0,1.32fr) minmax(338px,1fr);gap:var(--gap);height:clamp(544px,calc(100dvh - 138px),800px)}
.catalog{display:flex;flex-direction:column;min-height:0;min-width:0;overflow:hidden;border-radius:22px;padding:0;scroll-margin-top:128px}
.catalog-head{padding:20px 20px 14px;border-bottom:1px solid var(--border)}
.catalog-title{margin-bottom:14px}
.areas{display:flex;gap:4px;padding:4px;margin-bottom:12px;background:var(--g-100);border-radius:12px}
.areas button{flex:1 0 auto;border:none;min-height:34px;padding:0 5px;background:none;color:var(--text-2);font-size:13px;font-weight:550;border-radius:9px;cursor:pointer;transition:background .18s,color .18s,box-shadow .18s,transform .18s}
.areas button[aria-pressed=true]{background:var(--surface);box-shadow:0 2px 7px #17315217;color:var(--action);font-weight:700}
.areas button:active{transform:scale(.94)}
@media(hover:hover){.areas button:hover{color:var(--action);background:var(--surface)}}
.catalog-title h2,.studio-dialog h2{font-size:19px;line-height:1.4;letter-spacing:-.4px;margin:0;font-weight:750;color:var(--text-1)}
.catalog-title small{display:inline-block;color:var(--text-2);font-size:12px;font-weight:650;background:var(--g-100);border-radius:8px;padding:3px 8px;vertical-align:2px;margin-left:3px;font-variant-numeric:tabular-nums}
.link{color:var(--action);font-size:13px;min-height:32px;font-weight:600}
.catalog .input{height:40px;background-color:var(--g-50);width:100%}
.notice{flex:1;justify-content:center;gap:10px;color:var(--text-2);padding:24px 8px;font-size:14px}
.rows{padding:7px 10px 12px;overflow-y:auto;min-height:0;scrollbar-width:thin;scrollbar-color:var(--g-200) transparent}
.rows .skeleton{height:72px;margin:8px;border-radius:12px}
.row{gap:8px;position:relative;padding:9px 10px;border-radius:14px;transition:background .18s}
.row+.row{margin-top:4px}
.row.picked{background:var(--action-soft)}
.demo{flex:1;min-width:0;gap:14px;text-align:left;align-self:stretch;outline-offset:1px;border-radius:9px}
.thumb{position:relative;flex:none;width:clamp(84px,7.3vw,112px);aspect-ratio:1.53;display:grid;place-items:center;background:#202c41;border-radius:10px;color:#b4c6e5;overflow:hidden}
.thumb img,.thumb video{width:100%;height:100%;position:absolute;inset:0;object-fit:cover}
.thumb video{object-fit:contain;background:#101827}
.play{position:absolute;bottom:4px;right:4px;width:22px;height:22px;border-radius:50%;display:grid;place-items:center;background:#09101ec4;border:1px solid #ffffff40}
.play::before{content:'';border-left:7px solid white;border-block:4px solid transparent;margin-left:2px}
.info{display:grid;gap:5px;min-width:0;overflow-wrap:anywhere}
.info b{font-size:15px;line-height:1.35;color:var(--text-1)}
.info small{font-size:12px;color:var(--text-2);line-height:1.5}
.pick{display:grid;place-items:center;min-width:40px;height:40px;color:var(--action);border-radius:50%;background:var(--g-100);transition:background .2s,transform .2s,color .2s}
.pick:active{transform:scale(.87)}
.pick[aria-pressed=true]{background:var(--action);color:white}
.pick[aria-pressed=true] svg{animation:pop .3s ease-out}
@keyframes pop{0%{transform:scale(.72)}55%{transform:scale(1.12)}100%{transform:scale(1)}}
.studio-dialog{margin:auto;width:min(570px,92vw);max-height:88dvh;border:0;border-radius:24px;padding:0;overscroll-behavior:contain;color:var(--text-1);background:white}
.studio-dialog::backdrop{background:#0d142595;backdrop-filter:blur(6px)}
.studio-dialog article{padding:20px;display:grid;gap:13px}
.studio-dialog video{width:100%;max-height:43dvh;border-radius:15px;background:#101827}
.studio-dialog p,.studio-dialog ul{margin:0;color:var(--text-2);font-size:14px;line-height:1.65}
.studio-dialog ul{padding-left:20px}
.studio-dialog .source{font-size:11px;justify-self:end}
.studio-dialog .btn{width:100%;display:flex;align-items:center;justify-content:center;gap:5px}
@media(hover:hover){
  .row:not(.picked):hover,.review:not(:disabled):hover{background:var(--g-50)}
  .pick:hover{background:var(--action);color:#fff}
  .demo:hover b{color:var(--action)}
}
@media(min-width:781px) and (max-width:960px){
  .workbench{height:clamp(530px,calc(100dvh - 152px - var(--nav-clearance)),760px)}
}
@media(max-width:780px){
  .studio{--gap:12px}
  .studio-head{position:sticky;z-index:5;top:56px;padding:7px 0;margin-top:-7px;margin-bottom:5px;background:var(--bg,#f6f8fc)}
  .studio-head .page-title{font-size:21px}
  .actions{gap:6px}
  .begin{min-height:38px;padding:0 12px;gap:5px;font-size:13px}
  .review{gap:5px;min-height:38px;padding:0 6px;font-size:13px}
  .review>svg{display:none}
  .workbench{height:auto;display:flex;flex-direction:column}
  .workbench .atlas{height:clamp(398px,51dvh,490px);border-radius:19px}
  .catalog{border-radius:18px}
  .catalog-head{padding:12px 14px}
  .catalog-title{margin-bottom:7px}
  .areas{gap:2px;margin-bottom:9px}
  .areas button{min-height:36px;padding:0 3px}
  .catalog-title h2{font-size:17px}
  .catalog .input{height:38px}
  .rows{overflow-y:visible;padding:6px}
  .row{padding:8px}
  .thumb{width:80px}
  .demo{gap:11px}
  .info b{font-size:14px}
  .studio-dialog{width:100%;max-width:100%;margin:auto auto 0;border-radius:22px 22px 0 0}
  .studio-dialog article{padding:16px 16px calc(16px + env(safe-area-inset-bottom))}
}
@media(max-width:360px){.begin svg{display:none}.studio-head .page-title{font-size:19px}}
@media(prefers-reduced-motion:reduce){.studio *,.studio-dialog *{transition:none;animation:none}}
</style>
