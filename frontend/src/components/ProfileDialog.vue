<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { updateProfile, uploadAvatar } from '../api/auth'
import PasswordChangeForm from './PasswordChangeForm.vue'
import AppDialog from './AppDialog.vue'
import AppIcon from './AppIcon.vue'
import { showToast } from '../utils/toast'

const props = defineProps({
  open: { type: Boolean, default: false },
  user: { type: Object, default: null }
})

const emit = defineEmits(['update:open', 'saved', 'password-changed'])
const passwordMode = ref(false)
const changingPassword = ref(false)
const busy = computed(() => saving.value || uploadingAvatar.value || changingPassword.value)

const form = reactive({
  heightCm: '',
  weightKg: '',
  age: '',
  gender: ''
})
const error = ref('')
const saving = ref(false)
const profileVersion = ref(null)
const uploadingAvatar = ref(false)
const avatarInput = ref(null)
const avatarInitial = computed(() => (props.user?.nickname || props.user?.username || 'T').slice(0, 1))

async function onAvatarSelected(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file || uploadingAvatar.value) return
  if (!['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type)) {
    error.value = '请选择 JPG、PNG、WebP 或 GIF 图片'
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    error.value = '图片不能超过 5MB'
    return
  }
  error.value = ''
  uploadingAvatar.value = true
  try {
    const updated = await uploadAvatar(file, profileVersion.value)
    profileVersion.value = updated.profileVersion
    emit('saved', updated)
    showToast('头像已更新')
  } catch (e) {
    error.value = e.message
  } finally {
    uploadingAvatar.value = false
  }
}

/** 每日消耗只认用户表里的 daily_calories，不在前端临时算 */
const dailyCalories = computed(() => {
  const value = props.user?.dailyCalories
  return value ? Number(value) : null
})

const proteinNormal = computed(() => {
  const value = props.user?.proteinNormal
  return value ? Number(value) : null
})

const proteinBulk = computed(() => {
  const value = props.user?.proteinBulk
  return value ? Number(value) : null
})

const proteinCut = computed(() => {
  const value = props.user?.proteinCut
  return value ? Number(value) : null
})

const GENDERS = [
  { value: 'MALE', label: '男' },
  { value: 'FEMALE', label: '女' }
]

const bmi = computed(() => {
  const height = Number(form.heightCm) / 100
  const weight = Number(form.weightKg)
  if (!height || !weight) return null
  const value = weight / (height * height)
  return Number.isFinite(value) ? value : null
})

const bmiText = computed(() => {
  if (!bmi.value) return ''
  if (bmi.value < 18.5) return '偏瘦'
  if (bmi.value < 24) return '正常'
  if (bmi.value < 28) return '偏胖'
  return '肥胖'
})

function reset() {
  passwordMode.value = false
  profileVersion.value = props.user?.profileVersion ?? null
  form.heightCm = props.user?.heightCm ?? ''
  form.weightKg = props.user?.weightKg ?? ''
  form.age = props.user?.age ?? ''
  form.gender = props.user?.gender || ''
  error.value = ''
}

watch(
  () => props.open,
  (open) => {
    if (open) reset()
  }
)

function close() {
  if (busy.value) return
  emit('update:open', false)
}

async function submit() {
  if (saving.value || uploadingAvatar.value) return
  error.value = ''
  const height = Number(form.heightCm)
  const weight = Number(form.weightKg)
  if (!height || height < 50 || height > 250) {
    error.value = '身高需在 50 至 250 厘米之间'
    return
  }
  if (!weight || weight < 20 || weight > 300) {
    error.value = '体重需在 20 至 300 公斤之间'
    return
  }
  const age = Number(form.age)
  if (!age || age < 10 || age > 100) {
    error.value = '年龄需在 10 至 100 岁之间'
    return
  }
  if (!form.gender) {
    error.value = '请选择性别'
    return
  }

  saving.value = true
  try {
    const updated = await updateProfile({
      heightCm: height,
      weightKg: weight,
      age,
      gender: form.gender,
      profileVersion: profileVersion.value
    })
    showToast('资料已保存')
    emit('saved', updated)
    emit('update:open', false)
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
    title="账号设置"
    :subtitle="user?.username"
    :icon="passwordMode ? 'lock' : 'user'"
    :busy="busy"
    @update:open="close"
  >
    <div class="profile-tabs" role="group" aria-label="账号设置">
      <button type="button" :aria-pressed="!passwordMode" :disabled="busy" @click="passwordMode = false">
        <AppIcon name="user" :size="16" />个人资料
      </button>
      <button type="button" :aria-pressed="passwordMode" :disabled="busy" @click="passwordMode = true">
        <AppIcon name="lock" :size="16" />修改密码
      </button>
    </div>
    <PasswordChangeForm v-if="passwordMode && open" :username="user?.username"
      @busy="changingPassword = $event" @changed="emit('password-changed')" />
    <form v-else-if="!passwordMode" @submit.prevent="submit">
      <div class="profile-avatar-picker">
        <span class="avatar profile-avatar-preview">
          <img v-if="user?.avatarUrl" :src="user.avatarUrl" alt="" />
          <template v-else>{{ avatarInitial }}</template>
        </span>
        <div>
          <strong>个人头像</strong>
          <p class="hint">支持 JPG、PNG、WebP、GIF，最大 5MB</p>
          <button type="button" class="btn btn-ghost" :disabled="uploadingAvatar || saving" @click="avatarInput?.click()">
            {{ uploadingAvatar ? '上传中…' : '更换头像' }}
          </button>
        </div>
        <input ref="avatarInput" class="profile-avatar-input" type="file" accept="image/jpeg,image/png,image/webp,image/gif" @change="onAvatarSelected" />
      </div>
      <div class="form-grid">
        <div class="field">
          <label for="profile-height">身高（厘米）</label>
          <input id="profile-height" v-model="form.heightCm" class="input" type="number" min="50" max="250"
                 step="0.1" placeholder="例如：175" />
        </div>

        <div class="field">
          <label for="profile-weight">体重（公斤）</label>
          <input id="profile-weight" v-model="form.weightKg" class="input" type="number" min="20" max="300"
                 step="0.1" placeholder="例如：68.5" />
        </div>

        <div class="field">
          <label for="profile-age">年龄</label>
          <input id="profile-age" v-model="form.age" class="input" type="number" min="10" max="100"
                 placeholder="例如：28" />
        </div>

        <div class="field">
          <label for="profile-gender">性别</label>
          <select id="profile-gender" v-model="form.gender" class="input">
            <option value="" disabled>请选择</option>
            <option v-for="item in GENDERS" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
        </div>

        <div v-if="bmi" class="profile-bmi full">
          <div class="profile-bmi-row">
            <span>当前 BMI</span>
            <b>{{ bmi.toFixed(1) }}</b>
            <span class="badge plain">{{ bmiText }}</span>
          </div>
          <p class="hint">BMI 只作参考，结合训练目标和体感一起看更准确。</p>
        </div>

        <div class="profile-info full">
          <div class="profile-info-head">
            <span class="profile-info-title">每日总消耗参考</span>
            <span class="pill"><AppIcon name="flame" :size="12" />数据库计算</span>
          </div>
          <div v-if="dailyCalories" class="profile-info-big">{{ dailyCalories }}<small>千卡 / 天</small></div>
          <p v-if="dailyCalories" class="hint">按当前资料估算，包含日常活动。</p>
          <p v-else class="hint">数据库暂无每日消耗，保存资料后自动计算并写入。</p>
        </div>

        <div class="profile-info full">
          <div class="profile-info-head">
            <span class="profile-info-title">每日蛋白质建议</span>
            <span class="pill"><AppIcon name="target" :size="12" />按阶段</span>
          </div>
          <div v-if="proteinNormal" class="profile-info-values">
            <span>维持<b>{{ proteinNormal }}g</b></span>
            <span>增肌<b>{{ proteinBulk }}g</b></span>
            <span>减脂<b>{{ proteinCut }}g</b></span>
          </div>
          <p v-else class="hint">数据库暂无蛋白质数据，保存资料后自动计算并写入。</p>
        </div>
      </div>

      <p v-if="error" class="error-text" role="alert">{{ error }}</p>
    </form>

    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="busy" @click="close">取消</button>
      <button v-if="passwordMode" class="btn" type="submit" form="change-password" :disabled="busy">
        {{ changingPassword ? '修改中…' : '确认修改' }}
      </button>
      <button v-else class="btn" type="button" :disabled="busy" @click="submit">
        {{ saving ? '保存中' : '保存资料' }}
      </button>
    </template>
  </AppDialog>
</template>

<style scoped>
.profile-tabs{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:4px;padding:4px;background:var(--surface-selected);border-radius:12px;margin-bottom:18px}
.profile-tabs button{display:flex;align-items:center;justify-content:center;gap:7px;min-height:39px;font-weight:600;font-size:14px;color:var(--text-2);background:transparent;border:1px solid transparent;border-radius:9px}
.profile-tabs button[aria-pressed=true]{background:var(--surface);color:var(--action);border-color:var(--border);box-shadow:0 2px 5px #142c2110}
</style>
