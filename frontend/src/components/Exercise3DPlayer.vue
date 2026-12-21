<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as THREE from 'three'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { EffectComposer } from 'three/addons/postprocessing/EffectComposer.js'
import { RenderPass } from 'three/addons/postprocessing/RenderPass.js'
import { UnrealBloomPass } from 'three/addons/postprocessing/UnrealBloomPass.js'
import { OutputPass } from 'three/addons/postprocessing/OutputPass.js'
import { createMannequin, poseRig } from '../three/mannequin'
import { createProps } from '../three/props'
import { phaseLabel, resolveAnimation, samplePose } from '../three/exercises'

const props = defineProps({
  name: { type: String, default: '' },
  muscleGroup: { type: String, default: 'CHEST' },
  category: { type: String, default: 'STRENGTH' }
})

const stageEl = ref(null)
const canvasEl = ref(null)
const ready = ref(false)
const failed = ref(false)
const playing = ref(true)
const speed = ref(1)
const autoRotate = ref(true)
const showHint = ref(true)
const phase = ref('')
const rep = ref(1)
const progress = ref(0)

const MUSCLE_LABEL = {
  chest: '胸大肌',
  back: '背阔肌',
  leg: '腿部肌群',
  shoulder: '三角肌',
  arm: '手臂肌群',
  core: '核心肌群',
  cardio: '心肺'
}

const animation = computed(() =>
  resolveAnimation(props.name, props.category === 'CARDIO' ? 'CARDIO' : props.muscleGroup)
)

const muscleChips = computed(() => {
  const { primary = [], secondary = [] } = animation.value.muscles
  const list = primary.map((key) => ({ key, primary: true }))
  secondary.forEach((key) => {
    if (!primary.includes(key)) list.push({ key, primary: false })
  })
  return list.map((item) => ({ ...item, label: MUSCLE_LABEL[item.key] || item.key }))
})

const highlight = {
  primary: new THREE.Color(0xff3a14),
  secondary: new THREE.Color(0xff8a3d)
}

let renderer = null
let scene = null
let camera = null
let composer = null
let clock = null
let pmrem = null
let envTexture = null
let rig = null
let propState = null
let model = null
let currentAnim = null
let rafId = 0
let elapsed = 0
let lastCycle = 0
let resizeObserver = null
let cameraConfig = null
let userYaw = 0
let userPitch = 0
let zoom = 1
let autoYaw = 0
let dragging = false
let lastPointer = { x: 0, y: 0 }
let hintTimer = 0

function disposeTree(object) {
  if (!object) return
  object.traverse((child) => {
    if (child.geometry && !child.geometry.userData?.keep) child.geometry.dispose()
    if (child.material) {
      const mats = Array.isArray(child.material) ? child.material : [child.material]
      mats.forEach((m) => {
        if (m.userData?.keep) return
        if (m.map && m.map.dispose) m.map.dispose()
        m.dispose()
      })
    }
  })
}

function buildModel(anim) {
  if (!scene) return
  if (model) {
    scene.remove(model)
    disposeTree(model)
    model = null
  }
  currentAnim = anim
  model = new THREE.Group()

  rig = createMannequin()
  model.add(rig.root)

  propState = createProps(anim.props, {
    L: rig.handL,
    R: rig.handR,
    FL: rig.footL,
    FR: rig.footR,
    chest: rig.chest
  })
  model.add(propState.group)

  rig.muscleMeshes.forEach((mesh) => {
    mesh.userData.glow = 0
  })

  scene.add(model)

  cameraConfig = anim.camera
  userYaw = 0
  userPitch = 0
  zoom = 1
  autoYaw = 0
  elapsed = 0
  lastCycle = 0
  rep.value = 1
  progress.value = 0
  phase.value = phaseLabel(anim, 0)
  poseRig(rig, samplePose(anim, 0), anim)
  rig.root.updateMatrixWorld(true)
  propState.update(0)
}

function makeFloor() {
  const size = 512
  const canvas = document.createElement('canvas')
  canvas.width = size
  canvas.height = size
  const ctx = canvas.getContext('2d')
  const grad = ctx.createRadialGradient(size / 2, size / 2, 20, size / 2, size / 2, size / 2)
  grad.addColorStop(0, '#2b2d33')
  grad.addColorStop(0.45, '#1b1c21')
  grad.addColorStop(1, '#0a0a0c')
  ctx.fillStyle = grad
  ctx.fillRect(0, 0, size, size)
  const texture = new THREE.CanvasTexture(canvas)
  texture.colorSpace = THREE.SRGBColorSpace

  const floor = new THREE.Mesh(
    new THREE.CircleGeometry(5, 72),
    new THREE.MeshStandardMaterial({ map: texture, roughness: 0.92, metalness: 0.08 })
  )
  floor.rotation.x = -Math.PI / 2
  floor.receiveShadow = true
  scene.add(floor)

  // 脚下光圈，强调演示台
  const ring = new THREE.Mesh(
    new THREE.RingGeometry(1.02, 1.06, 96),
    new THREE.MeshBasicMaterial({ color: 0xff5a2d, transparent: true, opacity: 0.32, side: THREE.DoubleSide })
  )
  ring.rotation.x = -Math.PI / 2
  ring.position.y = 0.002
  scene.add(ring)
}

function initScene() {
  const canvas = canvasEl.value
  if (!canvas) return

  renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: false, powerPreference: 'high-performance' })
  renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2))
  renderer.toneMapping = THREE.ACESFilmicToneMapping
  renderer.toneMappingExposure = 1.0
  renderer.shadowMap.enabled = true
  renderer.shadowMap.type = THREE.PCFSoftShadowMap

  scene = new THREE.Scene()
  scene.background = new THREE.Color(0x08090b)
  scene.fog = new THREE.Fog(0x08090b, 6.5, 12)

  camera = new THREE.PerspectiveCamera(34, 16 / 9, 0.05, 30)

  pmrem = new THREE.PMREMGenerator(renderer)
  envTexture = pmrem.fromScene(new RoomEnvironment(), 0.04).texture
  scene.environment = envTexture
  scene.environmentIntensity = 0.12

  const hemi = new THREE.HemisphereLight(0xcdd8ff, 0x120e0a, 0.35)
  scene.add(hemi)

  const key = new THREE.DirectionalLight(0xfff4e6, 1.45)
  key.position.set(-2.4, 4.4, 3.2)
  key.castShadow = true
  key.shadow.mapSize.set(2048, 2048)
  key.shadow.camera.near = 0.5
  key.shadow.camera.far = 12
  key.shadow.camera.left = -3
  key.shadow.camera.right = 3
  key.shadow.camera.top = 4
  key.shadow.camera.bottom = -1
  key.shadow.radius = 5
  key.shadow.bias = -0.0006
  scene.add(key)

  const rim = new THREE.DirectionalLight(0x4d86ff, 2.2)
  rim.position.set(2.6, 2.8, -3.4)
  scene.add(rim)

  const fill = new THREE.DirectionalLight(0xff9d6a, 0.45)
  fill.position.set(3.4, 1.2, 2.4)
  scene.add(fill)

  const top = new THREE.DirectionalLight(0xffffff, 0.5)
  top.position.set(0.4, 6, 0.6)
  scene.add(top)

  makeFloor()

  composer = new EffectComposer(renderer)
  composer.addPass(new RenderPass(scene, camera))
  const bloom = new UnrealBloomPass(new THREE.Vector2(1, 1), 0.7, 0.5, 1.15)
  composer.addPass(bloom)
  composer.addPass(new OutputPass())

  clock = new THREE.Clock()
  resize()

  canvas.addEventListener('pointerdown', onPointerDown)
  canvas.addEventListener('pointermove', onPointerMove)
  canvas.addEventListener('pointerup', onPointerUp)
  canvas.addEventListener('pointercancel', onPointerUp)
  canvas.addEventListener('wheel', onWheel, { passive: false })

  buildModel(animation.value)
  ready.value = true
  rafId = requestAnimationFrame(tick)
}

function resize() {
  if (!renderer || !stageEl.value) return
  const rect = stageEl.value.getBoundingClientRect()
  const w = Math.max(rect.width, 1)
  const h = Math.max(rect.height, 1)
  renderer.setSize(w, h, false)
  if (composer) composer.setSize(w, h)
  camera.aspect = w / h
  camera.updateProjectionMatrix()
}

function onPointerDown(event) {
  dragging = true
  lastPointer = { x: event.clientX, y: event.clientY }
  canvasEl.value.setPointerCapture?.(event.pointerId)
  showHint.value = false
}

function onPointerMove(event) {
  if (!dragging) return
  const dx = event.clientX - lastPointer.x
  const dy = event.clientY - lastPointer.y
  lastPointer = { x: event.clientX, y: event.clientY }
  userYaw -= dx * 0.006
  userPitch = Math.min(Math.max(userPitch + dy * 0.004, -0.3), 0.75)
}

function onPointerUp() {
  dragging = false
}

function onWheel(event) {
  event.preventDefault()
  zoom = Math.min(Math.max(zoom * (1 + event.deltaY * 0.0012), 0.62), 1.9)
}

const targetVec = new THREE.Vector3()

function updateCamera(dt) {
  if (!cameraConfig) return
  if (autoRotate.value && !dragging) autoYaw += dt * 0.22
  const yaw = cameraConfig.yaw + userYaw + autoYaw
  const pitch = cameraConfig.pitch + userPitch
  const narrow = camera.aspect < 1.25 ? 1.32 : 1
  const radius = cameraConfig.radius * zoom * narrow
  targetVec.set(...cameraConfig.target)
  camera.position.set(
    targetVec.x + Math.sin(yaw) * Math.cos(pitch) * radius,
    targetVec.y + Math.sin(pitch) * radius,
    targetVec.z + Math.cos(yaw) * Math.cos(pitch) * radius
  )
  camera.lookAt(targetVec)
}

function updateHighlights(t) {
  if (!rig) return
  const { primary, secondary } = currentAnim.muscles
  const pulse = 0.72 + 0.28 * Math.sin(t * Math.PI * 2 - Math.PI / 2)
  rig.muscleMeshes.forEach((mesh) => {
    const tags = mesh.userData.muscleTags || []
    const isPrimary = tags.some((tag) => primary.includes(tag))
    const isSecondary = tags.some((tag) => secondary.includes(tag))
    const target = isPrimary ? 1.15 * pulse : isSecondary ? 0.3 * pulse : 0
    const current = mesh.userData.glow || 0
    const next = current + (target - current) * 0.18
    mesh.userData.glow = next
    const mat = mesh.material
    if (next > 0.01) {
      mat.emissive.copy(isPrimary ? highlight.primary : highlight.secondary)
      mat.emissiveIntensity = next
    } else {
      mat.emissiveIntensity = 0
    }
  })
}

function tick() {
  rafId = requestAnimationFrame(tick)
  if (!renderer || !camera) return
  const dt = Math.min(clock.getDelta(), 0.06)

  if (playing.value) elapsed += dt * speed.value
  const duration = currentAnim.duration
  const t = (elapsed % duration) / duration

  const cycle = Math.floor(elapsed / duration)
  if (cycle !== lastCycle) {
    lastCycle = cycle
    rep.value = cycle + 1
  }

  poseRig(rig, samplePose(currentAnim, t), currentAnim, t)
  propState.update(elapsed, duration)

  updateHighlights(t)
  updateCamera(dt)
  composer.render()

  const pct = Math.round(t * 100)
  if (Math.abs(pct - progress.value) >= 1) progress.value = pct
  const label = phaseLabel(currentAnim, t)
  if (label !== phase.value) phase.value = label
}

function togglePlay() {
  playing.value = !playing.value
}

function restart() {
  elapsed = 0
  lastCycle = 0
  rep.value = 1
  progress.value = 0
  playing.value = true
}

function cycleSpeed() {
  const options = [1, 0.5, 1.5]
  const index = options.indexOf(speed.value)
  speed.value = options[(index + 1) % options.length]
}

function toggleFullscreen() {
  const el = stageEl.value?.parentElement
  if (!el) return
  if (document.fullscreenElement) document.exitFullscreen?.()
  else el.requestFullscreen?.()
}

watch(
  () => [props.name, props.muscleGroup, props.category],
  () => {
    if (scene) buildModel(animation.value)
  }
)

onMounted(() => {
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  if (reduce) autoRotate.value = false
  try {
    initScene()
  } catch (error) {
    failed.value = true
    console.warn('3D 演示初始化失败', error)
  }
  resizeObserver = new ResizeObserver(() => resize())
  if (stageEl.value) resizeObserver.observe(stageEl.value)
  hintTimer = window.setTimeout(() => {
    showHint.value = false
  }, 5200)
})

onBeforeUnmount(() => {
  cancelAnimationFrame(rafId)
  window.clearTimeout(hintTimer)
  resizeObserver?.disconnect()
  if (canvasEl.value) {
    canvasEl.value.removeEventListener('pointerdown', onPointerDown)
    canvasEl.value.removeEventListener('pointermove', onPointerMove)
    canvasEl.value.removeEventListener('pointerup', onPointerUp)
    canvasEl.value.removeEventListener('pointercancel', onPointerUp)
    canvasEl.value.removeEventListener('wheel', onWheel)
  }
  if (scene) disposeTree(scene)
  envTexture?.dispose()
  pmrem?.dispose()
  composer?.dispose?.()
  renderer?.dispose()
})
</script>

<template>
  <div class="player3d" :class="{ 'is-failed': failed }">
    <div ref="stageEl" class="stage">
      <canvas ref="canvasEl"></canvas>

      <div v-if="failed" class="fallback">
        <b>3D 演示加载失败</b>
        <span>当前浏览器未启用 WebGL，可切换到真人视频观看</span>
      </div>

      <div class="hud hud-top">
        <span class="badge"><i></i>3D 动作演示</span>
        <div class="muscle-chips">
          <span
            v-for="item in muscleChips"
            :key="item.key + item.primary"
            class="muscle-chip"
            :class="{ primary: item.primary }"
          >
            {{ item.label }}
          </span>
        </div>
      </div>

      <div class="hud hud-bottom">
        <button type="button" class="icon-btn" :aria-label="playing ? '暂停' : '播放'" @click="togglePlay">
          <svg v-if="playing" viewBox="0 0 24 24" aria-hidden="true">
            <rect x="6" y="4" width="4" height="16" rx="1.2" />
            <rect x="14" y="4" width="4" height="16" rx="1.2" />
          </svg>
          <svg v-else viewBox="0 0 24 24" aria-hidden="true">
            <path d="M8 4.8v14.4a1 1 0 0 0 1.53.85l11-7.2a1 1 0 0 0 0-1.7l-11-7.2A1 1 0 0 0 8 4.8z" />
          </svg>
        </button>
        <button type="button" class="icon-btn" aria-label="重新播放" @click="restart">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 4a8 8 0 1 1-7.45 5.1l1.86.74A6 6 0 1 0 12 6v2.5L8 5l4-3.5V4z" />
          </svg>
        </button>

        <div class="status">
          <span class="phase">{{ phase }}</span>
          <span class="rep">第 {{ rep }} 次</span>
        </div>

        <div class="progress"><i :style="{ width: progress + '%' }"></i></div>

        <button type="button" class="text-btn" @click="cycleSpeed">{{ speed }}×</button>
        <button
          type="button"
          class="icon-btn"
          :class="{ on: autoRotate }"
          aria-label="自动旋转"
          @click="autoRotate = !autoRotate"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 5a7 7 0 0 1 6.32 4H16v2h6V5h-2v2.2A9 9 0 1 0 12 21v-2a7 7 0 1 1 0-14z" />
          </svg>
        </button>
        <button type="button" class="icon-btn" aria-label="全屏" @click="toggleFullscreen">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 4h6v2H6v4H4V4zm10 0h6v6h-2V6h-4V4zM4 14h2v4h4v2H4v-6zm16 0v6h-6v-2h4v-4h2z" />
          </svg>
        </button>
      </div>

      <transition name="fade">
        <p v-if="showHint && !failed" class="hint">拖动旋转视角 · 滚轮缩放</p>
      </transition>
    </div>
  </div>
</template>

<style scoped>
.player3d {
  width: 100%;
}

.stage {
  position: relative;
  width: 100%;
  aspect-ratio: 16 / 9;
  min-height: 300px;
  border-radius: 16px;
  overflow: hidden;
  background: radial-gradient(70% 80% at 50% 30%, #23262c 0%, #101114 60%, #070708 100%);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.06);
}

.stage canvas {
  display: block;
  width: 100%;
  height: 100%;
  touch-action: none;
  cursor: grab;
}

.stage canvas:active {
  cursor: grabbing;
}

.stage::after {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: radial-gradient(58% 58% at 50% 46%, transparent 35%, rgba(0, 0, 0, 0.42) 100%);
}

.hud {
  position: absolute;
  z-index: 2;
  pointer-events: none;
  display: flex;
  align-items: center;
}

.hud-top {
  inset: 14px 14px auto 14px;
  justify-content: space-between;
  gap: 10px;
}

.badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 10px;
  border-radius: 999px;
  background: rgba(15, 16, 19, 0.6);
  border: 1px solid rgba(255, 255, 255, 0.12);
  color: #f5f1ea;
  font-size: 11.5px;
  letter-spacing: 0.04em;
  backdrop-filter: blur(6px);
}

.badge i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #ff5a2d;
  box-shadow: 0 0 8px #ff5a2d;
}

.muscle-chips {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.muscle-chip {
  padding: 4px 9px;
  border-radius: 999px;
  font-size: 11px;
  color: rgba(255, 255, 255, 0.66);
  background: rgba(255, 255, 255, 0.07);
  border: 1px solid rgba(255, 255, 255, 0.08);
  backdrop-filter: blur(6px);
}

.muscle-chip.primary {
  color: #ffb59c;
  border-color: rgba(255, 106, 61, 0.45);
  background: rgba(255, 90, 45, 0.16);
}

.hud-bottom {
  inset: auto 12px 12px 12px;
  gap: 8px;
  padding: 7px 9px;
  border-radius: 13px;
  background: rgba(12, 13, 16, 0.62);
  border: 1px solid rgba(255, 255, 255, 0.08);
  backdrop-filter: blur(10px);
}

.icon-btn,
.text-btn {
  pointer-events: auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 28px;
  min-width: 28px;
  padding: 0 4px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: rgba(255, 255, 255, 0.78);
  cursor: pointer;
  transition: background 0.15s ease-out, color 0.15s ease-out;
}

.icon-btn:hover,
.text-btn:hover {
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}

.icon-btn.on {
  color: #ff8a63;
  background: rgba(255, 90, 45, 0.16);
}

.icon-btn svg {
  width: 15px;
  height: 15px;
  fill: currentColor;
}

.text-btn {
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
  min-width: 36px;
}

.status {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
  min-width: 62px;
}

.phase {
  font-size: 11.5px;
  color: #fff;
  font-weight: 600;
  white-space: nowrap;
}

.rep {
  font-size: 10px;
  color: rgba(255, 255, 255, 0.45);
}

.progress {
  flex: 1;
  height: 3px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  overflow: hidden;
}

.progress i {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #ffb26b, #ff5a2d);
  transition: width 0.1s linear;
}

.hint {
  position: absolute;
  left: 50%;
  bottom: 62px;
  transform: translateX(-50%);
  margin: 0;
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 11px;
  color: rgba(255, 255, 255, 0.55);
  background: rgba(0, 0, 0, 0.35);
  pointer-events: none;
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.4s ease-out;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}

.fallback {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: rgba(255, 255, 255, 0.75);
  font-size: 12.5px;
  text-align: center;
  padding: 20px;
}

.fallback b {
  font-size: 14px;
  color: #fff;
}

@media (max-width: 640px) {
  .stage {
    aspect-ratio: 4 / 3;
    min-height: 240px;
  }

  .muscle-chips {
    max-width: 66%;
  }

  .muscle-chip:not(.primary) {
    display: none;
  }

  .hud-bottom {
    gap: 4px;
  }

  .status {
    min-width: 48px;
  }
}
</style>
