<script setup>
import AppDialog from './AppDialog.vue'
import { confirmState, settleConfirm } from '../utils/confirm'

function cancel() {
  settleConfirm(false)
}

function confirm() {
  settleConfirm(true)
}
</script>

<template>
  <AppDialog
    :open="confirmState.open"
    :title="confirmState.title"
    icon="info"
    tone="danger"
    @update:open="cancel"
  >
    <p class="confirm-message">{{ confirmState.message }}</p>

    <template #footer>
      <button class="btn btn-ghost" type="button" @click="cancel">{{ confirmState.cancelText }}</button>
      <button class="btn btn-danger-solid" type="button" @click="confirm">{{ confirmState.confirmText }}</button>
    </template>
  </AppDialog>
</template>
