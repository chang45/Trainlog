import * as THREE from 'three'
import { GLTFLoader } from 'three/examples/jsm/loaders/GLTFLoader.js'
import { TARGET_BY_ID } from '../utils/trainingTargets.js'
import { createAtlasCanvas } from './atlasCanvas.js'

const focusHeight = { CHEST: 130, BACK: 123, CORE: 111, LEG: 49, ARM: 112, SHOULDER: 134, HIPS: 87 }
const palette = {
  skin: 0xefbe9d, hair: 0x392f30,
  shorts: 0x40597b, band: 0x18253b, hem: 0x788fae
}
const selected = new THREE.Color(0xff5836)
const hovered = new THREE.Color(0xffad7e)
const { clamp, damp } = THREE.MathUtils

export function regionOf(mesh) {
  const [layer, group, detail] = mesh.name.split('_')
  const area = TARGET_BY_ID[detail]
  return focusHeight[group] ? { layer, group, detail: area?.id || '', label: area?.name } : null
}

export function cameraFrame(aspect, zoom, group, offset = 0, detail = '') {
  const armSpan = group === 'ARM' || group === 'SHOULDER'
  const height = Math.max(185 / zoom, 84 / aspect / zoom, detail && armSpan ? 70 / aspect : 0)
  const target = TARGET_BY_ID[detail]?.height ?? focusHeight[group] ?? 86
  const limit = Math.max(0, 92.5 - height / 2)
  return { height, center: 86 + clamp((zoom > 1 ? target - 86 : 0) + offset, -limit, limit) }
}

// A few gaps in the superficial muscles show the underlay. Resolve a tap on
// those patches in the model's coordinates, independent of camera rotation.
export function hitRegion(hit, body) {
  const region = hit?.object.userData.region
  if (!region || region.detail) return region || null
  const { x, y, z } = body.worldToLocal(hit.point.clone())
  const side = Math.abs(x)
  const keys = {
    ARM: y < 111 ? 'forearm' : z < -4 ? 'triceps' : 'biceps',
    SHOULDER: z < -7 ? 'rear' : z > -2 ? 'anterior' : 'lateral',
    LEG: y < 43 ? 'calf' : side < 5 ? 'inner' : z < -3 ? 'ham' : 'quad',
    CHEST: y > 132.45 + .09 * side ? 'upper' : y < 124.4 + .17 * side ? 'lower' : 'middle',
    BACK: y < 112 ? 'lumbar' : y < 126 ? 'lats' : side > 10 ? 'scapula' : 'traps',
    CORE: side < 6.5 ? 'abs' : 'side',
    HIPS: side > 12 && y > 82 ? 'medius' : 'maximus'
  }
  const detail = keys[region.group]
  return { ...region, detail, label: TARGET_BY_ID[detail].name }
}

export function matchesRegion(region, group, detail) {
  return region.group === group && (detail ? region.detail === detail : Boolean(region.detail))
}

export function disposeAtlas(root) {
  root.traverse(node => {
    if (!node.isMesh) return
    node.geometry.dispose()
    node.material.dispose()
  })
}

export async function parseAtlas(buffer) {
  const { scene } = await new GLTFLoader().parseAsync(buffer, '')
  scene.traverse(node => {
    if (!node.isMesh) return
    const region = regionOf(node)
    // Adjacent picking regions share sculpted normals and baked ambient shading.
    // Recalculating normals per mesh would leave seams across the chest and arms.
    if (!node.geometry.attributes.normal) node.geometry.computeVertexNormals()
    node.geometry.computeBoundingBox()
    node.material.dispose()
    const layer = node.name.split('_')[0]
    node.material = new THREE.MeshStandardMaterial({
      color: palette[layer] ?? palette.skin,
      vertexColors: Boolean(node.geometry.attributes.color),
      roughness: palette[layer] ? .87 : .66
    })
    node.userData.base = node.material.color.clone()
    node.userData.region = region
  })
  scene.updateMatrixWorld()
  return scene
}

export function createAtlas(canvas, body, { motion, onFace }) {
  const options = { alpha: true, antialias: true, powerPreference: 'low-power' }
  const context = canvas.getContext('webgl2', options)
  const renderer = context
    ? new THREE.WebGLRenderer({ canvas, context, ...options })
    : createAtlasCanvas(canvas, body)
  if (context) renderer.setPixelRatio(Math.min(2, window.devicePixelRatio || 1))
  const scene = new THREE.Scene()
  const camera = new THREE.OrthographicCamera(-1, 1, 1, -1, 1, 700)
  camera.position.set(0, 86, 330)
  scene.add(body, new THREE.HemisphereLight(0xfff7ef, 0xacbed7, 1.03))
  const light = (x, y, z, color, strength) => {
    const source = new THREE.DirectionalLight(color, strength)
    source.position.set(x, y, z)
    scene.add(source)
  }
  light(-4, 6, 5, 0xfff7ef, 2.32)
  light(4, 2, -4, 0xb5d6ff, 3.08)
  light(3, -.5, 4, 0xe5eeff, .61)

  const ray = new THREE.Raycaster()
  const pointer = new THREE.Vector2()
  let aspect = 1, angle = 0, group = '', detail = '', hover = '', hoverDetail = '', zoom = 1, offset = 0
  let center = 86, height = 185, frame = 0, previous = 0
  const invalidate = () => { if (!frame) frame = requestAnimationFrame(draw) }
  function draw(now) {
    frame = 0
    const dt = previous ? clamp((now - previous) / 1000, .001, .05) : .016
    previous = now
    const target = cameraFrame(aspect, zoom, group, offset, detail)
    let moving = false
    function step(a, b) {
      if (motion.matches || Math.abs(a - b) < .001) return b
      moving = true
      return damp(a, b, 14, dt)
    }
    body.rotation.y = step(body.rotation.y, angle)
    height = step(height, target.height)
    center = step(center, target.center)
    camera.position.y = center
    camera.top = height / 2
    camera.bottom = -camera.top
    camera.right = aspect * camera.top
    camera.left = -camera.right
    camera.updateProjectionMatrix()
    onFace(Math.cos(body.rotation.y) < 0)
    body.traverse(node => {
      const { region, base } = node.userData
      if (!region?.detail) return
      const active = matchesRegion(region, group, detail)
      const preview = matchesRegion(region, hover, hoverDetail)
      const targetColor = preview && (!active || (!detail && hoverDetail)) ? hovered : active ? selected : base
      const color = node.material.color
      color.setRGB(step(color.r, targetColor.r), step(color.g, targetColor.g), step(color.b, targetColor.b))
    })
    renderer.render(scene, camera)
    if (moving) invalidate()
    else previous = 0
  }
  function resize() {
    const w = canvas.clientWidth, h = canvas.clientHeight
    if (!w || !h) return
    aspect = w / h
    renderer.setSize(w, h, false)
    height = cameraFrame(aspect, zoom, group, offset, detail).height
    invalidate()
  }
  const observer = new ResizeObserver(resize)
  observer.observe(canvas)
  resize()
  function turn(yaw, snap = false) {
    const diff = yaw - angle
    angle += Math.atan2(Math.sin(diff), Math.cos(diff))
    if (snap) body.rotation.y = angle
    invalidate()
  }
  function face(back, snap = false) { turn(back ? Math.PI : 0, snap) }
  return {
    face,
    highlight(value, id = '') { hover = value; hoverDetail = id; invalidate() },
    focus(value, snap = false, id = '') {
      group = value
      detail = id
      offset = 0
      if (detail) {
        const yaw = TARGET_BY_ID[detail].yaw
        turn(Math.sin(angle) < 0 ? -yaw : yaw, snap)
      } else if (group === 'BACK' || group === 'HIPS') face(true, snap)
      else if (!['ARM', 'LEG', 'SHOULDER'].includes(group) || snap) face(false, snap)
      invalidate()
    },
    zoom(value) { zoom = value; offset = 0; invalidate() },
    rotate(dx, dy = 0, direct = false) {
      angle += dx
      if (direct) body.rotation.y = angle
      if (zoom > 1) {
        const next = cameraFrame(aspect, zoom, group, offset + dy * height, detail)
        offset = next.center - (TARGET_BY_ID[detail]?.height ?? focusHeight[group] ?? 86)
      }
      invalidate()
    },
    pick(x, y) {
      const rect = canvas.getBoundingClientRect()
      pointer.set(2 * (x - rect.left) / rect.width - 1, 1 - 2 * (y - rect.top) / rect.height)
      ray.setFromCamera(pointer, camera)
      return hitRegion(ray.intersectObject(body, true)[0], body)
    },
    dispose() {
      cancelAnimationFrame(frame)
      observer.disconnect()
      disposeAtlas(body)
      renderer.dispose()
    }
  }
}
