<script setup>
import { ref } from 'vue'
import AppIcon from './AppIcon.vue'
import athlete from '../assets/ink-athlete.webp'
import lettering from '../assets/ink-lettering.webp'

defineProps({
  date: { type: String, required: true },
  program: Object,
  goal: String,
  loading: Boolean
})
defineEmits(['record'])
const paused = ref(false)

// 固定粒子的位置和相位，切换页面时画面不会突然重排。
const motes = Array.from({ length: 18 }, (_, index) => ({
  left: (index * 37 % 98) + '%',
  top: (index * 23 % 91 + 4) + '%',
  animationDelay: -(index % 9) + 's',
  animationDuration: (7 + index % 5) + 's'
}))
</script>

<template>
  <header class="ink-hero" :class="{ 'is-paused': paused }">
    <div class="hero-art" aria-hidden="true">
      <div class="ink-light"></div>
      <img class="ink-lettering" :src="lettering" alt="" />
      <img class="ink-athlete" :src="athlete" alt="" fetchpriority="high" />
      <div class="ink-dust"><i v-for="(style, i) in motes" :key="i" :style="style"></i></div>
    </div>
    <div class="hero-copy">
      <p class="hero-date"><AppIcon name="calendar" :size="15" />{{ date }}</p>
      <h1>训练概览</h1>
      <p v-if="loading" class="hero-plan">正在读取训练计划…</p>
      <template v-else>
        <p class="hero-plan">
          <span v-if="program" class="hero-goal">{{ goal }}</span>
          {{ program?.name || '还没有训练计划' }}
        </p>
        <p v-if="program?.description" class="hero-detail">{{ program.description }}</p>
      </template>
      <div class="hero-actions">
        <button class="btn" type="button" @click="$emit('record')">
          <AppIcon name="plus" :size="16" />记录训练
        </button>
        <router-link class="hero-plan-link" to="/plan">
          {{ loading || program ? '查看计划' : '创建计划' }}<AppIcon name="arrow-right" :size="16" />
        </router-link>
      </div>
    </div>
    <button class="hero-motion" type="button" :aria-label="paused ? '播放封面动效' : '暂停封面动效'"
            :title="paused ? '播放封面动效' : '暂停封面动效'" @click="paused = !paused">
      <svg viewBox="0 0 20 20" width="16" height="16" fill="currentColor" aria-hidden="true">
        <path v-if="paused" d="M6 3.5v13L16 10z" />
        <path v-else d="M5 4h3v12H5zm7 0h3v12h-3z" />
      </svg>
    </button>
  </header>
</template>

<style scoped>
.ink-hero {
  isolation: isolate;
  overflow: hidden;
  position: relative;
  display: flex;
  align-items: center;
  min-height: clamp(260px, 22vw, 318px);
  padding: 32px clamp(24px, 3.2vw, 50px);
  margin-bottom: 18px;
  border: 1px solid #242529;
  border-radius: 20px;
  color: #fafafa;
  background: #101113;
  box-shadow: 0 8px 24px -14px #10152260;
}
.hero-art { position: absolute; inset: 0 0 0 34%; z-index: -1; overflow: hidden; }
.ink-light {
  position: absolute;
  inset: -22%;
  background: radial-gradient(ellipse at 69% 57%, #68696d 0%, #353638 28%, transparent 56%);
  animation: ink-light-drift 8s ease-in-out infinite alternate;
}
.ink-athlete {
  position: absolute;
  top: 1%;
  right: 5%;
  height: 135%;
  width: auto;
  transform-origin: 50% 85%;
  animation: ink-camera 11s ease-in-out infinite alternate;
}
.ink-lettering {
  position: absolute;
  width: 26%;
  top: 25%;
  left: 8%;
  opacity: .43;
  mix-blend-mode: screen;
  mask-image: radial-gradient(ellipse, black 50%, transparent 72%);
}
.ink-dust { position: absolute; inset: 0 3% 0 24%; }
.ink-dust i {
  position: absolute;
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #eceef0;
  animation: chalk-rise 9s linear infinite;
}
.ink-dust i:nth-child(3n) { width: 1px; height: 4px; }
.hero-copy { width: 47%; position: relative; }
.hero-date, .hero-goal, .hero-actions, .hero-plan-link {
  display: flex;
  align-items: center;
}
.hero-date { gap: 8px; font-size: 13px; color: #bfc1c5; }
.hero-copy h1 {
  margin: 12px 0 18px;
  color: white;
  font-size: clamp(34px, 3.2vw, 52px);
  line-height: 1.16;
  font-weight: 750;
  letter-spacing: -.035em;
}
.hero-plan { line-height: 1.6; font-size: 16px; font-weight: 600; overflow-wrap: anywhere; }
.hero-goal {
  display: inline-block;
  margin-right: 5px;
  padding: 1px 7px;
  border: 1px solid #ffffff40;
  border-radius: 5px;
  color: #ddd;
  font-weight: 500;
  font-size: 12px;
  vertical-align: 1px;
}
.hero-detail {
  margin-top: 4px;
  color: #c0c1c5;
  font-size: 13px;
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  overflow-wrap: anywhere;
}
.hero-actions { gap: 18px; margin-top: 24px; flex-wrap: wrap; }
.hero-actions .btn { background: #f7f8fa; color: #121317; border-color: transparent; }
.hero-actions .btn:hover:not(:disabled) { background: #e0e5ed; }
.hero-plan-link { gap: 7px; min-height: 40px; color: #eceef0; text-decoration: none; }
.hero-plan-link:hover { text-decoration: underline; text-underline-offset: 4px; }
.hero-motion {
  position: absolute;
  bottom: 16px;
  right: 16px;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  color: white;
  background: #141518c9;
  border: 1px solid #ffffff4a;
  border-radius: 50%;
}
.hero-motion:hover { background: #383a40; }
.is-paused :is(.ink-light, .ink-athlete, .ink-dust i) { animation-play-state: paused; }
@keyframes ink-light-drift {
  from { opacity: .65; transform: translate(-2%, 0); }
  to { opacity: .97; transform: translate(2%, -2%); }
}
@keyframes ink-camera {
  from { transform: translateY(0) scale(1); }
  to { transform: translateY(-1%) scale(1.018); }
}
@keyframes chalk-rise {
  0% { opacity: 0; transform: translate(0, 24px) rotate(20deg); }
  24%, 65% { opacity: .57; }
  100% { opacity: 0; transform: translate(19px, -36px) rotate(35deg); }
}
@media (max-width: 720px) {
  .ink-hero { padding: 22px 18px; border-radius: 16px; min-height: 224px; }
  .hero-art { left: 26%; }
  .ink-athlete { height: min(103%, 62vw); right: -5%; top: auto; bottom: -3%; }
  .hero-art::after {
    content: '';
    position: absolute;
    inset: 0;
    background: linear-gradient(90deg, #101113 0%, #101113db 27%, transparent 70%);
  }
  .hero-copy { width: 60%; }
  .hero-copy h1 { font-size: 32px; margin: 9px 0 14px; }
  .hero-plan { font-size: 14px; }
  .hero-detail { font-size: 12px; }
  .hero-actions { gap: 5px 12px; margin-top: 16px; width: max-content; max-width: calc(100% + 38px); }
  .hero-actions .btn { padding: 0 10px; }
  .hero-plan-link { font-size: 13px; gap: 3px; }
  .hero-motion { width: 32px; height: 32px; right: 10px; bottom: 10px; }
  .ink-lettering { display: none; }
}
@media (prefers-reduced-motion: reduce) {
  .ink-light, .ink-athlete, .ink-dust i { animation: none; }
  .ink-dust { opacity: .3; }
  .hero-motion { display: none; }
}
</style>
