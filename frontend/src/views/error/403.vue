<template>
  <div class="forbidden-page">
    <div class="code">403</div>
    <div class="title">没有访问权限</div>
    <div class="desc">
      当前账号（{{ userStore.userInfo?.username || '-' }} / {{ userStore.roleName || '未知角色' }}）
      未被授予访问该页面的权限，如需开通请联系系统管理员。
    </div>
    <div class="actions">
      <el-button @click="$router.back()">返回上一页</el-button>
      <el-button type="primary" @click="goHome">回到首页</el-button>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { firstMenuPath } from '@/router/dynamic'

const router = useRouter()
const userStore = useUserStore()

function goHome() {
  router.push(firstMenuPath(userStore.visibleMenus) || '/dashboard')
}
</script>

<style scoped lang="scss">
.forbidden-page {
  padding: 90px 24px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.code {
  font-family: 'DIN Alternate', 'Consolas', monospace;
  font-size: 76px;
  font-weight: 700;
  line-height: 1;
  color: #d6e2f5;
  letter-spacing: 2px;
}

.title {
  margin-top: 10px;
  font-size: 20px;
  font-weight: 600;
  color: var(--park-text);
}

.desc {
  margin-top: 12px;
  max-width: 520px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--park-text-secondary);
}

.actions {
  margin-top: 26px;
  display: flex;
  gap: 10px;
}
</style>
