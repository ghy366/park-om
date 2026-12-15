<template>
  <div class="page-container" v-loading="loading">
    <div v-if="loadError" class="error-box">
      <el-icon class="err-icon"><WarningFilled /></el-icon>
      <div class="err-main">无法查看该告警</div>
      <div class="err-sub">{{ loadError }}</div>
      <el-button @click="router.back()">返回</el-button>
    </div>
    <template v-if="alarm">
      <div class="hero">
        <div class="hero-top">
          <div>
            <div class="hero-no">{{ alarm.alarmNo }} <el-tag v-if="alarm.isMock === 1" size="small" type="warning" effect="dark">MOCK 模拟数据</el-tag></div>
            <h2>{{ alarm.alarmTitle }}</h2>
            <div class="hero-tags">
              <AlarmLevelTag :level="alarm.alarmLevel" />
              <AlarmStatusTag :status="alarm.status" />
              <el-tag size="small" effect="plain">{{ alarm.sourceLabel }}</el-tag>
              <span>{{ alarm.typeLabel }}</span>
            </div>
          </div>
          <div class="title-actions">
            <el-button @click="router.back()">返回</el-button>
            <el-button v-if="canConfirm && alarm.canConfirm" type="primary" @click="confirmVisible = true">确认告警</el-button>
            <el-button v-if="canClose && alarm.canClose" type="warning" @click="closeVisible = true">关闭告警</el-button>
            <el-button v-if="canOrder && alarm.canCreateOrder" type="success" @click="orderVisible = true">创建维修工单</el-button>
          </div>
        </div>
        <div class="hero-meta">
          <span>设备 <b>{{ alarm.deviceName || '—' }}</b></span>
          <span>IP <b class="mono">{{ alarm.deviceIp || '—' }}</b></span>
          <span>首次 <b>{{ fmt(alarm.firstTime) }}</b></span>
          <span>最近 <b>{{ fmt(alarm.lastTime) }}</b></span>
          <span>次数 <b>{{ alarm.alarmCount || 1 }}</b></span>
        </div>
      </div>

      <div class="detail-grid">
        <div class="left">
          <section class="panel">
            <div class="panel-title">告警内容</div>
            <p class="content">{{ alarm.alarmContent || '暂无描述' }}</p>
            <div class="kv-grid">
              <div><span>告警等级</span><b>{{ alarm.levelLabel }}</b></div>
              <div><span>告警状态</span><b>{{ alarm.statusLabel }}</b></div>
              <div><span>恢复时间</span><b>{{ fmt(alarm.recoverTime) }}</b></div>
              <div><span>确认人</span><b>{{ alarm.confirmUserName || '—' }}</b></div>
              <div><span>确认时间</span><b>{{ fmt(alarm.confirmTime) }}</b></div>
              <div><span>关闭原因</span><b>{{ alarm.closeReason || '—' }}</b></div>
            </div>
          </section>

          <section class="panel">
            <div class="panel-title">设备与位置</div>
            <div class="device-line">
              <el-icon><Cpu /></el-icon>
              <b>{{ alarm.deviceName || '未关联设备' }}</b>
              <span class="device-code">{{ alarm.deviceCode }}</span>
              <span class="device-loc">{{ alarm.buildingName || '位置未标注' }}</span>
            </div>
            <div class="kv-grid">
              <div><span>设备 IP</span><b class="mono">{{ alarm.deviceIp || '—' }}</b></div>
              <div><span>所属园区</span><b>智慧园区</b></div>
              <div><span>所属楼宇</span><b>{{ alarm.buildingName || '—' }}</b></div>
              <div><span>设备编号</span><b class="mono">{{ alarm.deviceCode || '—' }}</b></div>
            </div>
          </section>

          <section class="panel">
            <div class="panel-title">触发规则与监控指标 <span class="panel-sub">数据来自 MOCK 模拟采集，非真实 SNMP</span></div>
            <div v-if="alarm.rule" class="kv-grid">
              <div><span>规则名称</span><b>{{ alarm.rule.ruleName }}</b></div>
              <div><span>判定条件</span><b>{{ alarm.rule.metricKey }} {{ alarm.rule.thresholdOp }} {{ alarm.rule.thresholdValue }}</b></div>
              <div><span>连续异常</span><b>{{ alarm.rule.durationCount }} 次触发</b></div>
              <div><span>连续正常</span><b>{{ alarm.rule.recoverCount }} 次恢复</b></div>
              <div><span>触发实测</span><b>{{ alarm.metricValue }} {{ alarm.metricUnit }}</b></div>
              <div><span>启用状态</span><b>{{ alarm.rule.enabled === 1 ? '启用中' : '已停用' }}</b></div>
            </div>
            <div v-else class="empty-line">人工上报告警，无触发规则</div>
            <el-table v-if="alarm.metrics?.length" :data="alarm.metrics.slice(0, 5)" size="small" class="metric-table">
              <el-table-column label="采集时间" width="150"><template #default="{ row }">{{ fmt(row.collectTime) }}</template></el-table-column>
              <el-table-column label="在线" width="60"><template #default="{ row }">{{ row.onlineStatus === 1 ? '是' : '否' }}</template></el-table-column>
              <el-table-column label="CPU" width="70"><template #default="{ row }">{{ row.cpuUsage }}%</template></el-table-column>
              <el-table-column label="内存" width="70"><template #default="{ row }">{{ row.memoryUsage }}%</template></el-table-column>
              <el-table-column label="延迟" width="80"><template #default="{ row }">{{ row.latencyMs }}ms</template></el-table-column>
              <el-table-column label="丢包" width="70"><template #default="{ row }">{{ row.packetLoss }}%</template></el-table-column>
              <el-table-column label="温度" width="70"><template #default="{ row }">{{ row.temperature }}℃</template></el-table-column>
              <el-table-column label="来源"><template #default="{ row }"><el-tag size="small" type="warning" effect="plain">{{ row.source === 1 ? 'MOCK' : 'SNMP' }}</el-tag></template></el-table-column>
            </el-table>
          </section>

          <section class="panel">
            <div class="panel-title">关联工单 <span class="panel-sub">工单完成不等于设备恢复</span></div>
            <div v-if="alarm.order" class="order-line">
              <el-icon><Tickets /></el-icon>
              <b class="mono">{{ alarm.order.orderNo }}</b>
              <span>{{ alarm.order.title }}</span>
              <el-tag size="small">{{ alarm.order.statusLabel }}</el-tag>
              <el-button link type="primary" @click="router.push(`/order/detail/${alarm.order.id}`)">查看工单</el-button>
            </div>
            <div v-else class="empty-line">尚未创建维修工单{{ canOrder && alarm.canCreateOrder ? '，可点击右上角「创建维修工单」' : '' }}</div>
          </section>
        </div>

        <div class="right">
          <section class="panel timeline-panel">
            <div class="panel-title">告警处理时间轴 <span class="count">{{ alarm.histories?.length || 0 }} 条</span></div>
            <el-timeline v-if="alarm.histories?.length">
              <el-timeline-item v-for="h in alarm.histories" :key="h.id" :type="toneOf(h.actionType)" size="normal">
                <div class="tl-title">{{ h.actionLabel }}
                  <el-tag v-if="h.isMock === 1" size="small" type="warning" effect="plain">MOCK</el-tag>
                </div>
                <div class="tl-content">{{ h.content }}</div>
                <div class="tl-meta">{{ h.operatorName || '系统' }} · {{ fmt(h.createTime) }}</div>
              </el-timeline-item>
            </el-timeline>
            <div v-else class="empty-line">暂无处理记录</div>
          </section>
        </div>
      </div>

      <ConfirmDialog v-model="confirmVisible" :alarm="alarm" @success="load" />
      <CloseDialog v-model="closeVisible" :alarm="alarm" @success="load" />
      <AlarmOrderDialog v-model="orderVisible" :alarm="alarm" @success="load" />
    </template>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { WarningFilled, Cpu, Tickets } from '@element-plus/icons-vue'
import AlarmLevelTag from '@/components/alarm/AlarmLevelTag.vue'
import AlarmStatusTag from '@/components/alarm/AlarmStatusTag.vue'
import ConfirmDialog from '@/components/alarm/ConfirmDialog.vue'
import CloseDialog from '@/components/alarm/CloseDialog.vue'
import AlarmOrderDialog from '@/components/alarm/AlarmOrderDialog.vue'
import { getAlarm } from '@/api/alarm'
import { fmt, levelColor } from '@/utils/alarm'
import { useUserStore } from '@/stores/user'

const route = useRoute(); const router = useRouter()
const userStore = useUserStore()
const perm = (p) => userStore.hasPermission(p)
const canConfirm = computed(() => perm('alarm:confirm'))
const canClose = computed(() => perm('alarm:close'))
const canOrder = computed(() => perm('alarm:order'))
const loading = ref(false); const alarm = ref(null); const loadError = ref('')
const confirmVisible = ref(false); const closeVisible = ref(false); const orderVisible = ref(false)
const toneOf = (t) => ({ 1: 'danger', 2: 'warning', 3: 'primary', 4: 'success', 5: 'info', 6: 'success', 7: 'primary' }[t] || 'info')
async function load() {
  loading.value = true; loadError.value = ''
  try { const res = await getAlarm(route.params.id); alarm.value = res.data }
  catch (e) { alarm.value = null; loadError.value = e?.message || '告警加载失败' }
  finally { loading.value = false }
}
onMounted(load)
</script>

<style scoped>
.hero { background: linear-gradient(120deg, #0c1728, #123b73); color: #fff; border-radius: 10px; padding: 20px 24px; margin-bottom: 16px; }
.hero-top { display: flex; justify-content: space-between; align-items: flex-start; gap: 20px; }
.hero-no { font-family: 'Roboto Mono', Consolas, monospace; font-size: 12.5px; color: #7fb2ff; }
.hero h2 { font-size: 21px; margin: 8px 0 12px; font-weight: 600; }
.hero-tags { display: flex; align-items: center; gap: 10px; font-size: 12.5px; color: #c7d8ef; }
.hero-meta { display: flex; flex-wrap: wrap; gap: 24px; margin-top: 18px; padding-top: 14px; border-top: 1px solid rgba(255,255,255,.14); font-size: 12.5px; color: #a9c4e5; }
.hero-meta b { color: #fff; font-weight: 600; margin-left: 5px; }
.title-actions { display: flex; gap: 8px; flex-wrap: wrap; justify-content: flex-end; }
.detail-grid { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(320px, 1fr); gap: 14px; }
.panel { background: #fff; border: 1px solid var(--park-border); border-radius: 10px; box-shadow: var(--park-shadow); padding: 16px 18px; margin-bottom: 14px; }
.panel-title { font-size: 14px; font-weight: 600; color: var(--park-text); margin-bottom: 14px; padding-left: 10px; border-left: 3px solid var(--park-primary); }
.panel-sub { font-size: 12px; font-weight: 400; color: var(--park-text-placeholder); margin-left: 8px; }
.count { float: right; font-size: 12px; color: var(--park-text-placeholder); font-weight: 400; }
.content { font-size: 13px; line-height: 1.8; color: var(--park-text-secondary); margin: 0 0 14px; }
.kv-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px 18px; }
.kv-grid > div { display: flex; flex-direction: column; gap: 4px; font-size: 12.5px; }
.kv-grid span { color: var(--park-text-placeholder); }
.kv-grid b { color: var(--park-text); font-weight: 500; word-break: break-all; }
.device-line, .order-line { display: flex; align-items: center; gap: 10px; padding: 10px 12px; background: #f4f7fb; border-radius: 6px; margin-bottom: 12px; font-size: 13px; }
.device-code { color: var(--park-text-secondary); font-size: 12px; }
.device-loc { margin-left: auto; color: var(--park-text-secondary); font-size: 12px; }
.metric-table { margin-top: 12px; }
.empty-line { padding: 10px 0; font-size: 12.5px; color: var(--park-text-placeholder); }
.tl-title { font-size: 13px; font-weight: 600; color: var(--park-text); }
.tl-content { font-size: 12px; color: var(--park-text-secondary); line-height: 1.6; margin-top: 4px; }
.tl-meta { font-size: 11.5px; color: var(--park-text-placeholder); margin-top: 4px; }
.mono { font-family: 'Roboto Mono', Consolas, monospace; }
.error-box { display: flex; flex-direction: column; align-items: center; gap: 10px; padding: 64px 24px; background: #fff; border-radius: 10px; }
.err-icon { font-size: 38px; color: var(--park-text-placeholder); }
.err-main { font-size: 15px; font-weight: 600; }
.err-sub { font-size: 12.5px; color: var(--park-text-secondary); margin-bottom: 6px; }
</style>
