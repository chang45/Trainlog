<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchCaptcha, register } from '../api/auth'
import AuthLayout from '../components/AuthLayout.vue'
import CaptchaField from '../components/CaptchaField.vue'
import AppIcon from '../components/AppIcon.vue'

const router = useRouter()

const form = reactive({
  username: '',
  nickname: '',
  password: '',
  confirm: '',
  captchaCode: ''
})
const captcha = reactive({ id: '', image: '', expiresIn: 120, loading: false })
const error = ref('')
const submitting = ref(false)
const showPassword = ref(false)

const usernamePattern = /^[A-Za-z][A-Za-z0-9_]{2,31}$/
const passwordPattern = /^(?=.*[A-Za-z])(?=.*\d).{8,64}$/

async function refreshCaptcha() {
  if (captcha.loading) return
  captcha.loading = true
  captcha.id = ''
  captcha.image = ''
  try {
    const data = await fetchCaptcha()
    captcha.id = data.captchaId
    captcha.image = data.image
    captcha.expiresIn = data.expiresIn
    form.captchaCode = ''
  } catch {
    error.value = '验证码加载失败，请重新获取'
  } finally {
    captcha.loading = false
  }
}

function validate() {
  if (!usernamePattern.test(form.username.trim())) {
    return '用户名需以字母开头，3 至 32 位字母、数字或下划线'
  }
  if (!passwordPattern.test(form.password)) {
    return '密码需 8 至 64 位，且同时包含字母和数字'
  }
  if (form.password !== form.confirm) {
    return '两次输入的密码不一致'
  }
  if (!form.captchaCode.trim()) {
    return '请输入图片验证码'
  }
  if (!captcha.id) {
    return '验证码已失效，请点图片刷新'
  }
  return ''
}

async function onSubmit() {
  if (submitting.value) return
  error.value = ''
  const message = validate()
  if (message) {
    error.value = message
    return
  }

  submitting.value = true
  try {
    await register({
      username: form.username.trim(),
      nickname: form.nickname.trim(),
      password: form.password,
      captchaId: captcha.id,
      captchaCode: form.captchaCode.trim()
    })
    // 注册接口已经直接返回 token，auth.js 里已落盘，直接进主页
    router.replace('/')
  } catch (e) {
    error.value = e.message
    await refreshCaptcha()
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  refreshCaptcha()
})
</script>

<template>
  <AuthLayout title="创建账号" subtitle="注册 TrainLog，记录你的第一次训练。">
    <form class="auth-form" novalidate @submit.prevent="onSubmit">
      <div class="field">
        <label for="username">用户名</label>
        <div class="input-wrap">
          <AppIcon name="user" :size="20" />
          <input id="username" v-model="form.username" class="input" type="text" maxlength="32"
                 autocomplete="username" placeholder="字母开头，3 至 32 位" />
        </div>
      </div>

      <div class="field">
        <label for="nickname">昵称（选填）</label>
        <div class="input-wrap">
          <AppIcon name="sparkles" :size="20" />
          <input id="nickname" v-model="form.nickname" class="input" type="text" maxlength="50"
                 autocomplete="nickname" placeholder="不填则使用用户名" />
        </div>
      </div>

      <div class="field">
        <label for="password">密码</label>
        <div class="input-wrap">
          <AppIcon name="lock" :size="20" />
          <input id="password" v-model="form.password" class="input" :type="showPassword ? 'text' : 'password'"
                 maxlength="64" autocomplete="new-password" placeholder="8 至 64 位，含字母和数字"
                 style="padding-right: 44px" />
          <button class="input-action" type="button" :title="showPassword ? '隐藏密码' : '显示密码'"
                  @click="showPassword = !showPassword">
            <AppIcon :name="showPassword ? 'eye-off' : 'eye'" :size="20" />
          </button>
        </div>
      </div>

      <div class="field">
        <label for="confirm">确认密码</label>
        <div class="input-wrap">
          <AppIcon name="shield" :size="20" />
          <input id="confirm" v-model="form.confirm" class="input" :type="showPassword ? 'text' : 'password'"
                 maxlength="64" autocomplete="new-password" placeholder="再输入一次密码" />
        </div>
      </div>

      <CaptchaField v-model="form.captchaCode" :captcha="captcha"
                    @refresh="error = ''; refreshCaptcha()" @invalid="captcha.image = ''; captcha.id = ''" />

      <p v-if="error" class="alert" role="alert">{{ error }}</p>

      <button class="btn btn-block btn-lg" type="submit" :disabled="submitting">
        <span v-if="submitting" class="spinner" aria-hidden="true"></span>
        {{ submitting ? '注册中' : '注册并登录' }}
        <AppIcon v-if="!submitting" name="arrow-right" :size="19" />
      </button>
    </form>

    <p class="auth-switch">
      已有账号？<router-link to="/login">直接登录</router-link>
    </p>
  </AuthLayout>
</template>
