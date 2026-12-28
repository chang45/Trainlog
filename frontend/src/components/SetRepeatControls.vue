<script setup>
import { MAX_TRAINING_SETS } from '../utils/workouts'
import AppIcon from './AppIcon.vue'

defineProps({ count: { type: Number, required: true }, disabled: Boolean })
const emit = defineEmits(['repeat'])
</script>

<template>
  <div class="repeat-controls" role="group" aria-label="复制上一组">
    <span class="repeat-count" role="status" aria-atomic="true">
      <strong :key="count">{{ count }}</strong> 组
    </span>
    <div class="presets">
      <span>补到</span>
      <button v-for="total in [3, 4, 5, 6]" :key="total" type="button"
              :title="'复制上一组，补到 ' + total + ' 组'" :aria-label="'补到 ' + total + ' 组'"
              :class="{ reached: count === total }" :disabled="disabled || count >= total"
              @click="emit('repeat', total)">{{ total }}</button>
    </div>
    <button type="button" class="add-set" :disabled="disabled || count >= MAX_TRAINING_SETS"
            title="复制上一组" aria-label="复制上一组，增加一组" @click="emit('repeat', count + 1)">
      <AppIcon name="plus" :size="16" :stroke-width="2.2" />1 组
    </button>
  </div>
</template>

<style scoped>
.repeat-controls {
  container: repeats / inline-size;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  padding: 10px 0;
  font-size: 13px;
  color: var(--text-2);
  font-variant-numeric: tabular-nums;
}
.repeat-count, .presets, button { display: flex; align-items: center; gap: 4px; }
.repeat-count { margin-right: auto; min-width: 49px; overflow: hidden; }
.repeat-count strong { color: var(--text-1); font-size: 20px; line-height: 26px; }
.presets span { margin-right: 4px; }
button {
  justify-content: center;
  min-width: 41px;
  min-height: 42px;
  padding: 0;
  border-radius: 13px;
  background: white;
  border: 1px solid var(--border);
  color: var(--text-1);
  font-size: 15px;
  font-weight: 650;
  touch-action: manipulation;
  -webkit-tap-highlight-color: transparent;
}
button:disabled { color: var(--g-500); background: var(--g-100); border-color: transparent; cursor: default; }
.presets .reached { color: var(--action-hover); background: var(--action-soft); border-color: var(--p-200); }
.add-set { padding-inline: 13px; font-size: 14px; background: var(--action); color: white; border-color: transparent; }
@media (hover: hover) {
  .presets button:enabled:hover { color: var(--action-hover); border-color: var(--p-300); }
  .add-set:enabled:hover { background: var(--action-hover); }
}
@container repeats (max-width: 387px) {
  .presets { flex: 1; }
  .presets button { flex: 1; min-width: 32px; }
  .repeat-count { min-width: 0; }
  .presets span { margin: 0; font-size: 12px; }
  .add-set { padding-inline: 7px; gap: 1px; }
}
@container repeats (max-width: 295px) {
  .presets { flex-basis: 100%; order: 1; }
  .presets span { margin-right: 8px; }
}
@media (prefers-reduced-motion: no-preference) {
  button { transition: transform .32s cubic-bezier(.19,1.8,.44,1), background-color .16s; }
  button:active:enabled { transform: scale(.9,.84); transition-duration: .06s; }
  .repeat-count strong { animation: count-step .26s cubic-bezier(.24,1.4,.48,1); }
  @keyframes count-step { from { transform: translateY(65%); opacity: .25; } }
}
</style>
