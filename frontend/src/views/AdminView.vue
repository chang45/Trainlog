<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { fetchUsers, setUserEnabled, setCoachEnabled, grantAdminRole, fetchOperationLogMetrics } from '../api/admin'
import { showToast } from '../utils/toast'
import { askConfirm } from '../utils/confirm'
import { getUser } from '../api/http'
import AppDialog from '../components/AppDialog.vue'
import PasswordChangeForm from '../components/PasswordChangeForm.vue'

const users = ref([])
const currentUserId = getUser()?.id
const pending = ref(new Set())
const keyword = ref('')
const loading = ref(true)
const resetTarget = ref(null)
const resetting = ref(false)

function onPasswordReset() {
  showToast('已重置 ' + resetTarget.value.username + ' 的密码，该用户需重新登录')
  resetTarget.value = null
}

const adminCount = computed(() => users.value.filter((u) => u.role === 'ADMIN').length)
const enabledCount = computed(() => users.value.filter((u) => u.enabled !== 0).length)

async function load() {
  loading.value = true
  try {
    users.value = (await fetchUsers(keyword.value.trim())) || []
  } catch (e) {
    showToast(e.message || '加载用户失败', 'error')
  } finally {
    loading.value = false
  }
}

async function toggle(user) {
  if (pending.value.has(user.id)) return
  pending.value.add(user.id)
  const next = user.enabled === 0
  try {
    await setUserEnabled(user.id, next)
    user.enabled = next ? 1 : 0
    showToast(next ? '已启用' : '已禁用')
  } catch (e) {
    showToast(e.message || '操作失败', 'error')
  } finally { pending.value.delete(user.id) }
}

async function toggleCoach(user) {
  if (pending.value.has(user.id)) return
  pending.value.add(user.id)
  try {
    const coach = user.role !== 'COACH'
    await setCoachEnabled(user.id, coach)
    user.role = coach ? 'COACH' : 'USER'
    showToast(coach ? '已授予教练资格' : '已撤销教练资格')
  } catch (e) { showToast(e.message, 'error') }
  finally { pending.value.delete(user.id) }
}

async function promoteAdmin(user) {
  if (pending.value.has(user.id) || user.enabled === 0 || user.role === 'ADMIN') return
  pending.value.add(user.id)
  try {
    const confirmed = await askConfirm({
      title: '授予管理员权限',
      message: '确认将「' + user.username + '」设为管理员？该账号将获得用户管理等后台权限。' +
        (user.role === 'COACH' ? ' 原教练关系及未完成的教练安排将解除。' : ''),
      confirmText: '确认授予'
    })
    if (!confirmed) return
    await grantAdminRole(user.id)
    user.role = 'ADMIN'
    showToast('已授予管理员权限')
  } catch (e) { showToast(e.message || '授予失败', 'error') }
  finally { pending.value.delete(user.id) }
}

function fmtTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

const logMetrics = ref(null)
let metricsTimer
async function loadMetrics() {
  try { logMetrics.value = await fetchOperationLogMetrics() }
  catch (_) { logMetrics.value = null }
}
onMounted(() => { load(); loadMetrics(); metricsTimer = setInterval(loadMetrics, 15000) })
onBeforeUnmount(() => clearInterval(metricsTimer))
</script>

<template>
  <section class="admin">
    <header class="page-head">
      <div class="page-head-text">
        <h1 class="page-title">用户管理</h1>
        <p class="page-sub">
          共 {{ users.length }} 位用户 · {{ adminCount }} 位管理员 · {{ enabledCount }} 位启用中
        </p>
      </div>
      <div class="page-actions">
        <router-link class="btn btn-ghost btn-sm" to="/admin/recognition-failures">识别死信</router-link>
        <router-link class="btn btn-ghost btn-sm" to="/admin/exercises">动作 / 视频库</router-link>
      </div>
    </header>

    <div v-if="logMetrics" class="log-metrics" :class="{ 'log-metrics-warning': logMetrics.rejected + logMetrics.writeFailed > 0 }">
      <strong>操作日志 · 本实例</strong>
      <span>待写入 {{ logMetrics.queued }}/{{ logMetrics.queueCapacity }}</span>
      <span>已写入 {{ logMetrics.persisted }}</span>
      <span>过载丢弃 {{ logMetrics.rejected }}</span>
      <span>写入失败 {{ logMetrics.writeFailed }}</span>
    </div>
    <div class="admin-toolbar">
      <input
        v-model="keyword"
        class="admin-search"
        type="search"
        placeholder="搜索用户名或昵称"
        @keyup.enter="load"
      />
      <button class="btn btn-ghost btn-sm" type="button" @click="load">搜索</button>
    </div>

    <p v-if="loading" class="empty">加载中…</p>

    <div v-else class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>ID</th>
            <th>用户名</th>
            <th>昵称</th>
            <th>角色</th>
            <th>状态</th>
            <th>最后登录</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="user in users" :key="user.id">
            <td class="mono">{{ user.id }}</td>
            <td>{{ user.username }}</td>
            <td>{{ user.nickname || '—' }}</td>
            <td>
              <span class="role-tag" :class="user.role === 'ADMIN' ? 'role-admin' : user.role === 'COACH' ? 'role-coach' : 'role-user'">
                {{ user.role === 'ADMIN' ? '管理员' : user.role === 'COACH' ? '教练' : '训练者' }}
              </span>
            </td>
            <td>
              <span class="status-dot" :class="user.enabled === 0 ? 'off' : 'on'"></span>
              {{ user.enabled === 0 ? '已禁用' : '正常' }}
            </td>
            <td class="mono">{{ fmtTime(user.lastLoginAt) }}</td>
            <td class="actions-cell">
              <div class="admin-actions">
                <button class="row-action" type="button" :disabled="user.id === currentUserId || pending.has(user.id)" @click="toggle(user)">
                {{ user.enabled === 0 ? '启用' : '禁用' }}
                </button>
                <button v-if="user.role !== 'ADMIN'" class="row-action coach-action" :class="{ 'is-coach': user.role === 'COACH' }" type="button" :disabled="pending.has(user.id)" @click="toggleCoach(user)">
                {{ user.role === 'COACH' ? '撤销教练' : '设为教练' }}
                </button>
                <button v-if="user.role !== 'ADMIN'" class="row-action admin-action" type="button"
                        :disabled="user.enabled === 0 || pending.has(user.id)"
                        @click="promoteAdmin(user)">设为管理员</button>
                <button v-if="user.id !== currentUserId && ['USER', 'COACH'].includes(user.role)"
                        class="row-action reset-action" type="button"
                        :disabled="user.enabled !== 1 || pending.has(user.id)"
                        :title="user.enabled === 0 ? '请先启用该账号' : '重置 ' + user.username + ' 的密码'"
                        @click="resetTarget = user">重置密码</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <AppDialog :open="!!resetTarget" title="重置用户密码" icon="lock" :busy="resetting"
               :subtitle="resetTarget ? '@' + resetTarget.username + ' · ID ' + resetTarget.id : ''"
               @update:open="resetTarget = null">
      <PasswordChangeForm v-if="resetTarget" :key="resetTarget.id" :username="resetTarget.username"
                          :reset-user-id="resetTarget.id" @busy="resetting = $event" @changed="onPasswordReset" />
      <template #footer>
        <button type="button" class="btn btn-ghost" :disabled="resetting" @click="resetTarget = null">取消</button>
        <button type="submit" class="btn" form="reset-password" :disabled="resetting">
          {{ resetting ? '重置中…' : '确认重置' }}
        </button>
      </template>
    </AppDialog>
  </section>
</template>

<style scoped>
.log-metrics { display:flex; flex-wrap:wrap; gap: 8px 18px; padding: 12px 16px; margin: 12px 0; border:1px solid #ccd5d1; border-radius:10px; font-size:13px; }
.log-metrics-warning { border-color:#d99d36; }
.admin {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.admin-toolbar {
  display: flex;
  gap: 8px;
}

.admin-search {
  flex: 1;
  max-width: 320px;
  height: 36px;
  padding: 0 12px;
  border-radius: 10px;
  border: 1px solid var(--line, #e6e2da);
  font-size: 13px;
  outline: none;
}

.admin-search:focus {
  border-color: var(--accent, #de5530);
  box-shadow: 0 0 0 3px rgba(222, 85, 48, 0.12);
}

.admin-table-wrap {
  overflow-x: auto;
  border-radius: 14px;
  border: 1px solid var(--line, #e6e2da);
  background: #fff;
}

.admin-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.admin-table th,
.admin-table td {
  padding: 12px 14px;
  text-align: left;
  border-bottom: 1px solid #f3efe8;
  white-space: nowrap;
}

.admin-table th {
  font-weight: 600;
  color: var(--muted, #8a8a8a);
  background: #faf8f4;
}

.admin-table tr:last-child td {
  border-bottom: none;
}

.admin-table td.actions-cell {
  min-width: 260px;
}

.admin-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.row-action {
  min-height: 32px;
  padding: 0 11px;
  border: 1px solid var(--border-strong);
  border-radius: 9px;
  background: var(--surface);
  color: var(--text-2);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  transition: background-color 160ms ease, border-color 160ms ease, color 160ms ease;
}

.row-action:disabled { opacity: .48; cursor: not-allowed; }

.reset-action { color: var(--action); border-color: var(--p-200); }

@media (max-width: 760px) {
  .admin-table thead { display: none; }
  .admin-table, .admin-table tbody { display: block; }
  .admin-table tr {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px 12px;
    padding: 16px;
    border-bottom: 1px solid var(--border);
  }
  .admin-table td { padding: 0; border: 0; white-space: normal; overflow-wrap: anywhere; }
  .admin-table td:first-child::before { content: 'ID '; }
  .admin-table td:nth-child(2) { font-weight: 600; }
  .admin-table td:nth-child(6)::before { content: '最后登录 '; }
  .admin-table td.actions-cell { width: 100%; min-width: 0; margin-top: 4px; }
  .admin-actions .row-action { flex: 1 0 42%; min-height: 38px; }
}

.admin-action { color: #b34426; border-color: #ead1c7; background: #fff5f0; }

.row-action:hover:not(:disabled) {
  background: var(--surface-subtle);
  border-color: var(--g-400);
  color: var(--text-1);
}

.row-action:focus-visible {
  outline: 2px solid var(--focus);
  outline-offset: 2px;
}

.coach-action {
  border-color: var(--p-200);
  background: var(--action-soft);
  color: var(--action-hover);
}

.coach-action:hover {
  border-color: var(--action);
  background: var(--p-100);
  color: var(--action-click);
}

.coach-action.is-coach {
  border-color: var(--border-strong);
  background: var(--surface-subtle);
  color: var(--text-2);
}

.coach-action.is-coach:hover {
  border-color: var(--g-400);
  background: var(--g-150);
  color: var(--text-1);
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  color: #6b6b6b;
}

.role-tag {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11.5px;
}

.role-tag.role-admin {
  background: #fff1ec;
  color: #d24a26;
}

.role-tag.role-coach {
  background: var(--action-soft);
  color: var(--action-hover);
}

.role-tag.role-user {
  background: #f2f2f2;
  color: #6b6b6b;
}

.status-dot {
  display: inline-block;
  width: 7px;
  height: 7px;
  border-radius: 50%;
  margin-right: 5px;
}

.status-dot.on {
  background: #2f9e5f;
}

.status-dot.off {
  background: #c9c3b8;
}

.empty {
  color: var(--muted, #8a8a8a);
  font-size: 13px;
}
</style>
