/** 在已收到的真实 SSE 内容范围内推进，避免大批文本瞬间跳出。 */
export function advanceAssistantSnapshot(current, target) {
  const full = String(target.content ?? '')
  const shown = String(current?.content ?? '')
  const characters = Array.from(full)
  const prefix = full.startsWith(shown) ? Array.from(shown).length : 0
  const remaining = characters.length - prefix
  const step = Math.max(2, Math.ceil(remaining / 55))
  const content = characters.slice(0, prefix + step).join('')
  return { ...target, content, status: content === full ? target.status : 'PENDING' }
}

/** 独立于网络接收的渲染队列；生成结束后才显示完整状态。 */
export function createAssistantPlayback(initial, publish, isActive, intervalMs = 30) {
  let current = initial
  let target = initial
  let timer = null
  let stopped = false
  let resolveDrain = null

  function completeDrain() {
    if (resolveDrain) { resolveDrain(); resolveDrain = null }
  }

  function tick() {
    timer = null
    if (stopped || !isActive()) { completeDrain(); return }
    if (!target) { completeDrain(); return }
    current = advanceAssistantSnapshot(current, target)
    publish(current)
    if (current.content !== target.content || current.status !== target.status) {
      timer = setTimeout(tick, intervalMs)
    } else {
      completeDrain()
    }
  }

  function offer(snapshot) {
    if (stopped || !isActive() || !snapshot) return
    target = { ...snapshot, content: String(snapshot.content ?? '') }
    if (timer === null) tick()
  }

  function finish(snapshot) {
    offer(snapshot)
    if (stopped || !isActive() || timer === null) return Promise.resolve()
    return new Promise(resolve => { resolveDrain = resolve })
  }

  function cancel({ flush = false } = {}) {
    stopped = true
    if (timer !== null) clearTimeout(timer)
    timer = null
    if (flush && target && isActive()) publish(target)
    completeDrain()
  }

  return { offer, finish, cancel }
}
