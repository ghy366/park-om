<template>
  <div class="table-card">
    <el-table v-loading="loading" :data="rows" stripe row-key="id" :empty-text="emptyText">
      <el-table-column label="工单编号" width="170">
        <template #default="{ row }">
          <span class="mono-link" @click="$emit('detail', row)">{{ row.orderNo }}</span>
        </template>
      </el-table-column>

      <el-table-column label="工单标题" min-width="240" show-overflow-tooltip>
        <template #default="{ row }">
          <div class="cell-title">{{ row.title }}</div>
          <div class="cell-sub">
            <span class="type-chip">{{ row.faultTypeName || '未分类' }}</span>
            <span class="reporter">报修人 {{ row.reporterName }}</span>
            <span v-if="row.overdue" class="overdue">已逾期</span>
          </div>
        </template>
      </el-table-column>

      <el-table-column label="关联设备" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">
          <div v-if="row.deviceName" class="cell-device">
            <span>{{ row.deviceName }}</span>
            <span class="mono">{{ row.deviceIp || row.deviceCode }}</span>
          </div>
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>

      <el-table-column label="楼宇" width="108">
        <template #default="{ row }">{{ row.buildingName || '—' }}</template>
      </el-table-column>

      <el-table-column label="优先级" width="80" align="center">
        <template #default="{ row }">
          <PriorityTag :priority="row.priority" />
        </template>
      </el-table-column>

      <el-table-column label="状态" width="96" align="center">
        <template #default="{ row }">
          <StatusTag :status="row.status" />
        </template>
      </el-table-column>

      <el-table-column label="提交时间" width="156">
        <template #default="{ row }">
          <span class="time-text">{{ row.createTime }}</span>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="128" fixed="right">
        <template #default="{ row }">
          <div class="op-cell">
            <el-button link type="primary" @click="$emit('action', row)">{{ actionLabel }}</el-button>
            <el-button link @click="$emit('detail', row)">详情</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import StatusTag from './StatusTag.vue'
import PriorityTag from './PriorityTag.vue'

defineProps({
  rows: { type: Array, default: () => [] },
  loading: Boolean,
  actionLabel: { type: String, default: '处理' },
  emptyText: { type: String, default: '暂无数据' }
})

defineEmits(['action', 'detail'])
</script>

<style scoped>
.mono-link {
  font-family: 'Roboto Mono', Consolas, monospace;
  font-size: 12px;
  white-space: nowrap;
  color: var(--park-primary);
  cursor: pointer;
}

.mono-link:hover {
  text-decoration: underline;
}

.cell-title {
  font-size: 13px;
  color: var(--park-text);
}

.cell-sub {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 3px;
}

.type-chip {
  padding: 0 5px;
  border-radius: 3px;
  background: #eef2f8;
  color: var(--park-text-secondary);
  font-size: 10.5px;
  line-height: 16px;
}

.reporter {
  font-size: 11px;
  color: var(--park-text-placeholder);
}

.overdue {
  padding: 0 5px;
  border-radius: 3px;
  background: #fdecea;
  color: #b42318;
  font-size: 10.5px;
  line-height: 16px;
}

.cell-device {
  display: flex;
  flex-direction: column;
  gap: 1px;
  font-size: 12.5px;
}

.mono {
  font-family: 'Roboto Mono', Consolas, monospace;
  font-size: 11px;
  color: var(--park-text-placeholder);
}

.muted {
  color: var(--park-text-placeholder);
}

.time-text {
  font-size: 12px;
  color: var(--park-text-secondary);
}

.op-cell {
  display: flex;
  align-items: center;
  gap: 4px;
}
</style>
