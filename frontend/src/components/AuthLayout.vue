<script setup>
import { onMounted, onBeforeUnmount, ref } from 'vue'
import TrainLogo from './TrainLogo.vue'

import portraitVideo from '../assets/track-session-portrait.mp4'
import wideVideo from '../assets/track-session-wide.mp4'
import portraitPoster from '../assets/track-session-portrait.jpg'
import widePoster from '../assets/track-session-wide.jpg'

const player = ref(null)
const compact = ref(false)
const motionAllowed = ref(false)
const failed = ref(false)
const playing = ref(false)
const userPaused = ref(false)
const motionPreference = window.matchMedia('(prefers-reduced-motion: no-preference)')
const compactLayout = window.matchMedia('(max-width: 800px)')

function syncMedia() {
  compact.value = compactLayout.matches
  motionAllowed.value = motionPreference.matches
  playing.value = false
  failed.value = false
}

onMounted(() => {
  syncMedia()
  motionPreference.addEventListener('change', syncMedia)
  compactLayout.addEventListener('change', syncMedia)
})

onBeforeUnmount(() => {
  motionPreference.removeEventListener('change', syncMedia)
  compactLayout.removeEventListener('change', syncMedia)
})

async function togglePlayback() {
  const video = player.value
  if (!video) return
  if (!video.paused) {
    userPaused.value = true
    video.pause()
    return
  }
  userPaused.value = false
  try {
    await video.play()
  } catch (error) {
    if (error.name === 'NotSupportedError') failed.value = true
  }
}

defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, required: true }
})
</script>

<template>
  <main class="auth">
    <aside class="auth-cover">
      <picture class="auth-film-poster" aria-hidden="true">
        <source media="(max-width: 800px)" :srcset="widePoster" />
        <img :src="portraitPoster" alt="" />
      </picture>
      <video v-if="motionAllowed && !failed" ref="player" :key="compact" class="auth-film"
             :src="compact ? wideVideo : portraitVideo" :poster="compact ? widePoster : portraitPoster"
             :autoplay="!userPaused" muted playsinline loop disablepictureinpicture
             aria-hidden="true" tabindex="-1" @playing="playing = true" @pause="playing = false" @error="failed = true">
      </video>
      <TrainLogo />
      <button v-if="motionAllowed && !failed" class="auth-motion-toggle" type="button"
              :aria-label="playing ? '暂停视频' : '播放视频'" :title="playing ? '暂停视频' : '播放视频'"
              @click="togglePlayback">
        <span :class="playing ? 'pause' : 'play'" aria-hidden="true"></span>
      </button>
      <div class="auth-caption">
        <span lang="en">TRAINING JOURNAL</span>
        <p>每一次训练，都算数。</p>
      </div>
    </aside>
    <section class="auth-main">
      <div class="auth-card">
        <header class="auth-head">
          <h1>{{ title }}</h1>
          <p>{{ subtitle }}</p>
        </header>
        <slot />
      </div>
    </section>
  </main>
</template>

<style>
.auth {
  min-height: 100vh;
  min-height: 100svh;
  background: var(--surface);
  display: grid;
  grid-template-columns: 51% 1fr;
}

.auth-cover {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  --logo-color: white;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: clamp(32px, 4vw, 80px);
  color: white;
  background: #132337;
}

.auth-film-poster,
.auth-film,
.auth-cover::after {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}

.auth-film-poster {
  z-index: -3;
}

.auth-film-poster img,
.auth-film {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.auth-film {
  z-index: -2;
}

.auth-cover::after {
  content: '';
  z-index: -1;
  background: linear-gradient(180deg, #071a346b, transparent 28%, transparent 55%, #071629ce);
}

.auth-motion-toggle {
  position: absolute;
  top: clamp(32px, 4vw, 80px);
  right: clamp(32px, 4vw, 80px);
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border: 1px solid #ffffff70;
  border-radius: 50%;
  background: #061c4680;
  color: white;
}

.auth-motion-toggle:hover {
  background: #061c46cc;
}

.auth-motion-toggle .pause {
  width: 10px;
  height: 12px;
  border-inline: 3px solid currentColor;
}

.auth-motion-toggle .play {
  margin-left: 2px;
  border-block: 7px solid transparent;
  border-left: 10px solid currentColor;
}

.auth-cover .train-logo {
  font-size: 30px;
}


.auth-caption span {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: .22em;
}

.auth-caption span::before {
  content: '';
  width: 38px;
  height: 2px;
  background: currentColor;
}

.auth-caption p {
  margin-top: 14px;
  font-size: clamp(32px, 3.1vw, 64px);
  font-weight: 700;
  letter-spacing: .02em;
  line-height: 1.3;
}

.auth-main {
  display: grid;
  place-items: center;
  padding: 48px 40px;
}

.auth-card {
  width: min(100%, 400px);
}

.auth-head h1 {
  font-size: 34px;
  line-height: 1.35;
  letter-spacing: -.02em;
}

.auth-head h1::after {
  content: '';
  display: inline-block;
  width: 8px;
  height: 8px;
  margin-left: 6px;
  border-radius: 50%;
  background: var(--action);
}

.auth-head p {
  margin: 10px 0 36px;
  color: var(--text-3);
  font-size: 15px;
  line-height: 1.5;
}

.auth-form {
  display: grid;
  gap: 22px;
}

.auth-form .field > label {
  font-size: 14px;
  line-height: 20px;
  font-weight: 600;
  color: var(--text-1);
}

.auth-form .input-wrap .input {
  padding-left: 44px;
  border-radius: 11px;
  font-size: 15px;
  height: 52px;
}

.auth-form .input-wrap > svg {
  left: 15px;
  color: var(--g-500);
}

.auth-form .input-wrap:focus-within > svg {
  color: var(--action);
}

.auth-form .input-wrap .input-action {
  right: 8px;
  width: 36px;
  height: 36px;
}

.auth-form input::placeholder {
  color: var(--g-500);
}

.captcha-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 38%;
  gap: 12px;
}

.captcha-box {
  display: flex;
  align-items: center;
  justify-content: space-evenly;
  gap: 6px;
  padding: 4px 8px;
  background: var(--surface-subtle);
  border: 1px solid var(--border-strong);
  border-radius: 11px;
  color: var(--text-2);
  font-size: 13px;
}

.captcha-box img {
  min-width: 0;
  max-height: 42px;
  object-fit: contain;
  border-radius: 5px;
}

.captcha-box svg {
  flex: none;
}

.captcha-box:hover {
  border-color: var(--action);
  color: var(--action);
}

.auth-form .btn {
  height: 52px;
  gap: 10px;
  margin-top: 8px;
  font-size: 16px;
  border-radius: 11px;
  box-shadow: 0 5px 14px #224ce926;
}

.auth-switch {
  margin-top: 26px;
  text-align: center;
  color: var(--text-3);
}

.auth-switch a {
  margin-left: 5px;
  color: var(--action);
  font-weight: 600;
  text-decoration: none;
}

.auth-switch a:hover {
  text-decoration: underline;
}

@media (max-width: 800px) {

  .auth-motion-toggle {
    top: 16px;
    right: 16px;
  }

  .auth {
    grid-template-columns: 100%;
    grid-template-rows: clamp(138px, 25svh, 235px) 1fr;
  }

  .auth-cover {
    padding: 24px;
  }

  .auth-cover .train-logo {
    font-size: 22px;
  }


  .auth-caption {
    display: none;
  }

  .auth-main {
    position: relative;
    margin-top: -20px;
    background: var(--surface);
    border-radius: 22px 22px 0 0;
    padding: 32px clamp(20px, 6vw, 40px) 40px;
    align-items: start;
  }

  .auth-head h1 {
    font-size: 28px;
  }

  .auth-head p {
    margin: 6px 0 24px;
    font-size: 14px;
  }

  .auth-form {
    gap: 18px;
  }

  .auth-form .input-wrap .input {
    height: 48px;
    font-size: 16px;
  }

  .captcha-row {
    gap: 8px;
  }

  .captcha-box {
    padding: 2px 5px;
    gap: 4px;
  }

  .captcha-box img {
    max-height: 38px;
  }
}
</style>
