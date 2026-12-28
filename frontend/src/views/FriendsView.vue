<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  acceptFriend,
  deleteFriend,
  listFriendRequests,
  listFriends,
  rejectFriend,
  searchUsers,
  sendFriendRequest
} from '../api/friend'
import AppIcon from '../components/AppIcon.vue'
import { askConfirm } from '../utils/confirm'
import { showToast } from '../utils/toast'

const router = useRouter()

const keyword = ref('')
const searching = ref(false)
const searchResults = ref([])
const requests = ref([])
const friends = ref([])
const loading = ref(false)
const searchInput = ref(null)

async function loadAll() {
  loading.value = true
  try {
    const [reqs, frs] = await Promise.all([listFriendRequests(), listFriends()])
    requests.value = Array.isArray(reqs) ? reqs : []
    friends.value = Array.isArray(frs) ? frs : []
  } catch (e) {
    showToast(e.message || '加载失败', 'error')
  } finally {
    loading.value = false
  }
}

async function onSearch() {
  const text = keyword.value.trim()
  if (!text) return
  searching.value = true
  try {
    const list = await searchUsers(text)
    searchResults.value = Array.isArray(list) ? list : []
  } catch (e) {
    showToast(e.message || '搜索失败', 'error')
  } finally {
    searching.value = false
  }
}

async function onAdd(user) {
  try {
    await sendFriendRequest(user.id)
    showToast('好友申请已发送')
    user.relation = 'PENDING'
  } catch (e) {
    showToast(e.message || '发送失败', 'error')
  }
}

async function onAccept(req) {
  try {
    await acceptFriend(req.userId)
    showToast('已添加为好友')
    await loadAll()
  } catch (e) {
    showToast(e.message || '操作失败', 'error')
  }
}

async function onReject(req) {
  try {
    await rejectFriend(req.userId)
    showToast('已拒绝')
    await loadAll()
  } catch (e) {
    showToast(e.message || '操作失败', 'error')
  }
}

async function onDelete(friend) {
  const ok = await askConfirm({
    title: '删除好友',
    message: `确定删除好友「${friend.nickname || friend.username}」吗？`,
    confirmText: '删除好友'
  })
  if (!ok) return
  try {
    await deleteFriend(friend.id)
    showToast('好友已删除，可重新添加')
    await loadAll()
  } catch (e) {
    showToast(e.message || '删除失败', 'error')
  }
}

function relationText(relation) {
  if (relation === 'ACCEPTED') return '已是好友'
  if (relation === 'PENDING') return '已申请'
  return '加好友'
}

function canAdd(user) {
  return user.relation !== 'ACCEPTED' && user.relation !== 'PENDING'
}

function openChat(friend) {
  router.push({ name: 'chat', params: { friendId: friend.id } })
}

function initial(name) {
  return (name || '?').slice(0, 1)
}

function focusSearch() {
  searchInput.value?.focus()
}

onMounted(loadAll)
</script>

<template>
  <section class="friends-page">
    <header class="page-head compact-head">
      <div class="page-head-text">
        <h1 class="page-title">好友</h1>
        <p class="page-sub">搜索训练伙伴，一起坚持。</p>
      </div>
      <div class="page-actions">
        <button class="btn btn-ghost btn-sm" type="button" @click="loadAll">
          <AppIcon name="refresh" :size="15" />
          刷新
        </button>
      </div>
    </header>

    <div class="friends-layout">
      <div class="friends-side">
        <section class="panel friends-search">
          <div class="panel-body">
            <div class="search-row">
              <div class="input-wrap">
                <AppIcon name="search" :size="16" />
                <input ref="searchInput" v-model="keyword" class="input" type="text"
                       aria-label="搜索用户名或昵称"
                       placeholder="输入用户名或昵称" @keyup.enter="onSearch" />
              </div>
              <button class="btn" type="button" :disabled="searching" @click="onSearch">
                <span v-if="searching" class="spinner" aria-hidden="true"></span>
                {{ searching ? '搜索中' : '搜索' }}
              </button>
            </div>
            <p class="field-hint">按用户名或昵称搜索，发送好友申请。</p>
          </div>
        </section>

        <section v-if="searchResults.length" class="panel">
          <header class="panel-head">
            <div>
              <h2 class="panel-title">搜索结果</h2>
              <p class="panel-sub">{{ searchResults.length }} 个用户</p>
            </div>
          </header>
          <div class="panel-body">
            <ul class="user-list">
              <li v-for="user in searchResults" :key="user.id" class="user-row">
                <span class="avatar">{{ initial(user.nickname || user.username) }}</span>
                <div class="user-info">
                  <b>{{ user.nickname || user.username }}</b>
                  <span>@{{ user.username }}</span>
                </div>
                <button v-if="canAdd(user)" class="btn btn-ghost btn-sm" type="button" @click="onAdd(user)">
                  {{ relationText(user.relation) }}
                </button>
                <span v-else class="caption">{{ relationText(user.relation) }}</span>
              </li>
            </ul>
          </div>
        </section>

        <section v-if="requests.length" class="panel">
          <header class="panel-head">
            <div>
              <h2 class="panel-title">好友申请</h2>
              <p class="panel-sub">等待你处理</p>
            </div>
            <span class="count-badge">{{ requests.length }}</span>
          </header>
          <div class="panel-body">
            <ul class="user-list">
              <li v-for="req in requests" :key="req.id" class="user-row">
                <span class="avatar">{{ initial(req.nickname || req.username) }}</span>
                <div class="user-info">
                  <b>{{ req.nickname || req.username }}</b>
                  <span>@{{ req.username }}</span>
                </div>
                <button class="btn btn-sm" type="button" @click="onAccept(req)">接受</button>
                <button class="btn btn-ghost btn-sm" type="button" @click="onReject(req)">拒绝</button>
              </li>
            </ul>
          </div>
        </section>
      </div>

      <section class="panel friends-main">
        <header class="panel-head">
          <div>
            <h2 class="panel-title">我的好友</h2>
            <p class="panel-sub">{{ friends.length }} 位训练伙伴</p>
          </div>
        </header>
        <div class="panel-body">
          <div v-if="loading" class="user-list">
            <div v-for="i in 3" :key="i" class="user-row-skeleton">
              <div class="skeleton" style="width: 36px; height: 36px; border-radius: 999px"></div>
              <div style="flex: 1">
                <div class="skeleton" style="width: 30%; height: 12px"></div>
                <div class="skeleton" style="width: 46%; height: 10px; margin-top: 8px"></div>
              </div>
            </div>
          </div>

          <div v-else-if="!friends.length" class="empty">
            <div class="empty-icon" aria-hidden="true"><AppIcon name="users" :size="22" /></div>
            <h3>还没有好友</h3>
            <p>搜索用户名或昵称，添加你的训练伙伴。</p>
            <button class="btn btn-ghost btn-sm" type="button" @click="focusSearch">搜索好友</button>
          </div>

          <ul v-else class="user-list">
            <li v-for="friend in friends" :key="friend.id" class="user-row">
              <span class="avatar">{{ initial(friend.nickname || friend.username) }}</span>
              <div class="user-info">
                <b>{{ friend.nickname || friend.username }}</b>
                <span>@{{ friend.username }}</span>
              </div>
              <span v-if="friend.unreadCount > 0" class="count-badge">{{ friend.unreadCount }}</span>
              <button class="btn btn-ghost btn-sm" type="button" @click="openChat(friend)">
                <AppIcon name="message" :size="15" />
                发消息
              </button>
              <button class="icon-btn danger" type="button" title="删除好友" @click="onDelete(friend)">
                <AppIcon name="trash" :size="16" />
              </button>
            </li>
          </ul>
        </div>
      </section>
    </div>
  </section>
</template>
