<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">个人中心<span class="title-desc">账号信息与安全设置</span></span>
    </div>

    <div class="profile-grid">
      <!-- 账号信息 -->
      <div class="page-card profile-card">
        <div class="profile-head">
          <el-avatar :size="64" :src="userStore.avatar || undefined" class="avatar">
            {{ (userStore.realName || 'U').slice(0, 1) }}
          </el-avatar>
          <div class="head-main">
            <div class="name">{{ userStore.realName || '-' }}</div>
            <div class="account mono">@{{ userStore.userInfo?.username }}</div>
            <div class="role-tags">
              <el-tag
                v-for="role in userStore.roles"
                :key="role"
                size="small"
                effect="light"
                :type="roleTagType(role)"
              >
                {{ roleLabel(role) }}
              </el-tag>
            </div>
          </div>
        </div>

        <div class="info-list">
          <div class="info-row">
            <span class="label">所属部门</span>
            <span class="value">{{ userStore.userInfo?.deptName || '—' }}</span>
          </div>
          <div class="info-row">
            <span class="label">手机号</span>
            <span class="value mono">{{ userStore.userInfo?.phone || '—' }}</span>
          </div>
          <div class="info-row">
            <span class="label">邮箱</span>
            <span class="value">{{ userStore.userInfo?.email || '—' }}</span>
          </div>
          <div class="info-row">
            <span class="label">账号状态</span>
            <span class="value">
              <span class="status-dot" :class="userStore.userInfo?.status === 1 ? 'online' : 'offline'"></span>
              {{ userStore.userInfo?.status === 1 ? '正常' : '已禁用' }}
            </span>
          </div>
          <div class="info-row">
            <span class="label">最后登录</span>
            <span class="value">{{ userStore.userInfo?.lastLoginTime || '首次登录' }}</span>
          </div>
          <div class="info-row">
            <span class="label">登录 IP</span>
            <span class="value mono">{{ userStore.userInfo?.lastLoginIp || '—' }}</span>
          </div>
        </div>

        <div class="perm-box">
          <div class="perm-head">
            <span>已授予权限</span>
            <span class="perm-count">{{ userStore.permissions.length }} 项</span>
          </div>
          <div class="perm-list">
            <span v-for="perm in userStore.permissions" :key="perm" class="perm-item mono">{{ perm }}</span>
          </div>
        </div>
      </div>

      <!-- 安全设置 -->
      <div class="page-card security-card">
        <div class="card-title">修改密码</div>
        <div class="card-tip">修改成功后当前登录状态会失效，需要使用新密码重新登录。</div>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-width="86px"
          class="pwd-form"
          @keyup.enter="submit"
        >
          <el-form-item label="原密码" prop="oldPassword">
            <el-input v-model="form.oldPassword" type="password" show-password placeholder="请输入当前密码" />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="form.newPassword" type="password" show-password placeholder="6-20 位，建议字母 + 数字" />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input v-model="form.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="submitting" @click="submit">保存并重新登录</el-button>
          </el-form-item>
        </el-form>

        <div class="logout-box">
          <div>
            <div class="card-title">退出登录</div>
            <div class="card-tip">退出后当前 Token 立即失效。</div>
          </div>
          <el-button :icon="SwitchButton" @click="handleLogout">退出登录</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { SwitchButton } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { changePassword } from '@/api/auth'
import { resetDynamicRoutes } from '@/router'

const router = useRouter()
const userStore = useUserStore()

const formRef = ref()
const submitting = ref(false)
const form = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const rules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度需为 6-20 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

const ROLE_LABELS = {
  ADMIN: '系统管理员',
  MANAGER: '园区管理员',
  ENGINEER: '运维工程师',
  USER: '普通用户'
}

function roleLabel(code) {
  return ROLE_LABELS[code] || code
}

function roleTagType(code) {
  return { ADMIN: 'danger', MANAGER: 'warning', ENGINEER: 'success', USER: 'info' }[code] || 'info'
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      await changePassword({ oldPassword: form.oldPassword, newPassword: form.newPassword })
      ElMessage.success('密码修改成功，请使用新密码重新登录')
      await userStore.logout()
      resetDynamicRoutes()
      router.push('/login')
    } finally {
      submitting.value = false
    }
  })
}

function handleLogout() {
  ElMessageBox.confirm('确定要退出登录吗？', '提示', { type: 'warning' })
    .then(async () => {
      await userStore.logout()
      resetDynamicRoutes()
      router.push('/login')
    })
    .catch(() => {})
}
</script>

<style scoped lang="scss">
.profile-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
  gap: 14px;
  align-items: start;
}

.profile-card {
  padding: 22px 24px 24px;
}

.profile-head {
  display: flex;
  gap: 16px;
  align-items: center;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--park-border);
}

.avatar {
  background: linear-gradient(135deg, #1e6fff, #0d4fd1);
  font-size: 24px;
  font-weight: 600;
  flex: none;
}

.name {
  font-size: 19px;
  font-weight: 600;
  color: var(--park-text);
  line-height: 1.3;
}

.account {
  font-size: 12.5px;
  color: var(--park-text-placeholder);
  margin: 3px 0 8px;
}

.role-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.info-list {
  padding: 6px 0 2px;
}

.info-row {
  display: flex;
  align-items: center;
  padding: 11px 0;
  border-bottom: 1px dashed #eef2f8;
  font-size: 13.5px;

  &:last-child {
    border-bottom: none;
  }

  .label {
    width: 96px;
    color: var(--park-text-placeholder);
    flex: none;
  }

  .value {
    color: #2b3a52;
  }
}

.perm-box {
  margin-top: 14px;
  background: #f7f9fc;
  border: 1px solid #e9eff7;
  border-radius: 8px;
  padding: 12px 14px;
}

.perm-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12.5px;
  color: var(--park-text-secondary);
  margin-bottom: 8px;
}

.perm-count {
  color: var(--park-primary);
  font-weight: 600;
}

.perm-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-height: 132px;
  overflow-y: auto;
}

.perm-item {
  font-size: 11.5px;
  color: #4a5c76;
  background: #fff;
  border: 1px solid #e3e9f2;
  border-radius: 4px;
  padding: 2px 7px;
}

.security-card {
  padding: 22px 24px 24px;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--park-text);
}

.card-tip {
  font-size: 12.5px;
  color: var(--park-text-placeholder);
  line-height: 1.7;
  margin: 6px 0 18px;
}

.pwd-form {
  max-width: 420px;
}

.logout-box {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
  padding-top: 18px;
  border-top: 1px solid var(--park-border);
}
</style>
