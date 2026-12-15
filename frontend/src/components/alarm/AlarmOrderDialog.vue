<template>
  <el-dialog v-model="visible" title="告警转维修工单" width="620px">
    <el-alert type="info" :closable="false" show-icon class="tip"
              title="将复用第五阶段工单创建服务，初始状态为 10 待审核；工单完成不等于设备恢复" />
    <div class="preview">
      <div class="preview-head">自动带入信息（来自告警 {{ alarm?.alarmNo }}）</div>
      <el-descriptions :column="1" size="small" border>
        <el-descriptions-item label="报修标题">{{ form.title || autoTitle }}</el-descriptions-item>
        <el-descriptions-item label="关联设备">{{ alarm?.deviceName }} · {{ alarm?.deviceIp }}</el-descriptions-item>
        <el-descriptions-item label="所在楼宇">{{ alarm?.buildingName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="故障发生">{{ fmt(alarm?.firstTime) }}</el-descriptions-item>
        <el-descriptions-item label="告警来源">
          {{ sourceLabel(alarm?.alarmSource) }}
          <el-tag v-if="alarm?.isMock === 1" size="small" type="warning" effect="plain">MOCK 模拟数据</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="故障描述">
          <div class="desc-preview">{{ form.faultDesc || autoDesc }}</div>
        </el-descriptions-item>
      </el-descriptions>
    </div>
    <el-form :model="form" label-width="92px" class="edit-form">
      <el-form-item label="自定义标题">
        <el-input v-model="form.title" :placeholder="autoTitle" maxlength="100" />
      </el-form-item>
      <el-form-item label="联系电话">
        <el-input v-model="form.reporterPhone" placeholder="留空则取当前账号手机号" maxlength="20" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">创建工单</el-button>
    </template>
  </el-dialog>
</template>
<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createAlarmOrder } from '@/api/alarm'
import { fmt, sourceLabel } from '@/utils/alarm'
const visible = defineModel({ type: Boolean, default: false })
const props = defineProps({ alarm: { type: Object, default: null } })
const emit = defineEmits(['success'])
const saving = ref(false)
const form = reactive({ title: '', faultDesc: '', reporterPhone: '' })
const autoTitle = computed(() => `【告警转单】${props.alarm?.alarmTitle || ''}（${props.alarm?.alarmNo || ''}）`)
const autoDesc = computed(() => `由告警 ${props.alarm?.alarmNo || ''} 自动转入报修。类型：${props.alarm?.typeLabel || ''}；等级：${props.alarm?.levelLabel || ''}；设备：${props.alarm?.deviceName || ''}；${props.alarm?.alarmContent || ''}`)
async function submit() {
  saving.value = true
  try {
    const res = await createAlarmOrder(props.alarm.id, {
      title: form.title || undefined,
      faultDesc: form.faultDesc || undefined,
      reporterPhone: form.reporterPhone || undefined
    })
    ElMessage.success(`工单已创建，编号 #${res.data}，状态 10 待审核`)
    visible.value = false
    emit('success', res.data)
  } finally { saving.value = false }
}
</script>
<style scoped>
.tip { margin-bottom: 14px; }
.preview-head { font-size: 13px; font-weight: 600; color: var(--park-text); margin-bottom: 10px; }
.desc-preview { max-height: 76px; overflow: auto; font-size: 12px; line-height: 1.6; color: var(--park-text-secondary); white-space: pre-wrap; }
.edit-form { margin-top: 16px; }
</style>
