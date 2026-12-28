<script setup>
import { computed, inject, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { trainingDestination, workoutNavigationKey } from '../stores/workoutNavigation'
import { useDockDrag } from '../utils/useDockDrag'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  primary: { type: Array, required: true },
  groups: { type: Array, required: true },
  user: Object,
  roleLabel: String,
  unread: { type: Number, default: 0 },
  sending: Boolean
})
defineEmits(['profile', 'logout'])
const route = useRoute()
const router = useRouter()
const { canResume, remaining, restText } = inject(workoutNavigationKey)
const drawer = ref(null)
const menu = ref(null)
const displayName = computed(() => props.user?.nickname || props.user?.username || 'TrainLog')
const open = ref(false)
const selected = computed(() => {
  const index = props.primary.findIndex(item => item.to === route.path)
  return open.value || index < 0 ? props.primary.length : index
})
const tabs = computed(() => props.primary.map(item => {
  const training = item.to === '/records'
  const target = training ? trainingDestination(route, canResume.value)
    : route.path === item.to ? route.fullPath : item.to
  return { ...item, icon: training ? 'workout' : item.icon, training, target }
}))
const tabCount = computed(() => tabs.value.length + 1)
const { position, highlighted, tracking, down, move, release, cancel, guardClick } =
  useDockDrag(selected, tabCount, index => {
    if (index === tabs.value.length) showDrawer()
    else if (tabs.value[index].target !== route.fullPath) router.push(tabs.value[index].target)
  })
const indicator = computed(() => tabs.value[highlighted.value])

function reselect(event, target) {
  if (target !== route.fullPath || event.button || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return
  event.preventDefault()
  window.scrollTo({ top: 0, behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' })
}

function showDrawer() {
  drawer.value.showModal()
  open.value = true
  const active = menu.value.querySelector('.active')
  menu.value.scrollTop = active ? Math.max(0, active.offsetTop - menu.value.clientHeight / 2) : 0
}
function closeDrawer() {
  if (drawer.value?.open) drawer.value.close()
  open.value = false
  resetDrag()
}

// Wait for a clear horizontal gesture so a tap or vertical scroll still works normally.
let origin = null
let swiped = false
const offset = ref(0)
function beginDrag(event) {
  if (!event.isPrimary || event.button !== 0) return
  swiped = false
  origin = { id: event.pointerId, x: event.clientX, y: event.clientY }
}
function drag(event) {
  if (!origin || event.pointerId !== origin.id) return
  const dx = event.clientX - origin.x
  const dy = Math.abs(event.clientY - origin.y)
  if (!swiped) {
    if (Math.max(Math.abs(dx), dy) < 8) return
    if (dx <= dy) {
      origin = null
      return
    }
    swiped = true
    event.currentTarget.setPointerCapture(event.pointerId)
  }
  offset.value = Math.max(0, dx)
}
function resetDrag() {
  origin = null
  offset.value = 0
}
function endDrag(event) {
  if (event.pointerId !== origin?.id) return
  if (offset.value >= 64) closeDrawer()
  else resetDrag()
}
function guardSwipe(event) {
  if (swiped && event.detail) {
    event.preventDefault()
    event.stopPropagation()
  }
}

let desktop
function onResize() {
  cancel()
  if (desktop.matches) closeDrawer()
}
watch(() => route.fullPath, () => { cancel(); closeDrawer() })
onMounted(() => {
  desktop = window.matchMedia('(min-width: 961px)')
  desktop.addEventListener('change', onResize)
})
onBeforeUnmount(() => desktop?.removeEventListener('change', onResize))
</script>

<template>
  <nav class="dock" :class="{ tracking }" aria-label="底部导航"
       :style="{ '--position': position, '--tabs': tabCount }">
    <div aria-hidden="true" class="dock-shell">
      <div class="dock-wave">
        <svg width="1" height="68" fill="currentColor">
          <path d="M-600 0H-44C-22 0-31 36 0 36S22 0 44 0H600V90H-600Z" />
          <path d="M-19 28Q0 45 19 28" fill="none" stroke="#d5e4ff" stroke-width="2" stroke-linecap="round" />
        </svg>
      </div>
    </div>
    <div class="dock-track" @pointerdown="down" @pointermove="move" @pointerup="release"
         @pointercancel="cancel" @click.capture="guardClick" @dragstart.prevent>
      <span aria-hidden="true" class="dock-marker">
        <span :key="highlighted" class="dock-ball">
          <AppIcon :name="indicator?.icon || 'menu'" :size="indicator?.training ? 27 : 23" :stroke-width="2" />
          <i v-if="indicator?.training ? canResume : !indicator && sending" class="live-dot"></i>
        </span>
      </span>
      <router-link v-for="(tab, index) in tabs" :key="tab.to" :to="tab.target" custom v-slot="{ href, navigate }">
        <a :href="href" class="dock-tab" :class="{ training: tab.training, active: highlighted === index }"
           :aria-current="route.path === tab.to ? 'page' : undefined"
           :aria-label="tab.training && canResume ? '继续训练' : tab.label"
           @click="reselect($event, tab.target); navigate($event)">
          <span class="dock-icon">
            <AppIcon :name="tab.icon" :size="tab.training ? 27 : 23" :stroke-width="tab.training ? 2 : 1.85" />
            <i v-if="tab.training && canResume" class="live-dot"></i>
          </span>
          <span v-if="tab.training && remaining" class="countdown" role="timer">{{ restText }}</span>
          <span v-else>{{ tab.training ? '训练' : tab.short }}</span>
        </a>
      </router-link>
      <button class="dock-tab" :class="{ active: highlighted === primary.length }" type="button"
              aria-haspopup="dialog" :aria-expanded="open" aria-controls="mobile-more" @click="showDrawer">
        <span class="dock-icon"><AppIcon name="menu" :size="24" /><i v-if="sending" class="live-dot"></i></span>
        <span>更多</span>
      </button>
    </div>
  </nav>

  <dialog ref="drawer" id="mobile-more" class="more-drawer" aria-label="更多功能"
          :class="{ dragging: offset > 0 }" :style="{ '--drag': offset + 'px' }"
          @cancel.prevent="closeDrawer" @click.self="closeDrawer">
    <div class="drawer-body" @pointerdown="beginDrag" @pointermove="drag" @pointerup="endDrag"
         @pointercancel="resetDrag" @click.capture="guardSwipe">
      <header>
        <button class="drawer-profile" type="button" aria-label="个人资料" @click="closeDrawer(); $emit('profile')">
          <span class="avatar">
            <img v-if="user?.avatarUrl" :src="user.avatarUrl" alt="" />
            <template v-else>{{ displayName.slice(0, 1) }}</template>
          </span>
          <span class="identity">
            <strong>{{ displayName }}</strong>
            <small>{{ roleLabel }} <AppIcon name="chevron-right" :size="13" /></small>
          </span>
        </button>
        <button class="icon-btn" type="button" autofocus aria-label="关闭更多功能" @click="closeDrawer">
          <span class="menu-cross" aria-hidden="true"><i></i><i></i><i></i></span>
        </button>
      </header>
      <nav ref="menu" class="drawer-menu" aria-label="更多功能">
        <div v-for="group in groups" :key="group.label" role="group" :aria-label="group.label" class="drawer-group">
          <router-link v-for="item in group.items" :key="item.to" :to="item.to" class="drawer-link"
                       :class="{ active: item.active }" :aria-current="item.active ? 'page' : undefined" @click="closeDrawer">
            <span class="drawer-icon" :data-icon="item.icon">
              <AppIcon :name="item.icon" :size="21" />
              <i v-if="item.to === '/assistant' && sending" class="live-dot" aria-label="正在生成"></i>
            </span>
            <span>{{ item.label }}</span>
            <span v-if="item.to === '/notifications' && unread" class="notice">{{ unread > 99 ? '99+' : unread }}</span>
            <AppIcon v-else :name="item.active ? 'check' : 'chevron-right'" class="trailing" :size="17" />
          </router-link>
        </div>
      </nav>
      <footer>
        <button class="drawer-logout" type="button" @click="closeDrawer(); $emit('logout')">
          <AppIcon name="logout" :size="18" /> 退出登录
        </button>
      </footer>
    </div>
  </dialog>
</template>

<style scoped>
.dock {
  --gutter: 10px;
  --ball-size: 44px;
  --ball-top: -12px;
  --curve-scale: 1;
  display: none;
}
@media (max-width: 960px) {
  .dock {
    display: block;
    position: fixed;
    z-index: 40;
    inset: auto 0 var(--nav-bottom);
    margin: auto;
    width: min(540px, calc(100% - 24px));
    height: var(--nav-height);
    padding-inline: var(--gutter);
    user-select: none;
    -webkit-user-select: none;
  }
}
/* The wave is wider than the dock. Only its curved centre moves into view. */
.dock-shell {
  position: absolute;
  inset: 0;
  padding-inline: var(--gutter);
  overflow: hidden;
  border-radius: 24px;
  filter: drop-shadow(0 1px 2px #19386512) drop-shadow(0 9px 16px #10254b21);
  pointer-events: none;
  color: var(--surface);
}
.dock-track {
  position: relative;
  height: 100%;
  display: grid;
  grid-template-columns: repeat(var(--tabs), minmax(0,1fr));
  touch-action: pan-y pinch-zoom;
}
.dock-wave, .dock-marker {
  position: relative;
  width: calc(100% / var(--tabs));
  transform: translate3d(calc(100% * var(--position)),0,0);
  pointer-events: none;
}
.dock-wave svg {
  position: absolute;
  left: 50%;
  overflow: visible;
  transform: scaleY(var(--curve-scale));
  transform-origin: top;
}
.dock-marker {
  position: absolute;
  top: var(--ball-top);
  left: 0;
  z-index: 1;
  display: grid;
  justify-items: center;
}
.dock-ball {
  display: grid;
  place-items: center;
  position: relative;
  width: var(--ball-size);
  height: var(--ball-size);
  border-radius: 50%;
  background: linear-gradient(145deg,#568aff,#285bf1 56%,#1642c7);
  box-shadow: inset 0 1px 1px #ffffff61, inset 0 -2px 4px #0d34a63d, 0 4px 9px #1949d543;
  color: white;
}
.dock-tab {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-direction: column;
  padding: 0 0 10px;
  gap: 4px;
  border: 0;
  border-radius: 18px;
  background: transparent;
  color: #566680;
  font-size: 12px;
  line-height: 16px;
  font-weight: 550;
  text-decoration: none;
  -webkit-tap-highlight-color: transparent;
  -webkit-touch-callout: none;
}
.dock-tab.active::before {
  content: '';
  position: absolute;
  inset: var(--ball-top) 0 0;
}
.dock-tab.active { color: var(--action-hover); font-weight: 700; }
.dock-icon, .drawer-icon { display: grid; position: relative; place-items: center; }
.dock-icon { height: 28px; }
.dock-tab.active .dock-icon { opacity: 0; }
.training .dock-icon { color: var(--action); }
.menu-cross { display: grid; gap: 4px; width: 18px; }
.menu-cross i { height: 2px; background: currentColor; border-radius: 2px; }
.menu-cross i:first-child { transform: translateY(6px) rotate(45deg); }
.menu-cross i:nth-child(2) { transform: scaleX(0); }
.menu-cross i:last-child { transform: translateY(-6px) rotate(-45deg); }
.countdown { font-weight: 720; font-variant-numeric: tabular-nums; color: var(--action-hover); }
.live-dot {
  position: absolute;
  width: 11px;
  height: 11px;
  top: -2px;
  right: -2px;
  border-radius: 50%;
  border: 2px solid white;
  background: #09b58c;
}
:global(html:has(.more-drawer[open])) { overflow: hidden; }
.more-drawer {
  position: fixed;
  inset: 0 0 0 auto;
  width: min(86vw, 348px);
  height: 100dvh;
  max-height: none;
  max-width: none;
  margin: 0;
  padding: 0;
  border: none;
  border-radius: 26px 0 0 26px;
  color: var(--text-1);
  background: var(--surface);
  overflow: hidden;
  box-shadow: -12px 0 54px #0b1e4924;
  transform: translateX(110%);
}
.more-drawer[open] { transform: translateX(var(--drag)); }
.more-drawer::backdrop { background: #0b183f57; backdrop-filter: blur(3px); opacity: 0; }
.more-drawer[open]::backdrop { opacity: 1; }
.drawer-body {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding-right: env(safe-area-inset-right);
  touch-action: pan-y pinch-zoom;
  user-select: none;
  -webkit-tap-highlight-color: transparent;
}
header {
  flex: none;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: calc(23px + env(safe-area-inset-top)) 18px 22px 24px;
  background: linear-gradient(155deg, #edf3ff, #fff 83%);
  border-bottom: 1px solid var(--g-150);
}
.drawer-profile {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 0;
  border: 0;
  border-radius: 14px;
  background: transparent;
  color: inherit;
  text-align: left;
}
.drawer-profile .avatar {
  width: 48px;
  height: 48px;
  font-size: 20px;
  font-weight: 700;
  color: white;
  background: linear-gradient(145deg,#5789ff,#1644cf);
  box-shadow: 0 0 0 3px white, 0 4px 14px #184ee52f;
}
.identity { display: grid; min-width: 0; gap: 4px; }
.identity strong { font-size: 18px; line-height: 24px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.identity small { display: flex; align-items: center; gap: 3px; color: var(--text-3); font-size: 13px; }
header .icon-btn { flex: none; width: 44px; height: 44px; border-radius: 50%; background: #edf1f8a8; }
.drawer-menu {
  position: relative;
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-width: thin;
  padding: 14px;
  touch-action: pan-y pinch-zoom;
}
.drawer-group { display: grid; gap: 3px; }
.drawer-group + .drawer-group::before {
  content: '';
  margin: 12px;
  height: 1px;
  background: var(--border);
}
.drawer-link {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: clamp(50px, 6.9dvh, 58px);
  padding: 6px 13px 6px 10px;
  border-radius: 15px;
  font-size: 15px;
  color: var(--g-870);
  font-weight: 550;
  text-decoration: none;
}
.drawer-icon {
  width: 36px;
  height: 36px;
  border-radius: 12px;
  color: var(--action);
  background: var(--action-soft);
}
.drawer-icon:is([data-icon="chart"], [data-icon="users"]) { color: #028471; background: #e2f7f2; }
.drawer-icon:is([data-icon="trophy"], [data-icon="bell"]) { color: #bc650c; background: #fff3de; }
.drawer-icon:is([data-icon="calendar"], [data-icon="sparkles"]) { color: #734cdb; background: #f1ecff; }
.drawer-link .trailing { margin-left: auto; color: var(--g-400); }
.drawer-link.active { color: var(--action-hover); background: var(--action-soft); font-weight: 700; }
.drawer-link.active .drawer-icon { color: white; background: var(--action); box-shadow: 0 4px 10px #285bf12b; }
.drawer-link.active .trailing { color: currentColor; }
.notice {
  margin-left: auto;
  padding: 0 6px;
  min-width: 21px;
  background: #e12e4f;
  border-radius: 12px;
  color: white;
  font-size: 12px;
  text-align: center;
  font-weight: 650;
  line-height: 21px;
}
footer {
  flex: none;
  border-top: 1px solid var(--g-150);
  padding: 14px 20px calc(16px + env(safe-area-inset-bottom));
}
.drawer-logout {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  height: 46px;
  border: 0;
  border-radius: 14px;
  color: var(--text-2);
  background: var(--g-100);
  font-size: 14px;
}
.drawer-link:not(.active):is(:hover,:active), .drawer-profile:active { background: var(--g-100); }
.drawer-logout:active { background: var(--danger-soft); color: var(--danger); }
@media (max-height: 640px) {
  header { padding-block: calc(10px + env(safe-area-inset-top)) 10px; }
  .drawer-profile .avatar { width: 40px; height: 40px; }
  .drawer-menu { padding-block: 6px; }
  .drawer-group { gap: 1px; }
  .drawer-group + .drawer-group::before { margin-block: 6px; }
  .drawer-link { min-height: 46px; padding-block: 5px; }
  footer { padding-block: 8px calc(8px + env(safe-area-inset-bottom)); }
}
@media (max-height: 500px) and (min-width: 461px) {
  .dock { --ball-size: 34px; --ball-top: -11px; --curve-scale: .74; }
  .dock-shell { border-radius: 18px; }
  .dock-tab { padding-bottom: 6px; gap: 1px; }
  .dock-icon { height: 25px; }
  .dock-icon svg, .dock-ball svg { width: 20px; height: 20px; }
}
@media (prefers-reduced-motion: no-preference) {
  .dock:not(.tracking) :is(.dock-marker,.dock-wave) {
    transition: transform .4s cubic-bezier(.23,1.18,.36,1);
  }
  .dock:not(.tracking) .dock-ball { animation: dock-land .42s both; }
  .dock.tracking .dock-ball { transform: translateY(-3px) scale(1.08,.95); }
  .dock-tab { transition: color .15s; }
  .dock-icon, .drawer-icon { transition: transform .26s cubic-bezier(.18,1.7,.4,1), opacity .12s; }
  .dock-tab:active .dock-icon, .drawer-link:active .drawer-icon { transform: scale(.86); transition-duration: .08s; }
  .dock-track:has(.active:active) .dock-ball { scale: .92; }
  .more-drawer[open] .menu-cross i { animation: fold-menu .34s cubic-bezier(.2,1.35,.36,1) both; }
  @keyframes dock-land {
    0% { transform: scale(1.08,.91); }
    38% { transform: translateY(-5px) scale(.96,1.06); }
    68% { transform: translateY(2px) scale(1.07,.92); }
    100% { transform: none; }
  }
  @keyframes fold-menu { from { transform: none; } }
  .more-drawer:not(.dragging) {
    transition: transform .24s cubic-bezier(.2,.85,.25,1);
    transition: transform .24s cubic-bezier(.2,.85,.25,1), display .24s allow-discrete, overlay .24s allow-discrete;
  }
  .more-drawer::backdrop {
    transition: opacity .2s ease, display .2s allow-discrete, overlay .2s allow-discrete;
  }
  @starting-style {
    .more-drawer[open] { transform: translateX(100%); }
    .more-drawer[open]::backdrop { opacity: 0; }
  }
}
</style>
