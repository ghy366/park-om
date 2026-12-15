<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">告警总览
        <span class="title-desc">设备异常态势与处理效率，数据来自园区告警记录</span>
      </span>
      <div class="head-actions">
        <el-tag type="warning" effect="plain" size="small">模拟监控 MOCK</el-tag>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="stat-grid">
      <div v-for="c in cards" :key="c.key" class="stat-card" :style="{ '--accent': c.color }">
        <div class="stat-icon"><el-icon><component :is="c.icon" /></el-icon></div>
        <div class="stat-body">
          <div class="stat-label">{{ c.label }}</div>
          <div class="stat-value">{{ stats[c.key] ?? 0 }}</div>
        </div>
        <div class="stat-bar"></div>
      </div>
    </div>

    <div class="chart-row">
      <div class="chart-card">
        <div class="chart-title">告警等级分布</div>
        <div ref="levelRef" class="chart-box"></div>
      </div>
      <div class="chart-card">
        <div class="chart-title">告警类型分布</div>
        <div ref="typeRef" class="chart-box"></div>
      </div>
    </div>

    <div class="chart-card full">
      <div class="chart-title">最近 24 小时告警趋势 <span class="chart-sub">按首次发生时间统计</span></div>
      <div ref="trendRef" class="chart-box trend"></div>
    </div>

    <div class="chart-row">
      <div class="chart-card">
        <div class="chart-title">楼宇告警排行</div>
        <div ref="buildingRef" class="chart-box"></div>
      </div>
      <div class="chart-card">
        <div class="chart-title">设备告警排行</div>
        <div ref="deviceRef" class="chart-box"></div>
      </div>
    </div>

    <div class="quick">
      <div class="quick-title">快捷入口</div>
      <el-button type="primary" plain @click="router.push('/alarm/list')">告警列表</el-button>
      <el-button plain @click="router.push('/alarm/rules')">告警规则</el-button>
      <el-button plain @click="router.push('/notification/center')">消息中心</el-button>
      <span class="quick-note">当前为 MOCK 模拟监控，未接入真实 SNMP 设备；模拟告警不会自动判定设备真实恢复。</span>
    </div>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, reactive, ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { Bell, Warning, WarningFilled, CircleCheck, DataAnalysis, Refresh, Timer } from '@element-plus/icons-vue'
import { getAlarmStats } from '@/api/alarm'
import { ALARM_LEVELS } from '@/utils/alarm'

const router = useRouter()
const stats = reactive({})
const levelRef = ref(); const typeRef = ref(); const trendRef = ref()
const buildingRef = ref(); const deviceRef = ref()
const charts = []
const cards = computed(() => [
  { key: 'total', label: '当前告警总数', color: '#1e6fff', icon: Bell },
  { key: 'urgent', label: '紧急告警', color: '#f04438', icon: WarningFilled },
  { key: 'serious', label: '严重告警', color: '#f79009', icon: Warning },
  { key: 'unconfirmed', label: '未确认告警', color: '#7c5cff', icon: Timer },
  { key: 'processing', label: '处理中告警', color: '#17b6d6', icon: DataAnalysis },
  { key: 'todayNew', label: '今日新增告警', color: '#12b76a', icon: CircleCheck },
  { key: 'todayRecovered', label: '今日恢复告警', color: '#0d4fd1', icon: CircleCheck }
])

const baseGrid = { left: 16, right: 20, top: 24, bottom: 16, containLabel: true }
function initChart(el) {
  const c = echarts.init(el)
  charts.push(c)
  return c
}
function pie(el, data) {
  initChart(el).setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { bottom: 0, textStyle: { color: '#5b6b82', fontSize: 11 } },
    color: ['#f04438', '#f79009', '#1e6fff', '#98a5b8'],
    series: [{ type: 'pie', radius: ['42%', '68%'], center: ['50%', '44%'],
      itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
      label: { formatter: '{b}\n{c}', fontSize: 11, color: '#16233a' },
      data: ALARM_LEVELS.map((l) => ({ name: l.label, value: (data || []).find((d) => d.name === l.label)?.value || 0 })) }]
  })
}
function bar(el, data, color = '#1e6fff', horizontal = true) {
  const rows = (data || []).slice(0, 6)
  const names = rows.map((r) => r.name)
  const values = rows.map((r) => r.value)
  initChart(el).setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: baseGrid,
    xAxis: horizontal ? { type: 'value', splitLine: { lineStyle: { color: '#eef2f8' } }, axisLabel: { color: '#98a5b8', fontSize: 11 } }
                      : { type: 'category', data: names, axisLabel: { color: '#5b6b82', fontSize: 10, interval: 0, rotate: 18 } },
    yAxis: horizontal ? { type: 'category', data: names, axisLabel: { color: '#5b6b82', fontSize: 11 } }
                      : { type: 'value', splitLine: { lineStyle: { color: '#eef2f8' } }, axisLabel: { color: '#98a5b8', fontSize: 11 } },
    series: [{ type: 'bar', data: values, barMaxWidth: horizontal ? 16 : 26,
      itemStyle: { color: new echarts.graphic.LinearGradient(0, 0, horizontal ? 1 : 0, horizontal ? 0 : 1,
        [{ offset: 0, color: color }, { offset: 1, color: '#17b6d6' }]), borderRadius: horizontal ? [0, 4, 4, 0] : [4, 4, 0, 0] },
      label: { show: true, position: horizontal ? 'right' : 'top', color: '#5b6b82', fontSize: 10 } }]
  })
}
function trend(el, data) {
  const rows = data || []
  initChart(el).setOption({
    tooltip: { trigger: 'axis' },
    grid: { ...baseGrid, left: 24, right: 24 },
    xAxis: { type: 'category', data: rows.map((r) => r.name), boundaryGap: false,
      axisLabel: { color: '#98a5b8', fontSize: 10 }, axisLine: { lineStyle: { color: '#e3e9f2' } } },
    yAxis: { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#eef2f8' } }, axisLabel: { color: '#98a5b8', fontSize: 11 } },
    series: [{ type: 'line', smooth: true, symbolSize: 7, data: rows.map((r) => r.value),
      itemStyle: { color: '#1e6fff' }, lineStyle: { width: 2.5, color: '#1e6fff' },
      areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1,
        [{ offset: 0, color: 'rgba(30,111,255,0.28)' }, { offset: 1, color: 'rgba(30,111,255,0.02)' }]) } }]
  })
}
function render() {
  charts.forEach((c) => c.dispose()); charts.length = 0
  pie(levelRef.value, stats.levelDistribution)
  bar(typeRef.value, stats.typeDistribution, '#7c5cff')
  trend(trendRef.value, stats.hourlyTrend)
  bar(buildingRef.value, stats.buildingRank, '#17b6d6')
  bar(deviceRef.value, stats.deviceRank, '#f79009')
}
async function load() {
  const res = await getAlarmStats()
  Object.assign(stats, res.data || {})
  render()
}
function resize() { charts.forEach((c) => c.resize()) }
onMounted(() => { load(); window.addEventListener('resize', resize) })
onUnmounted(() => { window.removeEventListener('resize', resize); charts.forEach((c) => c.dispose()) })
</script>

<style scoped>
.head-actions { display: flex; align-items: center; gap: 10px; }
.stat-grid { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 12px; margin-bottom: 16px; }
.stat-card { position: relative; display: flex; align-items: center; gap: 12px; padding: 16px 14px; background: #fff;
  border: 1px solid var(--park-border); border-radius: 10px; box-shadow: var(--park-shadow); overflow: hidden; }
.stat-icon { width: 38px; height: 38px; flex: none; display: grid; place-items: center; border-radius: 9px;
  background: color-mix(in srgb, var(--accent) 12%, #fff); color: var(--accent); font-size: 19px; }
.stat-label { font-size: 12px; color: var(--park-text-secondary); white-space: nowrap; }
.stat-value { font-size: 26px; font-weight: 700; color: var(--park-text); line-height: 1.2; }
.stat-bar { position: absolute; left: 0; top: 0; width: 3px; height: 100%; background: var(--accent); }
.chart-row { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 14px; }
.chart-card { background: #fff; border: 1px solid var(--park-border); border-radius: 10px; box-shadow: var(--park-shadow); padding: 14px 16px; }
.chart-card.full { margin-bottom: 14px; }
.chart-title { font-size: 14px; font-weight: 600; color: var(--park-text); margin-bottom: 6px; }
.chart-sub { font-size: 12px; font-weight: 400; color: var(--park-text-placeholder); margin-left: 8px; }
.chart-box { height: 220px; }
.chart-box.trend { height: 200px; }
.quick { display: flex; align-items: center; gap: 10px; padding: 14px 16px; background: #fff;
  border: 1px solid var(--park-border); border-radius: 10px; }
.quick-title { font-size: 13px; font-weight: 600; margin-right: 6px; }
.quick-note { margin-left: auto; font-size: 12px; color: var(--park-text-placeholder); }
@media (max-width: 1280px) { .stat-grid { grid-template-columns: repeat(4, 1fr); } }
</style>
