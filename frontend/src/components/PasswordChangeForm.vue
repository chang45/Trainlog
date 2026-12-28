<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { changePassword } from '../api/auth'
import { resetUserPassword } from '../api/admin'
import { passwordChangeIssue } from '../utils/password'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  username: String,
  resetUserId: { type: Number, default: null }
})
const adminReset = computed(() => props.resetUserId !== null)
const emit = defineEmits(['busy', 'changed'])
const fields = computed(() => [
  ...(!adminReset.value ? [{ key: 'currentPassword', label: '当前密码', placeholder: '请输入当前密码' }] : []),
  { key: 'newPassword', label: '新密码', placeholder: '请输入新密码' },
  { key: 'confirm', label: '确认新密码', placeholder: '再次输入新密码' }
])
const form = reactive({ currentPassword: '', newPassword: '', confirm: '' })
const visible = ref({})
const formElement = ref(null)
const saving = ref(false)
const submitted = ref(false)
const touched = reactive({})
const serverError = ref('')
const errorElement = ref(null)
const issue = computed(() => passwordChangeIssue(form, adminReset.value))
const rules = computed(() => [
  { label: '8 至 64 位', met: form.newPassword.length >= 8 && form.newPassword.length <= 64 },
  { label: '英文字母', met: /[A-Za-z]/.test(form.newPassword) },
  { label: '数字', met: /[0-9]/.test(form.newPassword) },
  ...(!adminReset.value ? [{ label: '与当前密码不同', met: !!form.currentPassword.trim() && !!form.newPassword && form.currentPassword !== form.newPassword }] : [])
])

function fieldError(key) {
  if (issue.value?.field !== key) return ''
  const live = (key === 'confirm' && form.confirm) || (key === 'newPassword' && form.newPassword.length > 64)
  return submitted.value || touched[key] || live ? issue.value.message : ''
}

function focusField(key) {
  formElement.value?.elements.namedItem(key)?.focus()
}

onMounted(() => focusField(fields.value[0].key))

async function submit() {
  if (saving.value) return
  submitted.value = true
  serverError.value = ''
  if (issue.value) {
    focusField(issue.value.field)
    return
  }
  visible.value = {}
  saving.value = true
  emit('busy', true)
  try {
    if (adminReset.value) await resetUserPassword(props.resetUserId, form.newPassword)
    else await changePassword(form)
    emit('changed')
  } catch (e) {
    serverError.value = e.message
  } finally {
    saving.value = false
    emit('busy', false)
  }
  if (serverError.value) {
    await nextTick()
    errorElement.value?.focus()
  }
}
</script>

<template>
  <form :id="adminReset ? 'reset-password' : 'change-password'" ref="formElement" class="password-fields" novalidate @submit.prevent="submit">
    <input type="text" name="username" :value="username" autocomplete="username" hidden readonly />
    <div v-for="field in fields" :key="field.key" class="field">
      <label :for="field.key">{{ field.label }}</label>
      <div class="input-wrap">
        <AppIcon name="lock" :size="17" />
        <input :id="field.key" v-model="form[field.key]" :name="field.key"
          class="input" :type="visible[field.key] ? 'text' : 'password'"
          :autocomplete="field.key === 'currentPassword' ? 'current-password' : 'new-password'"
          :placeholder="field.placeholder" :disabled="saving" :aria-invalid="!!fieldError(field.key)"
          :aria-describedby="field.key + '-hint'"
          autocapitalize="none" autocorrect="off" spellcheck="false" required
          @blur="touched[field.key] = true" @input="serverError = ''" />
        <button type="button" class="input-action" :disabled="saving"
          :aria-label="(visible[field.key] ? '隐藏' : '显示') + field.label" :aria-pressed="!!visible[field.key]"
          @click="visible[field.key] = !visible[field.key]">
          <AppIcon :name="visible[field.key] ? 'eye-off' : 'eye'" :size="18" />
        </button>
      </div>
      <div :id="field.key + '-hint'" class="feedback">
        <div v-if="field.key === 'newPassword'" class="rules">
          <span v-for="rule in rules" :key="rule.label" :class="{ met: rule.met }">
            <AppIcon v-if="rule.met" name="check-circle" :size="14" />
            <i v-else aria-hidden="true"></i>{{ rule.label }}
          </span>
        </div>
        <span v-if="fieldError(field.key)" class="invalid" role="alert">{{ fieldError(field.key) }}</span>
        <span v-else-if="field.key === 'confirm' && form.confirm && form.confirm === form.newPassword" class="met" role="status">
          <AppIcon name="check-circle" :size="14" />两次输入一致
        </span>
      </div>
    </div>
    <p v-if="serverError" ref="errorElement" class="error-text" role="alert" tabindex="-1">{{ serverError }}</p>
    <div class="tip-box">
      <AppIcon name="shield" :size="17" />
      <span v-if="adminReset">重置后，该用户的所有设备都需要重新登录。请私下告知用户新密码，并提醒其登录后修改。</span>
      <span v-else>修改成功后，所有设备都需要用新密码重新登录。</span>
    </div>
  </form>
</template>

<style scoped>
.password-fields{display:grid;gap:16px}
.password-fields .input{padding-right:44px;min-height:44px}
.password-fields .input-action{width:38px;height:38px;right:3px}
.password-fields .input[aria-invalid=true]{border-color:var(--danger)}
.feedback{display:grid;gap:6px;font-size:12px;line-height:18px;color:var(--text-2)}
.feedback:empty{display:none}
.rules{display:flex;flex-wrap:wrap;gap:4px 12px}
.feedback span{display:inline-flex;gap:4px;align-items:center}
.rules i{width:10px;height:10px;margin:2px;border:1px solid var(--text-3);border-radius:50%}
.met{color:var(--action)}
.invalid{color:var(--danger)}
.password-fields .tip-box{align-items:flex-start;line-height:1.6;background:var(--action-soft);color:var(--text-2);border-radius:10px}
.password-fields .tip-box svg{flex:none;color:var(--action)}
.password-fields .error-text{margin:0}
</style>
