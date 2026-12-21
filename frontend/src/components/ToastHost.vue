<script setup>
import AppIcon from './AppIcon.vue'
import { toasts, removeToast } from '../utils/toast'
</script>

<template>
  <div class="toast-host" aria-live="polite">
    <TransitionGroup name="toast">
      <div
        v-for="item in toasts"
        :key="item.id"
        class="toast"
        :class="item.type"
        role="status"
      >
        <span class="toast-icon" aria-hidden="true">
          <AppIcon :name="item.type === 'error' ? 'info' : 'check-circle'" :size="15" />
        </span>
        <span class="toast-message">{{ item.message }}</span>
        <button class="toast-close" type="button" aria-label="关闭提示" @click="removeToast(item.id)">
          <AppIcon name="close" :size="14" />
        </button>
      </div>
    </TransitionGroup>
  </div>
</template>
