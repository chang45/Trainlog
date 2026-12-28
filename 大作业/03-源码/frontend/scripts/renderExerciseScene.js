import * as THREE from 'three'
import { ANIMATIONS, samplePose } from '../src/three/exercises'
import { createMannequin, poseRig } from '../src/three/mannequin'
import { createProps } from '../src/three/props'

const WIDTH = 720
const HEIGHT = 404
const FPS = 24
const BACKGROUND = 0x171a20
const STRENGTH_REPS = 2

const canvas = document.createElement('canvas')
const renderer = new THREE.WebGLRenderer({ canvas, antialias: true, preserveDrawingBuffer: true })
renderer.setSize(WIDTH, HEIGHT)
renderer.toneMapping = THREE.ACESFilmicToneMapping
renderer.shadowMap.enabled = true
renderer.shadowMap.type = THREE.PCFSoftShadowMap

const scene = new THREE.Scene()
scene.background = new THREE.Color(BACKGROUND)
scene.fog = new THREE.Fog(BACKGROUND, 4.5, 10)
const camera = new THREE.PerspectiveCamera(37, WIDTH / HEIGHT, 0.05, 25)

scene.add(new THREE.HemisphereLight(0xf3f6ff, 0x77798a, 1.5))
const addLight = (color, intensity, x, y, z) => {
  const light = new THREE.DirectionalLight(color, intensity)
  light.position.set(x, y, z)
  scene.add(light)
  return light
}
const key = addLight(0xfff4e6, 2.8, -2.5, 5, 3.6)
key.castShadow = true
key.shadow.mapSize.set(512, 512)
key.shadow.camera.left = -2.6
key.shadow.camera.right = 2.6
key.shadow.camera.top = 2.6
key.shadow.camera.bottom = -2.6
key.shadow.normalBias = 0.025
addLight(0xb7cfff, 2.4, 2.4, 3, -3.2)
addLight(0xffffff, 0.8, 3, 2, 3)

const floor = new THREE.Mesh(
  new THREE.PlaneGeometry(40, 40),
  new THREE.MeshStandardMaterial({ color: 0x242832, roughness: 0.94 })
)
floor.rotation.x = -Math.PI / 2
floor.receiveShadow = true
scene.add(floor)

const platform = new THREE.Mesh(
  new THREE.RingGeometry(1.73, 1.737, 96),
  new THREE.MeshBasicMaterial({ color: 0x596071, transparent: true, opacity: 0.64 })
)
platform.rotation.x = -Math.PI / 2
platform.position.y = 0.003
scene.add(platform)

function disposeModel(model) {
  model.traverse((object) => {
    if (!object.isMesh && !object.isLine) return
    if (!object.geometry.userData.keep) object.geometry.dispose()
    if (!object.material.userData.keep) object.material.dispose()
  })
  model.removeFromParent()
}

function frame(model, animation, position) {
  const elapsed = Math.max(0, position)
  const progress = (elapsed % animation.duration) / animation.duration
  poseRig(model.rig, samplePose(animation, progress), animation, progress)
  model.props.update(elapsed, animation.duration)
  renderer.render(scene, camera)
}

async function send(path, method, body) {
  const response = await fetch(`/__render/${path}`, { method, body })
  if (!response.ok) throw new Error(await response.text())
}

function jpeg() {
  return new Promise((resolve, reject) => {
    canvas.toBlob((blob) => blob ? resolve(blob) : reject(new Error('空白动画帧')), 'image/jpeg', 0.89)
  })
}

async function renderVideo(id) {
  const animation = ANIMATIONS[id]
  const rig = createMannequin()
  const props = createProps(animation.props, {
    L: rig.handL, R: rig.handR, FL: rig.footL, FR: rig.footR, chest: rig.chest
  })
  const model = new THREE.Group()
  model.add(rig.root, props.group)
  model.traverse((object) => {
    if (object.isMesh) object.castShadow = true
  })
  scene.add(model)

  const { yaw, pitch, radius, target } = animation.camera
  camera.position.set(
    target[0] + Math.sin(yaw) * Math.cos(pitch) * radius,
    target[1] + Math.sin(pitch) * radius,
    target[2] + Math.cos(yaw) * Math.cos(pitch) * radius
  )
  camera.lookAt(...target)

  for (const muscle of rig.muscleMeshes) {
    const tags = muscle.userData.muscleTags
    if (tags.some((tag) => animation.muscles.primary.includes(tag))) {
      muscle.material.color.setHex(0xe78343)
      muscle.material.emissive.setHex(0xff4d15)
      muscle.material.emissiveIntensity = 0.26
    }
  }

  const reps = ['jog', 'jumpRope'].includes(id) ? Math.ceil(6 / animation.duration) : STRENGTH_REPS
  const totalFrames = Math.ceil(FPS * (0.35 + animation.duration * reps + 0.45))
  frame({ rig, props }, animation, animation.duration * (id === 'squat' ? 0.5 : 0.28))
  await send(`${id}/poster`, 'PUT', await jpeg())

  const batch = []
  for (let index = 0; index < totalFrames; index += 1) {
    const position = Math.min(index / FPS - 0.35, animation.duration * reps)
    frame({ rig, props }, animation, position)
    batch.push(await jpeg())
    if (batch.length === 16 || index === totalFrames - 1) {
      await send(`${id}/frames`, 'POST', new Blob(batch))
      batch.length = 0
    }
  }
  await send(`${id}/finish`, 'POST')
  disposeModel(model)
}

try {
  const ids = new URLSearchParams(location.search).getAll('id')
  for (const id of ids.length ? ids : Object.keys(ANIMATIONS)) {
    await renderVideo(id)
  }
  await send('done', 'POST')
} catch (error) {
  await send('error', 'POST', error.stack || String(error))
}
