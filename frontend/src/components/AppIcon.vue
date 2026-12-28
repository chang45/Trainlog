<script setup>
import { computed } from 'vue'

/**
 * 统一图标组件：全部 24×24、圆头、1.8 描边，保证整个界面视觉一致。
 * 用法：<AppIcon name="plus" :size="16" />
 */
const props = defineProps({
  name: { type: String, required: true },
  size: { type: [Number, String], default: 18 },
  strokeWidth: { type: [Number, String], default: 1.8 }
})

const ICONS = {
  cube: '<path d="m12 2 9 5v10l-9 5-9-5V7zM3 7l9 5 9-5M12 12v10"/>',
  home: '<path d="M3.2 10.5a3 3 0 0 1 1.1-2.3l6-4.8a2.7 2.7 0 0 1 3.4 0l6 4.8a3 3 0 0 1 1.1 2.3V18a3 3 0 0 1-3 3H6.2a3 3 0 0 1-3-3Z"/><path d="M9.5 16.8h5"/>',
  plan: '<rect x="3.5" y="4.5" width="17" height="16.5" rx="4"/><path d="M8 2.5v4M16 2.5v4M3.5 9.5h17m-12 5.3 2.4 2.3 4.7-4.5"/>',
  workout: '<g transform="rotate(-36 12 12)"><rect x="4.5" y="6.5" width="3.5" height="11" rx="1.4"/><rect x="16" y="6.5" width="3.5" height="11" rx="1.4"/><path d="M2 10v4m20-4v4M8 12h8"/></g>',
  nutrition: '<path d="M3 12.5h18a9.3 9.3 0 0 1-18 0ZM9 21h6M5 12.5A4.5 4.5 0 0 1 12 8m-1.5 4.5C11 6.4 14.4 3.4 20 3c.1 4.6-1 7.1-3.6 9.5m-2.6 0L16 9"/>',
  bell: '<path d="M5.5 10a6.5 6.5 0 0 1 13 0c0 4.5 2 5.5 2 6.5H3.5c0-1 2-2 2-6.5ZM10 20q2 2 4 0M12 2v1"/>',
  history: '<path d="M3 11a9 9 0 1 1 2.3 7M3 5v6h6M12 7v5l3 2"/>',
  mail: '<rect x="3" y="5" width="18" height="14" rx="3"/><path d="m4 7 8 6 8-6"/>',
  download: '<path d="M12 3v12m-5-5 5 5 5-5M4 15v4a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-4"/>',
  rows: '<path d="M9 6h12M9 12h12M9 18h12M3 6h1M3 12h1M3 18h1"/>',
  grid: '<rect x="3.5" y="3.5" width="7" height="7" rx="2"/><rect x="13.5" y="3.5" width="7" height="7" rx="2"/><rect x="3.5" y="13.5" width="7" height="7" rx="2"/><rect x="13.5" y="13.5" width="7" height="7" rx="2"/>',
  calendar:
    '<rect x="3.5" y="5" width="17" height="15.5" rx="3"/><path d="M8 3.5V7M16 3.5V7M3.5 10.5h17"/><path d="M8 14.5h2M14 14.5h2"/>',
  list: '<path d="M8.5 6.5h11M8.5 12h11M8.5 17.5h7"/><circle cx="4.4" cy="6.5" r="1.1" fill="currentColor" stroke="none"/><circle cx="4.4" cy="12" r="1.1" fill="currentColor" stroke="none"/><circle cx="4.4" cy="17.5" r="1.1" fill="currentColor" stroke="none"/>',
  bowl: '<path d="M3.5 11.5h17a8.5 8.5 0 0 1-17 0Z"/><path d="M8 4v3M12 2.5v4.5M16 4v3"/><path d="M9.5 20h5"/>',
  chart: '<path d="M3.5 20.5h17"/><path d="M6.5 20V13.5M12 20V5.5M17.5 20v-8.5"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  minus: '<path d="M5 12h14"/>',
  flame:
    '<path d="M12 21c3.5 0 6-2.4 6-5.6 0-3.4-2.7-5.3-3.8-8.2-.3-.7-1.2-.8-1.6-.1-.7 1.3-.9 2.6-.6 3.8-1.3-.7-2-2-2-3.4 0-.8-1-1.2-1.5-.5C7 9.2 6 11.5 6 14.4 6 18 8.5 21 12 21Z"/><path d="M12 21c-1.4 0-2.4-1.1-2.4-2.5 0-1.6 1.3-2.6 2.4-4.3 1.1 1.7 2.4 2.7 2.4 4.3 0 1.4-1 2.5-2.4 2.5Z"/>',
  clock: '<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5V12l3.2 2"/>',
  route:
    '<circle cx="6" cy="18" r="2.5"/><circle cx="18" cy="6" r="2.5"/><path d="M8.5 18h5.2a3.3 3.3 0 0 0 0-6.6H10a3.3 3.3 0 0 1 0-6.6h5.5"/>',
  dumbbell: '<path d="M4 9v6M7.5 7v10M16.5 7v10M20 9v6M7.5 12h9"/>',
  user: '<circle cx="12" cy="8" r="3.5"/><path d="M5.5 19c.8-3.2 3.4-5 6.5-5s5.7 1.8 6.5 5"/>',
  users:
    '<circle cx="9" cy="8" r="3.2"/><path d="M3.5 19c.7-3.1 3-4.8 5.5-4.8s4.8 1.7 5.5 4.8"/><circle cx="17" cy="9" r="2.4"/><path d="M15.6 14.4c2.3.1 4.2 1.7 4.9 4.3"/>',
  message:
    '<path d="M4 6.5A2.5 2.5 0 0 1 6.5 4h11A2.5 2.5 0 0 1 20 6.5v7a2.5 2.5 0 0 1-2.5 2.5H9l-5 4V6.5Z"/><path d="M8 9h8M8 12.5h5"/>',
  send: '<path d="M4 12l16-7-7 16-2.2-6.8L4 12Z"/><path d="M10.8 14.2L20 5"/>',
  logout:
    '<path d="M9 5H6.5A1.5 1.5 0 0 0 5 6.5v11A1.5 1.5 0 0 0 6.5 19H9"/><path d="M14 8l4 4-4 4M9 12h9"/>',
  edit: '<path d="M4 20h4L19 9a2.1 2.1 0 0 0-3-3L5 17v3Z"/><path d="M14.5 7.5l2 2"/>',
  trash:
    '<path d="M5 7h14M9.5 7V5h5v2M7 7l.8 12a2 2 0 0 0 2 1.9h4.4a2 2 0 0 0 2-1.9L17 7"/><path d="M10.5 11v5M13.5 11v5"/>',
  'chevron-left': '<path d="M14.5 6l-6 6 6 6"/>',
  'chevron-right': '<path d="M9.5 6l6 6-6 6"/>',
  'chevron-down': '<path d="M6 9.5l6 6 6-6"/>',
  'panel-left': '<rect x="3" y="4" width="18" height="16" rx="3"/><path d="M9 4v16m7-11-3 3 3 3"/>',
  'panel-right': '<rect x="3" y="4" width="18" height="16" rx="3"/><path d="M9 4v16m5-11 3 3-3 3"/>',
  close: '<path d="M6 6l12 12M18 6L6 18"/>',
  check: '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
  'check-circle': '<circle cx="12" cy="12" r="8.5"/><path d="M8.5 12.3l2.4 2.4 4.6-5"/>',
  search: '<circle cx="11" cy="11" r="6.5"/><path d="M16 16l4 4"/>',
  filter: '<path d="M4 7h16M7 12h10M10 17h4"/>',
  sparkles:
    '<path d="M11.5 3.5l1.7 4.5 4.5 1.7-4.5 1.7-1.7 4.5-1.7-4.5L5.3 9.7l4.5-1.7 1.7-4.5Z"/><path d="M18.2 14.6l.9 2.3 2.3.9-2.3.9-.9 2.3-.9-2.3-2.3-.9 2.3-.9.9-2.3Z"/>',
  camera:
    '<path d="M4 8.5A2.5 2.5 0 0 1 6.5 6h1.2l1.2-2h6.2l1.2 2h1.2A2.5 2.5 0 0 1 20 8.5v8A2.5 2.5 0 0 1 17.5 19h-11A2.5 2.5 0 0 1 4 16.5v-8Z"/><circle cx="12" cy="12.5" r="3.5"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 3v2M12 19v2M4.5 4.5l1.4 1.4M18.1 18.1l1.4 1.4M3 12h2M19 12h2M4.5 19.5l1.4-1.4M18.1 5.9l1.4-1.4"/>',
  moon: '<path d="M20 13.2A8.2 8.2 0 0 1 10.8 4a8.5 8.5 0 1 0 9.2 9.2Z"/>',
  target: '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="4.5"/><circle cx="12" cy="12" r="1.4" fill="currentColor" stroke="none"/>',
  'arrow-right': '<path d="M5 12h14M13 6l6 6-6 6"/>',
  refresh:
    '<path d="M20 11.5A8 8 0 0 0 6.3 6.8L4 9"/><path d="M4 4.5V9h4.5"/><path d="M4 12.5a8 8 0 0 0 13.7 4.7L20 15"/><path d="M20 19.5V15h-4.5"/>',
  info: '<circle cx="12" cy="12" r="8.5"/><path d="M12 11v5.2M12 7.7v.2"/>',
  eye: '<path d="M2.8 12S6.3 6.5 12 6.5 21.2 12 21.2 12 17.7 17.5 12 17.5 2.8 12 2.8 12Z"/><circle cx="12" cy="12" r="3"/>',
  'eye-off':
    '<path d="M4 4l16 16"/><path d="M9.9 5.2A9.6 9.6 0 0 1 12 4.9c5.7 0 9.2 5.2 9.2 5.2a17 17 0 0 1-2.5 3.1"/><path d="M6.4 7.3A17.4 17.4 0 0 0 2.8 10.1S6.3 15.3 12 15.3a9.4 9.4 0 0 0 3-.5"/><path d="M10 10a3 3 0 0 0 4 4"/>',
  lock: '<rect x="4.5" y="10.5" width="15" height="9.5" rx="2.5"/><path d="M8 10.5V8a4 4 0 0 1 8 0v2.5"/><path d="M12 14.2v2.2"/>',
  shield: '<path d="M12 3.5l7 2.5v5.4c0 4-2.9 7.6-7 9.1-4.1-1.5-7-5.1-7-9.1V6l7-2.5Z"/><path d="M8.8 12.2l2.2 2.2 4.2-4.4"/>',
  trophy:
    '<path d="M7.5 4h9v4.2a4.5 4.5 0 0 1-9 0V4Z"/><path d="M7.5 5.2H4.8v1.5a3.4 3.4 0 0 0 3.2 3.4M16.5 5.2h2.7v1.5a3.4 3.4 0 0 1-3.2 3.4"/><path d="M12 12.7v3.6M8.6 20h6.8"/>',
  trend: '<path d="M3.5 16.5l5-5 3.5 3.5 7.5-7.5"/><path d="M14 7.5h6v6"/>',
  menu: '<path d="M4 7h16M4 12h16M4 17h16"/>'
}

const inner = computed(() => ICONS[props.name] || ICONS.info)
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    :stroke-width="strokeWidth"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
    focusable="false"
    v-html="inner"
  ></svg>
</template>
