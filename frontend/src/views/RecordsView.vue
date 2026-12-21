<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { deleteRecord, exportTraining, fetchRecords } from '../api/training'
import AppIcon from '../components/AppIcon.vue'
import RecordDialog from '../components/RecordDialog.vue'
import { formatLoad, monthDay, weekdayOf } from '../utils/format'
import { TRAINING_GROUPS, typeLabel, isCardio } from '../utils/trainingTypes'
import { askConfirm } from '../utils/confirm'
import { showToast } from '../utils/toast'

const route = useRoute()
const router = useRouter()
const knownTypes = new Set(TRAINING_GROUPS.flatMap(group => group.types.map(type => type.value)))
const items = ref([])
const loading = ref(true)
const total = ref(0)
const totalPages = ref(0)
const page = ref(1)
const size = 10

const keyword = ref('')
const typeFilter = ref(typeof route.query.type === 'string' ? route.query.type : '')
const from = ref('')
const to = ref('')
const filtersOpen = ref(Boolean(typeFilter.value))
const hasFilters = computed(() => Boolean(keyword.value.trim() || typeFilter.value || from.value || to.value))

const dialogOpen = ref(false)
const editing = ref(null)
let requestId = 0
let keywordTimer = null

async function load() {
  const id = ++requestId
  loading.value = true
  try {
    const data = await fetchRecords({
      page: page.value,
      size,
      keyword: keyword.value.trim() || undefined,
      type: typeFilter.value || undefined,
      from: from.value || undefined,
      to: to.value || undefined
    })
    if (id !== requestId) return
    items.value = Array.isArray(data.items) ? data.items : []
    total.value = data.total
    totalPages.value = data.totalPages
  } catch (e) {
    if (id === requestId) showToast(e.message, 'error')
  } finally {
    if (id === requestId) loading.value = false
  }
}

function reloadFirstPage() {
  page.value = 1
  load()
}

watch(keyword, () => {
  window.clearTimeout(keywordTimer)
  keywordTimer = window.setTimeout(reloadFirstPage, 300)
})

watch([typeFilter, from, to], reloadFirstPage)
watch(() => route.query.type, (type) => {
  typeFilter.value = typeof type === 'string' ? type : ''
  if (typeFilter.value) filtersOpen.value = true
})
watch(typeFilter, (type) => {
  if (route.query.type === (type || undefined)) return
  router.replace({ query: { ...route.query, type: type || undefined } })
})

function resetFilters() {
  keyword.value = ''
  typeFilter.value = ''
  from.value = ''
  to.value = ''
  reloadFirstPage()
}

function openCreate() {
  editing.value = null
  dialogOpen.value = true
}

function openEdit(item) {
  editing.value = item
  dialogOpen.value = true
}

function onSaved() {
  load()
}

async function remove(item) {
  const ok = await askConfirm({
    title: '删除训练记录',
    message: `确定删除「${item.title}」这条训练记录吗？删除后无法恢复。`,
    confirmText: '删除记录'
  })
  if (!ok) return
  try {
    await deleteRecord(item.id)
    showToast('记录已删除，可重新添加')
    if (items.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    load()
  } catch (e) {
    showToast(e.message, 'error')
  }
}

function go(delta) {
  const next = page.value + delta
  if (next < 1 || next > totalPages.value) return
  page.value = next
  load()
}

function downloadBlob(blob, filename) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

async function onExport() {
  try {
    const data = await exportTraining(from.value, to.value)
    const blob = data instanceof Blob ? data : new Blob([data], { type: 'text/csv;charset=utf-8' })
    downloadBlob(blob, `训练记录-${new Date().toISOString().slice(0, 10)}.csv`)
    showToast('已导出 CSV')
  } catch (e) {
    showToast(e.message || '导出失败', 'error')
  }
}

onMounted(() => {
  load()
})
</script>

<template>
  <div>
    <header class="page-head">
      <div class="page-head-text">
        <h1 class="page-title">训练记录</h1>
        <p class="page-sub">{{ hasFilters ? '筛选结果' : '全部训练' }} · {{ total }} 条记录</p>
      </div>
      <div class="page-actions">
        <button class="btn btn-ghost btn-sm filter-toggle" type="button" :aria-expanded="filtersOpen" @click="filtersOpen = !filtersOpen">
          <AppIcon name="filter" :size="15" />
          筛选
        </button>
        <button class="btn btn-ghost btn-sm" type="button" title="按当前筛选导出 CSV" @click="onExport">
          导出
        </button>
        <button class="btn" type="button" @click="openCreate">
          <AppIcon name="plus" :size="16" />
          记录训练
        </button>
      </div>
    </header>

    <div class="records-layout">
      <aside class="panel filter-panel" :class="{ 'is-open': filtersOpen }">
        <div class="filter-head">
          <h2 class="panel-title">筛选</h2>
          <button class="text-button" type="button" @click="resetFilters">重置</button>
        </div>
        <div class="filter-fields">
          <div class="field">
            <label for="record-keyword">关键词</label>
            <div class="input-wrap">
              <AppIcon name="search" :size="16" />
              <input id="record-keyword" v-model="keyword" class="input" type="search"
                     placeholder="训练项目或备注" />
            </div>
          </div>

          <div class="field">
            <label for="record-type">训练类型</label>
            <select id="record-type" v-model="typeFilter" class="input">
              <option value="">全部项目</option>
              <option v-if="typeFilter && !knownTypes.has(typeFilter)" :value="typeFilter">{{ typeLabel(typeFilter) }}</option>
              <optgroup v-for="group in TRAINING_GROUPS" :key="group.value" :label="group.label">
                <option v-for="item in group.types" :key="item.value" :value="item.value">{{ item.label }}</option>
              </optgroup>
            </select>
          </div>

          <div class="field">
            <label for="record-from">开始日期</label>
            <input id="record-from" v-model="from" class="input" type="date" />
          </div>

          <div class="field">
            <label for="record-to">结束日期</label>
            <input id="record-to" v-model="to" class="input" type="date" />
          </div>
        </div>
      </aside>

      <section class="records-main">
        <div v-if="loading" class="panel">
          <div v-for="i in 6" :key="i" class="skeleton-row">
            <div class="skeleton" style="width: 34px; height: 34px; border-radius: 8px"></div>
            <div>
              <div class="skeleton" style="width: 46%; height: 12px"></div>
              <div class="skeleton" style="width: 68%; height: 10px; margin-top: 8px"></div>
            </div>
            <div class="skeleton" style="width: 42px; height: 12px"></div>
            <div class="skeleton" style="width: 52px; height: 12px"></div>
            <div></div>
          </div>
        </div>

        <div v-else-if="!items.length" class="panel">
          <div class="empty">
            <div class="empty-icon" aria-hidden="true"><AppIcon name="dumbbell" :size="22" /></div>
            <h3>{{ hasFilters ? '没有符合条件的记录' : '还没有训练记录' }}</h3>
            <p>{{ hasFilters ? '换个筛选条件试试。' : '记录第一次训练，开始积累你的数据。' }}</p>
            <button v-if="!hasFilters" class="btn btn-sm" type="button" @click="openCreate">记录第一笔</button>
            <button v-else class="btn btn-ghost btn-sm" type="button" @click="resetFilters">清空筛选</button>
          </div>
        </div>

        <div v-else class="panel record-panel">
          <div class="record-head">
            <span>日期</span>
            <span>训练项目</span>
            <span title="主观用力程度，满分 10">强度 RPE</span>
            <span>时长</span>
            <span>热量</span>
            <span style="text-align: right">操作</span>
          </div>

          <div v-for="item in items" :key="item.id" class="record-row">
            <div class="record-date">
              <b>{{ monthDay(item.trainingDate) }}</b>
              <span>{{ weekdayOf(item.trainingDate) }}</span>
            </div>

            <div class="record-title">
              <div class="record-name">
                <span class="badge sport-tag" :class="{ cardio: isCardio(item.type) }">
                  <AppIcon :name="isCardio(item.type) ? 'route' : 'dumbbell'" :size="16" />
                  {{ typeLabel(item.type) }}
                </span>
                <strong>{{ item.title }}</strong>
              </div>
              <div class="record-meta">
                <span>{{ formatLoad(item) || '未记录训练量' }}</span>
                <span v-if="item.notes" class="meta-notes"> · {{ item.notes }}</span>
              </div>
              <div class="record-mobile-stats">
                <span>RPE {{ item.intensity || '—' }}</span>
                <span>{{ item.durationMinutes }} 分钟</span>
                <span>{{ item.calories ? item.calories + ' 千卡' : '未记录热量' }}</span>
              </div>
            </div>

            <div class="record-effort">
              <b>{{ item.intensity || '—' }}</b>
              <span v-if="item.intensity" class="effort-scale" aria-hidden="true">
                <i v-for="n in 10" :key="n" :class="{ filled: n <= item.intensity }"></i>
              </span>
            </div>
            <div class="record-num">
              {{ item.durationMinutes }}<small>分钟</small>
            </div>
            <div class="record-num optional">
              {{ item.calories || '—' }}<small v-if="item.calories">千卡</small>
            </div>

            <div class="record-actions">
              <button class="icon-btn" type="button" title="编辑" @click="openEdit(item)">
                <AppIcon name="edit" :size="16" />
              </button>
              <button class="icon-btn danger" type="button" title="删除" @click="remove(item)">
                <AppIcon name="trash" :size="16" />
              </button>
            </div>
          </div>

          <div class="pager">
            <span class="pager-info">第 <b>{{ page }}</b> / {{ totalPages }} 页 · 共 <b>{{ total }}</b> 条</span>
            <div class="pager-btns">
              <button class="btn btn-ghost btn-sm" type="button" :disabled="page <= 1" @click="go(-1)">
                <AppIcon name="chevron-left" :size="14" />
                上一页
              </button>
              <button class="btn btn-ghost btn-sm" type="button" :disabled="page >= totalPages" @click="go(1)">
                下一页
                <AppIcon name="chevron-right" :size="14" />
              </button>
            </div>
          </div>
        </div>
      </section>
    </div>

    <RecordDialog v-model:open="dialogOpen" :record="editing" @saved="onSaved" />
  </div>
</template>
