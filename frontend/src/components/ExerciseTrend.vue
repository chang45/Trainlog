<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { fetchExerciseTrend } from '../api/workouts'
import { localDate } from '../utils/workouts'
import { showToast } from '../utils/toast'
const props=defineProps({ exercises:{type:Array,default:()=>[]} })
const keyOf=item=>item.exerciseId != null ? `id:${item.exerciseId}` : `title:${item.title}`
const selected=ref(''), search=ref(''), period=ref(90), metric=ref('maxWeight'), rows=ref([]), loading=ref(false), failed=ref(false)
let request=0
const options=computed(()=>props.exercises.filter(item=>String(item.title).toLowerCase().includes(search.value.trim().toLowerCase()) || keyOf(item)===selected.value))
const exercise=computed(()=>props.exercises.find(item=>keyOf(item)===selected.value))
const metrics=[{key:'maxWeight',label:'最大负重',unit:'kg'},{key:'reps',label:'完成次数',unit:'次'},{key:'volume',label:'训练容量',unit:'kg'}]
const currentMetric=computed(()=>metrics.find(item=>item.key===metric.value))
const fmt=v=>v==null?'—':Number(v).toLocaleString('zh-CN',{maximumFractionDigits:2})
const latest=computed(()=>rows.value.at(-1))
const previous=computed(()=>rows.value.at(-2))
const delta=computed(()=>latest.value?.[metric.value]!=null && previous.value?.[metric.value]!=null ? Number(latest.value[metric.value])-Number(previous.value[metric.value]) : null)
const totalDays=computed(()=>rows.value.length)
const visibleRows=computed(()=>[...rows.value].reverse())
const chart=computed(()=>{
  const all=rows.value, vals=all.filter(row=>row[metric.value]!=null && Number.isFinite(Number(row[metric.value])))
  if(!vals.length) return {points:[],paths:[],ticks:[],labels:[]}
  const W=740, L=68, R=22, T=24, H=225, B=H-36
  const max=Math.max(...vals.map(row=>Number(row[metric.value])),0)
  const limit=max===0?1:Math.ceil(max*1.12*100)/100
  const times=all.map(row=>Date.parse(row.trainingDate+'T00:00:00Z'))
  const first=times[0], last=times.at(-1), x=t=>first===last?(W+L-R)/2:L+(t-first)/(last-first)*(W-L-R)
  const y=value=>B-(Number(value)/limit)*(B-T)
  const points=[], paths=[]; let segment=[]
  all.forEach((row,i)=>{
    if(row[metric.value]==null || !Number.isFinite(Number(row[metric.value]))){if(segment.length)paths.push(segment.join(' '));segment=[];return}
    const p={x:x(times[i]),y:y(row[metric.value]),label:row.trainingDate,value:row[metric.value]};points.push(p);segment.push(`${p.x},${p.y}`)
  })
  if(segment.length)paths.push(segment.join(' '))
  const ticks=Array.from({length:5},(_,i)=>({y:y(limit*i/4),label:fmt(limit*i/4)}))
  const index=[0,Math.floor((all.length-1)/2),all.length-1].filter((n,i,a)=>a.indexOf(n)===i)
  return {points,paths,ticks,labels:index.map(i=>({x:x(times[i]),label:all[i].trainingDate.slice(5)}))}
})
async function load(){
  const seq=++request, item=exercise.value;rows.value=[];failed.value=false
  if(!item){loading.value=false;return} loading.value=true
  const now=new Date(), from=new Date(now);from.setDate(now.getDate()-period.value+1)
  try{const result=await fetchExerciseTrend({exerciseId:item.exerciseId??undefined,title:item.exerciseId==null?item.title:undefined,from:localDate(from),to:localDate(now)});if(seq===request)rows.value=result||[]}
  catch(e){if(seq===request){failed.value=true;showToast(e.message||'趋势加载失败','error')}}
  finally{if(seq===request)loading.value=false}
}
watch(()=>props.exercises,items=>{if(!items.some(item=>keyOf(item)===selected.value))selected.value=items.length?keyOf(items[0]):''},{immediate:true})
watch([selected,period],load,{immediate:true})
onBeforeUnmount(()=>{request++})
</script>
<template>
  <section class="panel trend-panel">
    <div class="trend-head"><div><h2>动作进步曲线</h2><p class="page-sub">按训练日期查看实际最大负重、总次数和训练容量。</p></div><div class="range" role="group" aria-label="时间范围"><button v-for="p in [30,90,365]" :key="p" type="button" :class="{active:period===p}" class="btn btn-ghost btn-sm" @click="period=p">{{p===365?'一年':p+'天'}}</button></div></div>
    <div v-if="!exercises.length" class="page-sub">记录力量训练后即可查看该动作的进步。</div>
    <template v-else>
      <div class="trend-controls"><input v-model="search" class="input" type="search" placeholder="搜索已记录动作" aria-label="搜索已记录动作"/><select v-model="selected" class="input" aria-label="选择动作"><option v-for="item in options" :key="keyOf(item)" :value="keyOf(item)">{{item.title}}</option></select><div class="range metric-switch" role="group" aria-label="趋势指标"><button v-for="m in metrics" :key="m.key" type="button" class="btn btn-ghost btn-sm" :class="{active:metric===m.key}" @click="metric=m.key">{{m.label}}</button></div></div>
      <p v-if="loading" class="page-sub">正在读取动作历史…</p><div v-else-if="failed" class="page-sub">趋势加载失败。<button class="btn btn-ghost btn-sm" @click="load">重试</button></div><p v-else-if="!rows.length" class="page-sub">所选时间范围内暂无该动作的训练记录。</p>
      <template v-else>
        <div class="trend-summary"><div><small>最近一次 · {{latest.trainingDate}}</small><strong>{{fmt(latest[metric])}} <small>{{currentMetric.unit}}</small></strong></div><div><small>较上一次训练日变化</small><strong :class="{up:delta>0,down:delta<0}">{{delta==null?'—':(delta>0?'+':'')+fmt(delta)}} <small>{{currentMetric.unit}}</small></strong></div><div><small>记录天数</small><strong>{{totalDays}} <small>天</small></strong></div></div>
        <div v-if="chart.points.length" class="chart-wrap"><svg viewBox="0 0 740 225" role="img" :aria-label="`${exercise?.title} ${currentMetric.label}趋势`"><text x="12" y="15" class="chart-label">{{currentMetric.unit}}</text><g v-for="tick in chart.ticks" :key="tick.y"><line x1="68" x2="718" :y1="tick.y" :y2="tick.y" stroke="#e0e7e1" stroke-dasharray="4 4"/><text x="57" :y="tick.y+4" text-anchor="end" class="chart-label">{{tick.label}}</text></g><polyline v-for="(path,i) in chart.paths" :key="i" :points="path" fill="none" stroke="#218253" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round"/><circle v-for="p in chart.points" :key="p.label" :cx="p.x" :cy="p.y" r="4.1" fill="#218253" stroke="white" stroke-width="1.5"><title>{{p.label}}：{{fmt(p.value)}} {{currentMetric.unit}}</title></circle><text v-for="item in chart.labels" :key="item.label" :x="item.x" y="217" text-anchor="middle" class="chart-label">{{item.label}}</text></svg></div><p v-else class="page-sub">该指标没有有效数据，请切换查看其他指标。</p>
        <div class="trend-table"><table><thead><tr><th>训练日期</th><th>最大负重 (kg)</th><th>组数</th><th>总次数</th><th>容量 (kg)</th></tr></thead><tbody><tr v-for="row in visibleRows" :key="row.trainingDate"><td>{{row.trainingDate}}</td><td>{{fmt(row.maxWeight)}}</td><td>{{fmt(row.sets)}}</td><td>{{fmt(row.reps)}}</td><td>{{fmt(row.volume)}}</td></tr></tbody></table></div>
        <p class="page-sub">同日同一动作汇总；最大负重取当天最高值，容量为各组外部负重 × 次数之和。自重不计额外负重；缺失数据以“—”显示。</p>
      </template>
    </template>
  </section>
</template>
<style scoped>
.trend-panel{padding:22px;display:grid;gap:16px}.trend-head{display:flex;align-items:flex-start;justify-content:space-between;gap:12px;flex-wrap:wrap}.trend-head h2{font-size:18px;margin:0 0 5px}.range{display:flex;gap:4px;flex-wrap:wrap}.range .active{background:var(--action-soft,#e6f2e9);color:var(--action,#216e46);font-weight:650}.trend-controls{display:grid;grid-template-columns:minmax(150px,1fr) minmax(150px,1fr) auto;gap:10px;align-items:center}.trend-summary{display:grid;grid-template-columns:repeat(3,1fr);gap:10px}.trend-summary>div{display:grid;gap:7px;padding:14px;border-radius:9px;background:var(--surface-subtle,#f5f8f5);min-width:0}.trend-summary small{font-size:12px;color:var(--text-2)}.trend-summary strong{font-size:23px;font-variant-numeric:tabular-nums;overflow-wrap:anywhere}.up{color:#217647}.down{color:#a65232}.chart-wrap{overflow-x:auto;background:var(--surface,#fff);border:1px solid var(--border);border-radius:10px;padding:8px}.chart-wrap svg{display:block;width:100%;min-width:420px}.chart-label{font-size:11px;fill:#637468}.trend-table{max-height:305px;overflow:auto}.trend-table table{width:100%;border-collapse:collapse;font-size:13px;white-space:nowrap}.trend-table th,.trend-table td{padding:10px 12px;text-align:right;border-bottom:1px solid var(--border)}.trend-table th{position:sticky;top:0;background:var(--surface,#fff);font-weight:650;color:var(--text-2)}.trend-table th:first-child,.trend-table td:first-child{text-align:left}.trend-panel .page-sub{margin:0;font-size:12px}@media(max-width:950px){.trend-controls{grid-template-columns:1fr 1fr}.metric-switch{grid-column:1/-1}}@media(max-width:600px){.trend-panel{padding:12px}.trend-summary{gap:5px}.trend-summary>div{padding:8px}.trend-summary strong{font-size:17px}.trend-controls{grid-template-columns:1fr}}
</style>