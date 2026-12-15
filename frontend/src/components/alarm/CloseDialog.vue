<template>
  <el-dialog v-model="visible" title="关闭告警" width="480px" @closed="reset">
    <el-alert type="warning" :closable="false" show-icon title="关闭后告警进入终态，不能再次确认或处理" class="tip" />
    <div class="alarm-brief">{{ alarm?.alarmNo }} · {{ alarm?.alarmTitle }}</div>
    <el-form ref="formRef" :model="form" :rules="rules" label-width="86px">
      <el-form-item label="关闭原因" prop="reason">
        <el-input v-model="form.reason" type="textarea" :rows="3" maxlength="500" show-word-limit
                  placeholder="必填：说明关闭依据（误报 / 已人工处理 / 重复告警等）" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">确认关闭</el-button>
    </template>
  </el-dialog>
</template>
<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { closeAlarm } from '@/api/alarm'
const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({ alarm: { type: Object, default: null } })
const emit = defineEmits(['success'])
const formRef = ref()
const form = reactive({ reason: '' })
const rules = { reason: [{ required: true, message: '关闭原因不能为空', trigger: 'blur' }] }
const saving = ref(false)
function reset() { form.reason = ''; formRef.value?.clearValidate() }
async function submit() {
  await formRef.value.validate(async (ok) => {
    if (!ok) return
    saving.value = true
    try {
      await closeAlarm(props.alarm.id, { reason: form.reason })
      ElMessage.success('告警已关闭')
      visible.value = false
      emit('success')
    } finally { saving.value = false }
  })
}
</script>
<style scoped>
.tip { margin-bottom: 14px; }
.alarm-brief { padding: 10px 12px; background: #f4f7fb; border: 1px solid var(--park-border); border-radius: 6px; font-size: 13px; color: var(--park-text-secondary); margin-bottom: 16px; }
</style>
