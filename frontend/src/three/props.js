import * as THREE from 'three'

const metal = new THREE.MeshStandardMaterial({ color: 0x33373f, metalness: 0.82, roughness: 0.28 })
const darkPad = new THREE.MeshStandardMaterial({ color: 0x22252b, metalness: 0.25, roughness: 0.72 })
const plateMat = new THREE.MeshStandardMaterial({ color: 0x1a1c21, metalness: 0.55, roughness: 0.42 })
const accentMat = new THREE.MeshStandardMaterial({
  color: 0xf2542d,
  metalness: 0.4,
  roughness: 0.4,
  emissive: 0x8c1e00,
  emissiveIntensity: 0.35
})

// 多个动作共用同一份材质，卸载时不要销毁
for (const shared of [metal, darkPad, plateMat, accentMat]) {
  shared.userData.keep = true
}

function box(w, h, d, mat, x = 0, y = 0, z = 0) {
  const mesh = new THREE.Mesh(new THREE.BoxGeometry(w, h, d), mat)
  mesh.position.set(x, y, z)
  mesh.castShadow = true
  mesh.receiveShadow = true
  return mesh
}

function rod(len, radius, mat = metal) {
  const mesh = new THREE.Mesh(new THREE.CylinderGeometry(radius, radius, len, 18), mat)
  mesh.castShadow = true
  return mesh
}

/** 杠铃：横杆 + 两端配重片，红色卡扣做视觉重点 */
function buildBarbell(width = 2.1) {
  const bar = new THREE.Group()
  const shaft = rod(width, 0.018)
  shaft.rotation.z = Math.PI / 2
  bar.add(shaft)
  const gripTex = null
  for (const side of [-1, 1]) {
    for (let i = 0; i < 2; i += 1) {
      const plate = new THREE.Mesh(new THREE.CylinderGeometry(0.17, 0.17, 0.035, 32), plateMat)
      plate.rotation.z = Math.PI / 2
      plate.position.x = side * (width / 2 - 0.06 - i * 0.045)
      plate.castShadow = true
      bar.add(plate)
      const ring = new THREE.Mesh(new THREE.TorusGeometry(0.172, 0.011, 8, 40), accentMat)
      ring.rotation.y = Math.PI / 2
      ring.position.x = side * (width / 2 - 0.06 - i * 0.045 - 0.02)
      bar.add(ring)
    }
    const collar = new THREE.Mesh(new THREE.CylinderGeometry(0.05, 0.05, 0.03, 20), accentMat)
    collar.rotation.z = Math.PI / 2
    collar.position.x = side * (width / 2 - 0.19)
    bar.add(collar)
  }
  return bar
}

/** 哑铃：短柄 + 两端配重 */
function buildDumbbell() {
  const g = new THREE.Group()
  const handle = rod(0.18, 0.018)
  handle.rotation.z = Math.PI / 2
  g.add(handle)
  for (const side of [-1, 1]) {
    const head = new THREE.Mesh(new THREE.CylinderGeometry(0.055, 0.055, 0.075, 24), plateMat)
    head.rotation.z = Math.PI / 2
    head.position.x = side * 0.115
    head.castShadow = true
    g.add(head)
    const ring = new THREE.Mesh(new THREE.TorusGeometry(0.056, 0.006, 6, 26), accentMat)
    ring.rotation.y = Math.PI / 2
    ring.position.x = side * 0.078
    g.add(ring)
  }
  return g
}

function buildBench(incline = false) {
  const g = new THREE.Group()
  if (!incline) {
    // 平板凳：一整条软垫，长度盖住肩背
    g.add(box(0.34, 0.1, 1.36, darkPad, 0, 0.455, -0.22))
    for (const z of [-0.74, 0.14]) {
      for (const x of [-0.13, 0.13]) g.add(box(0.055, 0.41, 0.055, metal, x, 0.205, z))
    }
    g.add(box(0.3, 0.045, 1.1, metal, 0, 0.15, -0.28))
    return g
  }
  // 上斜凳：水平坐垫 + 30° 靠背
  g.add(box(0.34, 0.1, 0.5, darkPad, 0, 0.43, 0.22))
  const back = box(0.34, 0.1, 0.92, darkPad, 0, 0.7, -0.42)
  back.rotation.x = Math.PI / 6
  g.add(back)
  for (const z of [0.34, -0.68]) {
    const h = z > 0 ? 0.38 : 0.52
    for (const x of [-0.13, 0.13]) g.add(box(0.055, h, 0.055, metal, x, h / 2, z))
  }
  g.add(box(0.3, 0.045, 0.95, metal, 0, 0.14, 0.05))
  return g
}

function buildPullupRack() {
  const g = new THREE.Group()
  for (const x of [-0.62, 0.62]) {
    const post = rod(2.35, 0.035)
    post.position.set(x, 1.175, 0.1)
    g.add(post)
    const foot = box(0.22, 0.05, 0.64, metal, x, 0.025, 0.1)
    g.add(foot)
  }
  const bar = rod(1.4, 0.022)
  bar.rotation.z = Math.PI / 2
  bar.position.set(0, 2.32, 0.1)
  g.add(bar)
  return g
}

function buildCable(height) {
  const g = new THREE.Group()
  const column = box(0.12, 2.4, 0.12, metal, 0, 1.2, 0)
  g.add(column)
  const base = box(0.5, 0.06, 0.5, metal, 0, 0.03, 0)
  g.add(base)
  const topArm = box(0.1, 0.1, 0.42, metal, 0, height, -0.18)
  g.add(topArm)
  const pulley = new THREE.Mesh(new THREE.TorusGeometry(0.07, 0.014, 8, 24), accentMat)
  pulley.position.set(0, height, 0.02)
  pulley.rotation.y = Math.PI / 2
  g.add(pulley)
  return g
}

function buildTreadmill() {
  const frame = new THREE.Group()
  frame.add(box(0.79, 0.12, 2.12, metal, 0, 0.065, 0.02))
  frame.add(box(0.62, 0.035, 1.94, darkPad, 0, 0.133, -0.06))
  for (const side of [-1, 1]) {
    const x = side * 0.41
    frame.add(box(0.08, 1.04, 0.08, metal, x, 0.6, 0.86))
    frame.add(box(0.08, 0.07, 0.48, darkPad, x, 1.1, 0.66))
  }
  const console = box(0.9, 0.16, 0.25, darkPad, 0, 1.14, 0.88)
  console.rotation.x = -0.28
  frame.add(console)
  frame.add(box(0.42, 0.025, 0.1, accentMat, 0, 1.221, 0.88))
  return frame
}

/**
 * 按动作配置搭建器械。
 * 返回更新函数：每帧把杠铃、绳索等对齐到双手。
 */
export function createProps(kinds = [], hands = {}) {
  const group = new THREE.Group()
  const dynamic = []

  const has = (name) => kinds.includes(name)

  if (has('bench')) group.add(buildBench(false))
  if (has('inclineBench')) group.add(buildBench(true))
  if (has('pullupBar')) group.add(buildPullupRack())
  if (has('treadmill')) group.add(buildTreadmill())
  if (has('cable') || has('rope')) {
    const cableHeight = has('rope') ? 2.1 : 1.62
    const machine = buildCable(cableHeight)
    machine.position.set(-1.05, 0, 0.6)
    group.add(machine)
  }

  // 杠铃（卧推、划船、深蹲、硬拉、推举通用）
  if (has('barbell')) {
    const bar = buildBarbell(2.05)
    group.add(bar)
    const a = new THREE.Vector3()
    const b = new THREE.Vector3()
    const mid = new THREE.Vector3()
    const dir = new THREE.Vector3()
    const axis = new THREE.Vector3(1, 0, 0)
    dynamic.push(() => {
      hands.L.getWorldPosition(a)
      hands.R.getWorldPosition(b)
      mid.copy(a).add(b).multiplyScalar(0.5)
      dir.copy(b).sub(a).normalize()
      bar.position.copy(mid)
      if (dir.lengthSq() > 0.001) {
        bar.quaternion.setFromUnitVectors(axis, dir)
      }
    })
  }

  // 深蹲：杠铃压在斜方肌上，跟随胸腔旋转
  if (has('barbellBack') && hands.chest) {
    const bar = buildBarbell(1.9)
    bar.position.set(0, 0.245, -0.145)
    hands.chest.add(bar)
  }

  // 高位下拉横杆
  if (has('latBar')) {
    group.add(box(0.44, 0.09, 0.44, darkPad, 0, 0.36, -0.12))
    group.add(box(0.09, 0.32, 0.09, metal, 0, 0.16, -0.12))
    group.add(box(0.5, 0.05, 0.45, metal, 0, 0.025, -0.12))
    const tower = buildCable(2.12)
    tower.position.set(-0.64, 0, 0.73)
    group.add(tower)
    const guide = box(0.65, 0.055, 0.06, metal, -0.32, 2.12, 0.56)
    group.add(guide)
    const pulley = new THREE.Vector3(0, 2.12, 0.56)
    const cableGeo = new THREE.BufferGeometry().setFromPoints([pulley, new THREE.Vector3()])
    const cable = new THREE.Line(cableGeo, new THREE.LineBasicMaterial({ color: 0xadb7c5 }))
    group.add(cable)
    const bar = rod(1.26, 0.017)
    group.add(bar)
    const a = new THREE.Vector3()
    const b = new THREE.Vector3()
    const mid = new THREE.Vector3()
    const dir = new THREE.Vector3()
    const axis = new THREE.Vector3(0, 1, 0)
    dynamic.push(() => {
      hands.L.localToWorld(a.set(0, -0.04, 0))
      hands.R.localToWorld(b.set(0, -0.04, 0))
      mid.copy(a).add(b).multiplyScalar(0.5)
      dir.copy(b).sub(a).normalize()
      bar.position.copy(mid)
      bar.quaternion.setFromUnitVectors(axis, dir)
      cableGeo.setFromPoints([pulley, mid])
    })
  }

  // 哑铃挂在手上
  if (has('dumbbells')) {
    for (const hand of [hands.L, hands.R]) {
      if (!hand) continue
      const db = buildDumbbell()
      db.position.set(0, -0.075, 0.005)
      hand.add(db)
    }
  }

  // 绳索把手 + 连接钢索
  if (has('rope')) {
    const cableMat = new THREE.LineBasicMaterial({ color: 0x9aa4b2, transparent: true, opacity: 0.75 })
    const points = [new THREE.Vector3(), new THREE.Vector3()]
    const lineGeo = new THREE.BufferGeometry().setFromPoints(points)
    const line = new THREE.Line(lineGeo, cableMat)
    group.add(line)
    const a = new THREE.Vector3()
    const b = new THREE.Vector3()
    const mid = new THREE.Vector3()
    dynamic.push(() => {
      hands.L.getWorldPosition(a)
      hands.R.getWorldPosition(b)
      mid.copy(a).add(b).multiplyScalar(0.5)
      lineGeo.setFromPoints([new THREE.Vector3(-1.05, 2.1, 0.62), mid.clone()])
    })
    for (const hand of [hands.L, hands.R]) {
      if (!hand) continue
      const grip = new THREE.Mesh(new THREE.ConeGeometry(0.032, 0.14, 12), darkPad)
      grip.position.set(0, -0.06, 0.02)
      grip.rotation.x = Math.PI
      hand.add(grip)
    }
  }

  // 腿举踏板：跟着双脚走
  if (has('pressSled')) {
    // 腿举机：坐垫 + 靠背 + 导轨，踏板随双脚前后滑动
    const frame = new THREE.Group()
    frame.add(box(0.42, 0.1, 0.62, darkPad, 0, 0.37, -0.12))
    const backrest = box(0.5, 0.66, 0.1, darkPad, 0, 0.72, -0.26)
    backrest.rotation.x = 0.12
    frame.add(backrest)
    for (const x of [-0.56, 0.56]) {
      frame.add(box(0.07, 1.15, 0.07, metal, x, 0.575, 1.22))
    }
    frame.add(box(1.24, 0.06, 0.6, metal, 0, 0.03, 1.0))
    group.add(frame)

    const sled = new THREE.Group()
    sled.add(box(0.96, 0.8, 0.08, plateMat, 0, 0, 0))
    sled.add(box(1.0, 0.05, 0.12, accentMat, 0, 0.39, 0.02))
    group.add(sled)
    const a = new THREE.Vector3()
    const b = new THREE.Vector3()
    dynamic.push(() => {
      if (!hands.FL || !hands.FR) return
      hands.FL.getWorldPosition(a)
      hands.FR.getWorldPosition(b)
      sled.position.copy(a).add(b).multiplyScalar(0.5)
      sled.position.y += 0.02
      sled.position.z += 0.16
      sled.rotation.x = 0
    })
  }

  // 跳绳：绕身体旋转的绳圈 + 两根握把
  if (has('jumpRope')) {
    const ropeGeometry = new THREE.BufferGeometry()
    const ropeLine = new THREE.Line(
      ropeGeometry,
      new THREE.LineBasicMaterial({ color: 0xff793b })
    )
    ropeLine.frustumCulled = false
    group.add(ropeLine)
    const a = new THREE.Vector3()
    const b = new THREE.Vector3()
    const mid = new THREE.Vector3()
    dynamic.push((time, duration) => {
      hands.L.localToWorld(a.set(0, -0.11, 0))
      hands.R.localToWorld(b.set(0, -0.11, 0))
      mid.copy(a).add(b).multiplyScalar(0.5)
      const turns = (time / duration - 0.38) * Math.PI * 2
      mid.y = Math.max(0.015, mid.y - 1.12 * Math.cos(turns))
      mid.z += 1.12 * Math.sin(turns)
      const left = a.clone().lerp(mid, 0.66)
      const right = b.clone().lerp(mid, 0.66)
      left.x = a.x + 0.1
      right.x = b.x - 0.1
      const curve = new THREE.CatmullRomCurve3([a, left, mid, right, b])
      ropeGeometry.setFromPoints(curve.getPoints(36))
    })
    for (const hand of [hands.L, hands.R]) {
      if (!hand) continue
      const handle = rod(0.11, 0.014, darkPad)
      handle.position.set(0, -0.07, 0)
      hand.add(handle)
    }
  }

  function update(time = 0, duration = 1.05) {
    dynamic.forEach((fn) => fn(time, duration))
  }

  return { group, update }
}
