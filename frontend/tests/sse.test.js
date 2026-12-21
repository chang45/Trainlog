import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readSseMessages } from '../src/utils/sse.js'

function bytes(text, size = 1) {
  const input = new TextEncoder().encode(text)
  return new ReadableStream({
    start(controller) {
      for (let i = 0; i < input.length; i += size) controller.enqueue(input.slice(i, i + size))
      controller.close()
    }
  })
}

test('SSE preserves split UTF-8, CRLF and partial then final snapshots', async () => {
  const received = []
  await readSseMessages(bytes(':heartbeat\r\n\r\nevent: message\r\ndata: {"content":"训练","status":"PENDING"}\r\n\r\ndata: {"content":"训练计划","status":"DONE"}\n\n'), frame => received.push(JSON.parse(frame.data)))
  assert.deepEqual(received, [{ content: '训练', status: 'PENDING' }, { content: '训练计划', status: 'DONE' }])
})

test('SSE combines multiline data and ignores an interrupted frame', async () => {
  const received = []
  await readSseMessages(bytes('event: update\ndata: first\ndata: second\n\ndata: unfinished', 7), frame => received.push(frame))
  assert.deepEqual(received, [{ event: 'update', data: 'first\nsecond' }])
})

test('terminal callback stops reading further events', async () => {
  const received = []
  await readSseMessages(bytes('data: done\n\ndata: extra\n\n', 100), frame => { received.push(frame.data); return false })
  assert.deepEqual(received, ['done'])
})
