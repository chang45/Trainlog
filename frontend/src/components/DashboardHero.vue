<script setup>
import { ref } from 'vue'
import AppIcon from './AppIcon.vue'
import athlete from '../assets/sprint.jpg'

defineProps({ program: Object, goal: String, loading: Boolean, failed: Boolean })
const paused = ref(false)
</script>

<template>
  <header class="plan-hero" :class="{paused}">
    <div class="hero-art" aria-hidden="true">
      <img :src="athlete" alt="" fetchpriority="high" />
    </div>
    <div class="plan-info">
      <div class="plan-label">
        <AppIcon name="calendar" :size="17" /> 当前训练计划
        <span v-if="!loading && program && goal">{{ goal }}</span>
      </div>
      <div v-if="loading" class="skeleton" aria-label="正在加载计划"></div>
      <h2 v-else>{{ failed ? '计划暂不可用' : program?.name || '还没有训练计划' }}</h2>
      <p v-if="!loading && program?.description">{{ program.description }}</p>
      <router-link to="/plan">
        {{ loading || failed || program ? '查看计划' : '创建计划' }}<AppIcon name="arrow-right" :size="17" />
      </router-link>
    </div>
    <button class="motion" type="button" :aria-label="paused ? '播放封面动效' : '暂停封面动效'"
            :title="paused ? '播放封面动效' : '暂停封面动效'" @click="paused = !paused">
      <svg viewBox="0 0 20 20" width="16" height="16" fill="currentColor" aria-hidden="true">
        <path :d="paused ? 'M6 3.5v13L16 10z' : 'M5 4h3v12H5zm7 0h3v12h-3z'" />
      </svg>
    </button>
  </header>
</template>

<style scoped>
.plan-hero {
  position:relative;
  isolation:isolate;
  overflow:hidden;
  display:flex;
  align-items:center;
  min-height:236px;
  padding:26px clamp(20px,3cqw,40px);
  border-radius:20px;
  color:white;
  background:linear-gradient(125deg,#091d62 0%,#123fad 47%,#296ffe 90%);
  box-shadow:0 6px 18px #12388216;
  container-type:inline-size;
}
.hero-art {position:absolute; inset:0; z-index:-2}
.hero-art img {
  position:absolute;
  width:auto;
  height:168%;
  max-width:70%;
  top:-22%;
  right:0;
  object-fit:cover;
  object-position:50% 44%;
  mask-image:linear-gradient(90deg,transparent,#000 25%);
  animation:run-zoom 12s ease-in-out infinite alternate;
}
.plan-hero::before {
  content:""; position:absolute; inset:0; z-index:-1;
  background:linear-gradient(90deg,#07184166 0%,#09257588 38%,transparent 72%);
}
.plan-hero::after {
  content:""; position:absolute; z-index:-1; width:104%; height:120%; left:-22%; top:92%;
  border:1px solid #bcdaff33; border-radius:50%; transform:rotate(-12deg);
  box-shadow:0 -10px 0 -9px #bcdaff36,0 -20px 0 -18px #bcdaff26,0 -31px 0 -28px #bcdaff21;
}
.plan-info {width:60%; text-shadow:0 1px 6px #07175a55}
.plan-label,.plan-info a {display:flex; align-items:center; gap:8px; font-size:14px; font-weight:550}
.plan-label span {font-size:12px; border-radius:6px; padding:1px 8px; background:#ffffff29; white-space:nowrap}
.plan-info h2,.plan-info p {overflow:hidden; display:-webkit-box; -webkit-box-orient:vertical; -webkit-line-clamp:2; overflow-wrap:anywhere; color:white}
.plan-info h2 {font-size:clamp(24px,5.6cqw,38px); margin:15px 0 0; line-height:1.22; letter-spacing:-.035em; font-weight:800}
.plan-info p {font-size:13px; line-height:1.6; margin-top:7px; color:#e2edff}
.plan-info a {
  margin-top:24px; width:fit-content; background:#fff; color:#102858; text-decoration:none;
  height:38px; padding:0 16px; border-radius:11px; text-shadow:none; font-weight:650; gap:12px;
}
.plan-info a svg {transition:transform .2s ease}
.plan-info a:hover svg {transform:translateX(4px)}
.skeleton {height:32px;width:83%;margin-top:14px;opacity:.32}
.motion {position:absolute; bottom:15px; right:15px; display:grid; place-items:center; border-radius:50%; width:34px; height:34px; color:white; background:#05174270; border:1px solid #ffffff66; backdrop-filter:blur(10px)}
.motion:hover {background:#081b51}
.paused img {animation-play-state:paused}
@keyframes run-zoom {to{transform:scale(1.055)}}
@container (max-width:400px) {
  .plan-info {width:69%}
  .plan-label {font-size:12px;gap:5px}
  .plan-info h2 {font-size:22px}
  .plan-info a {margin-top:20px;height:36px;font-size:13px}
  .plan-info p {font-size:12px}
  .hero-art img {width:68%;right:-8%;object-position:50% 40%}
}
@media(prefers-reduced-motion:reduce){.motion{display:none}.hero-art img{animation:none}}
</style>
