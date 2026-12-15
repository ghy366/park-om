<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">消息通知中心
        <span class="title-desc">数据库为可靠消息源，WebSocket 仅负责实时提醒</span>
      </span>
      <div class="head-actions">
        <div class="ws-badge" :class="connected ? 'on' : 'off'">
          <span class="dot"></span>{{ statusText }}
        </div>
        <el-button type="primary" plain @click="readAll">一键已读</el-button>
      </div>
    </div>

    <div class="notice-card">
      <el-tabs v-model="tab" @tab-change="reload">
        <el-tab-pane label="全部消息" name="all" />
        <el-tab-pane :label="`未读消息 (${unread})`" name="unread" />
        <el-tab-pane label="告警通知" name="alarm" />
        <el-tab-pane label="工单通知" name="order" />
      </el-tabs>

      <div class="notice-list" v-loading="loading">
        <div v-for="n in rows" :key="n.id" class="notice-item" :class="{ unread: n.isRead === 0 }" @click="open(n)">
          <div class="item-icon" :style="{ background: toneBg(n.notifyType) }"><el-icon><component :is="iconOf(n.notifyType)" /></el-icon></div>
          <div class="item-body">
            <div class="item-title">
              <span class="unread-dot" v-if="n.isRead === 0"></span>{{ n.title }}
              <el-tag size="small" effect="plain">{{ n.typeLabel }}</el-tag>
              <el-tag v-if="n.isMock === 1" size="small" type="warning" effect="plain">MOCK</el-tag>
            </div>
            <div class="item-content">{{ n.content }}</div>
            <div class="item-meta">{{ fmt(n.createTime) }}<span v-if="n.readTime"> · 已读 {{ fmt(n.readTime) }}</span></div>
          </div>
          <div class="item-actions">
            <el-button v-if="n.isRead === 0" link type="primary" size="small" @click.stop="read(n)">标为已读</el-button>
            <el-button link type="danger" size="small" @click.stop="remove(n)">删除</el-button>
          </div>
        </div>
        <el-empty v-if="!loading && !rows.length" description="暂无消息" :image-size="70" />
      </div>
      <div class="pager"><el-pagination v-model:current-page="page" v-model:page-size="size" :total="total"
        :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="load" /></div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell, WarningFilled, CircleCheck, Tickets, Refresh, InfoFilled } from '@element-plus/icons-vue'
import { getNotificationPage, readNotification, readAllNotifications, deleteNotification } from '@/api/notification'
import { useNotificationSocket } from '@/composables/useNotificationSocket'
import { fmt } from '@/utils/alarm'

const router = useRouter()
const socket = useNotificationSocket()
const connected = socket.connected; const statusText = socket.statusText
const unread = socket.unread
const tab = ref('all'); const rows = ref([]); const total = ref(0)
const page = ref(1); const size = ref(10); const loading = ref(false)

function params() {
  const p = { page: page.value, size: size.value }
  if (tab.value === 'unread') p.isRead = 0
  if (tab.value === 'alarm') p.notifyType = 'NEW_ALARM'
  if (tab.value === 'order') p.notifyType = 'ORDER_STATUS'
  return p
}
async function load() {
  loading.value = true
  try { const res = await getNotificationPage(params()); rows.value = res.data?.records || []; total.value = res.data?.total || 0 }
  finally { loading.value = false }
}
function reload() { page.value = 1; load() }
async function read(n) { await readNotification(n.id); await load(); socket.refreshUnread() }
async function readAll() { const res = await readAllNotifications(); ElMessage.success(`已标记 ${res.data || 0} 条为已读`); await load(); socket.refreshUnread() }
async function remove(n) { await deleteNotification(n.id); await load(); socket.refreshUnread() }
function open(n) {
  if (n.isRead === 0) readNotification(n.id).then(() => socket.refreshUnread()).catch(() => {})
  if (n.alarmId) router.push(`/alarm/detail/${n.alarmId}`)
  else if (n.orderId) router.push(`/order/detail/${n.orderId}`)
}
const iconOf = (t) => ({ URGENT_ALARM: WarningFilled, ALARM_RECOVER: CircleCheck, NEW_ALARM: Bell,
  ORDER_CREATED: Tickets, ORDER_STATUS: Refresh, ORDER_VERIFY: CircleCheck, SYSTEM: InfoFilled }[t] || Bell)
const toneBg = (t) => ({ URGENT_ALARM: '#fee4e2', ALARM_RECOVER: '#d1fadf', NEW_ALARM: '#d1e9ff',
  ORDER_CREATED: '#e4e7ff', ORDER_STATUS: '#e4e7ff', ORDER_VERIFY: '#d1fadf', SYSTEM: '#eef2f8' }[t] || '#eef2f8')
let offMessage = null
onMounted(() => {
  socket.start()
  load()
  // 实时提醒到达时同步刷新列表，DB 仍是可靠来源
  offMessage = socket.onMessage(() => load())
})
onUnmounted(() => { if (offMessage) offMessage() })
</script>

<style scoped>
.head-actions { display: flex; align-items: center; gap: 12px; }
.ws-badge { display: flex; align-items: center; gap: 6px; font-size: 12px; padding: 5px 10px; border-radius: 14px; border: 1px solid var(--park-border); }
.ws-badge .dot { width: 7px; height: 7px; border-radius: 50%; background: #98a5b8; }
.ws-badge.on .dot { background: #12b76a; box-shadow: 0 0 0 3px rgba(18,183,106,.15); }
.ws-badge.off .dot { background: #f04438; }
.notice-card { background: #fff; border: 1px solid var(--park-border); border-radius: 10px; padding: 8px 16px 16px; box-shadow: var(--park-shadow); }
.notice-item { display: flex; align-items: flex-start; gap: 12px; padding: 14px 10px; border-bottom: 1px solid #eef2f8; cursor: pointer; }
.notice-item:hover { background: #f8fbff; }
.notice-item.unread { background: #f5f9ff; }
.item-icon { width: 34px; height: 34px; flex: none; display: grid; place-items: center; border-radius: 8px; color: #1e6fff; }
.item-body { flex: 1; min-width: 0; }
.item-title { display: flex; align-items: center; gap: 8px; font-size: 13.5px; font-weight: 600; color: var(--park-text); }
.unread-dot { width: 7px; height: 7px; border-radius: 50%; background: #f04438; flex: none; }
.item-content { font-size: 12.5px; color: var(--park-text-secondary); margin-top: 6px; line-height: 1.6; }
.item-meta { font-size: 11.5px; color: var(--park-text-placeholder); margin-top: 6px; }
.item-actions { flex: none; }
.pager { display: flex; justify-content: flex-end; margin-top: 14px; }
</style>
