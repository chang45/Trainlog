<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { fetchCoachStudents, inviteStudent } from '../api/coach'
import { showToast } from '../utils/toast'

const students = ref([])
const filter = ref('')
const username = ref('')
const loading = ref(false)
const sending = ref(false)
const totalPlanned = computed(() => students.value.reduce((sum, student) => sum + (student.planned || 0), 0))
const totalCompleted = computed(() => students.value.reduce((sum, student) => sum + (student.completed || 0), 0))
let requestSeq = 0
const filters = [
  { value: '', label: '全部学员' },
  { value: 'UNPLANNED', label: '待安排计划' },
  { value: 'INACTIVE', label: '最近未训练' },
]

async function load() {
  const seq = ++requestSeq
  loading.value = true
  try {
    const result = await fetchCoachStudents(filter.value)
    if (seq === requestSeq) students.value = result
  } catch (e) { if (seq === requestSeq) showToast(e.message, 'error') }
  finally { if (seq === requestSeq) loading.value = false }
}
async function invite() {
  if (!username.value.trim() || sending.value) return
  sending.value = true
  try {
    await inviteStudent(username.value.trim())
    username.value = ''
    showToast('邀请已发送，等待学员接受')
  } catch (e) { showToast(e.message, 'error') }
  finally { sending.value = false }
}
watch(filter, load)
onMounted(load)
</script>

<template>
  <section class="coach-page">
    <div class="coach-overview" aria-label="当前筛选学员概览">
      <div><span>当前学员</span><strong>{{ students.length }}</strong><small>正在跟进</small></div>
      <div><span>本周完成</span><strong>{{ totalCompleted }}<em> / {{ totalPlanned }}</em></strong><small>训练任务</small></div>
    </div>
    <header class="coach-head">
      <div><span class="eyebrow">COACH DESK</span><h1>学员工作台</h1><p>从本周安排、训练动态和点评开始。</p></div>
      <RouterLink class="btn btn-ghost" to="/coach/invitations">邀请记录</RouterLink>
    </header>
    <form class="coach-invite" @submit.prevent="invite">
      <div><strong>邀请学员</strong><p>输入学员的登录用户名，邀请有效期为 7 天。</p></div>
      <input v-model="username" class="input" maxlength="50" placeholder="学员用户名" aria-label="学员用户名" />
      <button class="btn" type="submit" :disabled="sending || !username.trim()">发送邀请</button>
    </form>
    <nav class="coach-filters" aria-label="学员筛选">
      <button v-for="item in filters" :key="item.value" type="button" :class="{ selected: filter === item.value }"
              @click="filter = item.value">{{ item.label }}</button>
    </nav>
    <p v-if="loading" class="coach-empty">正在加载学员…</p>
    <div v-else-if="students.length" class="student-grid">
      <RouterLink v-for="student in students" :key="student.id" :to="`/coach/students/${student.id}`" class="student-card">
        <div class="student-top"><span class="student-avatar"><img v-if="student.avatarUrl" :src="student.avatarUrl" alt="" /><template v-else>{{ (student.nickname || student.username || '学').slice(0, 1) }}</template></span>
          <div><strong>{{ student.nickname || student.username }}</strong><small>@{{ student.username }}</small></div><span class="student-arrow">↗</span></div>
        <div class="student-metrics"><span><b>{{ student.completed }}/{{ student.planned }}</b> 本周完成</span>
          </div>
        <div class="student-progress" :aria-label="`本周完成 ${student.completed || 0} 项，共 ${student.planned || 0} 项`"><span :style="{ width: `${student.planned ? Math.min(100, student.completed / student.planned * 100) : 0}%` }"></span></div>
        <p>最近训练：{{ student.lastTrainingDate || '尚无训练记录' }}</p>
      </RouterLink>
    </div>
    <div v-else class="coach-empty">{{ filter ? '当前筛选下没有学员' : '暂无已绑定学员。先发送邀请，学员接受后会显示在这里。' }}</div>
  </section>
</template>

<style scoped>
.coach-page{display:grid;gap:22px;max-width:1120px;margin:auto}.coach-head{display:flex;justify-content:space-between;align-items:center;gap:16px}.coach-head h1{margin:4px 0;font-size:28px}.coach-head p,.coach-invite p,.student-card p{color:var(--muted,#737a75);margin:4px 0}.eyebrow{font-size:11px;letter-spacing:.18em;color:#4c765f;font-weight:800}.coach-invite{display:flex;align-items:center;gap:14px;background:#f3f8f1;border:1px solid #dce8d9;border-radius:18px;padding:18px 22px}.coach-invite>div{flex:1}.coach-invite .input{width:220px}.coach-filters{display:flex;flex-wrap:wrap;gap:8px}.coach-filters button{border:1px solid #dce3dd;background:#fff;border-radius:20px;padding:9px 16px;cursor:pointer;color:#44554b}.coach-filters .selected{background:#2d684a;border-color:#2d684a;color:#fff}.student-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:15px}.student-card{display:grid;gap:18px;padding:20px;border:1px solid #e3eae4;border-radius:18px;background:#fff;text-decoration:none;color:inherit;box-shadow:0 8px 25px #15251b08}.student-card:hover{border-color:#75a486;transform:translateY(-2px)}.student-top{display:flex;align-items:center;gap:12px}.student-top div{display:grid}.student-top small{color:#829087}.student-avatar{display:grid;place-items:center;width:43px;height:43px;border-radius:13px;background:#e4f1e6;color:#246442;font-weight:800}.student-arrow{margin-left:auto;color:#477259}.student-metrics{display:flex;gap:22px;font-size:12px;color:#68766b}.student-metrics span{display:grid;gap:3px}.student-metrics b{font-size:21px;color:#294c37}.student-card p{font-size:12px}.coach-empty{text-align:center;padding:50px 16px;background:#fff;border:1px dashed #dce6dc;border-radius:16px;color:#617167}@media(max-width:680px){.coach-invite{flex-wrap:wrap}.coach-invite>div{flex-basis:100%}.coach-invite .input{flex:1;min-width:150px}.coach-head h1{font-size:23px}}
</style>

<style scoped>
.coach-page { max-width: 1180px; gap: 24px; color: #20392b; }
.coach-head { order: -2; position: relative; overflow: hidden; min-height: 215px; align-items: center; padding: 32px 40px; border-radius: 22px; background: #193c2b; color: #f7f9f1; }
.coach-head::after { content: 'TRAIN BETTER.'; position: absolute; right: 6%; bottom: 12px; max-width: 250px; color: #ffffff16; font-size: clamp(42px, 6vw, 82px); font-weight: 900; line-height: .88; letter-spacing: -.08em; text-align: right; pointer-events: none; }
.coach-head > * { position: relative; z-index: 1; }
.coach-head h1 { margin: 12px 0 9px; font-size: clamp(28px, 3vw, 40px); letter-spacing: -.04em; }
.coach-head p { color: #d1e0d2; font-size: 14px; }
.coach-head .eyebrow { color: #bada9b; }
.coach-head .btn { color: #e9f3dc; border-color: #779986; background: #ffffff14; }
.coach-head .btn:hover { background: #ffffff25; }
.coach-overview { order: -1; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.coach-overview > div { display: grid; align-content: space-between; min-height: 116px; padding: 18px 22px; border: 1px solid #e0e9df; border-radius: 16px; background: #fff; }
.coach-overview span { font-size: 12px; color: #687d6d; font-weight: 600; }
.coach-overview strong { color: #28563b; font-size: 32px; line-height: 1; letter-spacing: -.05em; }
.coach-overview em { color: #91a397; font-style: normal; font-size: 15px; letter-spacing: 0; }
.coach-overview small { color: #96a79a; font-size: 11px; }
.coach-invite { padding: 22px 26px; border-radius: 16px; background: #eff5eb; border-color: #dce9d7; }
.coach-invite strong { font-size: 16px; }
.coach-invite p { font-size: 12px; }
.coach-invite .input { background: #fff; }
.coach-filters { gap: 5px; padding-bottom: 2px; }
.coach-filters button { border-color: transparent; border-radius: 9px; padding: 9px 14px; font-size: 13px; font-weight: 600; }
.coach-filters button:hover { background: #edf3ea; }
.coach-filters .selected { background: #244c36; border-color: #244c36; }
.student-grid { grid-template-columns: repeat(auto-fill, minmax(285px, 1fr)); gap: 14px; }
.student-card { gap: 0; padding: 22px; border-radius: 17px; box-shadow: none; transition: transform .18s, border-color .18s, box-shadow .18s; }
.student-card:hover { box-shadow: 0 14px 30px #173b2512; }
.student-card:focus-visible, .coach-filters button:focus-visible { outline: 2px solid #35875b; outline-offset: 2px; }
.student-top strong { font-size: 15px; }
.student-top small { font-size: 11px; }
.student-avatar { width: 46px; height: 46px; border-radius: 13px; overflow: hidden; }
.student-avatar img { width: 100%; height: 100%; object-fit: cover; }
.student-arrow { font-size: 20px; }
.student-metrics { margin: 27px 0 13px; justify-content: space-between; }
.student-metrics b { font-size: 23px; color: #245039; }
.student-progress { height: 6px; border-radius: 10px; overflow: hidden; background: #edf2ea; }
.student-progress span { display: block; height: 100%; border-radius: inherit; background: #579869; }
.student-card p { margin-top: 19px; padding-top: 14px; border-top: 1px solid #edf1ec; font-size: 11px; }
.coach-empty { border-color: #ccdccc; padding: 50px 20px; }
@media (max-width: 680px) { .coach-head { padding: 27px 24px; min-height: 205px; align-items: flex-start; flex-direction: column; gap: 16px; } .coach-head::after { font-size: 44px; right: 20px; } .coach-overview { gap: 7px; } .coach-overview > div { padding: 14px 11px; min-height: 104px; } .coach-overview strong { font-size: 24px; } .coach-overview small { font-size: 10px; } .coach-invite { padding: 18px; } .student-grid { grid-template-columns: 1fr; } }
</style>
