<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { syncNotifications, markNotificationsRead } from '../api/workouts'
import { showToast } from '../utils/toast'
import AppIcon from '../components/AppIcon.vue'
const router = useRouter()
const items = ref([])
const loading = ref(false)
const filter = ref('ALL')
const labels = { COACH:'教练计划', ACHIEVEMENT:'成就', REMINDER:'训练提醒', ASSISTANT:'AI 助手' }
const categories = [{value:'ALL',label:'全部'},{value:'UNREAD',label:'未读'},...Object.entries(labels).map(([value,label])=>({value,label}))]
const filtered = computed(() => items.value.filter(item => filter.value==='ALL' || (filter.value==='UNREAD' ? !item.readAt : item.kind===filter.value)))
const unread = computed(() => items.value.filter(item=>!item.readAt).length)
async function load() {
  if(loading.value) return
  loading.value=true
  try { items.value=await syncNotifications() || []; window.dispatchEvent(new Event('trainlog-notifications-updated')) } catch(e){showToast(e.message,'error')} finally{loading.value=false}
}
async function read(item) {
  try {
    if(!item.readAt) { await markNotificationsRead(item.id); item.readAt=new Date().toISOString(); window.dispatchEvent(new Event('trainlog-notifications-updated')) }
    if(['/plan','/achievements'].includes(item.linkPath) || /^\/assistant\?conversation=\d+$/.test(item.linkPath || '')) router.push(item.linkPath)
  } catch(e){showToast(e.message,'error')}
}
async function readAll() {
  try { await markNotificationsRead(); for(const item of items.value) item.readAt ||= new Date().toISOString(); window.dispatchEvent(new Event('trainlog-notifications-updated')) } catch(e){showToast(e.message,'error')}
}
onMounted(load)
</script>
<template>
  <div class="notice-page">
    <header class="page-head compact-head">
      <div class="page-head-text">
        <h1 class="page-title">消息通知</h1>
        <p class="page-sub">教练安排、成就解锁和到期训练提醒。</p>
      </div>
      <div class="notice-actions">
        <button class="btn btn-ghost" @click="load" :disabled="loading">刷新</button>
        <button class="btn" @click="readAll" :disabled="!unread || loading">全部已读</button>
      </div>
    </header>
    <section class="panel notices"><div class="notice-tabs"><button v-for="c in categories" :key="c.value" class="btn btn-ghost" :class="{active:filter===c.value}" @click="filter=c.value">{{c.label}}<template v-if="c.value==='UNREAD'"> ({{unread}})</template></button></div><p v-if="loading" class="page-sub">同步消息中…</p><p v-else-if="!filtered.length" class="page-sub">暂无通知。</p>
      <button v-for="item in filtered" :key="item.id" class="notice-row" :class="{unread:!item.readAt}" @click="read(item)"><span class="notice-icon"><AppIcon :name="item.kind==='ACHIEVEMENT'?'flame':'calendar'" :size="20"/></span><span class="notice-text"><strong>{{item.title}}</strong><span>{{item.body}}</span><small>{{labels[item.kind] || item.kind}} · {{String(item.createdAt).replace('T',' ').slice(0,16)}}</small></span><span v-if="!item.readAt" class="notice-dot" title="未读"></span></button>
    </section>
  </div>
</template>
<style scoped>
.notice-page{display:grid;gap:18px}.notice-actions,.notice-tabs{display:flex;gap:8px;flex-wrap:wrap}.notices{padding:22px;display:grid;gap:10px}.notice-tabs .active{background:#e4f2e9;color:#17683d}.notice-row{display:flex;gap:15px;align-items:center;padding:16px;border:1px solid var(--border,#e2e8f0);border-radius:12px;text-align:left;background:transparent;color:inherit;cursor:pointer}.notice-row.unread{background:#f1f8f3}.notice-icon{width:44px;height:44px;border-radius:10px;display:grid;place-items:center;background:#e6eee8;color:#17683d;flex-shrink:0}.notice-text{display:grid;gap:5px;flex:1}.notice-text small{color:#64748b}.notice-dot{width:9px;height:9px;border-radius:50%;background:#16864b}.notice-row:hover{border-color:#16864b}
.notice-page .page-head { margin-bottom: 0; }
@media (max-width: 760px) {
  .notice-page { gap: 14px; }
  .notice-actions .btn { padding-inline: 9px; }
}
</style>
