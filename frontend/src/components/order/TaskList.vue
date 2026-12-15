<template>
  <div v-loading="loading" class="task-list">
    <div v-for="task in tasks" :key="task.id" class="task-card" :class="`tone-${priorityTone(task.priority)}`">
      <div class="task-bar" />

      <div class="task-main">
        <div class="task-head">
          <span class="task-title" @click="$emit('action', 'detail', task)">{{ task.title }}</span>
          <PriorityTag :priority="task.priority" />
          <StatusTag :status="task.status" />
        </div>

        <div class="task-meta">
          <span class="mono">{{ task.orderNo }}</span>
          <span v-if="task.deviceName" class="meta-item">
            <el-icon><Cpu /></el-icon>{{ task.deviceName }}
          </span>
          <span v-if="task.buildingName" class="meta-item">
            <el-icon><OfficeBuilding /></el-icon>{{ task.buildingName }}
          </span>
          <span v-if="task.faultTypeName" class="meta-item">{{ task.faultTypeName }}</span>
        </div>

        <div class="task-foot">
          <span :class="{ overdue: task.overdue }">
            {{ task.overdue ? '已逾期 · ' : '' }}处理期限 {{ task.expectTime || '未设置' }}
          </span>
          <span class="reporter">报修人 {{ task.reporterName }}</span>
          <span class="create-time">提交于 {{ task.createTime }}</span>
        </div>
      </div>

      <div class="task-actions">
        <el-button size="small" @click="$emit('action', 'detail', task)">详情</el-button>
        <template v-for="key in actions" :key="key">
          <el-button
            v-if="key === 'accept'"
            size="small"
            type="primary"
            @click="$emit('action', 'accept', task)"
          >
            接单
          </el-button>
          <el-button
            v-else-if="key === 'return'"
            size="small"
            @click="$emit('action', 'return', task)"
          >
            退回
          </el-button>
          <el-button
            v-else-if="key === 'submit'"
            size="small"
            type="primary"
            @click="$emit('action', 'submit', task)"
          >
            提交维修结果
          </el-button>
        </template>
      </div>
    </div>

    <el-empty v-if="!tasks.length && !loading" :description="emptyText" :image-size="80" />
  </div>
</template>

<script setup>
import { Cpu, OfficeBuilding } from '@element-plus/icons-vue'
import { priorityTone } from '@/utils/order'
import PriorityTag from './PriorityTag.vue'
import StatusTag from './StatusTag.vue'

defineProps({
  tasks: { type: Array, default: () => [] },
  loading: Boolean,
  emptyText: { type: String, default: '暂无任务' },
  actions: { type: Array, default: () => [] }
})

defineEmits(['action'])
</script>

<style scoped>
.task-list {
  display: grid;
  gap: 10px;
  min-height: 120px;
}

.task-card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 13px 16px 13px 20px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid var(--park-border);
  box-shadow: var(--park-shadow);
  transition: border-color 0.18s, box-shadow 0.18s;
}

.task-card:hover {
  border-color: #c9ddff;
  box-shadow: 0 6px 18px rgba(30, 111, 255, 0.1);
}

.task-bar {
  position: absolute;
  left: 0;
  top: 10px;
  bottom: 10px;
  width: 3px;
  border-radius: 0 2px 2px 0;
}

.tone-urgent .task-bar { background: #f04438; }
.tone-high .task-bar { background: #f79009; }
.tone-normal .task-bar { background: #1e6fff; }
.tone-low .task-bar { background: #c3ccda; }

.task-main {
  flex: 1;
  min-width: 0;
}

.task-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.task-title {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--park-text);
  cursor: pointer;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 460px;
}

.task-title:hover {
  color: var(--park-primary);
}

.task-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
  margin-top: 6px;
  font-size: 11.5px;
  color: var(--park-text-secondary);
}

.task-meta .mono {
  font-family: 'Roboto Mono', Consolas, monospace;
  color: var(--park-primary);
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.task-foot {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  margin-top: 6px;
  font-size: 11px;
  color: var(--park-text-placeholder);
}

.task-foot .overdue {
  color: #d92d20;
  font-weight: 500;
}

.task-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: none;
}
</style>
