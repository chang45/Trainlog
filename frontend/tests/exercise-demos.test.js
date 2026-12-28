import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createHash } from 'node:crypto'
import { exerciseDemo } from '../src/utils/exerciseDemos.js'

test('扩展动作库中的每个名称都有独立 MP4 和 JPEG 封面', () => {
  const sql = readFileSync(new URL('../../backend1/TrainLog/sql/training_exercise_catalog.sql', import.meta.url), 'utf8')
  const names = [...sql.matchAll(/SELECT '([^']+)'/g)].map(m => m[1])
  assert.equal(names.length, 74)
  const videos = new Set()
  const posters = new Set()
  for (const name of names) {
    const media = exerciseDemo({ name })
    assert.ok(media, name)
    const video = readFileSync(new URL('../public' + media.video, import.meta.url))
    const poster = readFileSync(new URL('../public' + media.poster, import.meta.url))
    assert.equal(video.toString('ascii', 4, 8), 'ftyp', name)
    const avc = video.indexOf('avc1', 64)
    assert.ok(avc > 0, name)
    assert.equal(video.readUInt16BE(avc + 28), 960, name)
    assert.equal(video.readUInt16BE(avc + 30), 540, name)
    assert.ok(!video.includes(Buffer.from('soun')), name)
    assert.equal(poster.readUInt16BE(0), 0xffd8, name)
    videos.add(createHash('sha256').update(video).digest('hex'))
    posters.add(createHash('sha256').update(poster).digest('hex'))
    if (['户外骑行', '自由泳'].includes(name)) assert.equal(media.sourcePage, '')
    else assert.ok(media.sourcePage.startsWith('https://www.lyfta.app/exercise/'), name)
  }
  assert.equal(videos.size, names.length)
  assert.equal(posters.size, names.length)
})

test('只按完整动作名称匹配，动作改名或自定义时不误配相近视频', () => {
  assert.equal(exerciseDemo(null), null)
  assert.equal(exerciseDemo({ name: '我的上斜哑铃卧推' }), null)
  assert.equal(exerciseDemo({ name: '罗马椅挺身' }), null)
  assert.equal(exerciseDemo({ name: ' 罗马椅屈膝举腿 ' }).video, '/exercise-demos/move-58.mp4?v=anatomy1')
  assert.match(exerciseDemo({ name: '弹力带肩外旋' }).note, /绳索/)
  assert.notEqual(exerciseDemo({ name: '上斜哑铃卧推' }).video, exerciseDemo({ name: '下斜哑铃卧推' }).video)
})
