<template>
  <div class="page-container">
    <!-- 欢迎 + 运行状态 -->
    <div class="hero">
      <div class="hero-top">
        <div>
          <div class="greeting">{{ greeting }}，{{ userStore.realName }}</div>
          <div class="sub">当前角色：<b>{{ userStore.roleName }}</b><span class="dot">·</span>系统时间：<span class="mono">{{ now }}</span></div>
        </div>
        <div class="hero-badge"><span class="status-dot online"></span>服务运行中</div>
      </div>
      <div class="health-row">
        <span v-for="h in healthItems" :key="h.label" class="health-pill">
          <i :class="h.state"></i>{{ h.label }}<b>{{ h.value }}</b>
        </span>
      </div>
    </div>

    <div class="grid-main">
      <!-- 工单动态 -->
      <div class="page-card wb-card wb-orders">
        <div class="wb-head">
          <div>
            <div class="wb-title">{{ orderMeta.title }}</div>
            <div class="wb-sub">{{ orderMeta.desc }}</div>
          </div>
          <el-button v-if="orderMeta.link" link type="primary" @click="router.push(orderMeta.link)">
            查看全部<el-icon class="go-icon"><ArrowRight /></el-icon>
          </el-button>
        </div>

        <div v-loading="orderLoading" class="order-list">
          <div v-if="!orderLoading && orders.length === 0" class="wb-empty">
            <el-icon><Box /></el-icon>
            <span>{{ orderMeta.empty }}</span>
            <el-button v-if="canCreate" type="primary" plain size="small" @click="router.push('/order/create')">立即报修</el-button>
          </div>
          <div v-for="o in orders" :key="o.id" class="order-item" @click="openOrder(o)">
            <span class="order-bar" :style="{ background: statusColor(o.status) }"></span>
            <div class="order-main">
              <div class="order-title">
                {{ o.title }}
                <span v-if="o.overdue" class="overdue">已超时</span>
              </div>
              <div class="order-meta">
                <span class="mono">{{ o.orderNo }}</span>
                <span class="sep">·</span>{{ o.buildingName || '未指定楼宇' }}
                <span class="sep">·</span>{{ fmtShort(o.createTime) }}
                <template v-if="o.engineerName"><span class="sep">·</span>工程师 {{ o.engineerName }}</template>
              </div>
            </div>
            <el-tag size="small" effect="light" :type="statusTagType(o.status)">{{ o.statusLabel }}</el-tag>
          </div>
        </div>
      </div>

      <!-- 快捷入口：按角色取最常用 -->
      <div class="page-card wb-card wb-quick">
        <div class="wb-head">
          <div>
            <div class="wb-title">快捷入口</div>
            <div class="wb-sub">{{ quickDesc }}</div>
          </div>
        </div>
        <div class="quick-list">
          <div v-for="(q, i) in quickLinks" :key="q.path" class="quick-row" :class="{ primary: i === 0 }" @click="router.push(q.path)">
            <span class="quick-icon"><el-icon><component :is="q.icon" /></el-icon></span>
            <div class="quick-text">
              <span class="quick-label">{{ q.label }}</span>
              <span class="quick-desc">{{ q.desc }}</span>
            </div>
            <el-icon class="quick-arrow"><ArrowRight /></el-icon>
          </div>
          <div v-if="quickLinks.length === 0" class="wb-empty small">当前角色暂无快捷入口</div>
        </div>
      </div>
    </div>

    <!-- 最新消息 -->
    <div v-if="canNotice" class="page-card wb-card wb-notice">
      <div class="wb-head">
        <div>
          <div class="wb-title">最新消息</div>
          <div class="wb-sub">告警、工单流转与系统通知</div>
        </div>
        <el-button link type="primary" @click="router.push('/notification/center')">
          全部消息<el-icon class="go-icon"><ArrowRight /></el-icon>
        </el-button>
      </div>
      <div v-if="notices.length === 0" class="wb-empty small">暂无新消息</div>
      <div v-else class="notice-grid">
        <div v-for="n in notices" :key="n.id" class="notice-cell" @click="openNotice(n)">
          <div class="notice-top">
            <span class="notice-type">{{ n.typeLabel }}</span>
            <span class="notice-time">{{ fmtShort(n.createTime) }}</span>
            <span v-if="n.isRead === 0" class="unread-dot"></span>
          </div>
          <div class="notice-title">{{ n.title }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { myOrders, pageOrders } from '@/api/order'
import { getNotificationPage } from '@/api/notification'
import { fmtShort } from '@/utils/alarm'
import { isMenuAllowed } from '@/config/roleMenu'
import request from '@/api/request'

const router = useRouter()
const userStore = useUserStore()
const now = ref('')
const health = ref(null)

const can = (p) => userStore.hasPermission(p)
const canCreate = computed(() => can('order:create'))
const canNotice = computed(() => can('notification:list'))

let clockTimer = null

function tick() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  now.value = `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '凌晨好'
  if (h < 12) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const healthItems = computed(() => [
  { label: '后端服务', value: health.value?.status || '检测中', state: health.value ? (health.value.status === 'UP' ? 'ok' : 'bad') : 'idle' },
  { label: '数据库', value: health.value?.database || '检测中', state: health.value ? (health.value.database === 'UP' ? 'ok' : 'bad') : 'idle' },
  { label: '前端工程', value: 'RUNNING', state: 'ok' },
  { label: '接口文档', value: 'OPENAPI', state: 'ok' }
])

/* ---------- 工单动态 ---------- */
const orderLoading = ref(false)
const orders = ref([])

/** 管理员/园区管理看全量最新工单，工程师与普通用户看自己的工单 */
const orderAll = computed(() => userStore.isAdmin || userStore.isManager)

const orderMeta = computed(() => {
  if (orderAll.value) {
    return { title: '最新工单', desc: '园区范围内最近提交的工单进展', link: can('order:list') ? '/order/list' : '', empty: '暂无工单数据' }
  }
  if (userStore.isEngineer) {
    return { title: '我的工单', desc: '派给我处理的工单，按提交时间倒序', link: can('order:mine') ? '/order/mine' : '', empty: '暂时没有派给你的工单' }
  }
  return { title: '我的报修', desc: '我提交的报修工单与处理进度', link: can('order:mine') ? '/order/mine' : '', empty: '还没有提交过报修' }
})

const STATUS_TAG = { 10: 'warning', 20: 'warning', 30: 'info', 40: 'primary', 50: 'warning', 60: 'success', 70: 'danger', 80: 'info', 90: 'danger' }
const STATUS_COLOR = { 10: '#f79009', 20: '#f79009', 30: '#7cabff', 40: '#1e6fff', 50: '#17b6d6', 60: '#12b76a', 70: '#f04438', 80: '#98a5b8', 90: '#f04438' }
const statusTagType = (s) => STATUS_TAG[s] || 'info'
const statusColor = (s) => STATUS_COLOR[s] || '#98a5b8'

async function loadOrders() {
  if (orderAll.value ? !can('order:list') : !can('order:mine')) return
  orderLoading.value = true
  try {
    const res = orderAll.value ? await pageOrders({ page: 1, size: 5 }) : await myOrders({ page: 1, size: 5 })
    orders.value = res.data?.records || []
  } catch (e) {
    orders.value = []
  } finally {
    orderLoading.value = false
  }
}

function openOrder(o) {
  if (can('order:detail')) router.push(`/order/detail/${o.id}`)
}

/* ---------- 快捷入口（按角色取最常用，仍按权限兜底过滤） ---------- */
const QUICK_BY_ROLE = {
  USER: [
    { perm: 'order:create', label: '提交报修', desc: '填写故障信息，快速上报', icon: 'EditPen', path: '/order/create' },
    { perm: 'order:mine', label: '我的工单', desc: '跟踪进度、验收与评价', icon: 'Document', path: '/order/mine' },
    { perm: 'notification:list', label: '消息中心', desc: '查看工单与告警通知', icon: 'Message', path: '/notification/center' },
    { label: '个人中心', desc: '维护个人信息与密码', icon: 'User', path: '/profile' }
  ],
  ENGINEER: [
    { perm: 'order:workbench', label: '工程师工作台', desc: '接单、维修与提交结果', icon: 'Tools', path: '/order/workbench' },
    { perm: 'order:mine', label: '我的工单', desc: '派给我的工单与进度', icon: 'Document', path: '/order/mine' },
    { perm: 'alarm:list', label: '故障告警', desc: '查看设备告警并处理', icon: 'Warning', path: '/alarm/list' },
    { perm: 'park:device:list', label: '设备管理', desc: '设备档案与运行状态', icon: 'Platform', path: '/device/list' },
    { perm: 'notification:list', label: '消息中心', desc: '查看工单与告警通知', icon: 'Message', path: '/notification/center' }
  ],
  MANAGER: [
    { perm: 'order:review', label: '审核派单', desc: '审核报修并派发工单', icon: 'Stamp', path: '/order/review' },
    { perm: 'order:stats', label: '工单总览', desc: '工单流转与效率看板', icon: 'DataAnalysis', path: '/order/dashboard' },
    { perm: 'alarm:list', label: '故障告警', desc: '查看设备告警并处理', icon: 'Warning', path: '/alarm/list' },
    { perm: 'park:device:list', label: '设备管理', desc: '设备档案与运行状态', icon: 'Platform', path: '/device/list' },
    { perm: 'notification:list', label: '消息中心', desc: '查看工单与告警通知', icon: 'Message', path: '/notification/center' }
  ],
  ADMIN: [
    { perm: 'system:user:list', label: '用户管理', desc: '账号、角色与状态管理', icon: 'User', path: '/system/user' },
    { perm: 'system:role:list', label: '角色权限', desc: '角色与菜单权限分配', icon: 'Key', path: '/system/role' },
    { perm: 'system:config:list', label: '系统配置', desc: '运行参数与功能开关', icon: 'Tools', path: '/system/config' },
    { perm: 'system:log:list', label: '操作日志', desc: '操作与登录审计记录', icon: 'Memo', path: '/system/log' },
    { perm: 'screen:view', label: '监控大屏', desc: '园区实时态势大屏', icon: 'DataBoard', path: '/screen' }
  ]
}

const roleKey = computed(() => {
  if (userStore.isAdmin) return 'ADMIN'
  if (userStore.isManager) return 'MANAGER'
  if (userStore.isEngineer) return 'ENGINEER'
  return 'USER'
})

const quickDesc = computed(() => ({
  USER: '报修与查询进度最常用',
  ENGINEER: '接单维修与告警处理最常用',
  MANAGER: '审核派单与运行态势最常用',
  ADMIN: '账号权限与系统运维最常用'
}[roleKey.value] || ''))

const quickLinks = computed(() => (QUICK_BY_ROLE[roleKey.value] || [])
  .filter((q) => !q.perm || can(q.perm))
  .filter((q) => isMenuAllowed(userStore.roleNum, q.path)))

/* ---------- 最新消息 ---------- */
const notices = ref([])

async function loadNotices() {
  if (!can('notification:list')) return
  try {
    const res = await getNotificationPage({ page: 1, size: 4 })
    notices.value = res.data?.records || []
  } catch (e) {
    notices.value = []
  }
}

function openNotice(n) {
  if (n.orderId && can('order:detail')) router.push(`/order/detail/${n.orderId}`)
  else if (n.alarmId && can('alarm:detail')) router.push(`/alarm/detail/${n.alarmId}`)
  else router.push('/notification/center')
}

onMounted(async () => {
  tick()
  clockTimer = setInterval(tick, 1000)
  try {
    const res = await request.get('/health')
    health.value = res.data
  } catch (e) {
    health.value = { status: 'DOWN', database: 'DOWN' }
  }
  loadOrders()
  loadNotices()
})

onUnmounted(() => {
  if (clockTimer) clearInterval(clockTimer)
})
</script>

<style scoped lang="scss">
/* ---------- 欢迎卡 ---------- */
.hero {
  position: relative;
  overflow: hidden;
  background: linear-gradient(120deg, #0f2a52 0%, #123a6b 55%, #16508f 100%);
  border-radius: var(--park-radius-lg);
  padding: 22px 26px;
  color: #fff;
  margin-bottom: 14px;

  &::after {
    content: '';
    position: absolute;
    right: -40px;
    top: -70px;
    width: 240px;
    height: 240px;
    border: 1px solid rgba(120, 175, 255, 0.16);
    border-radius: 50%;
  }
}

.hero-top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
}

.greeting {
  font-size: 21px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.sub {
  margin-top: 7px;
  font-size: 12.5px;
  color: #a9c4e6;

  b {
    color: #d9e9ff;
    font-weight: 600;
  }

  .dot {
    margin: 0 8px;
    color: #4d719f;
  }
}

.hero-badge {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: #cfe2f7;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(140, 190, 255, 0.24);
  padding: 6px 13px;
  border-radius: 20px;
  white-space: nowrap;
}

.health-row {
  position: relative;
  z-index: 1;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 16px;
}

.health-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 11px;
  border-radius: 6px;
  font-size: 11.5px;
  color: #9db6d6;
  background: rgba(9, 24, 45, 0.35);
  border: 1px solid rgba(110, 160, 225, 0.16);

  b {
    color: #e4eeff;
    font-family: 'Consolas', 'Roboto Mono', monospace;
    font-weight: 600;
    letter-spacing: 0.3px;
  }

  i {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: #98a5b8;

    &.ok {
      background: #12b76a;
      box-shadow: 0 0 0 3px rgba(18, 183, 106, 0.16);
    }

    &.bad {
      background: #f04438;
      box-shadow: 0 0 0 3px rgba(240, 68, 56, 0.16);
    }
  }
}

/* ---------- 主网格 ---------- */
.grid-main {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(0, 1fr);
  gap: 14px;
  margin-bottom: 14px;
  align-items: stretch;
}

.wb-card {
  padding: 16px 18px;
}

.wb-orders {
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.wb-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}

.wb-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--park-text);
}

.wb-sub {
  margin-top: 4px;
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}

.go-icon {
  margin-left: 2px;
  font-size: 12px;
}

/* ---------- 工单列表 ---------- */
.order-list {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-height: 190px;
}

.order-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 10px 10px 0;
  border-bottom: 1px solid #f1f5fa;
  cursor: pointer;
  transition: background 0.15s;

  &:last-child {
    border-bottom: none;
  }

  &:hover {
    background: #f7faff;
  }
}

.order-bar {
  width: 3px;
  height: 28px;
  border-radius: 2px;
  flex: none;
  margin-left: 2px;
}

.order-main {
  flex: 1;
  min-width: 0;
}

.order-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--park-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.overdue {
  margin-left: 6px;
  padding: 1px 5px;
  border-radius: 3px;
  font-size: 10.5px;
  color: var(--park-danger);
  background: rgba(240, 68, 56, 0.1);
}

.order-meta {
  margin-top: 4px;
  font-size: 11.5px;
  color: var(--park-text-placeholder);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sep {
  margin: 0 5px;
}

/* ---------- 快捷入口 ---------- */
.wb-quick {
  display: flex;
  flex-direction: column;
}

.quick-list {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.quick-row {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 9px 11px;
  border-radius: 8px;
  border: 1px solid #eef2f8;
  background: #fbfcfe;
  cursor: pointer;
  transition: all 0.15s;

  &:hover {
    border-color: #c9daff;
    background: #f2f7ff;
    transform: translateX(2px);

    .quick-arrow {
      color: var(--park-primary);
      opacity: 1;
    }
  }

  &.primary {
    background: linear-gradient(120deg, #eef5ff 0%, #f7fbff 100%);
    border-color: #d6e6ff;

    .quick-icon {
      background: linear-gradient(135deg, #1e6fff, #4a8dff);
      color: #fff;
      box-shadow: 0 3px 8px rgba(30, 111, 255, 0.28);
    }

    .quick-label {
      color: var(--park-primary-dark);
      font-weight: 600;
    }
  }
}

.quick-icon {
  width: 30px;
  height: 30px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: #eff3f9;
  color: #5b6b82;
  font-size: 15px;
  transition: all 0.15s;
}

.quick-text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.quick-label {
  font-size: 12.5px;
  font-weight: 500;
  color: var(--park-text);
  white-space: nowrap;
}

.quick-desc {
  font-size: 11px;
  color: var(--park-text-placeholder);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.quick-arrow {
  font-size: 12px;
  color: #c8d3e2;
  opacity: 0.7;
  flex: none;
  transition: all 0.15s;
}

/* ---------- 最新消息 ---------- */
.wb-notice {
  padding: 16px 18px 18px;
}

.notice-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 10px;
}

.notice-cell {
  position: relative;
  padding: 11px 12px;
  border: 1px solid #eef2f8;
  border-radius: 8px;
  background: #fbfcfe;
  cursor: pointer;
  transition: all 0.15s;

  &:hover {
    border-color: #c9daff;
    background: #f7faff;
  }
}

.notice-top {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.notice-type {
  font-size: 11px;
  color: var(--park-primary);
  background: rgba(30, 111, 255, 0.08);
  padding: 1px 6px;
  border-radius: 3px;
  white-space: nowrap;
}

.notice-time {
  font-size: 11px;
  color: var(--park-text-placeholder);
  margin-left: auto;
  white-space: nowrap;
}

.unread-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--park-danger);
  flex: none;
}

.notice-title {
  font-size: 12px;
  line-height: 1.5;
  color: var(--park-text);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* ---------- 空状态 ---------- */
.wb-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 30px 0;
  color: var(--park-text-placeholder);
  font-size: 12.5px;

  .el-icon {
    font-size: 26px;
    color: #c8d3e2;
  }

  &.small {
    padding: 24px 0;
    font-size: 12px;
  }
}

.mono {
  font-family: 'Consolas', 'Roboto Mono', monospace;
}

@media (max-width: 1180px) {
  .grid-main {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
