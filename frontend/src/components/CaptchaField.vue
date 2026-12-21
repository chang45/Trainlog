<script setup>
import AppIcon from './AppIcon.vue'

defineProps({ captcha: { type: Object, required: true } })
defineEmits(['refresh', 'invalid'])
const code = defineModel({ type: String, required: true })
</script>

<template>
  <div class="field">
    <label for="captcha">图形验证码</label>
    <div class="captcha-row">
      <div class="input-wrap">
        <AppIcon name="shield" :size="20" />
        <input id="captcha" v-model="code" class="input" type="text" maxlength="4"
               autocomplete="off" placeholder="输入验证码" />
      </div>
      <button type="button" class="captcha-box" :disabled="captcha.loading"
              :title="'点击换一张，有效期 ' + captcha.expiresIn + ' 秒'" aria-label="刷新验证码"
              @click="$emit('refresh')">
        <img v-if="captcha.image" :src="captcha.image" alt="图片验证码" @error="$emit('invalid')" />
        <span v-else>{{ captcha.loading ? '加载中…' : '重新获取' }}</span>
        <AppIcon name="refresh" :size="17" />
      </button>
    </div>
  </div>
</template>
