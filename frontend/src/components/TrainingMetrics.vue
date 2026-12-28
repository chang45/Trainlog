<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from './AppIcon.vue'
import { formatDuration } from '../utils/format'
import { recentDateRange } from '../utils/date'

const props = defineProps({
  stats: Object,
  loading: Boolean,
  weekly: Boolean
})

const avgMinutes = computed(() => {
  const stats = props.stats
  return stats?.sessions ? Math.round(stats.totalMinutes / stats.sessions) : 0
})
</script>

<template>
  <section class="metric-panel" :class="{ 'is-interactive': weekly }" aria-label="训练数据">
    <template v-if="loading">
      <div v-for="i in 4" :key="i" class="panel metric">
        <div class="skeleton" style="height: 16px; width: 40%"></div>
        <div class="skeleton" style="height: 32px; width: 56%; margin: 8px 0 4px"></div>
        <div class="skeleton" style="height: 16px; width: 68%"></div>
      </div>
    </template>

    <template v-else>
      <component :is="weekly ? RouterLink : 'div'" class="panel metric" :class="{ 'metric-link': weekly }"
                 :to="weekly ? { name: 'records', query: recentDateRange(7) } : undefined">
        <div class="metric-top"><span class="metric-label">{{ weekly ? '近 7 天训练' : '训练次数' }}</span><span class="metric-symbol"><AppIcon name="dumbbell" :size="22" /></span></div>
        <div class="metric-value">{{ stats?.sessions ?? 0 }}<small>次</small></div>
        <span class="metric-foot">平均每次 {{ avgMinutes }} 分钟<AppIcon v-if="weekly" name="arrow-right" :size="15" /></span>
      </component>
      <component :is="weekly ? RouterLink : 'div'" class="panel metric" :class="{ 'metric-link': weekly }"
                 :to="weekly ? '/stats' : undefined">
        <div class="metric-top"><span class="metric-label">训练时长</span><span class="metric-symbol"><AppIcon name="clock" :size="22" /></span></div>
        <div v-if="weekly" class="metric-value">{{ stats?.totalMinutes ?? 0 }}<small>分钟</small></div>
        <div v-else class="metric-value metric-value-text">{{ formatDuration(stats?.totalMinutes ?? 0) }}</div>
        <span v-if="weekly" class="metric-foot">查看训练趋势<AppIcon name="arrow-right" :size="15" /></span>
        <span v-else class="metric-foot">累计 {{ stats?.totalMinutes ?? 0 }} 分钟</span>
      </component>
      <component :is="weekly ? RouterLink : 'div'" class="panel metric" :class="{ 'metric-link': weekly }"
                 :to="weekly ? '/stats' : undefined">
        <div class="metric-top"><span class="metric-label">{{ weekly ? '近 7 天距离' : '训练距离' }}</span><span class="metric-symbol"><AppIcon name="route" :size="22" /></span></div>
        <div class="metric-value">{{ (stats?.totalDistanceKm ?? 0).toFixed(1) }}<small>公里</small></div>
        <span class="metric-foot">跑步、骑车、爬坡<AppIcon v-if="weekly" name="arrow-right" :size="15" /></span>
      </component>
      <component :is="weekly ? RouterLink : 'div'" class="panel metric" :class="{ 'metric-link': weekly }"
                 :to="weekly ? '/stats' : undefined">
        <div class="metric-top"><span class="metric-label">连续打卡</span><span class="metric-symbol"><AppIcon name="flame" :size="22" /></span></div>
        <div class="metric-value">{{ stats?.streakDays ?? 0 }}<small>天</small></div>
        <span class="metric-foot">截至今天<AppIcon v-if="weekly" name="arrow-right" :size="15" /></span>
      </component>
    </template>
  </section>
</template>
