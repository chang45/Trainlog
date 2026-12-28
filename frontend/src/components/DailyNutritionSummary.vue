<script setup>
import { computed, inject } from 'vue'
import AppIcon from './AppIcon.vue'
import { formatNutritionValue as fmt } from '../utils/nutrition'

const props = defineProps({
  date: { type: String, required: true },
  dateLabel: { type: String, default: '今日' },
  diet: Object,
  dietRecordCount: { type: Number, default: 0 },
  dietLoading: Boolean,
  dietFailed: Boolean,
  training: Object,
  trainingLoading: Boolean,
  trainingFailed: Boolean,
  proteinTarget: Number,
  goalLabel: String,
  targetLoading: Boolean,
  targetFailed: Boolean,
  energyReference: Number,
  showDietLink: Boolean
})
const openProfile = inject('openProfile', null)
const dietReady = computed(() => !props.dietLoading && !props.dietFailed && props.diet)
const trainingReady = computed(() => !props.trainingLoading && !props.trainingFailed && props.training)
const protein = computed(() => dietReady.value ? props.diet.protein : null)
const targetPercent = computed(() => props.proteinTarget && protein.value != null ? Math.round(protein.value / props.proteinTarget * 100) : null)
const percent = computed(() => Math.min(100, Math.max(0, targetPercent.value || 0)))

const trainingNote = computed(() => {
  if (props.trainingLoading) return '读取训练记录…'
  if (props.trainingFailed) return '训练数据暂无法读取'
  const t = props.training
  if (!t?.total) return '暂无训练记录'
  const notes = []
  if (t.pending) notes.push(t.pending + ' 项正在估算')
  if (t.failed) notes.push(t.failed + ' 项估算失败')
  if (t.missing) notes.push(t.missing + ' 项未记录热量')
  return notes.length ? notes.join(' · ') : t.known + ' 项训练已记录热量'
})
</script>

<template>
  <section class="nutrition-section" aria-label="营养与热量">
    <header class="nutrition-heading">
      <h2>营养与热量</h2><span>{{ dateLabel }}</span>
    </header>
    <div class="nutrition-grid">
      <article class="panel nutrition-card protein-card">
        <div class="nutrition-top">
          <div v-if="proteinTarget && !targetLoading && !targetFailed && targetPercent != null" class="protein-ring" role="progressbar" aria-label="蛋白质摄入占参考值比例" :aria-valuenow="percent" aria-valuemin="0" aria-valuemax="100" :aria-valuetext="targetPercent + '%'">
            <svg viewBox="0 0 80 80" aria-hidden="true">
              <circle cx="40" cy="40" r="34" />
              <circle cx="40" cy="40" r="34" pathLength="100" :stroke-dashoffset="100-percent" :opacity="percent ? 1 : 0" />
            </svg>
            <b>{{ targetPercent }}%</b>
          </div>
          <span v-else class="nutrition-icon"><AppIcon name="target" :size="32" /></span>
          <h3>蛋白质摄入</h3>
          <router-link v-if="showDietLink" class="card-link" :to="{name:'diet',query:{date}}" title="查看饮食记录" aria-label="查看饮食记录"><AppIcon name="arrow-right" :size="18" /></router-link>
        </div>
        <div class="nutrition-value" :aria-busy="dietLoading">{{ fmt(protein,1) }}<small>g</small></div>
        <template v-if="proteinTarget && !targetLoading && !targetFailed">
          <p class="nutrition-note">当前{{ goalLabel || '计划' }}参考 {{ fmt(proteinTarget,1) }} g</p>
        </template>
        <p v-else-if="targetLoading" class="nutrition-note">获取当前参考值…</p>
        <p v-else-if="targetFailed" class="nutrition-note">当前计划参考值暂不可用</p>
        <button v-else-if="openProfile" class="nutrition-text-button" type="button" @click="openProfile">完善个人资料，查看参考值 <AppIcon name="chevron-right" :size="14" /></button>
        <p v-if="dietFailed" class="nutrition-note">饮食数据暂无法读取</p>
      </article>
      <article class="panel nutrition-card burn-card">
        <div class="nutrition-top">
          <svg class="nutrition-icon" viewBox="0 0 88 88" fill="none" aria-hidden="true">
            <defs>
              <linearGradient id="burn-outer" x1="0" y1="0" x2=".55" y2="1">
                <stop stop-color="#ffbd45"/><stop offset=".53" stop-color="#ff7035"/><stop offset="1" stop-color="#fa412f"/>
              </linearGradient>
              <linearGradient id="burn-inner" x1=".25" y1="0" x2=".65" y2="1">
                <stop stop-color="#fff4a5"/><stop offset="1" stop-color="#ffa62e"/>
              </linearGradient>
            </defs>
            <path fill="url(#burn-outer)" d="M45 81C23 81 12 67 14 51c1-11 8-19 14-23-1 8-1 12 3 16C33 26 49 19 42 5c14 5 21 19 19 35 6-5 7-9 6-13 16 22 12 54-22 54Z"/>
            <path fill="url(#burn-inner)" d="M44 81c-16-1-20-17-11-28-1 6 1 8 3 9 1-9 9-14 10-24 6 6 7 13 7 18l5-5c9 16 1 30-14 30Z"/>
          </svg>
          <h3>训练消耗热量</h3>
          <router-link class="card-link" :to="{name:'records',query:{from:date,to:date}}" title="查看当天训练" aria-label="查看当天训练"><AppIcon name="arrow-right" :size="18" /></router-link>
        </div>
        <div class="nutrition-value" :aria-busy="trainingLoading">{{ fmt(trainingReady ? training.calories : null) }}<small>千卡</small></div>
        <div class="nutrition-note" :class="{ 'is-pending': !!training?.pending }" role="status">
          <span v-if="training?.pending && !trainingFailed" class="pending-dot"></span>{{ trainingNote }}
        </div>
      </article>
      <article class="panel nutrition-card intake-card">
        <div class="nutrition-top">
          <svg class="nutrition-icon" viewBox="0 0 88 88" fill="none" aria-hidden="true">
            <defs>
              <linearGradient id="bowl-base" x1="0" y1=".2" x2=".85" y2="1">
                <stop stop-color="#73e8b8"/><stop offset=".68" stop-color="#16b98e"/><stop offset="1" stop-color="#009e82"/>
              </linearGradient>
            </defs>
            <path fill="#20b281" d="M16 48C5 36 9 24 10 20c13-1 27 5 30 20C36 23 49 13 69 12c2 20-8 35-26 38Z"/>
            <path fill="#9de657" d="M25 47C19 35 24 21 29 16c14 5 18 19 15 30Zm23 0c0-13 16-23 32-20 0 11-6 20-16 22Z"/>
            <circle cx="58" cy="41" r="13" fill="#ff8050"/><circle cx="29" cy="45" r="12" fill="#ffd568"/>
            <path fill="#078970" d="M28 69h32v6q0 3-4 3H32q-4 0-4-3Z"/>
            <path fill="url(#bowl-base)" d="M7 43h74c-2 20-16 31-37 31S9 63 7 43Z"/>
            <path d="M8 44h72" stroke="#4fddb0" stroke-width="7" stroke-linecap="round"/>
            <path d="M19 53q3 7 12 10" stroke="#c3f7dd" stroke-width="3.6" stroke-linecap="round"/>
          </svg>
          <h3>饮食热量摄入</h3>
          <router-link v-if="showDietLink" class="card-link" :to="{name:'diet',query:{date}}" title="查看饮食记录" aria-label="查看饮食记录"><AppIcon name="arrow-right" :size="18" /></router-link>
        </div>
        <div class="nutrition-value" :aria-busy="dietLoading">{{ fmt(dietReady ? diet.calories : null) }}<small>千卡</small></div>
        <p class="nutrition-note">{{ dietFailed ? '饮食数据暂无法读取' : dietLoading ? '读取饮食记录…' : dietRecordCount ? '已记录 ' + dietRecordCount + ' 项饮食' : '暂无饮食记录' }}</p>
      </article>
    </div>
    <div class="nutrition-baseline">
      <button v-if="openProfile" type="button" class="nutrition-text-button" @click="openProfile"
              title="参考值包含日常活动，不与训练消耗相加">
        {{ energyReference ? '每日总消耗参考 ' + fmt(energyReference) + ' 千卡' : '设置资料' }}
        <AppIcon name="chevron-right" :size="14" />
      </button>
    </div>
  </section>
</template>

<style scoped>
.nutrition-section {margin:0 0 26px;container-type:inline-size;position:relative}
.nutrition-heading {display:flex;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:14px;padding-right:190px}
.nutrition-heading h2 {font-size:18px;line-height:26px;margin:0}
.nutrition-heading span,.nutrition-note {margin:0;color:var(--text-3);font-size:13px;line-height:1.55}
.nutrition-baseline{position:absolute;right:0;top:1px}
.nutrition-text-button{display:inline-flex;align-items:center;gap:3px;padding:0;min-height:24px;border:0;background:none;color:var(--text-2);font-size:12px;position:relative;z-index:2}
.nutrition-text-button:hover{color:var(--action)}
.nutrition-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:18px}
.nutrition-card {
  --accent:var(--action); --tint:#ebf2ff;
  position:relative; isolation:isolate; display:flex;flex-direction:column;gap:6px;
  padding:19px clamp(16px,2cqw,28px);overflow:hidden;border-radius:18px;
  background:linear-gradient(112deg,white 40%,color-mix(in srgb,var(--tint) 55%,white));
  transition:box-shadow .2s ease,border-color .2s ease,transform .2s ease;
}
.burn-card{--accent:#e95922;--tint:#ffefe7}
.intake-card{--accent:#019e7a;--tint:#e3faf1}
.nutrition-top{display:flex;align-items:center;gap:6px}
.nutrition-top h3{font-size:15px;font-weight:600;margin:0;line-height:24px}
.card-link{display:grid;place-items:center;width:22px;height:22px;color:var(--text-3)}
.card-link svg{transform:rotate(-45deg);width:16px}
.card-link::after{content:"";position:absolute;inset:0;border-radius:18px;z-index:1}
.nutrition-card:has(.card-link:focus-visible){outline:3px solid var(--focus);outline-offset:2px}
.nutrition-value{font-size:clamp(32px,3.7cqw,46px);font-weight:750;line-height:1.22;letter-spacing:-.045em;overflow-wrap:anywhere;max-width:74%}
.nutrition-value small{font-size:14px;font-weight:500;color:var(--text-2);letter-spacing:0;margin-left:6px}
.nutrition-note{font-size:12px}
.nutrition-icon,.protein-ring {
  position:absolute;display:grid;place-items:center;right:6%;top:47%;transform:translateY(-50%);
  width:clamp(62px,7.3cqw,96px);aspect-ratio:1;color:var(--accent);z-index:-1;transition:transform .28s ease;
}
.nutrition-icon {filter:drop-shadow(0 6px 6px color-mix(in srgb,var(--accent) 18%,transparent))}
.protein-ring svg{width:100%;transform:rotate(-90deg);fill:none;stroke:#dce7ff;stroke-width:8}
.protein-ring circle+circle{stroke:var(--action);stroke-linecap:round;stroke-dasharray:100;transition:stroke-dashoffset .45s ease}
.protein-ring b{position:absolute;font-size:clamp(13px,1.55cqw,20px);font-variant-numeric:tabular-nums;letter-spacing:-.04em}
.is-pending{color:var(--accent)}
.pending-dot{display:inline-block;width:7px;height:7px;margin-right:6px;border-radius:50%;background:var(--accent);animation:calorie-pulse 1.6s infinite}
@keyframes calorie-pulse{50%{opacity:.35}}
@media(hover:hover){
  .nutrition-card:has(.card-link:hover){transform:translateY(-2px);box-shadow:var(--shadow-card-hover);border-color:color-mix(in srgb,var(--accent) 32%,var(--border))}
  .nutrition-card:hover :is(.nutrition-icon,.protein-ring){transform:translateY(-50%) scale(1.06)}
  .nutrition-card:hover .card-link{color:var(--accent)}
}
@container(max-width:790px){
  .nutrition-grid{gap:12px}
  .nutrition-icon,.protein-ring{width:53px;right:5%}
  .nutrition-card{padding:16px 14px}
  .nutrition-top h3{font-size:14px}
  .nutrition-value{font-size:29px}
}
@container(max-width:680px){
  .nutrition-grid{grid-template-columns:repeat(2,minmax(0,1fr))}
  .protein-card{grid-column:1/-1}
  .protein-ring{width:78px}
  .protein-ring b{font-size:17px}
  .nutrition-value{font-size:30px}
  .nutrition-card{gap:4px}
  .nutrition-note{font-size:12px}
}
@container(max-width:475px){
  .nutrition-heading{padding:0;gap:2px 8px}
  .nutrition-heading span{display:none}
  .nutrition-card:not(.protein-card) .nutrition-icon{width:34px;top:24px;right:9px}
  .nutrition-card:not(.protein-card) .card-link svg{display:none}
  .nutrition-card:not(.protein-card) .nutrition-value{font-size:27px;max-width:none}
  .nutrition-top h3{font-size:13px;flex:none}
  .nutrition-top{gap:1px}
  .nutrition-value small{font-size:12px}
}
@container(max-width:335px){
  .nutrition-baseline{position:static;margin-top:5px}
  .nutrition-card:not(.protein-card) .nutrition-icon{display:none}
  .nutrition-card:not(.protein-card) .nutrition-value{font-size:24px}
}
</style>
