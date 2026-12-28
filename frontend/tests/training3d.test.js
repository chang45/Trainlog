import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { Box3, Raycaster, Vector3 } from 'three'
import { cameraFrame, createAtlas, disposeAtlas, hitRegion, matchesRegion, parseAtlas } from '../src/three/muscleAtlas.js'
import { TRAINING_TARGETS, indexTargets, searchTargets } from '../src/utils/trainingTargets.js'
import { makeDraft, withExercises, workoutSlots } from '../src/utils/workoutDraft.js'
import { EXERCISE_GROUPS } from '../src/utils/workouts.js'

const bytes = await readFile(new URL('../public/anatomy.glb', import.meta.url))
const atlas = await parseAtlas(bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.length))

test('athletic model fits the tile and every strength category is mapped', () => {
  const parts = new Set()
  atlas.traverse(node => {
    if (!node.isMesh) return
    const normal = node.geometry.attributes.normal
    assert.ok(normal.array.every(Number.isFinite))
    if (node.userData.region) parts.add(node.userData.region.group)
  })
  assert.deepEqual(parts, new Set(EXERCISE_GROUPS.map(item => item.value).filter(key => key !== 'CARDIO')))
  const box = new Box3().setFromObject(atlas)
  for (const aspect of [.39, .68, 1, 1.65]) {
    const { height, center } = cameraFrame(aspect, 1, 'BACK')
    assert.ok(box.min.y > center - height / 2 && box.max.y < center + height / 2)
    assert.ok(box.min.x > -height * aspect / 2 && box.max.x < height * aspect / 2)
  }
})

test('the sculpt keeps smooth normals and ambient shading across muscle selections', () => {
  const v = new Vector3()
  const samples = new Map()
  let common = 0
  for (const mesh of atlas.children) {
    if (!mesh.isMesh) continue
    const { position, normal, color } = mesh.geometry.attributes
    assert.ok(mesh.material.vertexColors && color.count === position.count)
    assert.equal(normal.count, position.count)
    for (let i = 0; i < position.count; i++) {
      const length = v.fromBufferAttribute(normal, i).length()
      assert.ok(Math.abs(length - 1) < .02)
      assert.ok(color.getX(i) > 0 && color.getX(i) <= 1)
      if (!mesh.name.startsWith('muscle_CHEST_')) continue
      const key = v.fromBufferAttribute(position, i).toArray().join()
      const next = v.fromBufferAttribute(normal, i)
      const previous = samples.get(key)
      if (previous && previous.mesh !== mesh) {
        assert.ok(previous.normal.dot(next) > .97)
        common++
      } else samples.set(key, { mesh, normal: next.clone() })
    }
  }
  assert.ok(common > 50)
})

test('ray picks on the front, back and side follow the rendered muscle surface', () => {
  const pick = (x, y) => new Raycaster(new Vector3(x, y, 300), new Vector3(0, 0, -1))
    .intersectObject(atlas, true)[0]?.object.userData.region?.group
  for (const [angle, samples] of [
    [0, [[6, 129, 'CHEST'], [23, 136, 'SHOULDER'], [3, 110, 'CORE'], [22, 119, 'ARM'], [9, 58, 'LEG']]],
    [Math.PI, [[6, 129, 'BACK'], [8, 83, 'HIPS'], [10, 29, 'LEG']]],
    [Math.PI / 2, [[6, 129, 'CHEST'], [10, 29, undefined]]]
  ]) {
    atlas.rotation.y = angle
    atlas.updateMatrixWorld()
    for (const [x, y, expected] of samples) assert.equal(pick(x, y), expected)
  }
  atlas.rotation.y = 0
  atlas.updateMatrixWorld()
})

test('magnification centers the target and keeps vertical panning within the body', () => {
  const top = cameraFrame(1, 2, 'SHOULDER')
  const bottom = cameraFrame(1, 2, 'LEG')
  assert.ok(top.center > 120 && bottom.center < 55)
  assert.ok(cameraFrame(1, 2, 'LEG', 500).center + top.height / 2 <= 178.5)
  assert.ok(cameraFrame(1, 2, 'CHEST', -500).center - top.height / 2 >= -6.5)
})

const entries = [
  { id: 12, name: '杠铃卧推', category: 'STRENGTH', muscleGroup: 'CHEST' },
  { id: 26, name: '卷腹', category: 'STRENGTH', muscleGroup: 'CORE' },
  { id: 40, name: '跳绳', category: 'CARDIO' }
]
test('a new session replaces only the untouched blank row and creates independent sets', () => {
  for (const initial of [null, makeDraft()]) {
    const result = withExercises(initial, entries)
    assert.deepEqual(result.records.map(row => row.type), ['CHEST', 'ABS', 'JUMP_ROPE'])
    assert.deepEqual(result.records.map(row => row.exerciseId), [12, 26, 40])
    assert.equal(workoutSlots(result), 27)
    assert.equal(new Set(result.records.map(row => row.key)).size, 3)
    result.records[0].setDetails[0].weightKg = 40
    assert.equal(result.records[1].setDetails[0].weightKg, '')
  }
})
test('an active session keeps identity, order and edited sets, including an untitled draft', () => {
  const initial = makeDraft()
  initial.records[0].setDetails[0].reps = 12
  const result = withExercises(initial, entries)
  assert.equal(result.clientId, initial.clientId)
  assert.equal(result.records.length, 4)
  assert.equal(result.records[0], initial.records[0])
  assert.equal(result.records[0].setDetails[0].reps, 12)
  assert.equal(initial.records.length, 1)
})
test('the 30-exercise limit rejects the entire addition, never a partial update', () => {
  const initial = withExercises(null, Array(29).fill(entries[0]))
  assert.throws(() => withExercises(initial, entries), /30/)
  assert.equal(initial.records.length, 29)
  assert.equal(withExercises(initial, entries.slice(1, 2)).records.length, 30)
  assert.throws(() => withExercises(initial, []))
})
test('each detailed target is visible, pickable and independently highlighted from its preset view', () => {
  const positions = {
    upper: [-12.5, 136.5], middle: [-9, 130], lower: [-8, 125],
    lats: [-10.5, 118], traps: [-.5, 138], scapula: [-13, 133.5], lumbar: [-5, 102],
    anterior: [-17, 138], lateral: [-10.5, 136.5], rear: [-23, 134],
    biceps: [-22.5, 123], triceps: [-24, 118.5], forearm: [-22, 100.5],
    quad: [-10, 63], ham: [-10, 61], inner: [-5.5, 66.5], calf: [-12, 33],
    // At 129° the upper outer hip faces the camera on the right.
    maximus: [-2, 87], medius: [8, 88], abs: [-4, 110.5], side: [-7, 123]
  }
  assert.equal(TRAINING_TARGETS.length, Object.keys(positions).length)
  for (const t of TRAINING_TARGETS) {
    const [x, y] = positions[t.id]
    atlas.rotation.y = t.yaw
    atlas.updateMatrixWorld()
    const ray = new Raycaster(new Vector3(x, y, 300), new Vector3(0, 0, -1))
    const hit = ray.intersectObject(atlas)[0]
    const region = hitRegion(hit, atlas)
    assert.equal(region?.group, t.group, t.name)
    assert.equal(region?.detail, t.id, t.name)
    assert.equal(region?.label, t.name)
    assert.ok(matchesRegion(region, t.group, ''))
    const highlighted = atlas.children.filter(mesh => {
      const r = mesh.userData.region
      return r && matchesRegion(r, t.group, t.id)
    })
    assert.deepEqual(highlighted.map(mesh => mesh.name), [hit.object.name])
    for (const aspect of [.43, .82, 1.25]) {
      const { height, center } = cameraFrame(aspect, 1.5, t.group, 0, t.id)
      assert.ok(Math.abs(y - center) < height / 2 && Math.abs(x) < aspect * height / 2, t.name)
    }
  }
  atlas.rotation.y = 0
  atlas.updateMatrixWorld()
})

test('detailed filters keep custom movements, exclude cardio and do not duplicate compound movements', () => {
  const items = [
    { name: '上斜卧推', muscleGroup: 'CHEST' },
    { name: '自定推胸', muscleGroup: 'CHEST' },
    { name: '下斜哑铃卧推', muscleGroup: 'CHEST' },
    { name: '双杠臂屈伸', muscleGroup: 'CHEST' },
    { name: '哑铃耸肩', muscleGroup: 'SHOULDER' },
    { name: '跳绳', category: 'CARDIO' },
    { name: 'Ｔ杠划船', muscleGroup: 'BACK' }
  ]
  const index = indexTargets(items)
  assert.deepEqual(index.group(''), items)
  assert.deepEqual(index.group('CHEST'), items.slice(0, 4))
  assert.deepEqual(index.area('upper'), items.slice(0, 1))
  assert.deepEqual(index.area('triceps'), [items[3]])
  assert.deepEqual(index.area('traps'), [items[4]])
  assert.deepEqual(index.group('CARDIO'), [items[5]])
  assert.deepEqual(index.area('lats'), [items[6]])
  assert.deepEqual(searchTargets(items, '下胸 哑铃', index), [items[2]])
  assert.deepEqual(searchTargets(index.area('upper'), '下胸', index), [])
})

test('没有 WebGL 时仍能旋转人物，软件绘制的高亮区域与点击结果一致', async () => {
  const body = await parseAtlas(bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.length))
  let frame, image, facingBack, view
  const ctx = {
    createImageData: (w, h) => ({ data: new Uint8ClampedArray(w * h * 4) }),
    putImageData: result => { image = result.data }
  }
  const canvas = {
    clientWidth: 280, clientHeight: 560,
    getContext: type => type === '2d' ? ctx : null,
    getBoundingClientRect: () => ({ left: 0, top: 0, width: 280, height: 560 })
  }
  const pixel = (x, y) => {
    const index = 4 * (Math.round(y * canvas.height / 560) * canvas.width + Math.round(x * canvas.width / 280))
    return [...image.slice(index, index + 4)]
  }
  const restore = new Map(['ResizeObserver', 'requestAnimationFrame', 'cancelAnimationFrame']
    .map(key => [key, globalThis[key]]))
  try {
    globalThis.ResizeObserver = class { observe() {} disconnect() {} }
    globalThis.requestAnimationFrame = cb => { frame = cb; return 1 }
    globalThis.cancelAnimationFrame = () => {}
    view = createAtlas(canvas, body, { motion: { matches: true }, onFace: value => { facingBack = value } })
    view.focus('', true)
    frame(16)
    assert.equal(facingBack, false)
    assert.equal(pixel(2, 2)[3], 0)
    const x = 140 + 9 * 560 / 185, y = 280 - (130 - 86) * 560 / 185
    const skin = pixel(x, y)
    assert.equal(skin[3], 255)
    assert.equal(view.pick(x, y)?.detail, 'middle')
    view.focus('CHEST', true, 'middle')
    frame(32)
    const active = pixel(x, y)
    assert.ok(active[0] > active[1] && active[1] < skin[1])
    view.rotate(Math.PI, 0, true)
    frame(48)
    assert.ok(facingBack)
    assert.equal(view.pick(x, y)?.group, 'BACK')
    assert.equal(pixel(x, y)[3], 255)
    assert.notDeepEqual(pixel(x, y), active)
  } finally {
    view?.dispose()
    for (const [key, value] of restore) {
      if (value === undefined) delete globalThis[key]
      else globalThis[key] = value
    }
  }
})

test('leaving the model releases every mesh', () => {
  let geometries = 0, materials = 0, meshes = 0
  atlas.traverse(node => {
    if (!node.isMesh) return
    meshes++
    node.geometry.addEventListener('dispose', () => geometries++)
    node.material.addEventListener('dispose', () => materials++)
  })
  disposeAtlas(atlas)
  assert.equal(geometries, meshes)
  assert.equal(materials, meshes)
})
