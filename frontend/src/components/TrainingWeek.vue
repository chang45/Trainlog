<script setup>
import { computed, ref } from 'vue'
import { addDays, isoDate } from '../utils/date'
import { weekdayOf, monthDay } from '../utils/format'
import AppIcon from './AppIcon.vue'

const props = defineProps({ today: {type: String, required: true}, daily: Array, loading: Boolean })
defineEmits(['record'])
const offset = ref(0)
const selected = ref(6)
const days = computed(() => {
  const end = addDays(props.today + 'T00:00:00', -7 * offset.value)
  const byDate = new Map((props.daily || []).map(row => [row.date, row]))
  return Array.from({ length: 7 }, (_, index) => {
    const date = isoDate(addDays(end, index - 6))
    const day = byDate.get(date)
    return { date, sessions: day?.sessions || 0, minutes: day?.minutes || 0 }
  })
})
const day = computed(() => days.value[selected.value])
function choose(index) {
  selected.value = index
}
</script>

<template>
  <section class="week panel" aria-label="近期训练">
    <header>
      <h2>{{ day.date === today ? '今日训练' : monthDay(day.date) + ' 训练' }}</h2>
      <button v-if="day.date !== today" class="back" type="button" @click="offset=0;choose(6)">今天</button>
      <div class="week-nav">
        <button class="icon-btn" type="button" :disabled="offset >= 51" aria-label="前七天" @click="offset++"><AppIcon name="chevron-left" /></button>
        <button class="icon-btn" type="button" :disabled="offset === 0" aria-label="后七天" @click="offset--"><AppIcon name="chevron-right" /></button>
      </div>
    </header>
    <div class="week-days" role="group" aria-label="选择训练日期">
      <button v-for="(d,i) in days" :key="d.date" type="button"
              :aria-label="monthDay(d.date) + ' ' + weekdayOf(d.date) + (d.sessions ? ' 已训练' : '')"
              :aria-pressed="selected === i" @click="choose(i)">
        <span>{{ weekdayOf(d.date).slice(1) }}</span>
        <b>{{ Number(d.date.slice(-2)) }}</b>
        <i :class="{ trained: d.sessions > 0 }"></i>
      </button>
    </div>
    <div v-if="loading" class="skeleton"></div>
    <router-link v-else-if="!daily" class="back" to="/records">查看训练记录</router-link>
    <footer v-else>
      <div :key="day.date" class="day-numbers" aria-live="polite">
        <span><b>{{ day.sessions }}</b> 次</span>
        <span><b>{{ day.minutes }}</b> 分钟</span>
      </div>
      <router-link v-if="day.sessions" :to="{name:'records',query:{from:day.date,to:day.date}}" class="day-action">
        查看记录 <AppIcon name="arrow-right" :size="15" />
      </router-link>
      <button v-else class="day-action" type="button" @click="$emit('record',day.date)">
        <AppIcon name="plus" :size="15" /> {{ day.date === today ? '今日打卡' : '补记训练' }}
      </button>
    </footer>
  </section>
</template>

<style scoped>
.week {display:flex; flex-direction:column; justify-content:space-between; gap:16px; padding:18px clamp(16px,2cqw,27px) 22px; border-radius:20px;container-type:inline-size}
header,.week-nav,footer,.day-numbers,.day-action {display:flex;align-items:center}
h2{font-size:18px;line-height:1.3;margin:0}
.back {margin-left:10px;background:none;border:0;color:var(--action);font-size:13px}
.week-nav{margin-left:auto}
.week-nav button{height:32px;width:32px}
.week-nav button:disabled{opacity:.35}
.week-days{display:grid;grid-template-columns:repeat(7,minmax(0,1fr));gap:clamp(2px,1.6cqw,12px)}
.week-days button{border:0;background:var(--g-100);display:grid;place-items:center;gap:7px;color:var(--text-3);font-size:12px;border-radius:14px;padding:9px 0 8px;transition:background .2s,color .2s,transform .2s}
.week-days b {color:var(--text-1);font-size:17px;line-height:1.2}
.week-days i {width:5px;height:5px;border-radius:50%}
.trained{background:var(--action)}
@media(hover:hover){.week-days button:hover{background:var(--p-100);transform:translateY(-2px)}}
.week-days button[aria-pressed=true]{background:var(--action);box-shadow:0 4px 10px #244fed30;color:#fff}
.week-days [aria-pressed=true] b{color:white}
.week-days [aria-pressed=true] .trained{background:#fff}
@media (prefers-reduced-motion: no-preference) {
  .week-days button {transition:background .15s, color .15s, transform .33s cubic-bezier(.2,1.7,.35,1)}
  .week-days button:active {transform:scale(.93,.88);transition-duration:.06s}
  .week-days [aria-pressed=true] b {animation:date-snap .32s cubic-bezier(.2,1.65,.38,1)}
  @keyframes date-snap {from{transform:translateY(4px) scale(.85)}}
}
footer {justify-content:space-between;gap:8px;border-top:1px solid var(--border);padding-top:15px;flex-wrap:wrap}
.skeleton{height:42px}
.day-numbers{gap:clamp(12px,5cqw,28px);color:var(--text-3);font-size:13px;animation:fade-in .24s ease}
.day-numbers b{font-size:clamp(22px,7.8cqw,32px);color:var(--text-1);letter-spacing:-.04em;line-height:1.3;font-variant-numeric:tabular-nums;margin-right:2px}
.day-action{background:var(--action-soft);color:var(--action);border:0;text-decoration:none;gap:5px;border-radius:10px;height:36px;font-size:13px;font-weight:600;padding:0 12px}
.day-action:hover{background:var(--p-100)}
@keyframes fade-in{from{opacity:.3;transform:translateY(4px)}}
@container(max-width:295px){.day-action{padding:0 7px;font-size:12px}.week-days button{border-radius:10px}.day-numbers{gap:8px}}
</style>
