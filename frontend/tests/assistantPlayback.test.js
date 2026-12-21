import { test } from 'node:test'
import assert from 'node:assert/strict'
import { advanceAssistantSnapshot, createAssistantPlayback } from '../src/utils/assistantPlayback.js'

const message = (content, status = 'PENDING') => ({ id: 1, role: 'ASSISTANT', content, status })

test('shows only received characters and keeps the terminal status pending until complete', () => {
  const target = message('你好🏋️训练计划', 'DONE')
  let result = advanceAssistantSnapshot(message(''), target)
  assert.equal(result.content, '你好')
  assert.equal(result.status, 'PENDING')
  while (result.status === 'PENDING') {
    assert.ok(target.content.startsWith(result.content))
    result = advanceAssistantSnapshot(result, target)
  }
  assert.deepEqual(result, target)
})

test('rapid arriving and terminal SSE snapshots are progressively rendered', async () => {
  const history = []
  const player = createAssistantPlayback(message(''), frame => history.push(frame), () => true, 2)
  player.offer(message('第一段回复'))
  await player.finish(message('第一段回复。第二段回复。', 'DONE'))
  assert.ok(history.length > 2)
  assert.ok(history.slice(0, -1).every(frame => frame.status === 'PENDING'))
  assert.deepEqual(history.at(-1), message('第一段回复。第二段回复。', 'DONE'))
  player.cancel()
})

test('cancelled account playback does not publish queued content', async () => {
  const history = []
  let active = true
  const player = createAssistantPlayback(message(''), frame => history.push(frame), () => active, 2)
  const finished = player.finish(message('账号切换后不应继续输出', 'DONE'))
  active = false
  player.cancel({ flush: true })
  await finished
  assert.equal(history.length, 1)
  assert.equal(history[0].status, 'PENDING')
})
