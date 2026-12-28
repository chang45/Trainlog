import { Matrix3 } from 'three'

// 没有 WebGL 2 时，直接投影同一份立体网格。使用与相机相同的正交投影，
// 旋转、缩放与 Raycaster 拾取共用场景坐标，无须另存一套视图或点击区域。
export function createAtlasCanvas(canvas, body) {
  const context = canvas.getContext('2d')
  if (!context) throw new Error('Canvas is unavailable')
  let width, height, pixels, depth
  const normalMatrix = new Matrix3()
  const meshes = []
  body.traverse(mesh => {
    if (!mesh.isMesh) return
    const { position, normal, color } = mesh.geometry.attributes
    const count = position.count
    const surface = new Float32Array(count * 6)
    for (let i = 0; i < count; i++) {
      surface.set([normal.getX(i), normal.getY(i), normal.getZ(i),
        color?.getX(i) ?? 1, color?.getY(i) ?? 1, color?.getZ(i) ?? 1], i * 6)
    }
    meshes.push({ mesh, surface, projected: new Float32Array(count * 6) })
  })

  // 只在视角、尺寸、颜色变化时绘制。限制软件渲染的像素数，避免高分屏过载。
  function setSize(w, h) {
    const ratio = Math.min(1.75, 1152 / Math.max(w, h))
    width = canvas.width = Math.max(1, Math.round(w * ratio))
    height = canvas.height = Math.max(1, Math.round(h * ratio))
    pixels = context.createImageData(width, height)
    depth = new Float32Array(width * height)
  }

  function render(scene, camera) {
    if (!pixels) return
    scene.updateMatrixWorld()
    camera.updateMatrixWorld()
    depth.fill(-Infinity)
    pixels.data.fill(0)
    const scale = height / (camera.top - camera.bottom)
    const midY = height / 2 + camera.position.y * scale
    for (const { mesh, surface, projected } of meshes) {
      const { position } = mesh.geometry.attributes
      const m = mesh.matrixWorld.elements
      const n = normalMatrix.getNormalMatrix(mesh.matrixWorld).elements
      const normScale = 1 / Math.hypot(n[0], n[1], n[2])
      const base = mesh.material.color.clone().convertLinearToSRGB().multiplyScalar(255)
      for (let i = 0, j = 0; i < position.count; i++, j += 6) {
        const x = position.getX(i), y = position.getY(i), z = position.getZ(i)
        projected[j] = width / 2 + (m[0]*x + m[4]*y + m[8]*z + m[12]) * scale
        projected[j+1] = midY - (m[1]*x + m[5]*y + m[9]*z + m[13]) * scale
        projected[j+2] = m[2]*x + m[6]*y + m[10]*z + m[14]
        const u = surface[j], v = surface[j+1], w = surface[j+2]
        const nx = (n[0]*u + n[3]*v + n[6]*w) * normScale
        const ny = (n[1]*u + n[4]*v + n[7]*w) * normScale
        const nz = (n[2]*u + n[5]*v + n[8]*w) * normScale
        const key = Math.max(0, -.47*nx + .69*ny + .55*nz)
        const rim = Math.max(0, .8*nx + .23*ny - .47*nz)
        const light = .44 + .59*key + .21*rim + .14*(1 - Math.max(0, nz))**3
        projected[j+3] = base.r * light * surface[j+3]
        projected[j+4] = base.g * light * surface[j+4]
        projected[j+5] = base.b * light * surface[j+5]
      }
      drawTriangles(projected, mesh.geometry.index.array)
    }
    context.putImageData(pixels, 0, 0)
  }

  // 屏幕空间的重心插值和深度测试，只计算正面三角形包围盒内的像素。
  function drawTriangles(p, index) {
    const out = pixels.data
    for (let i = 0; i < index.length; i += 3) {
      const a = index[i] * 6, b = index[i+1] * 6, c = index[i+2] * 6
      const x = p[a], y = p[a+1]
      const x1 = p[b] - x, y1 = p[b+1] - y, x2 = p[c] - x, y2 = p[c+1] - y
      const area = x1*y2 - x2*y1
      if (area >= 0) continue
      const left = Math.max(0, Math.ceil(Math.min(x, p[b], p[c])))
      const right = Math.min(width-1, Math.floor(Math.max(x, p[b], p[c])))
      const top = Math.max(0, Math.ceil(Math.min(y, p[b+1], p[c+1])))
      const bottom = Math.min(height-1, Math.floor(Math.max(y, p[b+1], p[c+1])))
      for (let row = top; row <= bottom; row++) {
        for (let col = left; col <= right; col++) {
          const u = ((col-x)*y2 - (row-y)*x2) / area
          const v = ((row-y)*x1 - (col-x)*y1) / area
          const w = 1-u-v
          if (u < -1e-6 || v < -1e-6 || w < -1e-6) continue
          const at = row * width + col
          const z = w*p[a+2] + u*p[b+2] + v*p[c+2]
          if (z < depth[at]) continue
          depth[at] = z
          for (let k = 3; k < 6; k++) out[4*at + k-3] = w*p[a+k] + u*p[b+k] + v*p[c+k]
          out[4*at + 3] = 255
        }
      }
    }
  }

  return { setSize, render, dispose() { meshes.length = 0; pixels = depth = null } }
}
