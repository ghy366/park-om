<template>
  <el-dialog v-model="visible" title="确认告警" width="480px" @closed="reset">
    <div class="alarm-brief">
      <div class="brief-no">{{ alarm?.alarmNo }}</div>
      <div class="brief-title">{{ alarm?.alarmTitle }}</div>
      <div class="brief-meta">
        <AlarmLevelTag :level="alarm?.alarmLevel" />
        <span>{{ alarm?.deviceName }}</span>
        <span>{{ alarm?.deviceIp }}</span>
      </div>
    </div>
    <el-form label-width="86px">
      <el-form-item label="处理备注">
        <el-input v-model="remark" type="textarea" :rows="3" maxlength="200" show-word-limit
                  placeholder="可填写初步判断或处置说明（选填）" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">确认告警</el-button>
    </template>
  </el-dialog>
</template>
<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import AlarmLevelTag from './AlarmLevelTag.vue'
import { confirmAlarm } from '@/api/alarm'
const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({ alarm: { type: Object, default: null } })
const emit = defineEmits(['success'])
const remark = ref('')
const saving = ref(false)
function reset() { remark.value = '' }
async function submit() {
  saving.value = true
  try {
    await confirmAlarm(props.alarm.id, { remark: remark.value })
    ElMessage.success('告警已确认')
    visible.value = false
    emit('success')
  } finally { saving.value = false }
}
</script>
<style scoped>
.alarm-brief { padding: 14px 16px; border-radius: 8px; background: linear-gradient(120deg, #0c1728, #173a6b); color: #fff; margin-bottom: 18px; }
.brief-no { font-family: 'Roboto Mono', Consolas, monospace; font-size: 12px; color: #7fb2ff; }
.brief-title { font-size: 16px; font-weight: 600; margin: 6px 0 10px; }
.brief-meta { display: flex; align-items: center; gap: 12px; font-size: 12px; color: #c7d8ef; }
</style>
