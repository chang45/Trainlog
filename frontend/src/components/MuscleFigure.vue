<script setup>
import { computed } from 'vue'
import { MUSCLE_COLORS, muscleLevel } from '../utils/muscleHeatmap'

const props = defineProps({
  side: { type: String, required: true },
  muscles: { type: Array, required: true },
  period: { type: Number, required: true },
  selected: String,
  selectedDetail: String,
  detailed: Boolean,
  unavailable: Boolean
})
const emit = defineEmits(['select'])
const back = computed(() => props.side === 'back')
const byType = computed(() => Object.fromEntries(props.muscles.map(item => [item.type, item])))

// 左半身轮廓及肌群分区，右半身镜像；分区是训练记录分类示意而非医学解剖图。
const halfBody = 'M90 49 L79 41 L77 56 Q72 62 50 66 C34 67 26 81 29 101 Q22 116 24 132 C15 141 16 163 15 176 L10 187 L9 198 L15 205 Q20 208 22 203 L24 191 L26 199 Q30 201 30 195 L29 178 Q40 157 42 140 Q51 127 51 108 Q54 127 59 137 L56 154 C49 175 49 202 55 223 L58 246 L59 255 Q52 274 60 300 L63 322 L53 337 Q48 345 56 346 L74 346 Q79 345 79 337 L78 322 L79 304 C83 288 87 277 80 257 L79 243 Q88 216 90 192 Z'
const lateral = { type: 'SHOULDER', id: 'lateral', paths: [
  'M53 67 C36 67 26 82 30 103 Q37 102 43 95 Q40 78 53 67Z'
] }
const forearm = { type: 'ARM', id: 'forearm', paths: [
  'M25 135 Q30 143 40 138 C40 150 31 169 26 178 L18 176 Q15 152 25 135Z'
] }
const calf = { type: 'LEG', id: 'calf', paths: [
  'M62 254 C54 273 60 297 68 305 L72 287 Q72 262 62 254Z',
  'M65 257 C75 271 71 289 70 301 Q88 284 76 253Z'
] }
const inner = { type: 'LEG', id: 'inner', paths: [
  'M73 183 Q79 188 88 191 Q87 208 77 229 Q79 207 73 183Z'
] }
const front = [
  lateral,
  { type: 'SHOULDER', id: 'anterior', paths: [
    'M44 96 C39 75 55 63 71 67 C57 71 58 88 44 96Z'
  ] },
  { type: 'CHEST', id: 'upper', paths: [
    'M51 89 Q61 70 71 68 L88 74 L88 85 Q72 79 51 89Z'
  ] },
  { type: 'CHEST', id: 'middle', paths: [
    'M51 90 Q71 80 88 86 L88 98 Q71 102 52 96Z'
  ] },
  { type: 'CHEST', id: 'lower', paths: [
    'M52 97 Q71 103 88 99 L88 105 Q70 117 55 104Z'
  ] },
  { type: 'ARM', id: 'biceps', paths: [
    'M30 104 Q41 101 50 93 C52 113 45 132 32 138 Q22 128 30 104Z'
  ] },
  forearm,
  { type: 'ABS', id: 'side', paths: [
    'M54 105 Q60 109 71 111 Q68 137 72 160 L58 151 Q61 138 57 123Z'
  ] },
  { type: 'ABS', id: 'abs', paths: [
    'M73 111 Q81 111 88 108 L88 123 Q80 121 72 125Z',
    'M72 126 Q80 123 88 125 L88 138 Q79 135 71 139Z',
    'M71 141 Q79 137 88 140 L88 154 Q78 150 72 153Z',
    'M73 155 Q81 152 88 156 L88 177 Q78 170 73 155Z'
  ] },
  { type: 'LEG', id: 'quad', paths: [
    'M57 157 Q65 167 72 182 C77 203 73 232 67 243 Q52 222 53 189 Q53 172 57 157Z',
    'M75 201 Q81 225 76 240 L70 245 Q70 233 75 201Z'
  ] },
  inner, calf
]
const rear = [
  lateral,
  { type: 'SHOULDER', id: 'rear', paths: [
    'M44 95 Q40 75 55 67 L68 72 Q60 89 44 95Z'
  ] },
  { type: 'BACK', id: 'traps', paths: [
    'M57 66 Q73 63 79 56 L88 61 L88 112 Q77 102 69 72Z'
  ] },
  { type: 'BACK', id: 'scapula', paths: [
    'M51 94 Q63 86 69 74 Q77 101 84 109 Q60 104 51 94Z'
  ] },
  { type: 'BACK', id: 'lats', paths: [
    'M52 96 Q66 107 86 111 Q80 131 61 143 Q53 121 52 96Z'
  ] },
  { type: 'BACK', id: 'lumbar', paths: [
    'M62 145 Q80 133 88 113 L88 162 Q79 151 62 145Z'
  ] },
  { type: 'ARM', id: 'triceps', paths: [
    'M30 104 Q40 101 50 94 Q52 115 42 132 L34 138 Q19 126 30 104Z'
  ] },
  forearm,
  { type: 'HIPS', id: 'medius', paths: [
    'M59 146 Q68 149 80 157 Q66 157 55 172Z'
  ] },
  { type: 'HIPS', id: 'maximus', paths: [
    'M55 174 Q67 154 82 159 L88 167 L88 185 Q78 194 62 184Z'
  ] },
  { type: 'LEG', id: 'ham', paths: [
    'M54 177 Q62 189 76 190 Q80 213 74 234 L70 247 Q49 220 54 177Z',
    'M78 191 L87 192 Q82 226 75 244 Q79 210 78 191Z'
  ] },
  calf
]
const regions = computed(() => (back.value ? rear : front).map(region => {
  const group = byType.value[region.type]
  const area = props.detailed && group?.areas?.find(item => item.id === region.id)
  const summary = area || group
  const active = props.selected === region.type && (!props.selectedDetail || props.selectedDetail === region.id)
  const level = props.unavailable ? 0 : muscleLevel(summary?.days || 0, props.period)
  const title = (summary?.name || summary?.label) + ' · ' + (props.unavailable ? '数据未加载' : (summary?.days || 0) + ' 个训练日')
  return { ...region, active, title, color: MUSCLE_COLORS[level] }
}))
</script>

<template>
  <figure class="muscle-figure">
    <svg class="body-figure" viewBox="3 0 174 352" role="img"
         :aria-label="back ? '人体背面肌群训练频率示意' : '人体正面肌群训练频率示意'">
      <g class="body-base" aria-hidden="true">
        <path :d="halfBody" />
        <path :d="halfBody" transform="translate(180 0) scale(-1 1)" />
        <path d="M90 5 Q69 5 72 27 Q68 25 72 37 L75 38 L77 45 L85 52 Q90 54 95 52 L103 45 L105 38 L108 37 Q112 25 108 27 Q111 5 90 5Z" />
      </g>
      <g v-for="region in regions" :key="region.id" class="muscle-region"
         :class="{ 'is-selected': region.active, 'is-unavailable': unavailable }"
         :fill="region.color" @click="!unavailable && emit('select', region.type, detailed ? region.id : '')">
        <title>{{ region.title }}</title>
        <g v-for="(path, i) in region.paths" :key="i">
          <path :d="path" />
          <path :d="path" transform="translate(180 0) scale(-1 1)" />
        </g>
      </g>
      <g class="body-lines" aria-hidden="true">
        <path d="M90 74 L90 154 M90 181 L90 192" />
        <path d="M62 249 Q67 255 72 250 M108 250 Q113 255 118 249 M63 323 L77 323 M103 323 L117 323" />
        <path v-if="!back" d="M79 54 L86 67 M101 54 L94 67 M66 64 L90 71 L114 64" />
      </g>
    </svg>
    <figcaption>{{ back ? '背面' : '正面' }}</figcaption>
  </figure>
</template>

<style scoped>
.muscle-figure{min-width:0;margin:0;display:flex;flex-direction:column;align-items:center;gap:5px}
.body-figure{width:100%;height:clamp(215px,26vw,305px);display:block;overflow:visible}
.body-base{fill:#e4e9e4;stroke:#c9d4cb;stroke-width:1.1;stroke-linecap:round;stroke-linejoin:round}
.muscle-region{stroke:#f9fbf8;stroke-width:1.2;stroke-linejoin:round;cursor:pointer;transition:fill .18s ease,stroke .18s ease}
.muscle-region:is(:hover,.is-selected):not(.is-unavailable){stroke:#174f35;stroke-width:1.9}
.muscle-region.is-unavailable{cursor:default}
.body-lines{fill:none;stroke:#b1bfb4;stroke-width:1.1;stroke-linecap:round;pointer-events:none}
figcaption{font-size:12px;color:var(--text-3);font-weight:600}
@media(prefers-reduced-motion:reduce){.muscle-region{transition:none}}
</style>
