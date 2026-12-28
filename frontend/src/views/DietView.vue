<script setup>
import { computed, inject, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  deleteDietRecord,
  fetchDietRecords,
  updateDietRecord
} from '../api/diet'
import AppDialog from '../components/AppDialog.vue'
import AppIcon from '../components/AppIcon.vue'
import DailyNutritionSummary from '../components/DailyNutritionSummary.vue'
import { fetchPrograms } from '../api/plan'
import { proteinTargetForGoal, summarizeDiet } from '../utils/nutrition'
import { useDailyTrainingEnergy } from '../utils/useDailyTrainingEnergy'
import { useDietRecognition } from '../stores/dietRecognition'
import { askConfirm } from '../utils/confirm'
import { showToast } from '../utils/toast'

const MEALS = [
  { value: 'BREAKFAST', label: '早餐', icon: 'sun', color: '#c9922c', soft: '#fdf5e3' },
  { value: 'LUNCH', label: '午餐', icon: 'bowl', color: '#f2542d', soft: '#fff0e9' },
  { value: 'DINNER', label: '晚餐', icon: 'moon', color: '#7a5cd6', soft: '#f1edfd' }
]

function today() {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

const route = useRoute()
const currentUser = inject('currentUser', null)
const queryDate = () => typeof route.query.date === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(route.query.date) ? route.query.date : today()
const date = ref(queryDate())
const records = ref([])
const loading = ref(true)
const dietFailed = ref(false)
const targetLoading = ref(true)
const targetFailed = ref(false)
const activeProgram = ref(null)
const trainingEnergy = useDailyTrainingEnergy(date)
const proteinTarget = computed(() => proteinTargetForGoal(currentUser?.value, activeProgram.value?.goal))
const goalLabel = computed(() => ({ BULK:'增肌', CUT:'减脂', MAINTAIN:'维持' })[activeProgram.value?.goal] || '维持')
const energyReference = computed(() => {
  const value = Number(currentUser?.value?.dailyCalories)
  return Number.isFinite(value) && value > 0 ? value : null
})
async function loadTarget() {
  try {
    const programs = await fetchPrograms()
    activeProgram.value = (Array.isArray(programs) ? programs : []).find(item => item.active) || null
  } catch { targetFailed.value = true }
  finally { targetLoading.value = false }
}
watch(() => route.query.date, () => { date.value = queryDate() })
const { pending, completed, recognizing: busy, startRecognition, resumeRecognition } = useDietRecognition()
const recognizing = computed(() => pending.value?.date === date.value ? pending.value.mealType : '')
const fileInput = ref(null)
const activeMeal = ref('BREAKFAST')
let loadRequestId = 0

const dialogOpen = ref(false)
const editingId = ref(null)
const saving = ref(false)
const form = reactive({
  mealType: 'BREAKFAST',
  foodName: '',
  calories: '',
  protein: '',
  carbs: '',
  fat: ''
})

const totals = computed(() => summarizeDiet(records.value))

const macros = computed(() => {
  const energy = {
    protein: totals.value.protein * 4,
    carbs: totals.value.carbs * 4,
    fat: totals.value.fat * 9
  }
  const sum = energy.protein + energy.carbs + energy.fat
  return [
    { key: 'protein', label: '蛋白质', color: 'var(--action)' },
    { key: 'carbs', label: '碳水化合物', color: '#099d8c' },
    { key: 'fat', label: '脂肪', color: '#ed8c32' }
  ].map(macro => ({
    ...macro,
    value: totals.value[macro.key],
    percent: sum ? energy[macro.key] / sum * 100 : 0
  }))
})

// 环形图使用原始比例，仅在显示百分比时取整。
const macroRing = computed(() => {
  let end = 0
  const stops = macros.value.map(macro => {
    const start = end
    end += macro.percent
    return macro.color + ' ' + start + '% ' + end + '%'
  })
  return end ? 'conic-gradient(' + stops.join(', ') + ')' : 'var(--g-150)'
})

const dateLabel = computed(() => {
  if (!date.value) return '今天'
  const [, m, d] = date.value.split('-')
  return `${Number(m)} 月 ${Number(d)} 日`
})

function mealLabel(type) {
  return MEALS.find((meal) => meal.value === type)?.label || '用餐'
}

function mealRecords(type) {
  return records.value.filter((item) => item.mealType === type)
}

function mealCalories(type) {
  return mealRecords(type).reduce((sum, item) => sum + (Number(item.calories) || 0), 0)
}

async function load() {
  const requestId = ++loadRequestId
  const requestedDate = date.value
  loading.value = true
  dietFailed.value = false
  try {
    const data = await fetchDietRecords(requestedDate)
    if (requestId === loadRequestId) records.value = Array.isArray(data) ? data : []
  } catch (e) {
    if (requestId === loadRequestId) {
      records.value = []
      dietFailed.value = true
      showToast(e.message, 'error')
    }
  } finally {
    if (requestId === loadRequestId) loading.value = false
  }
}

function triggerUpload(mealType) {
  if (busy.value) return
  activeMeal.value = mealType
  fileInput.value?.click()
}

function onFileChange(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  void startRecognition(file, activeMeal.value, date.value)
}

function openEdit(item) {
  editingId.value = item.id
  form.mealType = item.mealType
  form.foodName = item.foodName
  form.calories = item.calories ?? ''
  form.protein = item.protein ?? ''
  form.carbs = item.carbs ?? ''
  form.fat = item.fat ?? ''
  dialogOpen.value = true
}

async function saveEdit() {
  if (saving.value) return
  if (!form.foodName.trim()) {
    showToast('请填写食物名', 'error')
    return
  }
  saving.value = true
  try {
    await updateDietRecord(editingId.value, {
      mealType: form.mealType,
      foodName: form.foodName.trim(),
      calories: form.calories === '' ? null : Number(form.calories),
      protein: form.protein === '' ? null : Number(form.protein),
      carbs: form.carbs === '' ? null : Number(form.carbs),
      fat: form.fat === '' ? null : Number(form.fat),
      eatenDate: date.value
    })
    showToast('饮食记录已更新')
    dialogOpen.value = false
    await load()
  } catch (e) {
    showToast(e.message, 'error')
  } finally {
    saving.value = false
  }
}

async function remove(item) {
  const ok = await askConfirm({
    title: '删除饮食记录',
    message: `确定删除「${item.foodName}」这条饮食记录吗？删除后无法恢复。`,
    confirmText: '删除记录'
  })
  if (!ok) return
  try {
    await deleteDietRecord(item.id)
    await load()
    showToast('饮食记录已删除，可重新添加')
  } catch (e) {
    showToast(e.message, 'error')
  }
}

watch(date, value => { if (!value) date.value = today(); else void load() })
watch(completed, result => {
  if (result?.status === 'SUCCESS' && result.date === date.value) void load()
})
onMounted(() => {
  void resumeRecognition()
  void load()
  void loadTarget()
})
</script>

<template>
  <div>
    <header class="page-head compact-head">
      <div class="page-head-text">
        <h1 class="page-title">每日饮食</h1>
        <p class="page-sub">拍照记录三餐，AI 估算热量和营养素，识别后可手动调整。</p>
      </div>
      <div class="page-actions">
        <input v-model="date" class="input" type="date" style="width: 158px" aria-label="选择日期" />
      </div>
    </header>

    <div v-if="pending && pending.date !== date" class="recognition-notice" role="status">
      <span class="spinner dark" aria-hidden="true"></span>
      {{ pending.date }} 的{{ mealLabel(pending.mealType) }}照片正在识别
      <button class="text-button" type="button" @click="date = pending.date">查看进度</button>
    </div>

    <DailyNutritionSummary :date="date" :date-label="dateLabel" :diet="totals" :diet-record-count="records.length"
                           :diet-loading="loading" :diet-failed="dietFailed" :training="trainingEnergy.summary.value"
                           :training-loading="trainingEnergy.loading.value" :training-failed="trainingEnergy.failed.value"
                           :protein-target="proteinTarget" :goal-label="goalLabel" :target-loading="targetLoading"
                           :target-failed="targetFailed" :energy-reference="energyReference" />

    <section class="panel macro-panel" :aria-busy="loading">
      <div class="macro-ring" :style="{ background: loading ? 'var(--g-150)' : macroRing }">
        <div class="macro-energy">
          <span>三大营养素</span>
          <b class="macro-ring-label">供能占比</b>
        </div>
      </div>
      <div class="macro-summary">
        <h2 class="panel-title">营养素供能占比</h2>
        <p class="panel-sub">{{ dateLabel }} · {{ loading ? '读取中…' : records.length + ' 条饮食记录' }}</p>
      </div>
      <div class="macro-grid">
        <div v-for="macro in macros" :key="macro.key" class="macro-card" :style="{ '--macro-color': macro.color }">
          <span class="macro-label">{{ macro.label }}</span>
          <div class="macro-value">{{ loading ? '—' : macro.value.toFixed(1) }}<small>g</small></div>
          <span class="macro-share">{{ loading ? '—' : Math.round(macro.percent) + '%' }}</span>
        </div>
      </div>
    </section>

    <input ref="fileInput" type="file" accept="image/*" style="display: none" @change="onFileChange" />

    <div v-if="loading" class="diet-meals">
      <div v-for="i in 3" :key="i" class="skeleton" style="height: 260px; border-radius: 16px"></div>
    </div>

    <div v-else class="diet-meals">
      <section v-for="meal in MEALS" :key="meal.value" class="meal-card" :style="{ '--meal-tint': meal.soft, '--meal-color': meal.color }">
        <header class="meal-head">
          <span class="meal-icon" aria-hidden="true"><AppIcon :name="meal.icon" :size="21" /></span>
          <div class="meal-head-main">
            <h2 class="meal-title">{{ meal.label }}</h2>
            <div class="meal-count">
              {{ mealRecords(meal.value).length }} 条记录 · {{ mealCalories(meal.value) }} 千卡
            </div>
          </div>
          <button class="meal-upload" type="button" :disabled="busy"
                  @click="triggerUpload(meal.value)">
            <AppIcon :name="recognizing === meal.value ? 'refresh' : 'camera'" :size="14" />
            {{ recognizing === meal.value ? '识别中' : '拍照识别' }}
          </button>
        </header>

        <div class="meal-body">
          <template v-if="mealRecords(meal.value).length">
            <div v-if="recognizing === meal.value" class="meal-recognizing" role="status">
              <span class="spinner dark" aria-hidden="true"></span>
              {{ pending?.progress || '正在提交照片…' }}
            </div>
            <div class="meal-list">
              <div v-for="item in mealRecords(meal.value)" :key="item.id" class="meal-item">
                <div class="meal-item-main">
                  <div class="meal-item-name">{{ item.foodName }}</div>
                  <div class="meal-item-macros">
                    蛋白 {{ item.protein ?? 0 }}g · 碳水 {{ item.carbs ?? 0 }}g · 脂肪 {{ item.fat ?? 0 }}g
                  </div>
                </div>
                <span class="meal-item-kcal">{{ item.calories ?? 0 }}<small> 千卡</small></span>
                <div class="meal-item-actions">
                  <button class="icon-btn" type="button" title="编辑" @click="openEdit(item)">
                    <AppIcon name="edit" :size="14" />
                  </button>
                  <button class="icon-btn danger" type="button" title="删除" @click="remove(item)">
                    <AppIcon name="trash" :size="14" />
                  </button>
                </div>
              </div>
            </div>
          </template>

          <div v-else-if="recognizing === meal.value" class="meal-recognizing" role="status">
            <span class="spinner dark" aria-hidden="true"></span>
            {{ pending?.progress || '正在提交照片…' }}
          </div>

          <button v-else class="meal-drop" type="button" :disabled="busy"
                  @click="triggerUpload(meal.value)">
            <AppIcon name="camera" :size="20" />
            <b>拍张照片记录{{ meal.label }}</b>
            <small>AI 自动估算热量与三大营养素</small>
          </button>
        </div>
      </section>
    </div>

    <AppDialog
      :open="dialogOpen"
      title="编辑饮食记录"
      subtitle="AI 识别结果可以手动改，改完保存即可。"
      icon="bowl"
      :busy="saving"
      @update:open="dialogOpen = $event"
    >
      <form @submit.prevent="saveEdit">
        <div class="form-grid">
          <div class="field">
            <label for="diet-meal">餐次</label>
            <select id="diet-meal" v-model="form.mealType" class="input">
              <option v-for="meal in MEALS" :key="meal.value" :value="meal.value">{{ meal.label }}</option>
            </select>
          </div>
          <div class="field">
            <label for="diet-food">食物</label>
            <input id="diet-food" v-model="form.foodName" class="input" maxlength="100" />
          </div>
          <div class="field">
            <label for="diet-calories">热量（千卡）</label>
            <input id="diet-calories" v-model="form.calories" class="input" type="number" min="0" max="5000" />
          </div>
          <div class="field">
            <label for="diet-protein">蛋白质（克）</label>
            <input id="diet-protein" v-model="form.protein" class="input" type="number" min="0" max="500" step="0.1" />
          </div>
          <div class="field">
            <label for="diet-carbs">碳水（克）</label>
            <input id="diet-carbs" v-model="form.carbs" class="input" type="number" min="0" max="500" step="0.1" />
          </div>
          <div class="field">
            <label for="diet-fat">脂肪（克）</label>
            <input id="diet-fat" v-model="form.fat" class="input" type="number" min="0" max="500" step="0.1" />
          </div>
        </div>
      </form>

      <template #footer>
        <button class="btn btn-ghost" type="button" :disabled="saving" @click="dialogOpen = false">取消</button>
        <button class="btn" type="button" :disabled="saving" @click="saveEdit">
          {{ saving ? '保存中' : '保存修改' }}
        </button>
      </template>
    </AppDialog>
  </div>
</template>

<style scoped>
.macro-ring-label{font-size:clamp(14px,1.5vw,20px)!important;letter-spacing:0}
</style>
