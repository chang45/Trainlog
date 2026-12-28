import { spawn } from 'node:child_process'
import { once } from 'node:events'
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { text } from 'node:stream/consumers'
import { fileURLToPath } from 'node:url'
import { createServer } from 'vite'

// 用独立的 Chromium 渲染每帧，再由 FFmpeg 编码，生成普通的 H.264 MP4。
const [chrome, ffmpeg, ...ids] = process.argv.slice(2)
if (!chrome || !ffmpeg || ids.some((id) => !/^[a-z][a-zA-Z]+$/.test(id))) {
  throw new Error('用法：node scripts/render-exercise-videos.mjs <Chromium路径或-> <FFmpeg路径> [动作编码…]')
}

const project = fileURLToPath(new URL('..', import.meta.url))
// 旧版模型只输出预览，避免覆盖动作库的成片和封面。
const output = fileURLToPath(new URL('../../.tools/exercise-render-preview/', import.meta.url))
const work = await mkdtemp(join(tmpdir(), 'trainlog-exercise-render-'))
await mkdir(output, { recursive: true })

const encoders = new Map()
let complete
let fail
const finished = new Promise((resolve, reject) => {
  complete = resolve
  fail = reject
})

function startEncoder(id) {
  const process = spawn(ffmpeg, [
    '-hide_banner', '-loglevel', 'error', '-y',
    '-f', 'image2pipe', '-framerate', '24', '-vcodec', 'mjpeg', '-i', 'pipe:0',
    '-an', '-c:v', 'libx264', '-threads', '2', '-preset', 'fast', '-crf', '22',
    '-pix_fmt', 'yuv420p', '-movflags', '+faststart', join(work, `${id}.mp4`)
  ], { stdio: ['pipe', 'ignore', 'inherit'], windowsHide: true })
  process.stdin.on('error', fail)
  const done = once(process, 'close').then(([code]) => {
    if (code !== 0) throw new Error(`FFmpeg 编码 ${id} 失败，退出码 ${code}`)
  })
  done.catch(fail)
  encoders.set(id, { process, done })
  return process.stdin
}

function respond(response, status, message = '') {
  response.writeHead(status, { 'Content-Type': 'text/plain; charset=utf-8' })
  response.end(message)
}

const html = '<!doctype html><meta charset="utf-8"><script type="module" src="/scripts/renderExerciseScene.js"></script>'
const server = await createServer({
  root: project,
  configFile: false,
  publicDir: false,
  cacheDir: join(work, 'vite'),
  server: { host: '127.0.0.1', port: 5190, hmr: false, fs: { allow: [project, work] } },
  plugins: [{
    name: 'exercise-video-export',
    configureServer(vite) {
      vite.middlewares.use(async (request, response, next) => {
        const path = request.url.split('?')[0]
        if (path === '/__render-page') {
          response.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' })
          response.end(html)
          return
        }
        if (!path.startsWith('/__render/')) return next()
        const [, , id, action] = path.split('/')
        try {
          if (id === 'done') {
            respond(response, 200)
            complete()
            return
          }
          if (id === 'error') throw new Error(await text(request))
          if (!/^[a-z][a-zA-Z]+$/.test(id)) return respond(response, 400)
          if (action === 'poster') {
            await writeFile(join(work, `${id}.jpg`), request)
          } else if (action === 'frames') {
            const stream = encoders.get(id)?.process.stdin ?? startEncoder(id)
            for await (const chunk of request) {
              if (!stream.write(chunk)) await once(stream, 'drain')
            }
          } else if (action === 'finish') {
            const encoder = encoders.get(id)
            encoder.process.stdin.end()
            await encoder.done
            encoders.delete(id)
            for (const extension of ['mp4', 'jpg']) {
              const filename = `${id}.${extension}`
              await writeFile(join(output, filename), await readFile(join(work, filename)))
            }
            console.log(`已生成 ${id}`)
          } else {
            return respond(response, 404)
          }
          respond(response, 200)
        } catch (error) {
          respond(response, 500, error.message)
          fail(error)
        }
      })
    }
  }]
})

let browser
let timer
try {
  await server.listen()
  const port = server.httpServer.address().port
  const query = new URLSearchParams(ids.map((id) => ['id', id]))
  const url = `http://127.0.0.1:${port}/__render-page?${query}`
  if (chrome === '-') {
    console.log(url)
  } else {
    browser = spawn(chrome, [
      '--headless=new', '--no-first-run', '--enable-unsafe-swiftshader', '--use-angle=swiftshader',
      '--disable-background-timer-throttling', `--user-data-dir=${join(work, 'chrome')}`, url
    ], { stdio: ['ignore', 'ignore', 'inherit'], windowsHide: true })
    browser.on('error', fail)
    browser.on('exit', (code) => fail(new Error(`Chromium 已退出，退出码 ${code}`)))
  }
  timer = setTimeout(() => fail(new Error('渲染超时')), 15 * 60 * 1000)
  await finished
} finally {
  clearTimeout(timer)
  for (const { process } of encoders.values()) process.kill()
  if (browser?.pid && browser.exitCode === null) {
    browser.kill()
    await once(browser, 'close')
  }
  await server.close()
  await rm(work, { recursive: true, force: true, maxRetries: 5, retryDelay: 250 }).catch(() => {})
}
