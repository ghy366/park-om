import { reactive, ref, nextTick } from 'vue'

/**
 * AI 流式对话 composable。
 *
 * 为什么不用 EventSource：对话需要 POST body + Authorization 头，EventSource 都做不到，
 * 所以用 fetch + ReadableStream 手动解析 SSE 帧。
 *
 * 关键点：占位的 assistant 消息必须是 reactive 对象，
 * 直接 push 普通对象到 ref 数组里，后续 += 不会触发渲染（“流式有返回但界面空白”的根因）。
 */
export function useAiStream(messages, history, opts = {}) {
  const loading = ref(false)
  const error = ref('')
  let abortCtrl = null

  const endpoint = opts.endpoint || '/api/ai/chat/stream'
  const fallbackEndpoint = opts.fallbackEndpoint || '/api/ai/chat'
  const getToken = opts.getToken || (() => '')
  const getPage = opts.getPage || (() => '')

  function stop() {
    abortCtrl?.abort()
    abortCtrl = null
  }

  function tokenHeaders() {
    const token = getToken()
    return {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: 'Bearer ' + token } : {})
    }
  }

  function buildBody(content, hist) {
    return { message: content, history: hist, page: getPage() }
  }

  async function send(input) {
    const content = (input || '').trim()
    if (!content || loading.value) return
    error.value = ''
    messages.value.push({ role: 'user', content })
    history.value.push({ role: 'user', content })
    if (history.value.length > 16) history.value = history.value.slice(-16)

    const tail = reactive({ role: 'assistant', content: '', reasoning: '', reasoningOpen: false, loading: true, streaming: false })
    messages.value.push(tail)
    loading.value = true
    await nextTick()
    opts.onScroll?.()

    const body = buildBody(content, history.value.slice(0, -1))
    abortCtrl = new AbortController()
    let streamed = false

    try {
      const resp = await fetch(endpoint, {
        method: 'POST',
        headers: tokenHeaders(),
        body: JSON.stringify(body),
        signal: abortCtrl.signal
      })
      if (!resp.ok || !resp.body) throw new Error('HTTP ' + resp.status)
      tail.loading = false
      tail.streaming = true

      const reader = resp.body.getReader()
      const decoder = new TextDecoder()
      let buf = ''
      let finished = false
      while (!finished) {
        const { done, value } = await reader.read()
        if (done) break
        buf += decoder.decode(value, { stream: true })
        const frames = buf.split('\n\n')
        buf = frames.pop() || '' // 末尾可能是半帧，留到下一轮
        for (const frame of frames) {
          const lines = frame.split('\n')
          // Spring 输出 event:delta，冒号后没有空格
          const name = (lines.find((l) => l.startsWith('event:')) || '').slice(6).trim()
          // data: 后只去掉一个可选空格，不要 trim（缩进有意义）
          const data = lines
            .filter((l) => l.startsWith('data:'))
            .map((l) => l.slice(5).replace(/^ /, ''))
            .join('\n')
          if (!name && !data) continue

          if (name === 'meta') {
            try { tail.meta = JSON.parse(data) } catch (e) { tail.meta = null }
            continue
          }
          if (name === 'reasoning') {
            tail.reasoning = (tail.reasoning || '') + data
            tail.reasoningOpen = true
            opts.onScroll?.()
            continue
          }
          if (name === 'error') throw new Error(data || 'AI 服务异常')
          if (name === 'done') {
            tail.reasoningOpen = false
            finished = true
            break
          }
          if (name === 'delta' || (!name && data)) {
            streamed = true
            tail.content += data
            opts.onScroll?.()
          }
        }
      }
      if (!streamed) throw new Error('AI 返回为空')
      tail.streaming = false
      history.value.push({ role: 'assistant', content: tail.content })
    } catch (e) {
      tail.streaming = false
      if (e?.name === 'AbortError') {
        if (streamed && tail.content) history.value.push({ role: 'assistant', content: tail.content })
      } else if (!streamed) {
        // 流式完全不可用 -> 走非流式兜底
        try {
          const resp = await fetch(fallbackEndpoint, {
            method: 'POST',
            headers: tokenHeaders(),
            body: JSON.stringify(body)
          })
          const json = await resp.json()
          const data = json?.data ?? json ?? {}
          if (json?.code && json.code !== 200) throw new Error(json.message || 'AI 服务异常')
          tail.content = data.reply || '（AI 返回为空）'
          tail.meta = data
          history.value.push({ role: 'assistant', content: tail.content })
        } catch (e2) {
          tail.content = '⚠️ AI 服务暂不可用：' + (e2?.message || '未知错误')
          error.value = tail.content
          tail.retryable = true
          if (history.value.length) history.value.pop()
        }
      } else if (tail.content) {
        history.value.push({ role: 'assistant', content: tail.content })
      }
    } finally {
      tail.loading = false
      tail.streaming = false
      loading.value = false
      abortCtrl = null
      opts.onScroll?.()
    }
    return tail
  }

  return { loading, error, send, stop }
}
