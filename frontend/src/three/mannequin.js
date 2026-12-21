import * as THREE from 'three'

/** 角度转弧度 */
export const D2R = Math.PI / 180

/**
 * 椭圆截面放样：用若干横截面拼出躯干、四肢这类带起伏的形体，
 * 比圆柱更接近人体轮廓（胸宽腰细、大腿上粗下细）。
 */
function loft(sections, segments = 28) {
  const ordered = [...sections].sort((a, b) => a.y - b.y)
  const positions = []
  const indices = []
  const rings = []

  ordered.forEach((s) => {
    const cx = s.x ?? 0
    const cz = s.z ?? 0
    const ring = []
    for (let i = 0; i < segments; i += 1) {
      const a = (i / segments) * Math.PI * 2
      ring.push(positions.length / 3)
      positions.push(cx + Math.cos(a) * s.rx, s.y, cz + Math.sin(a) * s.rz)
    }
    rings.push(ring)
  })

  for (let r = 0; r < rings.length - 1; r += 1) {
    const lower = rings[r]
    const upper = rings[r + 1]
    for (let i = 0; i < segments; i += 1) {
      const j = (i + 1) % segments
      indices.push(lower[i], upper[i], upper[j])
      indices.push(lower[i], upper[j], lower[j])
    }
  }

  // 首尾封口，避免从斜下方看到空心的躯干
  const cap = (ring, section, flip) => {
    const center = positions.length / 3
    positions.push(section.x ?? 0, section.y, section.z ?? 0)
    for (let i = 0; i < segments; i += 1) {
      const j = (i + 1) % segments
      if (flip) indices.push(center, ring[j], ring[i])
      else indices.push(center, ring[i], ring[j])
    }
  }
  cap(rings[0], ordered[0], false)
  cap(rings[rings.length - 1], ordered[ordered.length - 1], true)

  const geo = new THREE.BufferGeometry()
  geo.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3))
  geo.setIndex(indices)
  geo.computeVertexNormals()
  return geo
}

const ellipsoidGeo = new THREE.SphereGeometry(1, 24, 18)
ellipsoidGeo.userData.keep = true
const skin = new THREE.MeshStandardMaterial({
  color: 0xbfb8ae,
  roughness: 0.58,
  metalness: 0.06
})
skin.userData.keep = true

/** 椭球：肌肉块、头部、关节都用它，缩放后就是自然的圆润形体 */
function ellipsoid(rx, ry, rz, dx = 0, dy = 0, dz = 0, rot = null) {
  const mesh = new THREE.Mesh(ellipsoidGeo, skin)
  mesh.scale.set(rx, ry, rz)
  mesh.position.set(dx, dy, dz)
  if (rot) mesh.rotation.set(rot[0], rot[1], rot[2])
  return mesh
}

/**
 * 创建可动的人体模型。
 * 面向 +Z，身高约 1.82，单位接近米；返回各关节以便做姿态动画。
 */
export function createMannequin() {
  const shortsMat = new THREE.MeshStandardMaterial({
    color: 0x1d1f24,
    roughness: 0.55,
    metalness: 0.18
  })

  /** 肌肉块单独一份材质，方便按动作单独点亮 */
  function muscleMaterial() {
    return new THREE.MeshStandardMaterial({
      color: 0xd8d2c9,
      roughness: 0.5,
      metalness: 0.04,
      emissive: new THREE.Color(0x000000),
      emissiveIntensity: 0
    })
  }

  const muscleMeshes = []
  /** 打标签，播放器据此决定哪些肌肉发光 */
  function tag(mesh, groups) {
    const mat = muscleMaterial()
    mesh.material = mat
    mesh.userData.muscleTags = groups
    muscleMeshes.push(mesh)
    return mesh
  }

  const root = new THREE.Group()
  root.name = 'mannequinRoot'

  const pelvis = new THREE.Group()
  pelvis.position.set(0, 0.92, 0)
  root.add(pelvis)

  // ---- 骨盆 / 下腹 ----------------------------------------------------------
  const hips = new THREE.Mesh(
    loft([
      { y: -0.10, rx: 0.085, rz: 0.075 },
      { y: -0.055, rx: 0.135, rz: 0.098 },
      { y: 0.0, rx: 0.152, rz: 0.104 },
      { y: 0.08, rx: 0.143, rz: 0.098 },
      { y: 0.17, rx: 0.128, rz: 0.092 }
    ]),
    skin
  )
  pelvis.add(hips)

  // 短裤：比骨盆略大一圈，形成运动装的观感
  const shorts = new THREE.Mesh(
    loft([
      { y: -0.09, rx: 0.137, rz: 0.1 },
      { y: -0.03, rx: 0.158, rz: 0.11 },
      { y: 0.05, rx: 0.152, rz: 0.106 },
      { y: 0.11, rx: 0.14, rz: 0.1 }
    ]),
    shortsMat
  )
  pelvis.add(shorts)

  // 臀大肌（背面）
  pelvis.add(tag(ellipsoid(0.072, 0.062, 0.055, 0.062, -0.03, -0.075, [0.15, 0, 0]), ['leg']))
  pelvis.add(tag(ellipsoid(0.072, 0.062, 0.055, -0.062, -0.03, -0.075, [-0.15, 0, 0]), ['leg']))

  // ---- 腰腹 ----------------------------------------------------------------
  const spine = new THREE.Group()
  spine.position.set(0, 0.17, 0)
  pelvis.add(spine)

  const waist = new THREE.Mesh(
    loft([
      { y: -0.06, rx: 0.128, rz: 0.092 },
      { y: 0.03, rx: 0.122, rz: 0.088 },
      { y: 0.1, rx: 0.126, rz: 0.09 },
      { y: 0.15, rx: 0.136, rz: 0.094 }
    ]),
    skin
  )
  spine.add(waist)

  // 腹直肌：三块一组，左右各一
  for (let row = 0; row < 3; row += 1) {
    for (const side of [-1, 1]) {
      spine.add(
        tag(
          ellipsoid(0.031, 0.024, 0.017, side * 0.035, 0.075 - row * 0.048, 0.074, [0.1, 0, 0]),
          ['core']
        )
      )
    }
  }
  // 腹斜肌
  spine.add(tag(ellipsoid(0.028, 0.07, 0.03, 0.1, 0.03, 0.055, [0, 0, 0.2]), ['core']))
  spine.add(tag(ellipsoid(0.028, 0.07, 0.03, -0.1, 0.03, 0.055, [0, 0, -0.2]), ['core']))

  // ---- 胸腔 ----------------------------------------------------------------
  const chest = new THREE.Group()
  chest.position.set(0, 0.15, 0)
  spine.add(chest)

  const ribcage = new THREE.Mesh(
    loft([
      { y: -0.08, rx: 0.132, rz: 0.094 },
      { y: 0.0, rx: 0.152, rz: 0.104 },
      { y: 0.09, rx: 0.18, rz: 0.122 },
      { y: 0.18, rx: 0.186, rz: 0.118 },
      { y: 0.26, rx: 0.158, rz: 0.1 },
      { y: 0.31, rx: 0.105, rz: 0.082 }
    ]),
    skin
  )
  chest.add(ribcage)

  // 胸大肌
  chest.add(tag(ellipsoid(0.08, 0.045, 0.04, 0.076, 0.135, 0.078, [0, -0.16, -0.12]), ['chest']))
  chest.add(tag(ellipsoid(0.08, 0.045, 0.04, -0.076, 0.135, 0.078, [0, 0.16, 0.12]), ['chest']))
  // 上胸
  chest.add(tag(ellipsoid(0.062, 0.028, 0.035, 0.08, 0.19, 0.082, [0, -0.1, -0.25]), ['chest']))
  chest.add(tag(ellipsoid(0.062, 0.028, 0.035, -0.08, 0.19, 0.082, [0, 0.1, 0.25]), ['chest']))
  // 背阔肌
  chest.add(tag(ellipsoid(0.075, 0.115, 0.05, 0.115, 0.075, -0.062, [0.1, 0, 0.28]), ['back']))
  chest.add(tag(ellipsoid(0.075, 0.115, 0.05, -0.115, 0.075, -0.062, [0.1, 0, -0.28]), ['back']))
  // 斜方肌
  chest.add(tag(ellipsoid(0.085, 0.032, 0.05, 0.045, 0.255, -0.03, [0, 0, 0.28]), ['back', 'shoulder']))
  chest.add(tag(ellipsoid(0.085, 0.032, 0.05, -0.045, 0.255, -0.03, [0, 0, -0.28]), ['back', 'shoulder']))

  // ---- 头颈 ----------------------------------------------------------------
  const neck = new THREE.Group()
  neck.position.set(0, 0.3, 0.005)
  chest.add(neck)
  const neckMesh = new THREE.Mesh(new THREE.CylinderGeometry(0.046, 0.052, 0.1, 16), skin)
  neckMesh.position.y = 0.03
  neck.add(neckMesh)

  const head = new THREE.Group()
  head.position.y = 0.1
  neck.add(head)
  head.add(ellipsoid(0.088, 0.108, 0.098, 0, 0.06, 0.005))
  // 下颌与后脑，避免鸡蛋太光滑
  head.add(ellipsoid(0.062, 0.045, 0.062, 0, 0.012, 0.03))

  // ---- 手臂 ----------------------------------------------------------------
  function buildArm(side) {
    const shoulder = new THREE.Group()
    shoulder.position.set(side * 0.195, 0.235, 0)
    shoulder.rotation.order = 'ZXY'
    chest.add(shoulder)

    // 三角肌随手臂运动
    shoulder.add(tag(ellipsoid(0.056, 0.066, 0.056, side * 0.012, -0.01, 0), ['shoulder']))

    const upper = new THREE.Mesh(
      loft([
        { y: 0.0, rx: 0.055, rz: 0.055 },
        { y: -0.1, rx: 0.052, rz: 0.052 },
        { y: -0.22, rx: 0.043, rz: 0.043 },
        { y: -0.29, rx: 0.038, rz: 0.038 }
      ]),
      skin
    )
    shoulder.add(upper)
    // 肱二头肌 / 肱三头肌
    shoulder.add(tag(ellipsoid(0.033, 0.062, 0.027, 0, -0.13, 0.028), ['arm']))
    shoulder.add(tag(ellipsoid(0.031, 0.066, 0.026, 0, -0.1, -0.028), ['arm']))

    const elbow = new THREE.Group()
    elbow.position.y = -0.3
    elbow.rotation.order = 'ZXY'
    shoulder.add(elbow)
    elbow.add(ellipsoid(0.038, 0.038, 0.038))

    const fore = new THREE.Mesh(
      loft([
        { y: 0.0, rx: 0.043, rz: 0.04 },
        { y: -0.09, rx: 0.042, rz: 0.037 },
        { y: -0.2, rx: 0.032, rz: 0.028 },
        { y: -0.26, rx: 0.028, rz: 0.024 }
      ]),
      skin
    )
    elbow.add(fore)
    elbow.add(tag(ellipsoid(0.03, 0.06, 0.026, 0, -0.085, 0.018), ['arm']))

    const wrist = new THREE.Group()
    wrist.position.y = -0.27
    elbow.add(wrist)

    const hand = new THREE.Group()
    wrist.add(hand)
    hand.add(ellipsoid(0.034, 0.052, 0.022, 0, -0.04, 0.004))
    hand.add(ellipsoid(0.03, 0.03, 0.018, 0, -0.088, 0.006))

    return { shoulder, elbow, wrist, hand }
  }

  const armL = buildArm(1)
  const armR = buildArm(-1)

  // ---- 腿 ------------------------------------------------------------------
  function buildLeg(side) {
    const hip = new THREE.Group()
    hip.position.set(side * 0.088, -0.03, 0)
    hip.rotation.order = 'ZXY'
    pelvis.add(hip)

    const thigh = new THREE.Mesh(
      loft([
        { y: 0.02, rx: 0.082, rz: 0.082 },
        { y: -0.12, rx: 0.083, rz: 0.085 },
        { y: -0.3, rx: 0.064, rz: 0.068 },
        { y: -0.42, rx: 0.05, rz: 0.054 }
      ]),
      skin
    )
    hip.add(thigh)
    // 短裤裤腿
    const cuff = new THREE.Mesh(
      loft([
        { y: 0.0, rx: 0.09, rz: 0.09 },
        { y: -0.11, rx: 0.087, rz: 0.088 }
      ]),
      shortsMat
    )
    hip.add(cuff)
    // 股四头肌 / 腘绳肌
    hip.add(tag(ellipsoid(0.050, 0.133, 0.041, 0, -0.17, 0.064, [0.06, 0, 0]), ['leg']))
    hip.add(tag(ellipsoid(0.041, 0.108, 0.033, 0, -0.19, -0.061), ['leg']))

    const knee = new THREE.Group()
    knee.position.y = -0.45
    knee.rotation.order = 'ZXY'
    hip.add(knee)
    knee.add(ellipsoid(0.052, 0.052, 0.05, 0, 0, 0.008))

    const shin = new THREE.Mesh(
      loft([
        { y: 0.0, rx: 0.05, rz: 0.05 },
        { y: -0.1, rx: 0.048, rz: 0.046 },
        { y: -0.26, rx: 0.034, rz: 0.032 },
        { y: -0.38, rx: 0.028, rz: 0.027 }
      ]),
      skin
    )
    knee.add(shin)
    // 小腿三头肌
    knee.add(tag(ellipsoid(0.038, 0.075, 0.032, 0, -0.11, -0.036), ['leg']))

    const ankle = new THREE.Group()
    ankle.position.y = -0.4
    ankle.rotation.order = 'ZXY'
    knee.add(ankle)
    ankle.add(ellipsoid(0.034, 0.032, 0.034))
    const foot = new THREE.Group()
    ankle.add(foot)
    // 脚掌朝前
    foot.add(ellipsoid(0.045, 0.035, 0.105, 0, -0.024, 0.062))
    foot.add(ellipsoid(0.04, 0.028, 0.04, 0, -0.02, -0.022))

    return { hip, knee, ankle, foot }
  }

  const legL = buildLeg(1)
  const legR = buildLeg(-1)

  return {
    root,
    pelvis,
    spine,
    chest,
    neck,
    head,
    armL,
    armR,
    legL,
    legR,
    handL: armL.hand,
    handR: armR.hand,
    footL: legL.foot,
    footR: legR.foot,
    muscleMeshes
  }
}

/** 姿态默认值：站姿，手臂自然下垂 */
export const BASE_POSE = {
  rootX: 0,
  rootY: 0,
  rootZ: 0,
  rootRX: 0,
  rootRY: 0,
  rootRZ: 0,
  pelvisRX: 0,
  pelvisRY: 0,
  pelvisRZ: 0,
  spineRX: 0,
  spineRY: 0,
  spineRZ: 0,
  chestRX: 0,
  chestRY: 0,
  chestRZ: 0,
  neckRX: 0,
  headRX: 0,
  headRY: 0,
  armLFlex: 0,
  armLAbduct: 9,
  armLRotate: 0,
  armRFlex: 0,
  armRAbduct: 9,
  armRRotate: 0,
  elbowL: 8,
  elbowR: 8,
  wristL: 0,
  wristR: 0,
  hipL: 0,
  hipLAbduct: 3,
  hipLRotate: 0,
  hipR: 0,
  hipRAbduct: 3,
  hipRRotate: 0,
  kneeL: 4,
  kneeR: 4,
  ankleL: 0,
  ankleR: 0
}

/**
 * 把一组角度写进骨架。
 * 约定：armFlex / hip 为正表示向身体前侧抬起，abduct 为正表示向外展开，
 * knee 为正表示小腿向后收，spineRX 为正表示前屈。
 */
export function applyPose(rig, p) {
  const root = rig.root
  root.rotation.order = 'YXZ'
  root.position.set(p.rootX, p.rootY, p.rootZ)
  root.rotation.set(p.rootRX * D2R, p.rootRY * D2R, p.rootRZ * D2R)

  rig.pelvis.rotation.set(p.pelvisRX * D2R, p.pelvisRY * D2R, p.pelvisRZ * D2R)
  rig.spine.rotation.set(p.spineRX * D2R, p.spineRY * D2R, p.spineRZ * D2R)
  rig.chest.rotation.set(p.chestRX * D2R, p.chestRY * D2R, p.chestRZ * D2R)
  rig.neck.rotation.set(p.neckRX * D2R, 0, 0)
  rig.head.rotation.set(p.headRX * D2R, p.headRY * D2R, 0)

  rig.armL.shoulder.rotation.set(-p.armLFlex * D2R, p.armLRotate * D2R, p.armLAbduct * D2R)
  rig.armL.elbow.rotation.set(-p.elbowL * D2R, 0, 0)
  rig.armL.wrist.rotation.set(-p.wristL * D2R, 0, 0)

  rig.armR.shoulder.rotation.set(-p.armRFlex * D2R, p.armRRotate * D2R, -p.armRAbduct * D2R)
  rig.armR.elbow.rotation.set(-p.elbowR * D2R, 0, 0)
  rig.armR.wrist.rotation.set(-p.wristR * D2R, 0, 0)

  rig.legL.hip.rotation.set(-p.hipL * D2R, p.hipLRotate * D2R, p.hipLAbduct * D2R)
  rig.legL.knee.rotation.set(p.kneeL * D2R, 0, 0)
  rig.legL.ankle.rotation.set(-p.ankleL * D2R, 0, 0)

  rig.legR.hip.rotation.set(-p.hipR * D2R, p.hipRRotate * D2R, -p.hipRAbduct * D2R)
  rig.legR.knee.rotation.set(p.kneeR * D2R, 0, 0)
  rig.legR.ankle.rotation.set(-p.ankleR * D2R, 0, 0)
}

const FOOT_SOLE = 0.06

/** 矩阵里的世界坐标 Y，用于让脚掌落地或双手贴住器械 */
function worldY(obj) {
  return obj.matrixWorld.elements[13]
}

/**
 * 应用姿态后做一次接触修正：
 * - ground: 'feet' 时把最低的脚掌放回地面，蹲、站类动作不会悬空；
 * - gripAt 给出一帧的横杆位置时，让双手保持握杆。
 */
export function poseRig(rig, pose, anim = {}, progress = 0) {
  applyPose(rig, pose)
  rig.root.updateMatrixWorld(true)

  if (anim.ground === 'feet') {
    const sole = Math.min(worldY(rig.footL), worldY(rig.footR)) - FOOT_SOLE
    rig.root.position.y += (anim.groundHeight ?? 0) + 0.006 - sole
    rig.root.updateMatrixWorld(true)
  }

  if (anim.gripAt) gripBar(rig, ...anim.gripAt(progress))
}

const ARM_DOWN = new THREE.Vector3(0, -1, 0)
const UPPER_ARM_LENGTH = 0.3
const FOREARM_TO_PALM = 0.31

/** 让双掌握在横杆上，肘部按自然的向外、向下方向弯曲。 */
function gripBar(rig, halfWidth, height, depth) {
  for (const [arm, side] of [[rig.armL, 1], [rig.armR, -1]]) {
    const palm = rig.chest.worldToLocal(new THREE.Vector3(side * halfWidth, height, depth))
    const direction = palm.sub(arm.shoulder.position)
    const distance = THREE.MathUtils.clamp(direction.length(), 0.02, UPPER_ARM_LENGTH + FOREARM_TO_PALM - 0.002)
    direction.normalize()

    const pole = new THREE.Vector3(side, -1, -0.35)
    pole.addScaledVector(direction, -pole.dot(direction)).normalize()
    const projection = (UPPER_ARM_LENGTH ** 2 - FOREARM_TO_PALM ** 2 + distance ** 2) / (2 * distance)
    const offset = Math.sqrt(Math.max(0, UPPER_ARM_LENGTH ** 2 - projection ** 2))
    const upper = direction.clone().multiplyScalar(projection).addScaledVector(pole, offset)
    arm.shoulder.quaternion.setFromUnitVectors(ARM_DOWN, upper.clone().normalize())

    const forearm = direction.multiplyScalar(distance).sub(upper).normalize()
    forearm.applyQuaternion(arm.shoulder.quaternion.clone().invert())
    arm.elbow.quaternion.setFromUnitVectors(ARM_DOWN, forearm)
  }
  rig.root.updateMatrixWorld(true)
}
