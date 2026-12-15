<template>
  <div class="layout" :class="{ collapsed }">
    <!-- 侧边栏 -->
    <aside class="sidebar">
      <div class="logo-area">
        <div class="logo-mark">
          <svg viewBox="0 0 32 32" width="26" height="26" fill="none">
            <path d="M16 3 27 9v14l-11 6-11-6V9l11-6Z" stroke="#4a8dff" stroke-width="1.6" />
            <circle cx="16" cy="16" r="2.6" fill="#7fd4ff" />
            <path d="M16 13.4V7M16 18.6V25M13.4 16H7M18.6 16H25" stroke="#2f7dff" stroke-width="1.2" />
          </svg>
        </div>
        <transition name="fade">
          <div v-show="!collapsed" class="logo-text">
            <div class="logo-title">智慧园区运维</div>
            <div class="logo-sub">PARK O&amp;M PLATFORM</div>
          </div>
        </transition>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="activeMenu"
          :collapse="collapsed"
          :collapse-transition="false"
          background-color="#0c1728"
          text-color="#a7b6cc"
          active-text-color="#ffffff"
          router
          unique-opened
        >
          <template v-for="item in menus" :key="item.key">
            <el-sub-menu v-if="item.children" :index="item.key">
              <template #title>
                <el-icon><component :is="item.icon" /></el-icon>
                <span>{{ item.title }}</span>
              </template>
              <el-menu-item v-for="child in item.children" :key="child.path" :index="child.path">
                <el-icon><component :is="child.icon" /></el-icon>
                <template #title>{{ child.title }}</template>
              </el-menu-item>
            </el-sub-menu>

            <el-menu-item v-else :index="item.path">
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>{{ item.title }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>

      <div class="sidebar-foot" v-show="!collapsed">
        <span class="status-dot online"></span>
        <span>园区网络运行正常</span>
      </div>
    </aside>

    <!-- 主区域 -->
    <div class="main">
      <header class="header">
        <div class="header-left">
          <el-icon class="collapse-btn" @click="toggleCollapse">
            <component :is="collapsed ? 'Expand' : 'Fold'" />
          </el-icon>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="parentTitle && parentTitle !== currentTitle">{{ parentTitle }}</el-breadcrumb-item>
            <el-breadcrumb-item>{{ currentTitle }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <el-tooltip v-if="userStore.hasPermission('screen:view')" content="监控大屏" placement="bottom">
            <el-icon class="action-icon" @click="router.push('/screen')"><FullScreen /></el-icon>
          </el-tooltip>

          <el-popover placement="bottom-end" :width="320" trigger="click" popper-class="notice-popover">
            <template #reference>
              <div class="notice-wrap">
                <el-icon class="action-icon"><Bell /></el-icon>
                <span v-if="unreadCount > 0" class="badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
              </div>
            </template>
            <div class="notice-panel">
              <div class="notice-head">
                <span>实时通知</span>
                <span class="ws-state" :class="connected ? 'on' : 'off'"><i></i>{{ statusText }}</span>
                <el-button link type="primary" size="small" @click="goCenter">消息中心</el-button>
              </div>
              <div v-if="notices.length === 0" class="notice-empty">暂无新消息</div>
              <div v-else class="notice-list">
                <div v-for="n in notices" :key="n.id" class="notice-item" @click="goNotice(n)">
                  <span class="level-dot" :class="n.isRead === 0 ? 'lv-1' : 'lv-4'"></span>
                  <div class="notice-body">
                    <div class="notice-title">{{ n.title }}</div>
                    <div class="notice-meta">{{ n.typeLabel }} · {{ fmt(n.createTime) }}</div>
                  </div>
                </div>
              </div>
            </div>
          </el-popover>

          <div class="divider"></div>

          <el-dropdown trigger="click" @command="handleCommand">
            <div class="user-box">
              <el-avatar :size="30" class="avatar" :src="userStore.avatar || undefined">{{ avatarText }}</el-avatar>
              <div class="user-info">
                <div class="user-name">{{ userStore.realName }}</div>
                <div class="user-role">{{ userStore.roleName }}</div>
              </div>
              <el-icon class="caret"><CaretBottom /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile" :icon="User">个人中心</el-dropdown-item>
                <el-dropdown-item command="password" :icon="Lock">修改密码</el-dropdown-item>
                <el-dropdown-item command="logout" :icon="SwitchButton" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>

    <!-- 全局 AI 助手：登录后所有后台页面可用 -->
    <AiAssistant />

    <el-dialog v-model="pwdVisible" title="修改密码" width="420px">
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="90px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-20 位" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="submitPassword">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { User, Lock, SwitchButton } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { normalizeMenus, findParentTitle } from './menu'
import AiAssistant from '@/components/ai/AiAssistant.vue'
import { changePassword } from '@/api/auth'
import request from '@/api/request'
import { getNotificationPage } from '@/api/notification'
import { useNotificationSocket } from '@/composables/useNotificationSocket'
import { fmt } from '@/utils/alarm'
import { resetDynamicRoutes } from '@/router'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const socket = useNotificationSocket()

const collapsed = ref(localStorage.getItem('park_om_collapsed') === '1')
const notices = ref([])

const menus = computed(() => normalizeMenus(userStore.visibleMenus))
const unreadCount = socket.unread
const connected = socket.connected
const statusText = socket.statusText

const activeMenu = computed(() => route.path)
const currentTitle = computed(() => route.meta.title || '')
const parentTitle = computed(() => findParentTitle(menus.value, route.path))
const avatarText = computed(() => (userStore.realName || 'U').slice(0, 1))

function toggleCollapse() {
  collapsed.value = !collapsed.value
  localStorage.setItem('park_om_collapsed', collapsed.value ? '1' : '0')
}

function goCenter() {
  router.push('/notification/center')
}

function goNotice(n) {
  if (n.isRead === 0) {
    import('@/api/notification').then(({ readNotification }) =>
      readNotification(n.id).then(() => socket.refreshUnread()).catch(() => {}))
  }
  if (n.alarmId) router.push(`/alarm/detail/${n.alarmId}`)
  else if (n.orderId) router.push(`/order/detail/${n.orderId}`)
  else router.push('/notification/center')
}

/* ---------- 修改密码 ---------- */
const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwdFormRef = ref()
const pwdForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度 6-20 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.value.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

async function submitPassword() {
  await pwdFormRef.value.validate(async (valid) => {
    if (!valid) return
    pwdLoading.value = true
    try {
      await changePassword({ oldPassword: pwdForm.value.oldPassword, newPassword: pwdForm.value.newPassword })
      ElMessage.success('密码修改成功，请重新登录')
      pwdVisible.value = false
      await userStore.logout()
      router.push('/login')
    } finally {
      pwdLoading.value = false
    }
  })
}

function handleCommand(cmd) {
  if (cmd === 'password') {
    pwdForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
    pwdVisible.value = true
  } else if (cmd === 'profile') {
    router.push('/profile')
  } else if (cmd === 'logout') {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', { type: 'warning' }).then(async () => {
      await userStore.logout()
      resetDynamicRoutes()
      router.push('/login')
    }).catch(() => {})
  }
}

/* ---------- 告警通知轮询（WebSocket 接入前的降级方案） ---------- */
let timer = null

async function loadNotices() {
  // 消息中心对四类角色都开放，后端强制限定为当前用户自己的消息
  if (!userStore.hasPermission('notification:list')) {
    notices.value = []
    return
  }
  try {
    const res = await getNotificationPage({ page: 1, size: 5 })
    notices.value = res.data?.records || []
  } catch (e) {
    notices.value = []
  }
}

onMounted(() => {
  // 全局单例：登录后在顶栏建立连接，消息中心复用同一连接
  if (userStore.isLogin) socket.start()
  loadNotices()
  timer = setInterval(loadNotices, 45000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped lang="scss">
.layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
}

/* ---------- 侧边栏 ---------- */
.sidebar {
  width: var(--park-sidebar-width);
  flex: none;
  background: var(--park-sidebar-bg);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
  border-right: 1px solid #0a1424;
}

.collapsed .sidebar {
  width: var(--park-sidebar-collapsed);
}

.logo-area {
  height: var(--park-header-height);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  flex: none;
  border-bottom: 1px solid rgba(74, 141, 255, 0.1);
  overflow: hidden;
}

.logo-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}

.logo-text {
  white-space: nowrap;
}

.logo-title {
  font-size: 14.5px;
  font-weight: 700;
  color: #e6efff;
  letter-spacing: 0.6px;
  line-height: 1.2;
}

.logo-sub {
  font-size: 9px;
  color: #4d6484;
  letter-spacing: 1.4px;
  margin-top: 2px;
}

.menu-scroll {
  flex: 1;
  overflow-x: hidden;

  :deep(.el-menu) {
    border-right: none;
  }

  :deep(.el-menu-item),
  :deep(.el-sub-menu__title) {
    height: 44px;
    line-height: 44px;
    font-size: 13.5px;
    margin: 2px 8px;
    border-radius: 5px;
    padding-left: 14px !important;
  }

  :deep(.el-menu-item:hover),
  :deep(.el-sub-menu__title:hover) {
    background-color: #14263f !important;
    color: #dce8fa;
  }

  /* 收起模式：统一宽度/边距/高度，图标用 flex 水平居中，
     覆盖 element 自带的 0 20px 内边距与 64px 宽度假设，消除目录/叶子项错位 */
  :deep(.el-menu--collapse.el-menu) {
    width: var(--park-sidebar-collapsed);
  }

  :deep(.el-menu--collapse .el-menu-item),
  :deep(.el-menu--collapse .el-sub-menu__title) {
    width: 100%;
    margin: 4px 8px;
    height: 44px;
    line-height: 44px;
    padding: 0 !important;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  :deep(.el-menu--collapse .el-menu-item .el-icon),
  :deep(.el-menu--collapse .el-sub-menu__title .el-icon) {
    margin: 0 !important;
    font-size: 18px;
  }

  :deep(.el-menu-item.is-active) {
    background: linear-gradient(90deg, #1e6fff 0%, #1558d6 100%) !important;
    color: #fff !important;
    box-shadow: 0 4px 12px rgba(30, 111, 255, 0.28);
  }

  :deep(.el-sub-menu .el-menu-item) {
    min-width: auto;
    padding-left: 40px !important;
    height: 40px;
    line-height: 40px;
  }

  :deep(.el-sub-menu.is-active > .el-sub-menu__title) {
    color: #fff;
  }
}

.sidebar-foot {
  flex: none;
  height: 38px;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 0 18px;
  font-size: 11.5px;
  color: #55708f;
  border-top: 1px solid rgba(74, 141, 255, 0.08);
  white-space: nowrap;
}

/* ---------- 主区域 ---------- */
.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background: var(--park-bg);
}

.header {
  height: var(--park-header-height);
  flex: none;
  background: #fff;
  border-bottom: 1px solid var(--park-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 18px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.collapse-btn {
  font-size: 18px;
  color: #5b6b82;
  cursor: pointer;
  transition: color 0.15s;

  &:hover {
    color: var(--park-primary);
  }
}

.header-right {
  display: flex;
  align-items: center;
  gap: 6px;
}

.action-icon {
  font-size: 17px;
  color: #5b6b82;
  cursor: pointer;
  padding: 8px;
  border-radius: 6px;
  transition: all 0.15s;
  flex: none;
  width: 33px;
  height: 33px;
  display: grid;
  place-items: center;

  /* 防止 svg 被父级 flex 挤压成细线 */
  :deep(svg) {
    width: 17px;
    height: 17px;
    flex: none;
    min-width: 17px;
  }

  &:hover {
    color: var(--park-primary);
    background: #f0f5ff;
  }
}

.notice-wrap {
  position: relative;
  display: flex;
  align-items: center;
  flex: none;
}

.badge {
  position: absolute;
  top: 2px;
  right: 0;
  min-width: 15px;
  height: 15px;
  padding: 0 3px;
  border-radius: 8px;
  background: var(--park-danger);
  color: #fff;
  font-size: 10px;
  line-height: 15px;
  text-align: center;
  border: 1px solid #fff;
}

.divider {
  width: 1px;
  height: 22px;
  background: var(--park-border);
  margin: 0 8px;
}

.user-box {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 5px 8px;
  border-radius: 6px;
  cursor: pointer;
  transition: background 0.15s;

  &:hover {
    background: #f5f8fd;
  }
}

.avatar {
  background: linear-gradient(135deg, #1e6fff, #0d4fd1);
  font-size: 13px;
  font-weight: 600;
  flex: none;
}

.user-info {
  line-height: 1.25;
}

.user-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--park-text);
}

.user-role {
  font-size: 11px;
  color: var(--park-text-placeholder);
}

.caret {
  font-size: 11px;
  color: #98a5b8;
}

.content {
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
}

/* ---------- 通知面板 ---------- */
.notice-panel {
  .notice-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding-bottom: 10px;
    border-bottom: 1px solid #eef2f8;
    font-size: 13px;
    font-weight: 600;
    color: var(--park-text);
  }

  .notice-empty {
    padding: 26px 0;
    text-align: center;
    color: #a8b4c6;
    font-size: 13px;
  }

  .notice-list {
    max-height: 320px;
    overflow-y: auto;
  }

  .notice-item {
    display: flex;
    gap: 9px;
    padding: 10px 0;
    border-bottom: 1px dashed #f0f4fa;

    &:last-child {
      border-bottom: none;
    }
  }

  .level-dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    margin-top: 6px;
    flex: none;
    background: #f79009;

    &.lv-1 {
      background: #f04438;
    }

    &.lv-2 {
      background: #f79009;
    }

    &.lv-3 {
      background: #17b6d6;
    }
  }

  .notice-title {
    font-size: 13px;
    color: #2b3a52;
    line-height: 1.4;
  }

  .notice-meta {
    font-size: 11.5px;
    color: #98a5b8;
    margin-top: 3px;
  }
}

/* 第六阶段：顶栏 WebSocket 连接状态（不重做顶栏，仅在原有 popover 内扩展） */
.notice-head .ws-state {
  margin-left: auto;
  margin-right: 8px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11px;
  font-weight: 400;
  color: var(--park-text-placeholder);
}
.notice-head .ws-state i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #f04438;
}
.notice-head .ws-state.on i {
  background: #12b76a;
}
.notice-item {
  cursor: pointer;
}
</style>
