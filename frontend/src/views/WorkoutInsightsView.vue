<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { fetchCalendar, fetchPersonalRecords } from '../api/workouts'
import { fetchRecords } from '../api/training'
import { calendarCells, localDate } from '../utils/workouts'
import { typeLabel } from '../utils/trainingTypes'
import { showToast } from '../utils/toast'
import ExerciseTrend from '../components/ExerciseTrend.vue'
const month = ref(new Date(new Date().getFullYear(),new Date().getMonth(),1))
const daily = ref([])
const personal = ref([])
const selected = ref(localDate())
const selectedRecords = ref([])
const loading = ref(false)
let calendarRequest = 0
let recordsRequest = 0
const cells = computed(() => calendarCells(month.value))
const grouped = computed(() => {
  const map = new Map()
  for (const row of daily.value) { const list = map.get(row.trainingDate) || []; list.push(row); map.set(row.trainingDate,list) }
  return map
})
const days = computed(() => grouped.value.size)
const minutes = computed(() => daily.value.reduce((sum,row)=>sum+Number(row.minutes || 0),0))
const totalRecords = computed(() => daily.value.reduce((sum,row)=>sum+Number(row.recordCount || 0),0))
const monthText = computed(() => month.value.getFullYear()+' 年 '+(month.value.getMonth()+1)+' 月')
const fmt = n => Number(n || 0).toLocaleString(undefined,{ maximumFractionDigits:2 })
function changeMonth(delta) {
  month.value = new Date(month.value.getFullYear(),month.value.getMonth()+delta,1)
  selected.value = localDate(month.value)
}
async function loadMonth() {
  const request = ++calendarRequest
  loading.value = true
  try {
    const start = localDate(month.value)
    const end = localDate(new Date(month.value.getFullYear(),month.value.getMonth()+1,0))
    const rows = await fetchCalendar(start,end)
    if (request === calendarRequest) daily.value = rows || []
  } catch (e) { if(request===calendarRequest) showToast(e.message,'error') }
  finally { if(request===calendarRequest) loading.value=false }
}
async function loadDay() {
  const request = ++recordsRequest
  selectedRecords.value = []
  try {
    const result = await fetchRecords({ from:selected.value,to:selected.value,page:1,size:100 })
    if(request===recordsRequest) selectedRecords.value = result?.items || []
  } catch(e) { if(request===recordsRequest) showToast(e.message,'error') }
}
watch(month,loadMonth)
watch(selected,loadDay)
onMounted(async () => {
  await Promise.all([loadMonth(),loadDay()])
  try { personal.value = await fetchPersonalRecords() || [] } catch(e) { showToast(e.message,'error') }
})
</script>
<template>
  <div class="insight-page">
    <header class="page-head"><div><h1 class="page-title">训练日历与个人纪录</h1><p class="page-sub">查看训练分布，追踪每个动作的历史突破。</p></div><router-link class="btn" :to="{path:'/assistant',query:{weekly:'1'}}">生成 AI 训练周报</router-link></header>
    <section class="summary-row"><div class="panel"><small>本月有记录天数</small><strong>{{days}}</strong></div><div class="panel"><small>本月训练时长</small><strong>{{ minutes }} 分钟</strong></div><div class="panel"><small>本月动作记录</small><strong>{{totalRecords}}</strong></div></section>
    <section class="calendar-layout">
      <div class="panel calendar-panel"><div class="calendar-head"><button class="btn btn-ghost" @click="changeMonth(-1)">上一月</button><h2>{{monthText}}</h2><button class="btn btn-ghost" @click="changeMonth(1)">下一月</button></div>
        <div class="calendar-grid"><span v-for="w in ['一','二','三','四','五','六','日']" :key="w" class="weekday">{{w}}</span>
          <button v-for="cell in cells" :key="cell.date" class="calendar-cell" :class="{'other-month':!cell.inMonth,'is-selected':selected===cell.date,'has-training':grouped.has(cell.date)}" :disabled="!cell.inMonth || loading" @click="selected=cell.date"><strong>{{cell.day}}</strong><template v-if="grouped.has(cell.date)"><span>{{grouped.get(cell.date).map(row=>typeLabel(row.type).replace('训练','')).join(' · ')}}</span><small>{{grouped.get(cell.date).reduce((s,x)=>s+x.minutes,0)}} 分钟</small></template><small v-else-if="cell.inMonth && cell.date<=localDate()">未记录</small></button>
        </div>
      </div>
      <aside class="panel day-panel"><h2>{{selected}} 训练详情</h2><p v-if="!selectedRecords.length" class="page-sub">当天暂无训练记录。</p><div class="day-record" v-for="record in selectedRecords" :key="record.id"><strong>{{record.title}}</strong><span>{{typeLabel(record.type)}} · {{record.durationMinutes}} 分钟</span><small v-if="record.setDetails?.length">{{record.setDetails.length}} 组</small></div><router-link class="btn btn-ghost" :to="{name:'records',query:{mode:'training'}}">记录训练</router-link></aside>
    </section>
    <ExerciseTrend :exercises="personal" />
    <section class="panel records-panel"><div><h2>个人训练纪录</h2><p class="page-sub">最大容量按单条动作记录计算。逐组记录按每组负重 × 次数求和；旧记录按统一重量和次数估算，自重不额外计重量。</p></div>
      <div v-if="!personal.length" class="page-sub">记录力量训练后将自动生成个人纪录。</div>
      <div v-else class="personal-grid"><article v-for="item in personal" :key="item.exerciseId?'exercise-'+item.exerciseId:item.title" class="personal-card"><strong>{{item.title}}</strong><div class="pr-metrics"><div><small>历史最大负重</small><b>{{fmt(item.maxWeight)}} <small>kg</small></b></div><div><small>单次最大容量</small><b>{{fmt(item.maxVolume)}} <small>kg</small></b></div></div><small>训练 {{item.recordCount}} 次 · 最近 {{item.lastDate}} · 累计 {{fmt(item.totalVolume)}} kg</small></article></div>
    </section>
  </div>
</template>
<style scoped>
.insight-page{display:grid;gap:18px}.summary-row{display:grid;grid-template-columns:repeat(3,1fr);gap:15px}.summary-row .panel{padding:20px;display:grid;gap:12px}.summary-row strong{font-size:25px}.summary-row small,.weekday,.calendar-cell small,.personal-card small{color:var(--muted,#637083)}.calendar-layout{display:grid;grid-template-columns:minmax(0,2.2fr) minmax(240px,1fr);gap:16px}.calendar-panel,.day-panel,.records-panel{padding:20px;display:grid;gap:15px;align-content:start}.calendar-head{display:flex;align-items:center;justify-content:space-between;gap:8px}.calendar-head h2,.day-panel h2,.records-panel h2{font-size:18px;margin:0}.calendar-grid{display:grid;grid-template-columns:repeat(7,minmax(0,1fr));gap:6px}.weekday{text-align:center;padding:6px}.calendar-cell{min-height:85px;display:flex;flex-direction:column;gap:5px;align-items:flex-start;border:1px solid var(--border,#e5e7eb);border-radius:8px;background:transparent;color:inherit;padding:8px;text-align:left;cursor:pointer;overflow:hidden}.calendar-cell span{font-size:11px;line-height:1.35}.calendar-cell small{font-size:10px}.calendar-cell.has-training{background:#edf6ef;color:#17663b}.calendar-cell.is-selected{outline:2px solid #18814b}.calendar-cell.other-month{opacity:.3;cursor:default}.day-record{display:grid;gap:4px;padding:12px 0;border-bottom:1px solid var(--border,#ddd)}.day-record span{font-size:13px;color:var(--muted,#64748b)}.personal-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:14px}.personal-card{border:1px solid var(--border,#ddd);border-radius:12px;padding:16px;display:grid;gap:14px}.pr-metrics{display:grid;grid-template-columns:1fr 1fr;gap:12px}.pr-metrics div{display:grid;gap:6px}.pr-metrics b{font-size:20px}
@media(max-width:950px){.calendar-layout{grid-template-columns:1fr}.personal-grid{grid-template-columns:repeat(2,minmax(0,1fr))}}
@media(max-width:600px){.summary-row{gap:5px}.summary-row .panel{padding:10px}.summary-row strong{font-size:16px}.calendar-panel,.records-panel{padding:10px}.calendar-cell{min-height:75px;padding:4px}.calendar-grid{gap:3px}.personal-grid{grid-template-columns:1fr}}
.insight-page .page-head { margin-bottom: 0; }
@media (max-width: 720px) {
  .insight-page { gap: 14px; }
  .insight-page .page-head { gap: 10px; }
}
</style>
