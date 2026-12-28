<script setup>
import { onMounted, ref } from 'vue'
import { acceptInvitation, endCoachRelation, fetchCoachRelation, fetchInvitations, rejectInvitation, updateCoachPermissions } from '../api/coach'
import { showToast } from '../utils/toast'
import { getUser } from '../api/http'

const invitations = ref([])
const relation = ref(null)
const loading = ref(true)
const isCoach = getUser()?.role === 'COACH'
const statusLabels = { PENDING: '待处理', ACCEPTED: '已接受', REJECTED: '已拒绝', EXPIRED: '已过期' }
function invitationStatus(invite) {
  return invite.status === 'PENDING' && new Date(invite.expiresAt) < new Date()
    ? '已过期' : (statusLabels[invite.status] || invite.status)
}
async function load() {
  loading.value = true
  try {
    invitations.value = await fetchInvitations()
    relation.value = await fetchCoachRelation()
  } catch (e) { showToast(e.message, 'error') }
  finally { loading.value = false }
}
async function decide(id, accept) {
  try {
    if (accept) await acceptInvitation(id)
    else await rejectInvitation(id)
    showToast(accept ? '已接受教练邀请' : '已拒绝邀请')
    await load()
  } catch (e) { showToast(e.message, 'error') }
}
async function disconnect() {
  if (!relation.value || !window.confirm('解除绑定后，教练将立即失去查看资料和点评权限。确定解除？')) return
  try { await endCoachRelation(relation.value.id); showToast('已解除绑定'); await load() }
  catch (e) { showToast(e.message, 'error') }
}
async function toggle(key) {
  const next = { dietAccess: relation.value.dietAccess, bodyMetricsAccess: relation.value.bodyMetricsAccess }
  next[key] = !next[key]
  try { relation.value = await updateCoachPermissions(relation.value.id, next); showToast('授权已更新') }
  catch (e) { showToast(e.message, 'error') }
}
onMounted(load)
</script>

<template>
  <section class="coach-invitations">
    <header><router-link to="/coach" v-if="isCoach">← 工作台</router-link><h1>教练邀请与授权</h1><p>由你决定是否建立关系，以及额外资料的访问权限。</p></header>
    <div v-if="relation" class="relation-card">
      <div><strong>当前已绑定教练</strong><p>训练计划和训练记录已向这位教练开放。</p></div>
      <div class="permissions"><button type="button" @click="toggle('dietAccess')">饮食记录：{{ relation.dietAccess ? '已授权' : '未授权' }}</button>
        <button type="button" @click="toggle('bodyMetricsAccess')">体重资料：{{ relation.bodyMetricsAccess ? '已授权' : '未授权' }}</button></div>
      <button class="btn btn-ghost" type="button" @click="disconnect">解除关系</button>
    </div>
    <h2>{{ isCoach ? '发出的邀请' : '收到的邀请' }}</h2>
    <p v-if="loading">正在加载…</p>
    <div v-else-if="!invitations.length" class="empty-state">暂时没有邀请</div>
    <div v-for="invite in invitations" :key="invite.id" class="invite-card">
      <div><strong>{{ isCoach ? `学员 #${invite.studentId}` : invite.coachName }}</strong>
        <p>发送于 {{ String(invite.createdAt).slice(0, 16).replace('T', ' ') }} · 截止 {{ String(invite.expiresAt).slice(0, 10) }}</p></div>
      <span class="status" :class="invite.status.toLowerCase()">{{ invitationStatus(invite) }}</span>
      <div v-if="!isCoach && invite.status === 'PENDING' && new Date(invite.expiresAt) >= new Date() && !relation" class="actions">
        <button type="button" class="btn btn-ghost" @click="decide(invite.id, false)">拒绝</button>
        <button type="button" class="btn" @click="decide(invite.id, true)">接受邀请</button>
      </div>
    </div>
  </section>
</template>

<style scoped>
.coach-invitations{max-width:850px;margin:auto;display:grid;gap:16px}.coach-invitations h1{margin:8px 0 4px}.coach-invitations h2{font-size:18px;margin:16px 0 0}.coach-invitations p{margin:4px 0;color:#718078}.relation-card,.invite-card{background:#fff;border:1px solid #dfe8e0;border-radius:16px;padding:18px;display:flex;align-items:center;gap:16px;flex-wrap:wrap}.relation-card{background:#f3f8f1}.relation-card>div:first-child,.invite-card>div:first-child{flex:1}.permissions{display:flex;gap:8px;flex-wrap:wrap}.permissions button{padding:8px 12px;border-radius:10px;border:1px solid #b8d2bf;background:#fff;cursor:pointer}.status{font-size:12px;color:#5c8166}.actions{display:flex;gap:8px}.empty-state{padding:30px;text-align:center;border:1px dashed #dce6dc;border-radius:14px}
</style>

<style scoped>
.coach-invitations { max-width: 950px; gap: 14px; color: #203b2c; }
.coach-invitations > header { position: relative; padding: 30px 34px; min-height: 176px; border-radius: 20px; background: #193c2b; color: #f7f9f0; overflow: hidden; }
.coach-invitations > header::after { content: 'COACH / CONNECT'; position: absolute; right: 25px; bottom: 4px; font-size: clamp(34px, 5vw, 65px); font-weight: 900; letter-spacing: -.08em; color: #ffffff10; pointer-events: none; }
.coach-invitations > header a { position: relative; z-index: 1; color: #c5dfa8; font-size: 12px; font-weight: 700; text-decoration: none; }
.coach-invitations > header h1 { position: relative; z-index: 1; font-size: clamp(26px, 3vw, 36px); letter-spacing: -.04em; margin: 18px 0 8px; }
.coach-invitations > header p { position: relative; z-index: 1; color: #d3e1d2; font-size: 13px; }
.coach-invitations h2 { font-size: 19px; letter-spacing: -.02em; margin: 17px 0 4px; }
.relation-card, .invite-card { border-color: #e0e9df; border-radius: 16px; padding: 22px 24px; box-shadow: none; }
.relation-card { background: #eff5eb; border-color: #dce9d7; align-items: center; }
.relation-card strong, .invite-card strong { font-size: 15px; }
.relation-card p, .invite-card p { margin-top: 8px; font-size: 12px; line-height: 1.6; }
.permissions button { border-radius: 8px; font-size: 12px; font-weight: 650; color: #326246; }
.permissions button:hover { border-color: #76a984; background: #f7fbf5; }
.status { border-radius: 7px; padding: 6px 9px; background: #f8f1e3; color: #9b753d; font-weight: 700; white-space: nowrap; }
.status.accepted { background: #edf5ec; color: #3d7951; }
.status.rejected, .status.expired { background: #f2f3f0; color: #778579; }
.actions { margin-left: auto; }
.empty-state { padding: 50px 20px; border-color: #cbdccc; background: #fff; color: #647d6a; }
@media (max-width: 650px) { .coach-invitations > header { padding: 26px 22px; } .coach-invitations > header::after { display: none; } .relation-card, .invite-card { padding: 18px; } .permissions { width: 100%; } .actions { width: 100%; justify-content: flex-end; } }
</style>
