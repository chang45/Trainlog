<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { createRecord, updateRecord } from '../api/training'
import { fetchExercises } from '../api/exercise'
import { prepareAchievements, checkNewAchievements } from '../stores/achievements'
import AppDialog from './AppDialog.vue'
import AppIcon from './AppIcon.vue'
import ExerciseSearchSelect from './ExerciseSearchSelect.vue'
import SetRepeatControls from './SetRepeatControls.vue'
import { defaultExerciseType, repeatSets } from '../utils/workouts'
import { showToast } from '../utils/toast'
import {
  TRAINING_CATEGORIES,
  TRAINING_TYPES,
  categoryOf,
  typeLabel,
  typesOfCategory
} from '../utils/trainingTypes'

const props = defineProps({
  open: { type: Boolean, default: false },
  record: { type: Object, default: null },
  presetDate: { type: String, default: '' }
})

const emit = defineEmits(['update:open', 'saved'])

const form = reactive({
  exerciseId: null,
  title: '',
  category: 'STRENGTH',
  type: 'CHEST',
  trainingDate: '',
  durationMinutes: 45,
  distanceKm: '',
  sets: 4,
  reps: 8,
  weightKg: '',
  calories: '',
  intensity: 6,
  notes: ''
})
const error = ref('')
const saving = ref(false)
const perSet = ref(false)
const setDetails = ref([])
const exercises = ref([])
const libraryLoading = ref(false)

function addDetailedSets(target) {
  setDetails.value.push(...repeatSets(setDetails.value, target, { reps: Number(form.reps || 8), weightKg: form.weightKg, restSeconds: 60 }))
}
function enablePerSet() {
  if (perSet.value && !setDetails.value.length) {
    addDetailedSets(Math.max(1, Number(form.sets) || 1))
  }
}
async function loadLibrary() {
  if (exercises.value.length || libraryLoading.value) return
  libraryLoading.value = true
  try { exercises.value = await fetchExercises() || [] }
  catch { /* 动作库不可用时仍可手动记录。 */ }
  finally { libraryLoading.value = false }
}
function selectExercise(id) {
  const exercise = exercises.value.find(item => String(item.id) === String(id))
  form.exerciseId = exercise?.id ?? null
  if (!exercise) return
  form.category = exercise.category
  form.type = defaultExerciseType(exercise)
  form.title = exercise.name
}

const categories = TRAINING_CATEGORIES
const typeOptions = computed(() => typesOfCategory(form.category))
const isCardio = computed(() => form.category === 'CARDIO')

function today() {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

function reset() {
  const source = props.record
  form.exerciseId = source?.exerciseId ?? null
  form.category = source?.category || categoryOf(source?.type)
  // 老记录可能是 STRENGTH / SWIMMING 这类旧编码，落到当前大类的第一个项目
  const knownType = source && TRAINING_TYPES.some((item) => item.value === source.type)
  form.type = knownType ? source.type : (typesOfCategory(form.category)[0]?.value || 'CHEST')
  // 新建时默认用项目名当标题，用户可以直接改
  form.title = source?.title || typeLabel(form.type)
  form.trainingDate = source?.trainingDate || props.presetDate || today()
  form.durationMinutes = source?.durationMinutes ?? 45
  form.distanceKm = source?.distanceKm ?? ''
  form.sets = source?.sets ?? (form.category === 'STRENGTH' ? 4 : '')
  form.reps = source?.reps ?? (form.category === 'STRENGTH' ? 8 : '')
  form.weightKg = source?.weightKg ?? ''
  // 自动估算值不是手填值，编辑后留空让后台按最新训练参数重新估算。
  form.calories = ['AI', 'FORMULA'].includes(source?.calorieSource) ? '' : (source?.calories ?? '')
  form.intensity = source?.intensity ?? 6
  form.notes = source?.notes || ''
  setDetails.value = (source?.setDetails || []).map(s => ({ reps:s.reps, weightKg:s.weightKg ?? '', restSeconds:s.restSeconds || 0 }))
  perSet.value = setDetails.value.length > 0
  error.value = ''
}

// 切换大类时，把具体项目切成该大类的第一个，避免出现"有氧 + 胸部训练"这种组合
watch(
  () => form.category,
  () => {
    if (!typeOptions.value.some((item) => item.value === form.type)) {
      form.type = typeOptions.value[0]?.value || ''
    }
    // 力量训练默认 4 组 8 次，省得每次手填
    if (form.category === 'STRENGTH') {
      if (!Number(form.sets)) form.sets = 4
      if (!Number(form.reps)) form.reps = 8
    }
  }
)

// 具体项目变了：标题还空着、或者还是上一个项目的默认名，就跟着换
watch(
  () => form.type,
  (value, oldValue) => {
    if (!value) return
    const current = form.title.trim()
    if (!current || current === typeLabel(oldValue)) {
      form.title = typeLabel(value)
    }
  }
)

watch(
  () => props.open,
  (open) => {
    if (open) {
      reset()
      void loadLibrary()
    }
  },
  { immediate: true }
)

function close() {
  if (saving.value) return
  emit('update:open', false)
}

async function submit(keepOpen = false) {
  if (saving.value) return
  error.value = ''
  if (!form.title.trim()) {
    error.value = '请填写训练项目'
    return
  }
  const duration = Number(form.durationMinutes)
  if (!duration || duration < 1) {
    error.value = '训练时长至少 1 分钟'
    return
  }
  if (!isCardio.value && !perSet.value && (!Number(form.sets) || !Number(form.reps))) {
    error.value = '力量训练请填写组数和每组次数'
    return
  }
  if (!isCardio.value && perSet.value && (!setDetails.value.length || setDetails.value.some(s =>
    !Number.isInteger(Number(s.reps)) || Number(s.reps)<1 || Number(s.reps)>200 ||
    (s.weightKg!=='' && (Number(s.weightKg)<0 || Number(s.weightKg)>999)) ||
    Number(s.restSeconds)<0 || Number(s.restSeconds)>3600))) {
    error.value = '请检查逐组训练数据'
    return
  }
  const payload = {
    exerciseId: form.exerciseId,
    title: form.title.trim(),
    category: form.category,
    type: form.type,
    trainingDate: form.trainingDate,
    durationMinutes: duration,
    // 有氧记距离，力量记组数/次数/重量，互斥
    distanceKm: !isCardio.value || form.distanceKm === '' ? null : Number(form.distanceKm),
    sets: isCardio.value || form.sets === '' ? null : Number(form.sets),
    reps: isCardio.value || form.reps === '' ? null : Number(form.reps),
    weightKg: isCardio.value || form.weightKg === '' ? null : Number(form.weightKg),
    calories: form.calories === '' ? null : Number(form.calories),
    intensity: Number(form.intensity),
    notes: form.notes.trim() || null
  }
  payload.setDetails = !isCardio.value && perSet.value ? setDetails.value.map(s => ({
    reps: Number(s.reps), weightKg:s.weightKg===''?null:Number(s.weightKg), restSeconds:Number(s.restSeconds)||0
  })) : []

  saving.value = true
  try {
    await prepareAchievements()
    if (props.record) {
      await updateRecord(props.record.id, payload)
      showToast('训练记录已更新')
    } else {
      const saved = await createRecord(payload)
      showToast(saved?.taskId ? '训练已保存，完成一项周任务' : '训练记录已保存')
    }
    emit('saved')
    if (keepOpen && !props.record) {
      // 保留训练日期和类型，方便继续记录同一天的其他动作。
      form.title = ''
      form.exerciseId = null
      form.durationMinutes = 45
      form.distanceKm = ''
      form.sets = isCardio.value ? '' : 4
      form.reps = isCardio.value ? '' : 8
      form.weightKg = ''
      form.calories = ''
      form.intensity = 6
      form.notes = ''
      perSet.value = false
      setDetails.value = []
    } else {
      emit('update:open', false)
    }
    void checkNewAchievements()
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <AppDialog
    :open="open"
    :title="record ? '编辑训练' : '快速记录'"
    :subtitle="record ? '调整这次训练的细节' : '记录一个动作，或保存后继续记录'"
    icon="dumbbell"
    wide
    :busy="saving"
    @update:open="close"
  >
    <form @submit.prevent="submit()">
      <div class="form-grid">
            <div class="field full">
              <label for="record-exercise-library">从动作库选择（选填）</label>
              <ExerciseSearchSelect id="record-exercise-library" :exercises="exercises" :model-value="form.exerciseId" :loading="libraryLoading" :disabled="saving" @update:model-value="selectExercise" />
            </div>
            <div class="field full">
              <label for="record-title">训练项目</label>
              <input id="record-title" v-model="form.title" class="input" maxlength="80"
                     :placeholder="isCardio ? '例如：5 公里慢跑、40 分钟爬坡' : '例如：卧推 4 组、深蹲 5 组'" />
            </div>

            <div class="field">
              <label for="record-date">训练日期</label>
              <input id="record-date" v-model="form.trainingDate" class="input" type="date" />
            </div>

            <div class="field">
              <label for="record-category">训练大类</label>
              <select id="record-category" v-model="form.category" class="input" @change="form.exerciseId = null">
                <option v-for="item in categories" :key="item.value" :value="item.value">{{ item.label }}</option>
              </select>
            </div>

            <div class="field">
              <label for="record-type">具体项目</label>
              <select id="record-type" v-model="form.type" class="input" @change="form.exerciseId = null">
                <option v-for="item in typeOptions" :key="item.value" :value="item.value">{{ item.label }}</option>
              </select>
            </div>

            <div class="field">
              <label for="record-duration">时长（分钟）</label>
              <input id="record-duration" v-model="form.durationMinutes" class="input" type="number" min="1" max="1440" />
            </div>

            <div v-if="isCardio" class="field">
              <label for="record-distance">距离（公里，选填）</label>
              <input id="record-distance" v-model="form.distanceKm" class="input" type="number" min="0" max="1000"
                     step="0.01" placeholder="跑步、骑车、爬坡都可以填" />
            </div>

            <template v-else>
              <label class="full detail-switch">
                每组分别记录重量与次数
                <input type="checkbox" role="switch" v-model="perSet" :disabled="saving" @change="enablePerSet" />
              </label>
              <div v-if="perSet" class="full detail-sets">
                <SetRepeatControls :count="setDetails.length" :disabled="saving" @repeat="addDetailedSets" />
                <div class="detail-row detail-labels" aria-hidden="true">
                  <span>组</span><span>负重 kg</span><span>次数</span><span>休息 秒</span>
                </div>
                <div class="detail-row" v-for="(set,i) in setDetails" :key="i" role="group" :aria-label="'第 ' + (i + 1) + ' 组'">
                  <b>{{ i + 1 }}</b>
                  <input class="input" aria-label="负重公斤" type="number" min="0" max="999" step="0.5" v-model.number="set.weightKg" placeholder="自重" :disabled="saving" />
                  <input class="input" aria-label="次数" type="number" min="1" max="200" v-model.number="set.reps" placeholder="次数" :disabled="saving" />
                  <input class="input" aria-label="休息秒" type="number" min="0" max="3600" v-model.number="set.restSeconds" placeholder="秒" :disabled="saving" />
                  <button type="button" class="icon-btn danger" :aria-label="'删除第 ' + (i + 1) + ' 组'" :disabled="saving || setDetails.length<=1" @click="setDetails.splice(i,1)">
                    <AppIcon name="trash" :size="17" />
                  </button>
                </div>
              </div>
              <template v-else>
              <div class="field">
                <label for="record-sets">组数</label>
                <input id="record-sets" v-model="form.sets" class="input" type="number" min="1" max="99" />
              </div>

              <div class="field">
                <label for="record-reps">每组次数</label>
                <input id="record-reps" v-model="form.reps" class="input" type="number" min="1" max="200" />
              </div>

              <div class="field">
                <label for="record-weight">重量（公斤，选填）</label>
                <input id="record-weight" v-model="form.weightKg" class="input" type="number" min="0" max="999"
                       step="0.5" placeholder="自重动作留空" />
              </div>
              </template>
            </template>

            <div class="field">
              <label for="record-calories">消耗热量（千卡，选填）</label>
              <input id="record-calories" v-model="form.calories" class="input" type="number" min="0" max="20000"
                     placeholder="留空则保存后自动估算" />
              <span class="hint">{{ record?.calorieSource === 'AI' || record?.calorieSource === 'FORMULA' ? '原估算 ' + record.calories + ' 千卡，保存后按最新数据重新估算。' : '手动填写则保留该值；否则后台自动估算。' }}</span>
            </div>

            <div class="field">
              <label for="record-intensity">主观强度 RPE</label>
              <div class="range-row">
                <input id="record-intensity" v-model="form.intensity" type="range" min="1" max="10" step="1"
                       :style="{ '--range': ((Number(form.intensity) - 1) / 9 * 100) + '%' }" />
                <span class="range-value">{{ form.intensity }}</span>
              </div>
              <span class="hint">1 = 很轻松，10 = 极限</span>
            </div>

            <div class="field full">
              <label for="record-notes">备注（选填）</label>
              <textarea id="record-notes" v-model="form.notes" class="input" maxlength="500"
                        :placeholder="isCardio ? '配速、坡度、心率……' : '动作、组数、重量……'"></textarea>
            </div>

            <div class="tip-box full">
              <AppIcon name="info" :size="14" />
              <span>每个动作均可独立记录。同一天同一训练类型只完成一项周任务，时长、组数等仍分别累计。</span>
            </div>
      </div>

      <p v-if="error" class="error-text" role="alert">{{ error }}</p>
    </form>

    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="saving" @click="close">取消</button>
      <button v-if="!record" class="btn btn-ghost" type="button" :disabled="saving" @click="submit(true)">保存并继续</button>
      <button class="btn" type="button" :disabled="saving" @click="submit()">
        <span v-if="saving" class="spinner" aria-hidden="true"></span>
        {{ saving ? '保存中' : '保存记录' }}
      </button>
    </template>
  </AppDialog>
</template>

<style scoped>
.detail-switch {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  min-height: 46px;
  border-block: 1px solid var(--border);
  color: var(--text-1);
  font-weight: 550;
  cursor: pointer;
  -webkit-tap-highlight-color: transparent;
}
.detail-switch input {
  appearance: none;
  position: relative;
  width: 46px;
  height: 27px;
  flex: none;
  border-radius: 20px;
  margin: 0;
  background: var(--g-400);
  cursor: pointer;
}
.detail-switch input::before {
  content: '';
  position: absolute;
  inset: 3px 22px 3px 3px;
  background: white;
  border-radius: 14px;
  box-shadow: 0 1px 4px #101c3636;
}
.detail-switch input:checked { background: var(--action); }
.detail-switch input:checked::before { left: 22px; right: 3px; }
@media (prefers-reduced-motion: no-preference) {
  .detail-switch input { transition: background-color .18s; }
  .detail-switch input::before {
    transition: left .19s cubic-bezier(.24,1.24,.4,1), right .24s .045s cubic-bezier(.24,1.24,.4,1);
  }
  .detail-switch input:checked::before { transition-delay: .045s, 0s; transition-duration: .24s, .19s; }
}
.detail-sets { display: grid; gap: 7px; min-width: 0; }
.detail-row {
  display: grid;
  align-items: center;
  grid-template-columns: 24px repeat(3,minmax(0,1fr)) 40px;
  gap: 6px;
  text-align: center;
  font-variant-numeric: tabular-nums;
}
.detail-labels { font-size: 12px; color: var(--text-3); }
.detail-row .input { width: 100%; min-width: 0; text-align: center; padding-inline: 3px; }
.detail-row .icon-btn { width: 40px; height: 42px; }
@media (max-width: 720px) {
  .detail-row .input { font-size: 16px; }
}
</style>
