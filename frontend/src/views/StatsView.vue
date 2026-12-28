<script setup>
import { onMounted, ref, watch } from 'vue'
import { fetchStats } from '../api/training'
import AppIcon from '../components/AppIcon.vue'
import TrainingMetrics from '../components/TrainingMetrics.vue'
import RecordDialog from '../components/RecordDialog.vue'
import TrainingInsights from '../components/TrainingInsights.vue'
import { showToast } from '../utils/toast'

const days = ref(30)
const stats = ref(null)
const loading = ref(true)
const dialogOpen = ref(false)
let requestId = 0

async function load() {
  const id = ++requestId
  loading.value = true
  try {
    const data = await fetchStats(days.value)
    if (id === requestId) stats.value = data
  } catch (e) {
    if (id !== requestId) return
    stats.value = null
    showToast(e.message, 'error')
  } finally {
    if (id === requestId) loading.value = false
  }
}

function onSaved() {
  load()
}

watch(days, load)
onMounted(load)
</script>

<template>
  <div>
    <header class="page-head compact-head">
      <div class="page-head-text">
        <h1 class="page-title">数据统计</h1>
        <p class="page-sub">对比每天的训练时长和各项目的时间分配。</p>
      </div>
      <div class="page-actions">
        <div class="seg" role="group" aria-label="时间范围">
          <button v-for="period in [7, 30, 90]" :key="period" type="button"
                  :class="{ active: days === period }" :aria-pressed="days === period"
                  @click="days = period">{{ period }} 天</button>
        </div>
      </div>
    </header>

    <TrainingMetrics :stats="stats" :loading="loading" />

    <TrainingInsights :stats="stats" :days="days" :loading="loading" @record="dialogOpen = true" />

    <RecordDialog v-model:open="dialogOpen" @saved="onSaved" />
  </div>
</template>
