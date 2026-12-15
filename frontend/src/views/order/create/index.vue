<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">
        {{ isEdit ? '修改报修信息' : '提交报修' }}
        <span class="title-desc">
          {{ isEdit ? '仅待审核状态的工单可修改，修改后仍进入审核流程' : '描述清楚故障现象与发生时间，有助于工程师快速定位' }}
        </span>
      </span>
      <el-button :icon="Back" @click="goBack">返回</el-button>
    </div>

    <div class="create-layout">
      <div class="form-panel">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" label-position="top">
          <el-form-item label="故障标题" prop="title">
            <el-input
              v-model="form.title"
              maxlength="100"
              show-word-limit
              placeholder="一句话说明问题，例如「A栋3楼研发二部大范围断网」"
            />
          </el-form-item>

          <div class="form-row">
            <el-form-item label="故障类型" prop="faultTypeId">
              <el-select v-model="form.faultTypeId" placeholder="选择故障类型" style="width: 100%">
                <el-option
                  v-for="item in faultTypeList"
                  :key="item.id"
                  :label="item.typeName"
                  :value="item.id"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="故障发生时间" prop="faultTime">
              <el-date-picker
                v-model="form.faultTime"
                type="datetime"
                placeholder="选择故障发生时间"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
                :disabled-date="disableFuture"
              />
            </el-form-item>
          </div>

          <el-form-item label="关联设备" prop="deviceId">
            <el-select
              v-model="form.deviceId"
              filterable
              remote
              reserve-keyword
              placeholder="输入设备编号 / 名称 / IP 搜索"
              :remote-method="searchDevices"
              :loading="deviceLoading"
              style="width: 100%"
              @change="handleDeviceChange"
            >
              <el-option
                v-for="item in deviceList"
                :key="item.id"
                :label="`${item.deviceName}（${item.deviceCode}）`"
                :value="item.id"
              >
                <div class="device-option">
                  <span class="d-name">{{ item.deviceName }}</span>
                  <span class="d-code">{{ item.deviceCode }}</span>
                  <span class="d-ip">{{ item.ipAddress }}</span>
                </div>
              </el-option>
            </el-select>
            <div v-if="selectedDevice" class="device-info">
              <span><b>IP</b>{{ selectedDevice.ipAddress || '—' }}</span>
              <span><b>位置</b>{{ deviceLocation }}</span>
              <span><b>状态</b>{{ deviceStatusText }}</span>
            </div>
          </el-form-item>

          <el-form-item label="故障描述" prop="faultDesc">
            <el-input
              v-model="form.faultDesc"
              type="textarea"
              :rows="5"
              maxlength="1000"
              show-word-limit
              placeholder="补充故障现象：影响范围、是否有报错、已尝试过的处理等"
            />
          </el-form-item>

          <el-form-item label="联系电话">
            <el-input v-model="form.reporterPhone" maxlength="20" placeholder="便于工程师联系你确认现场情况" />
          </el-form-item>

          <el-form-item label="故障现场图片">
            <ImageUpload v-model="form.faultImages" :limit="4" hint="上传故障现场照片，最多 4 张，用于工程师提前判断" />
          </el-form-item>

          <div class="form-footer">
            <el-button @click="goBack">取消</el-button>
            <el-button type="primary" :loading="submitting" @click="submit">
              {{ isEdit ? '保存修改' : '提交报修' }}
            </el-button>
          </div>
        </el-form>
      </div>

      <aside class="tip-panel">
        <div class="tip-title">提交后会发生什么</div>
        <ol class="tip-steps">
          <li><span class="step-no">1</span>工单进入「待审核」，园区管理员核对故障信息</li>
          <li><span class="step-no">2</span>审核通过后进入「待派单」，管理员指派运维工程师</li>
          <li><span class="step-no">3</span>工程师接单处理，完成后你会在「我的工单」看到待验收</li>
          <li><span class="step-no">4</span>验收通过后工单完成，可对本次维修进行评价</li>
        </ol>
        <div class="tip-note">
          提示：报修提交后、派单前可在「我的工单」中撤销。若问题已自行恢复，请及时撤销，避免占用运维资源。
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Back } from '@element-plus/icons-vue'
import {
  createOrder, getDeviceOptions, getFaultTypes, getOrder, updateOrder
} from '@/api/order'
import ImageUpload from '@/components/order/ImageUpload.vue'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref()
const submitting = ref(false)
const deviceLoading = ref(false)
const faultTypeList = ref([])
const deviceList = ref([])
const selectedDevice = ref(null)

const editId = computed(() => (route.query.id ? Number(route.query.id) : null))
const isEdit = computed(() => !!editId.value)

const form = reactive({
  title: '',
  faultTypeId: null,
  faultTime: '',
  deviceId: null,
  faultDesc: '',
  reporterPhone: '',
  faultImages: []
})

const rules = {
  title: [{ required: true, message: '请填写故障标题', trigger: 'blur' }],
  faultTypeId: [{ required: true, message: '请选择故障类型', trigger: 'change' }],
  faultTime: [{ required: true, message: '请选择故障发生时间', trigger: 'change' }],
  deviceId: [{ required: true, message: '请选择关联设备', trigger: 'change' }],
  faultDesc: [{ required: true, message: '请填写故障描述', trigger: 'blur' }]
}

const deviceLocation = computed(() => {
  const d = selectedDevice.value
  if (!d) return '—'
  return [d.buildingName, d.floorName, d.roomName].filter(Boolean).join(' / ') || '未登记位置'
})

const DEVICE_STATUS = { 0: '离线', 1: '在线', 2: '故障', 3: '维护中' }
const deviceStatusText = computed(() => {
  const d = selectedDevice.value
  if (!d) return '—'
  return DEVICE_STATUS[d.status] || '未知'
})

const disableFuture = (date) => date.getTime() > Date.now()

const searchDevices = async (keyword) => {
  deviceLoading.value = true
  try {
    const res = await getDeviceOptions(keyword)
    deviceList.value = res.data || []
  } finally {
    deviceLoading.value = false
  }
}

const handleDeviceChange = (id) => {
  selectedDevice.value = deviceList.value.find((item) => item.id === id) || null
}

const nowText = () => {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

const submit = async () => {
  await formRef.value.validate()
  submitting.value = true
  try {
    const payload = {
      title: form.title.trim(),
      faultTypeId: form.faultTypeId,
      faultDesc: form.faultDesc.trim(),
      faultTime: form.faultTime,
      deviceId: form.deviceId,
      reporterPhone: form.reporterPhone?.trim() || null,
      faultImages: form.faultImages.length ? form.faultImages.join(',') : null
    }
    if (isEdit.value) {
      await updateOrder(editId.value, payload)
      ElMessage.success('报修信息已保存')
      router.push(`/order/detail/${editId.value}`)
    } else {
      const res = await createOrder(payload)
      ElMessage.success('报修提交成功，等待管理员审核')
      router.push(`/order/detail/${res.data}`)
    }
  } finally {
    submitting.value = false
  }
}

const goBack = () => router.back()

onMounted(async () => {
  const [typeRes] = await Promise.all([getFaultTypes(), searchDevices('')])
  faultTypeList.value = typeRes.data || []

  if (!isEdit.value) {
    form.faultTime = nowText()
    form.reporterPhone = userStore.userInfo?.phone || ''
    return
  }

  const res = await getOrder(editId.value)
  const order = res.data
  if (!order) return
  if (!(order.actions || []).includes('edit')) {
    ElMessage.warning('该工单当前不可修改')
    router.replace(`/order/detail/${editId.value}`)
    return
  }
  form.title = order.title
  form.faultTypeId = order.faultTypeId
  form.faultTime = order.faultTime || nowText()
  form.deviceId = order.deviceId
  form.faultDesc = order.faultDesc
  form.reporterPhone = order.reporterPhone || ''
  form.faultImages = order.faultImageList || []
  if (order.deviceId) {
    selectedDevice.value = {
      id: order.deviceId,
      deviceName: order.deviceName,
      deviceCode: order.deviceCode,
      ipAddress: order.deviceIp,
      buildingName: order.buildingName,
      floorName: order.floorName,
      roomName: order.roomName
    }
  }
})
</script>

<style scoped>
.create-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  gap: 16px;
  align-items: start;
}

.form-panel {
  padding: 20px 22px 22px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid var(--park-border);
  box-shadow: var(--park-shadow);
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}

.form-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 6px;
}

.device-option {
  display: flex;
  align-items: center;
  gap: 10px;
}

.device-option .d-name {
  font-size: 13px;
}

.device-option .d-code {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
  font-family: 'Roboto Mono', Consolas, monospace;
}

.device-option .d-ip {
  margin-left: auto;
  font-size: 11.5px;
  color: #1a5fd0;
  font-family: 'Roboto Mono', Consolas, monospace;
}

.device-info {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 8px;
  padding: 8px 12px;
  border-radius: 6px;
  background: #f5f9ff;
  border: 1px solid #dbe8fb;
  font-size: 12px;
  color: var(--park-text-secondary);
}

.device-info b {
  margin-right: 5px;
  font-weight: 500;
  color: var(--park-text-placeholder);
}

.tip-panel {
  position: sticky;
  top: 12px;
  padding: 16px 18px;
  border-radius: 8px;
  background: linear-gradient(180deg, #0f2340 0%, #12293f 100%);
  color: #c6d6ea;
  box-shadow: var(--park-shadow);
}

.tip-title {
  font-size: 13px;
  font-weight: 600;
  color: #eaf3ff;
  margin-bottom: 12px;
}

.tip-steps {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 11px;
}

.tip-steps li {
  display: flex;
  gap: 9px;
  font-size: 12px;
  line-height: 1.65;
}

.step-no {
  flex: none;
  width: 17px;
  height: 17px;
  margin-top: 1px;
  border-radius: 50%;
  background: rgba(30, 111, 255, 0.22);
  color: #7fb0ff;
  font-size: 10.5px;
  text-align: center;
  line-height: 17px;
}

.tip-note {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid rgba(126, 166, 214, 0.22);
  font-size: 11.5px;
  line-height: 1.7;
  color: #8fa6c2;
}

@media (max-width: 1180px) {
  .create-layout {
    grid-template-columns: 1fr;
  }

  .tip-panel {
    position: static;
  }
}
</style>
