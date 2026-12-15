<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">
        工单列表
        <span class="title-desc">查看权限范围内的工单，并直接完成本角色的流转操作</span>
      </span>
      <el-button v-if="canCreate" type="primary" :icon="EditPen" @click="router.push('/order/create')">
        提交报修
      </el-button>
    </div>

    <OrderTable scope="all" />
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
</script>
