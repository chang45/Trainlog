<script setup>
defineProps({ markOnly: Boolean })
</script>

<template>
  <span class="train-logo">
    <svg viewBox="0 0 42 32" fill="currentColor" aria-hidden="true">
      <path d="M4 2h30l-3 7H21l-9 21H4l9-21H1zM23 12h8l-4.5 11H41l-3 7H15.5z" />
    </svg>
    <template v-if="!markOnly">TrainLog</template>
  </span>
</template>

<style scoped>
.train-logo {
  display: inline-flex;
  align-items: center;
  gap: .35em;
  font-size: 24px;
  font-weight: 800;
  line-height: 1.2;
  letter-spacing: -.055em;
}

svg {
  width: 1.48em;
  color: var(--logo-color, var(--action));
}
</style>
