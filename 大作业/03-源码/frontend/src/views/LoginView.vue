<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { fetchCaptcha, login } from '../api/auth'
import AuthLayout from '../components/AuthLayout.vue'
import CaptchaField from '../components/CaptchaField.vue'
import AppIcon from '../components/AppIcon.vue'

const router = useRouter()
const route = useRoute()

const form = reactive({ username: '', password: '', captchaCode: '' })
const captcha = reactive({ id: '', image: '', expiresIn: 120, loading: false })
const error = ref('')
const submitting = ref(false)
const showPassword = ref(false)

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

async function onSubmit() {
  if (submitting.value) return
  error.value = ''
  if (!form.username.trim()) {
    error.value = '请输入用户名'
    return
  }
  if (!form.password) {
    error.value = '请输入密码'
    return
  }
  if (!form.captchaCode.trim()) {
    error.value = '请输入图片验证码'
    return
  }
  if (!captcha.id) {
    error.value = '验证码已失效，请点图片刷新'
    await refreshCaptcha()
    return
  }

  submitting.value = true
  try {
    await login({
      username: form.username.trim(),
      password: form.password,
      captchaId: captcha.id,
      captchaCode: form.captchaCode.trim()
    })
    const requested = route.query.redirect
    const redirect = typeof requested === 'string' && requested.startsWith('/') && !requested.startsWith('//')
      ? requested : '/'
    router.replace(redirect)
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
  <AuthLayout title="欢迎回来" subtitle="登录 TrainLog，继续你的训练计划。">
    <form class="auth-form" novalidate @submit.prevent="onSubmit">
      <div class="field">
        <label for="username">用户名</label>
        <div class="input-wrap">
          <AppIcon name="user" :size="20" />
          <input id="username" v-model="form.username" class="input" type="text" maxlength="50"
                 autocomplete="username" placeholder="请输入用户名" />
        </div>
      </div>

      <div class="field">
        <label for="password">密码</label>
        <div class="input-wrap">
          <AppIcon name="lock" :size="20" />
          <input id="password" v-model="form.password" class="input" :type="showPassword ? 'text' : 'password'"
                 maxlength="64" autocomplete="current-password" placeholder="请输入密码"
                 style="padding-right: 44px" />
          <button class="input-action" type="button" :title="showPassword ? '隐藏密码' : '显示密码'"
                  @click="showPassword = !showPassword">
            <AppIcon :name="showPassword ? 'eye-off' : 'eye'" :size="20" />
          </button>
        </div>
      </div>

      <CaptchaField v-model="form.captchaCode" :captcha="captcha"
                    @refresh="error = ''; refreshCaptcha()" @invalid="captcha.image = ''; captcha.id = ''" />

      <p v-if="error" class="alert" role="alert">{{ error }}</p>

      <button class="btn btn-block btn-lg" type="submit" :disabled="submitting">
        <span v-if="submitting" class="spinner" aria-hidden="true"></span>
        {{ submitting ? '登录中' : '登录' }}
        <AppIcon v-if="!submitting" name="arrow-right" :size="19" />
      </button>
    </form>

    <p class="auth-switch">
      还没有账号？<router-link to="/register">立即注册</router-link>
    </p>
  </AuthLayout>
</template>
