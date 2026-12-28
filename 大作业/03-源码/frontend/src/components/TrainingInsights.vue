<script setup>
import { computed } from 'vue'
import AppIcon from './AppIcon.vue'
import { monthDay, weekdayOf } from '../utils/format'
import { isoDate } from '../utils/date'
import { typeLabel, isCardio } from '../utils/trainingTypes'
import { useChartTip } from '../utils/chartTip'

const props = defineProps({
  stats: Object,
  loading: Boolean,
  days: { type: Number, default: 7 },
  overview: Boolean
})
defineEmits(['record'])

const daily = computed(() => props.stats?.daily || [])
const activeDays = computed(() => daily.value.filter(day => day.minutes > 0).length)
const peak = computed(() => Math.max(0, ...daily.value.map(day => day.minutes)))
// 纵轴分四档，向上取整到 5 分钟的倍数。
const step = computed(() => Math.max(1, Math.ceil(peak.value / 20)) * 5)
const chart = computed(() => {
  const today = isoDate(new Date())
  const labels = new Set(Array.from({ length: 5 }, (_, i) => Math.round(i * (daily.value.length - 1) / 4)))
  return daily.value.map((day, i) => ({
    ...day,
    label: props.overview ? weekdayOf(day.date) : props.days <= 7 || labels.has(i) ? monthDay(day.date) : '',
    height: day.minutes / (step.value * 4) * 100,
    today: day.date === today
  }))
})
const { tip, select, hide, move } = useChartTip(chart)

const typeRows = computed(() => {
  const total = props.stats?.totalMinutes || 1
  return [...(props.stats?.byType || [])]
    .sort((a, b) => b.minutes - a.minutes)
    .map(row => ({ ...row, percent: row.minutes / total * 100 }))
})
</script>

<template>
  <div class="split-grid">
    <section class="panel chart-panel">
      <header class="panel-head">
        <div>
          <h2 class="panel-title">每日训练时长</h2>
          <p class="panel-sub">近 {{ days }} 天 · 单位分钟</p>
        </div>
        <router-link v-if="overview" class="text-link" to="/stats">更多统计</router-link>
        <div v-else-if="!loading" class="chart-energy">
          <AppIcon name="flame" :size="18" />
          <b>{{ stats?.totalCalories ?? 0 }}</b> 千卡
        </div>
      </header>
      <div class="panel-body">
        <div v-if="loading" class="skeleton" style="height: 220px"></div>
        <div v-else-if="!stats?.sessions || !chart.length" class="empty">
          <div class="empty-icon"><AppIcon name="chart" :size="22" /></div>
          <h3>近 {{ days }} 天还没有训练记录</h3>
          <button class="btn btn-sm" type="button" @click="$emit('record')">记录训练</button>
        </div>
        <template v-else>
          <div class="bars" :class="{ dense: days > 7 }"
               role="slider" tabindex="0" aria-label="按日期查看训练时长"
               :aria-valuemin="1" :aria-valuemax="chart.length" :aria-valuenow="(tip?.index ?? chart.length - 1) + 1"
               :aria-valuetext="(tip?.day || chart.at(-1)).date + '，' + (tip?.day || chart.at(-1)).minutes + ' 分钟'"
               @keydown="move" @focus="select(chart.length - 1)" @blur="hide"
               @pointerleave="hide" @pointercancel="hide">
            <div v-for="tick in 5" :key="tick" class="chart-axis" :style="{ bottom: (tick - 1) * 25 + '%' }">
              <span>{{ (tick - 1) * step }}</span>
            </div>
            <div v-for="(day, index) in chart" :key="day.date" class="bar-col"
                 :class="{ today: day.today, selected: tip?.index === index }"
                 @pointerenter="select(index)" @click="select(index)">
              <div class="bar-fill" :style="{ height: day.height + '%' }">
                <span v-if="days <= 7 && day.minutes" class="bar-value">{{ day.minutes }}</span>
              </div>
              <span class="bar-label">{{ day.label }}</span>
            </div>
            <div v-if="tip" class="chart-tip" :style="{ left: 'clamp(57px, ' + tip.left + '%, 100% - 57px)' }">
              {{ monthDay(tip.day.date) }} · {{ tip.day.minutes }} 分钟
            </div>
          </div>
          <div v-if="!overview" class="chart-summary">
            <span>训练天数 <b>{{ activeDays }}</b> 天</span>
            <span>单日最长 <b>{{ peak }}</b> 分钟</span>
          </div>
        </template>
      </div>
    </section>

    <section class="panel type-panel">
      <header class="panel-head">
        <div>
          <h2 class="panel-title">训练类型</h2>
          <p class="panel-sub">按训练时长占比排序</p>
        </div>
        <button v-if="!overview" class="text-button" type="button" @click="$emit('record')">补记训练</button>
      </header>
      <div class="panel-body">
        <div v-if="loading" class="skeleton-stack">
          <div v-for="i in 4" :key="i" class="skeleton" style="height: 40px"></div>
        </div>
        <div v-else-if="!typeRows.length" class="empty compact">暂无训练数据</div>
        <div v-else class="type-list">
          <router-link v-for="row in typeRows" :key="row.type" class="type-row" :class="{ cardio: isCardio(row.type) }"
                       :to="{ path: '/records', query: { type: row.type } }" :aria-label="`查看${typeLabel(row.type)}训练记录`">
            <div class="type-row-head">
              <strong>{{ typeLabel(row.type) }}</strong>
              <span>{{ row.minutes }} 分钟 · {{ row.sessions }} 次</span>
              <b>{{ Math.round(row.percent) }}%</b>
              <AppIcon class="type-row-chevron" name="chevron-right" :size="15" />
            </div>
            <div class="type-track">
              <div class="type-fill" :style="{ width: row.percent + '%' }"></div>
            </div>
          </router-link>
        </div>
      </div>
    </section>
  </div>
</template>
