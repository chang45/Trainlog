<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import AppDialog from './AppDialog.vue'
import AppIcon from './AppIcon.vue'
import { unlockedAchievements, dismissAchievements } from '../stores/achievements'

const router = useRouter()
const open = ref(false)
const first = computed(() => unlockedAchievements.value[0])
let timer
watch(unlockedAchievements, items => {
  window.clearTimeout(timer)
  if (!items.length) { open.value = false; return }
  // 等待训练表单关闭，避免两个弹窗同时争夺焦点。
  timer = window.setTimeout(() => { open.value = true }, 300)
})
onBeforeUnmount(() => window.clearTimeout(timer))
function close() {
  open.value = false
  dismissAchievements()
}
function viewAchievements() {
  close()
  router.push('/achievements')
}
</script>

<template>
  <AppDialog :open="open" title="成就解锁" icon="trophy" @update:open="close">
    <div v-if="first" class="unlock-celebration">
      <div class="unlock-medal" aria-hidden="true">
        <i v-for="n in 8" :key="n" :style="{ '--n': n }"></i>
        <AppIcon name="trophy" :size="44" :stroke-width="1.5" />
      </div>
      <p class="unlock-eyebrow">又一个里程碑，属于你</p>
      <h3>{{ first.title }}</h3>
      <p class="unlock-description">{{ first.description }}</p>
      <div v-if="unlockedAchievements.length > 1" class="unlock-more">
        <p>本次还解锁了 {{ unlockedAchievements.length - 1 }} 枚徽章</p>
        <div v-for="item in unlockedAchievements.slice(1)" :key="item.code" class="unlock-extra">
          <AppIcon name="check-circle" :size="19" />
          <div><b>{{ item.title }}</b><span>{{ item.description }}</span></div>
        </div>
      </div>
    </div>
    <template #footer>
      <button class="btn btn-ghost" type="button" @click="close">继续训练</button>
      <button class="btn" type="button" @click="viewAchievements">查看成就<AppIcon name="arrow-right" :size="16" /></button>
    </template>
  </AppDialog>
</template>

<style scoped>
.unlock-celebration { text-align: center; padding: 18px 6px 12px; }
.unlock-medal { position: relative; display: grid; place-items: center; width: 104px; height: 104px; margin: 6px auto 26px; border: 1px solid #e7cc92; border-radius: 50%; background: #fff5de; color: #a97119; box-shadow: inset 0 0 0 7px white, 0 8px 26px #a9711918; animation: medal-in .5s ease-out both; }
.unlock-medal i { position: absolute; width: 4px; height: 8px; background: #dbb35b; border-radius: 3px; transform: rotate(calc(var(--n) * 45deg)) translateY(-66px); animation: ray-in .65s ease-out both; }
.unlock-eyebrow { font-size: 12px; color: var(--text-3); letter-spacing: .08em; }
.unlock-celebration h3 { margin: 9px 0; font-size: 28px; line-height: 36px; color: var(--text-1); }
.unlock-description { font-size: 14px; line-height: 22px; color: var(--text-2); }
.unlock-more { margin-top: 24px; padding-top: 16px; border-top: 1px solid var(--border); text-align: left; }
.unlock-more > p { font-size: 12px; color: var(--text-3); margin-bottom: 12px; }
.unlock-extra { display: flex; align-items: center; gap: 12px; padding: 10px 12px; background: var(--g-100); border-radius: 10px; margin-top: 8px; }
.unlock-extra svg { flex: none; color: var(--success); }
.unlock-extra b { font-size: 14px; font-weight: 600; }
.unlock-extra span { display: block; font-size: 12px; color: var(--text-3); margin-top: 3px; }
@keyframes medal-in { from { opacity: 0; transform: scale(.8) translateY(8px); } to { opacity: 1; transform: none; } }
@keyframes ray-in { from { opacity: 0; } to { opacity: 1; } }
@media (prefers-reduced-motion: reduce) { .unlock-medal, .unlock-medal i { animation: none; } }
</style>
