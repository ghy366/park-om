<template>
  <div class="order-timeline">
    <el-timeline v-if="processes.length">
      <el-timeline-item
        v-for="item in processes"
        :key="item.id"
        :timestamp="item.createTime"
        placement="top"
        :color="dotColor(item)"
        :hollow="isHollow(item)"
      >
        <div class="tl-card">
          <div class="tl-head">
            <span class="tl-type">{{ item.processTypeLabel }}</span>
            <span v-if="item.oldStatus !== null" class="tl-change">
              {{ item.oldStatusLabel || '—' }}
              <el-icon class="arrow"><Right /></el-icon>
              {{ item.newStatusLabel }}
            </span>
          </div>
          <p v-if="item.content" class="tl-content">{{ item.content }}</p>
          <div class="tl-meta">
            <span>{{ item.operatorName }}</span>
            <span v-if="item.operatorRoleLabel" class="role">{{ item.operatorRoleLabel }}</span>
            <span v-if="item.costMinutes !== null && item.costMinutes !== undefined" class="cost">
              耗时 {{ formatCost(item.costMinutes) }}
            </span>
          </div>
        </div>
      </el-timeline-item>
    </el-timeline>
    <el-empty v-else description="暂无流转记录" :image-size="70" />
  </div>
</template>

<script setup>
import { Right } from '@element-plus/icons-vue'

defineProps({
  processes: { type: Array, default: () => [] }
})

const COLOR_MAP = {
  1: '#1e6fff',
  2: '#12b76a',
  3: '#f04438',
  4: '#7a5af8',
  5: '#1e6fff',
  6: '#17b6d6',
  7: '#17b6d6',
  8: '#12b76a',
  9: '#f79009',
  10: '#d97706',
  11: '#98a5b8'
}

const dotColor = (item) => COLOR_MAP[item.processType] || '#c3ccda'

const isHollow = (item) => [9, 11].includes(item.processType)

const formatCost = (minutes) => {
  if (minutes < 60) return `${minutes} 分钟`
  const hour = Math.floor(minutes / 60)
  const rest = minutes % 60
  return rest ? `${hour} 小时 ${rest} 分` : `${hour} 小时`
}
</script>

<style scoped>
.order-timeline {
  padding: 4px 2px 0;
}

.tl-card {
  padding: 10px 12px;
  border-radius: 6px;
  background: #f7f9fc;
  border: 1px solid var(--park-border);
}

.tl-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.tl-type {
  font-size: 13px;
  font-weight: 600;
  color: var(--park-text);
}

.tl-change {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  color: var(--park-text-secondary);
  background: #fff;
  border: 1px solid var(--park-border);
  border-radius: 3px;
  padding: 1px 6px;
}

.arrow {
  font-size: 10px;
  color: var(--park-text-placeholder);
}

.tl-content {
  margin: 6px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--park-text-secondary);
  word-break: break-all;
}

.tl-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 6px;
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}

.tl-meta .role {
  padding: 0 5px;
  border-radius: 3px;
  background: #eaf2ff;
  color: #1a5fd0;
}

.tl-meta .cost {
  color: #0b7c93;
}

:deep(.el-timeline-item__timestamp) {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}
</style>
