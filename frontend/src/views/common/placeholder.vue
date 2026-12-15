<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">{{ title }}</span>
    </div>
    <div class="page-card placeholder">
      <div class="ph-icon">
        <el-icon><Tools /></el-icon>
      </div>
      <div class="ph-title">{{ title }}模块建设中</div>
      <div class="ph-desc">
        当前阶段已完成登录认证、RBAC 权限体系与用户管理，本模块将在后续阶段接入真实业务数据。
      </div>
      <div class="ph-actions">
        <el-button type="primary" plain @click="$router.push('/dashboard')">返回首页</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { Tools } from '@element-plus/icons-vue'

const route = useRoute()
const title = computed(() => route.meta.title || '功能模块')
</script>

<style scoped lang="scss">
.placeholder {
  padding: 64px 24px 72px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.ph-icon {
  width: 64px;
  height: 64px;
  border-radius: 16px;
  background: #eef4ff;
  color: var(--park-primary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 30px;
  margin-bottom: 18px;
}

.ph-title {
  font-size: 17px;
  font-weight: 600;
  color: var(--park-text);
  margin-bottom: 8px;
}

.ph-desc {
  font-size: 13px;
  color: var(--park-text-secondary);
  line-height: 1.7;
  max-width: 520px;
}

.ph-actions {
  margin-top: 22px;
}
</style>
