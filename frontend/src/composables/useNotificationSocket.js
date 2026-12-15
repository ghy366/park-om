import { ref, computed } from 'vue'
import { ElNotification } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { getUnreadCount, getNotificationPage } from '@/api/notification'

/**
 * 全局单例 WebSocket 通道（浏览器原生 API，无额外依赖）。
 * - 握手 token 走 URL query，由后端 JwtHandshakeInterceptor 校验。
 * - 断线指数退避重连，重连后 PULL(lastId) 从 DB 补拉断线期间消息。
 * - DB 是可靠来源；本通道只负责实时提醒与未读数刷新。
 */
const connected = ref(false)
const unread = ref(0)
const lastMessage = ref(null)
const reconnecting = ref(false)
const listeners = new Set()

let ws = null
let retry = 0
let timer = null
let manualClose = false
let lastId = Number(sessionStorage.getItem('park_om_last_notify_id') || 0)
let started = false

const statusText = computed(() => connected.value ? '实时连接' : (reconnecting.value ? '重连中' : '已断开'))

function emit(msg) {
  lastMessage.value = msg
  listeners.forEach((fn) => { try { fn(msg) } catch (e) { /* 单个订阅者异常不影响其他 */ } })
}

function url() {
  const proto = location.protocol === 'https:' ? 'wss' : 'ws'
  const token = useUserStore().token
  return `${proto}://${location.host}/api/ws/notify?token=${encodeURIComponent(token || '')}`
}

function send(obj) {
  if (ws && ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify(obj))
}

function refreshUnread() {
  return getUnreadCount().then((res) => { unread.value = res.data || 0 }).catch(() => {})
}

/** 断线补偿：从数据库按增量 ID 补拉 */
function pullUnread() {
  return getNotificationPage({ page: 1, size: 20, isRead: 0 })
    .then((res) => {
      const rows = res.data?.records || []
      if (rows.length) {
        const maxId = Math.max(...rows.map((r) => r.id))
        lastId = Math.max(lastId, maxId)
        sessionStorage.setItem('park_om_last_notify_id', String(lastId))
      }
      return rows
    }).catch(() => [])
}

function connect() {
  const token = useUserStore().token
  if (!token || manualClose) return
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return
  try {
    ws = new WebSocket(url())
  } catch (e) {
    scheduleReconnect()
    return
  }
  ws.onopen = () => {
    connected.value = true
    reconnecting.value = false
    retry = 0
    send({ type: 'PULL', lastId })
    send({ type: 'SUBSCRIBE', userId: Number(useUserStore().userInfo?.id || 0) })
    refreshUnread()
  }
  ws.onmessage = (evt) => {
    let msg
    try { msg = JSON.parse(evt.data) } catch (e) { return }
    if (msg.type === 'NOTIFICATION') {
      const d = msg.data || {}
      unread.value += 1
      lastId = Math.max(lastId, Number(d.id || 0))
      sessionStorage.setItem('park_om_last_notify_id', String(lastId))
      emit(d)
      ElNotification({
        title: d.title || '新通知',
        message: d.content || '',
        type: d.notifyType === 'URGENT_ALARM' ? 'error' : (d.notifyType === 'ALARM_RECOVER' ? 'success' : 'info'),
        duration: 4500
      })
    } else if (msg.type === 'REPLAY') {
      // 断线期间消息已由后端从库里补发，这里只刷新计数，避免重复弹窗
      const rows = msg.data || []
      if (rows.length) {
        lastId = Math.max(lastId, ...rows.map((r) => Number(r.id || 0)))
        sessionStorage.setItem('park_om_last_notify_id', String(lastId))
      }
      refreshUnread()
    } else if (msg.type === 'CONNECTED') {
      refreshUnread()
    }
  }
  ws.onclose = () => {
    connected.value = false
    if (!manualClose) scheduleReconnect()
  }
  ws.onerror = () => { connected.value = false }
}

function scheduleReconnect() {
  if (manualClose || timer) return
  reconnecting.value = true
  retry = Math.min(retry + 1, 6)
  const delay = Math.min(1000 * Math.pow(2, retry - 1), 30000)
  timer = setTimeout(() => { timer = null; connect() }, delay)
}

function disconnect() {
  manualClose = true
  if (timer) { clearTimeout(timer); timer = null }
  if (ws) { try { ws.close() } catch (e) { /* ignore */ } }
  ws = null
  connected.value = false
}

function start() {
  if (started) return
  started = true
  manualClose = false
  connect()
  refreshUnread()
  // 心跳 + HTTP 兜底轮询（WS 不可用时仍能拿到未读数）
  setInterval(() => {
    if (connected.value) send({ type: 'PING' })
    else if (!manualClose) refreshUnread()
  }, 30000)
  setInterval(() => { if (!manualClose) refreshUnread() }, 60000)
}

export function useNotificationSocket() {
  return {
    connected, unread, statusText, lastMessage, reconnecting,
    start, connect, disconnect, pullUnread, refreshUnread,
    onMessage(fn) { listeners.add(fn); return () => listeners.delete(fn) }
  }
}
