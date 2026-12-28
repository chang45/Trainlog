import { test } from 'node:test'
import assert from 'node:assert/strict'
import { http, saveToken, TOKEN_KEY } from '../src/api/http.js'

test('改密后旧请求返回 401 不影响新登录，当前令牌过期仍清理会话', async (t) => {
  const store = new Map()
  const previous = Object.getOwnPropertyDescriptor(globalThis, 'localStorage')
  Object.defineProperty(globalThis, 'localStorage', {
    configurable: true,
    value: {
      getItem: key => store.get(key) ?? null,
      setItem: (key, value) => store.set(key, value),
      removeItem: key => store.delete(key)
    }
  })
  t.after(() => {
    if (previous) Object.defineProperty(globalThis, 'localStorage', previous)
    else delete globalThis.localStorage
  })
  const expired = config => Promise.reject({
    config, response: { status: 401, data: { message: '登录失效' } }
  })
  saveToken('old-session', 'user-token')
  await assert.rejects(http.get('/auth/me', {
    adapter(config) {
      saveToken('fresh-session', 'user-token')
      return expired(config)
    }
  }), { status: 401 })
  assert.equal(store.get(TOKEN_KEY), 'fresh-session')
  await assert.rejects(http.get('/auth/me', { adapter: expired }), { status: 401 })
  assert.equal(store.has(TOKEN_KEY), false)
})
