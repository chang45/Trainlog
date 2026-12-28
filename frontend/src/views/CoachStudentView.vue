<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { addDays, isoDate, mondayOf } from '../utils/date'
import { TRAINING_CATEGORIES, typesOfCategory, typeLabel } from '../utils/trainingTypes'
import { createCoachProgram, updateCoachProgram, fetchCoachStudents, fetchStudentPrograms, fetchStudentRecords, fetchStudentWeek, removeCoachTask } from '../api/coach'
import { showToast } from '../utils/toast'
import AppIcon from '../components/AppIcon.vue'

const route = useRoute()
const studentId = computed(() => Number(route.params.id))
const weekOffset = ref(0)
const monday = computed(() => isoDate(addDays(mondayOf(new Date()), weekOffset.value * 7)))
const sunday = computed(() => isoDate(addDays(mondayOf(new Date()), weekOffset.value * 7 + 6)))
const tasks = ref([])
const programs = ref([])
const editingId = ref(null)
const editingVersion = ref(null)
const records = ref([])
const loading = ref(false)
let requestSeq = 0
const studentName = ref('')
const saving = ref(false)
const MAX_TASKS = 30
let rowId = 0
const newTask = () => ({ key: ++rowId, id: null, locked: false, goal: '', scheduledDate: '', category: 'STRENGTH', type: 'CHEST', targetDuration: '', targetDistance: '', note: '' })
const draft = reactive({ name: '', goal: 'MAINTAIN', description: '', tasks: [newTask()] })
const editingProgram = computed(() => programs.value.find(program => program.id === editingId.value))
const editingSelf = computed(() => editingProgram.value?.source === 'SELF')
const editablePrograms = computed(() => programs.value.filter(program =>
  program.source === 'SELF' ? weekOffset.value === 0 : weekOffset.value >= 0 && tasks.value.some(task => task.programId === program.id)))

function resetDraft() {
  editingId.value = null
  editingVersion.value = null
  Object.assign(draft, { name: '', goal: 'MAINTAIN', description: '', tasks: [newTask()] })
}

function editProgram(id) {
  if (saving.value || loading.value) return
  const program = editablePrograms.value.find(item => item.id === id)
  if (!program) { resetDraft(); return }
  editingId.value = program.id
  editingVersion.value = program.version ?? null
  const weekly = tasks.value.filter(task => task.programId === id)
  const self = program.source === 'SELF'
  const source = self ? program.items || [] : weekly
  Object.assign(draft, {
    name: program.name, goal: program.goal || 'MAINTAIN', description: program.description || '',
    tasks: source.map(item => ({
      ...newTask(), id: item.id, category: item.category, type: item.type || '', goal: item.goal || '',
      scheduledDate: item.scheduledDate || '', targetDuration: item.targetDuration ?? '',
      targetDistance: item.targetDistance ?? '', note: item.note || '',
      locked: self ? weekly.some(task => task.programItemId === item.id && task.recordId) : Boolean(item.recordId)
    }))
  })
  if (!draft.tasks.length) draft.tasks.push(newTask())
}

function editPublishedPlan(id) {
  editProgram(id)
  document.getElementById('student-plan-editor')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}
const weekDays = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const dateOptions = computed(() => weekDays.map((label, index) => ({
  value: isoDate(addDays(mondayOf(new Date()), weekOffset.value * 7 + index)), label
})))
function changeCategory(row) {
  row.type = typesOfCategory(row.category)[0]?.value || ''
  if (row.category !== 'CARDIO') row.targetDistance = ''
}
function addRow() { if (draft.tasks.length < MAX_TASKS) draft.tasks.push(newTask()) }
function removeRow(index) { if (draft.tasks.length > 1 && !draft.tasks[index].locked) draft.tasks.splice(index, 1) }
const completed = computed(() => tasks.value.filter(t => t.status === 'DONE').length)
const missed = computed(() => tasks.value.filter(t => t.status === 'MISSED').length)
const unplanned = computed(() => records.value.filter(r => !r.taskId))
const planGroups = computed(() => {
  const groups = new Map()
  for (const item of tasks.value) {
    const key = item.programId ?? (item.coachRelationId ? 'coach' : 'self')
    if (!groups.has(key)) groups.set(key, { key, name: item.programName || (item.coachRelationId ? '独立教练安排' : '学员自建计划'), tasks: [] })
    groups.get(key).tasks.push(item)
  }
  return [...groups.values()]
})

async function load() {
  const seq = ++requestSeq
  loading.value = true
  try {
    const [weekly, actual, studentList, availablePrograms] = await Promise.all([
      fetchStudentWeek(studentId.value, monday.value), fetchStudentRecords(studentId.value, monday.value, sunday.value), fetchCoachStudents().catch(() => []), fetchStudentPrograms(studentId.value)
    ])
    if (seq !== requestSeq) return
    tasks.value = weekly
    records.value = actual
    programs.value = availablePrograms
    const student = studentList.find(item => item.id === studentId.value)
    studentName.value = student?.nickname || student?.username || `学员 #${studentId.value}`
  } catch (e) { if (seq === requestSeq) showToast(e.message, 'error') }
  finally { if (seq === requestSeq) loading.value = false }
}
async function publishProgram() {
  if (saving.value || !draft.name.trim()) return
  saving.value = true
  try {
    const editing = editingId.value !== null
    const payload = {
      name: draft.name.trim(), goal: draft.goal, description: draft.description.trim() || null,
      version: editing ? editingVersion.value : null,
      weekStart: monday.value,
      tasks: draft.tasks.filter(row => !row.locked).map(row => ({
        id: row.id, goal: editingSelf.value ? row.goal || null : null,
        scheduledDate: editingSelf.value ? null : row.scheduledDate || null, category: row.category, type: row.type || null,
        targetDuration: editingSelf.value || row.targetDuration === '' ? null : Number(row.targetDuration),
        targetDistance: !editingSelf.value && row.category === 'CARDIO' && row.targetDistance !== '' ? Number(row.targetDistance) : null,
        note: row.note.trim() || null
      }))
    }
    if (editing) await updateCoachProgram(studentId.value, editingId.value, payload)
    else await createCoachProgram(studentId.value, payload)
    resetDraft()
    showToast(editing ? '训练计划已更新' : '训练计划已发布给学员')
    await load()
  } catch (e) { showToast(e.message, 'error') }
  finally { saving.value = false }
}
async function remove(id) {
  try { await removeCoachTask(studentId.value, id); showToast('已移除任务'); await load() }
  catch (e) { showToast(e.message, 'error') }
}
watch(weekOffset, () => {
  // 切换周时保留草稿中的项目，并将所选星期映射到新的日期。
  for (const row of draft.tasks) {
    if (!row.scheduledDate) continue
    const weekday = new Date(`${row.scheduledDate}T12:00:00`).getDay()
    row.scheduledDate = dateOptions.value[(weekday + 6) % 7].value
  }
  load()
})
watch(studentId, () => { resetDraft(); tasks.value = []; programs.value = []; records.value = []; if (weekOffset.value === 0) load(); else weekOffset.value = 0 })
onMounted(load)
</script>

<template>
  <section class="student-detail">
    <header class="detail-head"><div><router-link to="/coach">← 返回学员工作台</router-link><h1>{{ studentName || `学员 #${studentId}` }}的训练</h1><p>制定每周训练计划，查看学员完成情况。</p></div>
      <div class="week-nav"><button type="button" :disabled="saving || editingId !== null" aria-label="上一周" @click="weekOffset--">‹</button><span>{{ monday }} — {{ sunday }}</span><button type="button" :disabled="saving || editingId !== null" aria-label="下一周" @click="weekOffset++">›</button></div></header>
    <div class="detail-metrics"><span><b>{{ tasks.length }}</b> 已安排</span><span><b>{{ completed }}</b> 已完成</span>
      <span><b>{{ missed }}</b> 已缺课</span><span><b>{{ unplanned.length }}</b> 额外训练</span></div>
    <section class="detail-card" id="student-plan-editor"><h2>训练计划管理</h2>
      <div class="plan-selector"><label for="coach-edit-program">选择计划</label><select id="coach-edit-program" v-model="editingId" class="input" :disabled="loading || saving" @change="editProgram(editingId)"><option :value="null">新建周计划</option><option v-for="program in editablePrograms" :key="program.id" :value="program.id">{{ program.name }} · {{ program.source === 'SELF' ? '学员自建' : '教练制定' }}</option></select><button v-if="editingId !== null" class="btn btn-ghost btn-sm" type="button" :disabled="saving" @click="resetDraft">取消编辑</button></div>
      <p v-if="editingSelf">修改学员的长期计划，从本周起生效；已完成项目保持不变。</p>
      <p v-else>适用周期：{{ weekOffset === 0 ? '本周 · ' : '' }}{{ monday }} 至 {{ sunday }}</p>
      <form class="weekly-plan-form" @submit.prevent="publishProgram">
        <fieldset :disabled="saving" class="plan-fields">
          <label>计划名称<input v-model="draft.name" class="input" required maxlength="50" placeholder="例如：一周四练" /></label>
          <label>训练目标<select v-model="draft.goal" class="input"><option value="MAINTAIN">维持</option><option value="BULK">增肌</option><option value="CUT">减脂</option></select></label>
          <label class="plan-description">计划说明<input v-model="draft.description" class="input" maxlength="200" placeholder="可选" /></label>
        </fieldset>
        <fieldset :disabled="saving" class="weekly-plan-rows">
          <div class="weekly-table-scroll">
            <table class="weekly-plan-table">
              <thead><tr><th v-if="!editingSelf">训练日期</th><th>类别</th><th>训练项目</th><th v-if="editingSelf">阶段目标</th><th v-if="!editingSelf">时长（分钟）</th><th v-if="!editingSelf">距离（公里）</th><th>训练要求</th><th>操作</th></tr></thead>
              <tbody>
                <tr v-for="(row, index) in draft.tasks" :key="row.key" :class="{ 'locked-row': row.locked }">
                  <td v-if="!editingSelf"><select v-model="row.scheduledDate" class="input" :disabled="row.locked" :aria-label="`第 ${index + 1} 项训练日期`"><option value="">本周内</option><option v-for="day in dateOptions" :key="day.value" :value="day.value">{{ day.label }} {{ day.value.slice(5) }}</option></select></td>
                  <td><select v-model="row.category" class="input" :disabled="row.locked" :aria-label="`第 ${index + 1} 项类别`" @change="changeCategory(row)"><option v-for="item in TRAINING_CATEGORIES" :key="item.value" :value="item.value">{{ item.label }}</option></select></td>
                  <td><select v-model="row.type" class="input" :disabled="row.locked" :aria-label="`第 ${index + 1} 项训练项目`"><option value="">任意项目</option><option v-for="item in typesOfCategory(row.category)" :key="item.value" :value="item.value">{{ item.label }}</option></select></td>
                  <td v-if="editingSelf"><select v-model="row.goal" class="input" :disabled="row.locked" :aria-label="`第 ${index + 1} 项阶段目标`"><option value="">未指定</option><option value="BULK">增肌</option><option value="CUT">减脂</option></select></td>
                  <td v-if="!editingSelf"><input v-model="row.targetDuration" class="input" :disabled="row.locked" type="number" min="1" max="1440" placeholder="可选" :aria-label="`第 ${index + 1} 项时长`" /></td>
                  <td v-if="!editingSelf"><input v-if="row.category === 'CARDIO'" v-model="row.targetDistance" class="input" :disabled="row.locked" type="number" min="0" max="9999.99" step="0.01" placeholder="可选" :aria-label="`第 ${index + 1} 项距离`" /><span v-else class="not-applicable">—</span></td>
                  <td><input v-model="row.note" class="input" :disabled="row.locked" :maxlength="editingSelf ? 60 : 200" placeholder="可选" :aria-label="`第 ${index + 1} 项训练要求`" /></td>
                  <td><span v-if="row.locked" class="locked-status" title="已完成，不能更改"><AppIcon name="lock" :size="15" /><span>已完成</span></span><button v-else class="icon-btn danger" type="button" :disabled="draft.tasks.length === 1" :aria-label="`移除第 ${index + 1} 项`" @click="removeRow(index)"><AppIcon name="trash" :size="16" /></button></td>
                </tr>
              </tbody>
            </table>
          </div>
          <button class="btn btn-ghost btn-sm" type="button" :disabled="draft.tasks.length >= MAX_TASKS" @click="addRow"><AppIcon name="plus" :size="16" /> 添加训练项目</button>
        </fieldset>
        <div class="weekly-plan-footer"><span>{{ draft.tasks.length }} 项训练 · {{ editingSelf ? '从本周起生效' : '仅适用于所选周' }}</span><button class="btn" type="submit" :disabled="saving || !draft.name.trim()">{{ saving ? '保存中…' : editingId !== null ? '保存计划修改' : '发布训练计划' }}</button></div>
      </form>
    </section>
    <section class="detail-card"><h2>计划与实际</h2><p v-if="loading">正在加载…</p><p v-else-if="!tasks.length">这一周还没有安排任务。</p>
      <section v-for="group in loading ? [] : planGroups" :key="group.key" class="published-plan">
        <div class="published-plan-head"><h3>{{ group.name }}</h3><span>{{ group.tasks.filter(item => item.status === 'DONE').length }} / {{ group.tasks.length }} 项已完成</span><button v-if="editablePrograms.some(program => program.id === group.key)" type="button" class="text-button" :disabled="saving" @click="editPublishedPlan(group.key)">编辑计划</button></div>
      <div v-for="item in group.tasks" :key="item.id" class="task-row">
        <span class="task-mark" :class="item.status.toLowerCase()"></span><div class="task-main"><strong>{{ item.type ? typeLabel(item.type) : item.category === 'CARDIO' ? '任意有氧' : '任意力量' }}</strong>
          <p>{{ item.scheduledDate || '本周内' }} · {{ item.note || '无附加说明' }}</p>
          <small>计划 {{ item.targetDuration ? `${item.targetDuration} 分钟` : '未设时长' }}<template v-if="item.targetDistance"> · {{ item.targetDistance }} 公里</template>
          <template v-if="item.recordId"> → 实际 {{ item.actualDuration }} 分钟 · {{ item.recordCount || 1 }} 个动作<template v-if="item.actualDistance"> · {{ item.actualDistance }} 公里</template>（{{ item.trainingDate }}）</template></small>
          <small v-if="item.targetDuration || Number(item.targetDistance)>0" style="display:block;margin-top:5px">
            <template v-if="item.targetDuration">时长达成 {{ Math.round((item.actualDuration || 0)/item.targetDuration*100) }}%</template>
            <template v-if="Number(item.targetDistance)>0"> · 距离达成 {{ Math.round((item.actualDistance || 0)/item.targetDistance*100) }}%</template>
          </small></div>
        <span class="state">{{ { DONE: '已完成', MISSED: '缺课', UPCOMING: '待完成' }[item.status] }}</span>
        <button v-if="item.coachRelationId && !item.programId && !item.recordId" class="text-button" type="button" :disabled="saving" @click="remove(item.id)">删除</button>
      </div>
      </section>
    </section>
  </section>
</template>

<style scoped>
.student-detail{max-width:1140px;margin:auto;display:grid;gap:18px}.detail-head{display:flex;justify-content:space-between;align-items:end;gap:18px;flex-wrap:wrap}.detail-head h1{margin:9px 0 2px}.detail-head p,.detail-card>p,.task-main p,.record-row p{color:#748179;margin:4px 0}.week-nav{display:flex;align-items:center;gap:12px;background:#eaf3e9;border-radius:12px;padding:6px}.week-nav button{border:0;background:#fff;border-radius:8px;font-size:23px;width:33px;cursor:pointer}.week-nav span{font-size:13px}.detail-metrics{display:grid;grid-template-columns:repeat(4,1fr);gap:10px}.detail-metrics span{background:#fff;border:1px solid #e2e8e2;border-radius:14px;padding:15px;color:#6b7b6e}.detail-metrics b{display:block;font-size:24px;color:#2c694a}.detail-card{background:#fff;border:1px solid #e2e8e2;border-radius:18px;padding:20px}.detail-card h2{margin:0 0 4px;font-size:18px}.program-row,.task-form{display:flex;gap:10px;align-items:end;flex-wrap:wrap;margin-top:18px}.program-row .input{max-width:300px}.task-form label{display:grid;gap:6px;color:#607164;font-size:12px}.task-form .input{min-width:125px}.task-form .note{flex:1}.task-form .note .input{width:100%}.task-row{display:flex;align-items:center;gap:12px;padding:15px 0;border-top:1px solid #edf0ec}.task-row:first-of-type{margin-top:18px}.task-mark{width:10px;height:10px;flex:none;border-radius:50%;background:#d5ae64}.task-mark.done{background:#48a970}.task-mark.missed{background:#cf7061}.task-main{flex:1}.task-main small{color:#6d7f72}.state{font-size:12px;color:#5c785e}.record-row{padding:18px 0;border-top:1px solid #edf0ec}.record-head{display:flex;justify-content:space-between;gap:12px}.record-head span{font-size:12px;color:#65806d}@media(max-width:650px){.detail-metrics{grid-template-columns:repeat(2,1fr)}.record-head{display:grid}.week-nav{width:100%;justify-content:space-between}}
</style>

<style scoped>
.student-detail { max-width: 1180px; gap: 18px; color: #203b2d; }
.detail-head { position: relative; min-height: 178px; padding: 28px 32px; align-items: end; background: #193c2b; border-radius: 20px; color: #f7f9f0; overflow: hidden; }
.detail-head::after { content: 'WEEKLY / PLAN'; position: absolute; right: 30px; top: -15px; color: #ffffff0d; font-size: clamp(40px, 7vw, 90px); font-weight: 900; letter-spacing: -.08em; pointer-events: none; }
.detail-head > * { position: relative; z-index: 1; }
.detail-head a { color: #c5dfa8; text-decoration: none; font-size: 12px; font-weight: 700; }
.detail-head a:hover { text-decoration: underline; }
.detail-head h1 { margin: 17px 0 5px; font-size: clamp(25px, 3vw, 36px); letter-spacing: -.04em; }
.detail-head p { color: #d1e1d3; font-size: 13px; }
.week-nav { flex: none; background: #ffffff1a; border: 1px solid #ffffff27; border-radius: 12px; color: #f2f7ed; }
.week-nav button { width: 34px; height: 34px; color: #275039; font-size: 21px; }
.week-nav span { white-space: nowrap; font-weight: 650; }
.detail-metrics { gap: 10px; }
.detail-metrics span { min-height: 104px; padding: 18px 20px; border-radius: 15px; font-size: 12px; color: #718173; }
.detail-metrics b { font-size: 30px; margin-bottom: 8px; line-height: 1; letter-spacing: -.05em; color: #25563b; }
.detail-metrics span:nth-child(3) b { color: #a97749; }
.detail-card { border-radius: 18px; padding: 26px 28px; border-color: #e0e9df; }
.detail-card h2 { font-size: 19px; letter-spacing: -.02em; margin-bottom: 8px; }
.detail-card > p { font-size: 12px; }
.program-row { align-items: center; margin-top: 17px; padding: 14px 16px; border: 1px solid #e4ebe2; border-radius: 12px; background: #f8faf6; }
.program-row + .program-row { margin-top: 8px; }
.program-row label { font-size: 12px; font-weight: 700; color: #506955; }
.program-row small { font-size: 11px; color: #849788; }
.program-row .input { background: #fff; }
.task-form { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); align-items: end; gap: 14px; margin-top: 24px; padding-top: 22px; border-top: 1px solid #e9eee7; }
.task-form label { min-width: 0; gap: 7px; color: #516958; font-size: 12px; font-weight: 700; }
.task-form .input { width: 100%; min-width: 0; background: #fff; }
.task-form .note { grid-column: span 3; }
.task-form > .btn { min-height: 40px; }
.task-row { gap: 15px; min-width: 0; padding: 17px 0; border-color: #e9eee8; }
.task-mark { width: 9px; height: 9px; box-shadow: 0 0 0 5px #f9f2e6; }
.task-mark.done { box-shadow: 0 0 0 5px #e9f5ec; }
.task-mark.missed { box-shadow: 0 0 0 5px #fbefeb; }
.task-main { min-width: 0; }
.task-main strong { font-size: 14px; }
.task-main p { font-size: 12px; margin: 7px 0; }
.task-main small { display: block; font-size: 11px; line-height: 1.6; }
.state { flex: none; padding: 6px 9px; border-radius: 7px; background: #edf5ec; color: #3d7851; font-weight: 700; }
.task-row:has(.task-mark.missed) .state { background: #f9eee9; color: #ab644d; }
.task-row:has(.task-mark.upcoming) .state { background: #f9f2e6; color: #9b7539; }
.record-row { padding: 20px 0; border-color: #e8eee7; }
.record-head strong { font-size: 14px; }
.record-head span { color: #7c907f; }
.weekly-plan-form { margin-top: 20px; display: grid; gap: 20px; }
.plan-selector { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; padding: 12px 0; }
.plan-selector label { font-size: 13px; font-weight: 700; color: #516958; }
.plan-selector .input { width: min(100%, 360px); min-width: 0; }
.locked-row { background: #f4f8f3; }
.locked-status { display: flex; flex-direction: column; align-items: center; gap: 3px; white-space: nowrap; font-size: 10px; color: #39774d; }
.weekly-plan-form fieldset { min-width: 0; border: 0; padding: 0; margin: 0; }
.plan-fields { display: grid; grid-template-columns: minmax(0, 2fr) minmax(0, 1fr); gap: 12px; }
.plan-fields label { display: grid; gap: 7px; color: #516958; font-size: 13px; font-weight: 650; }
.plan-fields .input { width: 100%; }
.plan-description { grid-column: 1 / -1; }
.weekly-plan-rows { display: grid; justify-items: start; gap: 12px; }
.weekly-table-scroll { width: 100%; overflow-x: auto; border: 1px solid #e2e9e0; border-radius: 12px; }
.weekly-plan-table { width: 100%; min-width: 790px; table-layout: fixed; border-collapse: collapse; }
.weekly-plan-table th { padding: 12px 8px; text-align: left; color: #526a59; background: #f5f8f3; font-size: 12px; font-weight: 700; white-space: nowrap; }
.weekly-plan-table td { padding: 10px 7px; border-top: 1px solid #e9eee7; }
.weekly-plan-table th:nth-child(1), .weekly-plan-table th:nth-child(3) { width: 17%; }
.weekly-plan-table th:nth-child(2) { width: 15%; }
.weekly-plan-table th:nth-child(4), .weekly-plan-table th:nth-child(5) { width: 12%; }
.weekly-plan-table th:last-child { width: 48px; text-align: center; }
.weekly-plan-table td:last-child { text-align: center; }
.weekly-plan-table .input { width: 100%; min-width: 0; padding-inline: 8px; font-size: 12px; }
.not-applicable { display: block; text-align: center; color: #849788; }
.weekly-plan-footer { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 12px; border-top: 1px solid #e9eee7; padding-top: 16px; }
.weekly-plan-footer > span { color: #607164; font-size: 13px; }
.published-plan { margin-top: 16px; border: 1px solid #e2e9e0; border-radius: 12px; padding: 0 16px; }
.published-plan-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 14px 0; }
.published-plan-head h3 { margin: 0; font-size: 15px; font-weight: 700; }
.published-plan-head span { color: #526a59; font-size: 12px; white-space: nowrap; }
.published-plan .task-row:first-of-type { margin-top: 0; }
@media (max-width: 600px) { .plan-fields { grid-template-columns: 1fr; }.weekly-plan-footer .btn { width: 100%; } }
@media (max-width: 850px) { .task-form { grid-template-columns: repeat(2, minmax(0, 1fr)); } .task-form .note { grid-column: span 2; } .detail-head { align-items: start; } }
@media (max-width: 600px) { .detail-head { padding: 25px 22px; } .detail-head::after { display: none; } .detail-metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); } .detail-metrics span { min-height: 91px; padding: 15px; } .detail-metrics b { font-size: 25px; } .detail-card { padding: 20px 17px; } .task-form { gap: 12px; } .task-form .note { grid-column: span 2; } .task-form > .btn { grid-column: span 2; } .task-row { flex-wrap: wrap; } .task-main { flex-basis: calc(100% - 28px); } .state { margin-left: 24px; } }
</style>
