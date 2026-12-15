<template>
  <el-dialog
    v-model="visible"
    :title="title"
    width="480px"
    :close-on-click-modal="false"
    @closed="reset"
  >
    <div v-if="order" class="order-brief">
      <span class="no">{{ order.orderNo }}</span>
      <span class="title">{{ order.title }}</span>
    </div>

    <el-form label-position="top">
      <el-form-item :label="label" required>
        <el-input
          v-model="reason"
          type="textarea"
          :rows="4"
          maxlength="500"
          show-word-limit
          :placeholder="placeholder"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">确认提交</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

const props = defineProps({
  title: { type: String, default: '退回工单' },
  label: { type: String, default: '退回原因' },
  placeholder: { type: String, default: '请说明退回原因' },
  order: { type: Object, default: null },
  /** 提交处理函数，返回 Promise */
  handler: { type: Function, required: true }
})
const visible = defineModel({ type: Boolean, default: false })
const emit = defineEmits(['done'])

const reason = ref('')
const saving = ref(false)

watch(visible, (val) => {
  if (val) reason.value = ''
})

const reset = () => {
  reason.value = ''
}

const submit = async () => {
  if (!reason.value.trim()) {
    ElMessage.warning(`${props.label}不能为空`)
    return
  }
  saving.value = true
  try {
    await props.handler(props.order.id, reason.value.trim())
    ElMessage.success('操作成功')
    visible.value = false
    emit('done')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.order-brief {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
  padding: 9px 12px;
  border-radius: 6px;
  background: #f7f9fc;
  border: 1px solid var(--park-border);
  font-size: 12.5px;
}

.order-brief .no {
  font-family: 'Roboto Mono', Consolas, monospace;
  color: var(--park-primary);
}

.order-brief .title {
  color: var(--park-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
