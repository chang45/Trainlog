/** 按 SSE 帧读取 UTF-8 字节流，兼容分包、CRLF、多行 data 和心跳。 */
export async function readSseMessages(stream, onMessage) {
  const reader = stream.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  let event = 'message'
  let data = []

  function processLine(line) {
    if (line.endsWith('\r')) line = line.slice(0, -1)
    if (!line) {
      const stop = data.length && onMessage({ event, data: data.join('\n') }) === false
      event = 'message'
      data = []
      return stop
    }
    if (line.startsWith(':')) return false
    const colon = line.indexOf(':')
    const field = colon < 0 ? line : line.slice(0, colon)
    let value = colon < 0 ? '' : line.slice(colon + 1)
    if (value.startsWith(' ')) value = value.slice(1)
    if (field === 'event') event = value || 'message'
    if (field === 'data') data.push(value)
    return false
  }

  try {
    while (true) {
      const { done, value } = await reader.read()
      buffer += done ? decoder.decode() : decoder.decode(value, { stream: true })
      let newline
      while ((newline = buffer.indexOf('\n')) !== -1) {
        const line = buffer.slice(0, newline)
        buffer = buffer.slice(newline + 1)
        if (processLine(line)) return
      }
      if (done) return // 未完整接收的帧不提交，重连后获取服务端完整快照
    }
  } finally {
    try { await reader.cancel() } catch { /* 连接已断开 */ }
    reader.releaseLock()
  }
}
