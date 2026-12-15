<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">
        我的工单
        <span class="title-desc">{{ scopeDesc }}</span>
      </span>
      <el-button v-if="canCreate" type="primary" :icon="EditPen" @click="router.push('/order/create')">
        提交报修
      </el-button>
    </div>

    <OrderTable scope="mine" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { EditPen } from '@element-plus/icons-vue'
import OrderTable from '@/components/order/OrderTable.vue'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const canCreate = computed(() => userStore.hasPermission('order:create'))

const scopeDesc = computed(() => {
  if (userStore.isEngineer) return '派给我处理的工单，可接单、退回与提交维修结果'
  if (userStore.isAdmin || userStore.isManager) return '我报修或经手的工单'
  return '我提交的报修工单，可查看进度、验收与评价'
})
</script>
