<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">数据分析<span class="title-desc">工单、告警与运维绩效的多维分析</span></span>
      <el-radio-group v-model="days" @change="loadTrends">
        <el-radio-button :value="7">近 7 天</el-radio-button>
        <el-radio-button :value="14">近 14 天</el-radio-button>
        <el-radio-button :value="30">近 30 天</el-radio-button>
      </el-radio-group>
    </div>

    <!-- 总览指标 -->
    <div class="stat-row" v-loading="loading">
      <div v-for="t in tiles" :key="t.label" class="stat-tile">
        <span class="tile-num" :style="{ color: t.color }">{{ t.value ?? '—' }}</span>
        <span class="tile-label">{{ t.label }}</span>
      </div>
    </div>

    <!-- 趋势 -->
    <div class="chart-grid">
      <div class="chart-card">
        <div class="chart-title">工单趋势<span class="chart-sub">新增 / 完成</span></div>
        <div ref="orderChart" class="chart-body" />
      </div>
      <div class="chart-card">
        <div class="chart-title">告警趋势<span class="chart-sub">每日新增告警</span></div>
        <div ref="alarmChart" class="chart-body" />
      </div>
      <div class="chart-card">
        <div class="chart-title">故障类型分布<span class="chart-sub">按工单数量</span></div>
        <div ref="faultChart" class="chart-body" />
      </div>
      <div class="chart-card">
        <div class="chart-title">工程师绩效<span class="chart-sub">完成工单量 TOP 8</span></div>
        <div ref="rankChart" class="chart-body" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { alarmTrend, engineerRank, faultDistribution, orderTrend, statsSummary } from '@/api/statistics'

const days = ref(14)
const loading = ref(false)
const summary = ref({})
const orderChart = ref(null)
const alarmChart = ref(null)
const faultChart = ref(null)
const rankChart = ref(null)

let charts = []
let resizeHandler = null

const tiles = computed(() => {
  const s = summary.value || {}
  return [
    { label: '工单总数', value: s.orderTotal, color: '#2f6f9d' },
    { label: '进行中工单', value: s.orderActive, color: '#e68a2e' },
    { label: '已完成工单', value: s.orderCompleted, color: '#2e9e6b' },
    { label: '告警总数', value: s.alarmTotal, color: '#d45454' },
    { label: '未确认告警', value: s.alarmUnconfirmed, color: '#d47b2e' },
    { label: '设备总数', value: s.deviceTotal, color: '#2f9de0' },
    { label: '故障设备', value: s.deviceFault, color: '#c94f4f' },
    { label: '运维人员', value: s.engineerCount, color: '#5a6fd0' }
  ]
})

function axisStyle() {
  return {
    axisLine: { lineStyle: { color: '#dde5ee' } },
    axisTick: { show: false },
    axisLabel: { color: '#7d8ea3', fontSize: 11 },
    splitLine: { lineStyle: { color: 'rgba(90,140,200,0.14)' } }
  }
}

function renderOrderChart(data) {
  const chart = echarts.init(orderChart.value)
  chart.setOption({
    grid: { left: 40, right: 16, top: 30, bottom: 26 },
    tooltip: { trigger: 'axis' },
    legend: { data: ['新增', '完成'], top: 0, right: 0, textStyle: { color: '#7d8ea3', fontSize: 11 } },
    xAxis: { type: 'category', boundaryGap: false, data: data.map((d) => d.name), ...axisStyle() },
    yAxis: { type: 'value', minInterval: 1, ...axisStyle() },
    series: [
      {
        name: '新增', type: 'line', smooth: true, symbolSize: 5,
        data: data.map((d) => Number(d.created) || 0),
        lineStyle: { width: 2, color: '#2f9de0' },
        itemStyle: { color: '#2f9de0' },
        areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(47,157,224,0.28)' }, { offset: 1, color: 'rgba(47,157,224,0.02)' }
        ]) }
      },
      {
        name: '完成', type: 'line', smooth: true, symbolSize: 5,
        data: data.map((d) => Number(d.completed) || 0),
        lineStyle: { width: 2, color: '#2e9e6b' },
        itemStyle: { color: '#2e9e6b' },
        areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(46,158,107,0.22)' }, { offset: 1, color: 'rgba(46,158,107,0.02)' }
        ]) }
      }
    ]
  })
  charts.push(chart)
}

function renderAlarmChart(data) {
  const chart = echarts.init(alarmChart.value)
  chart.setOption({
    grid: { left: 40, right: 16, top: 18, bottom: 26 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', boundaryGap: true, data: data.map((d) => d.name), ...axisStyle() },
    yAxis: { type: 'value', minInterval: 1, ...axisStyle() },
    series: [{
      type: 'bar', barMaxWidth: 16,
      data: data.map((d) => Number(d.value) || 0),
      itemStyle: {
        borderRadius: [3, 3, 0, 0],
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#d47b2e' }, { offset: 1, color: 'rgba(212,123,46,0.25)' }
        ])
      }
    }]
  })
  charts.push(chart)
}

function renderFaultChart(data) {
  const chart = echarts.init(faultChart.value)
  const palette = ['#2f9de0', '#17d3c4', '#f7a13b', '#f05a5a', '#7c7bff', '#42c9ff', '#8bc34a', '#e68a2e']
  chart.setOption({
    tooltip: { trigger: 'item', valueFormatter: (v) => `${v} 单` },
    legend: { orient: 'vertical', right: 6, top: 'center', textStyle: { color: '#7d8ea3', fontSize: 11 }, itemWidth: 10, itemHeight: 10 },
    color: palette,
    series: [{
      type: 'pie',
      radius: ['42%', '68%'],
      center: ['38%', '50%'],
      data: data.map((d) => ({ name: d.name, value: Number(d.value) || 0 })),
      label: { show: false },
      itemStyle: { borderColor: '#fff', borderWidth: 2, borderRadius: 3 }
    }]
  })
  charts.push(chart)
}

function renderRankChart(data) {
  const chart = echarts.init(rankChart.value)
  const sorted = [...data].reverse()
  chart.setOption({
    grid: { left: 8, right: 42, top: 10, bottom: 10, containLabel: true },
    tooltip: {
      trigger: 'item',
      valueFormatter: (v) => `${v} 单`,
      formatter: (p) => {
        const row = sorted[p.dataIndex] || {}
        return `${p.name}<br/>完成 ${row.completed ?? 0} 单 · 评分 ${row.score ?? '—'} · 平均 ${row.duration ?? '—'} 分钟`
      }
    },
    xAxis: { type: 'value', minInterval: 1, ...axisStyle() },
    yAxis: {
      type: 'category',
      data: sorted.map((d) => d.name),
      axisLine: { show: false }, axisTick: { show: false },
      axisLabel: { color: '#5c7186', fontSize: 12 }
    },
    series: [{
      type: 'bar', barWidth: 12,
      data: sorted.map((d) => Number(d.completed) || 0),
      itemStyle: {
        borderRadius: [0, 6, 6, 0],
        color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
          { offset: 0, color: '#2f9de0' }, { offset: 1, color: '#17d3c4' }
        ])
      },
      label: { show: true, position: 'right', color: '#5c7186', fontSize: 11 }
    }]
  })
  charts.push(chart)
}

async function loadSummary() {
  const res = await statsSummary()
  summary.value = res.data || {}
}

async function loadCharts() {
  const [order, alarm, fault, rank] = await Promise.all([
    orderTrend(days.value), alarmTrend(days.value), faultDistribution(), engineerRank()
  ])
  charts.forEach((c) => c.dispose())
  charts = []
  renderOrderChart(order.data || [])
  renderAlarmChart(alarm.data || [])
  renderFaultChart(fault.data || [])
  renderRankChart(rank.data || [])
}

async function loadTrends() {
  await loadCharts()
}

onMounted(async () => {
  loading.value = true
  try {
    await loadSummary()
    await loadCharts()
  } finally {
    loading.value = false
  }
  resizeHandler = () => charts.forEach((c) => c.resize())
  window.addEventListener('resize', resizeHandler)
})

onBeforeUnmount(() => {
  if (resizeHandler) window.removeEventListener('resize', resizeHandler)
  charts.forEach((c) => c.dispose())
  charts = []
})
</script>

<style scoped>
.stat-row {
  display: grid;
  grid-template-columns: repeat(8, 1fr);
  gap: 12px;
  margin-bottom: 14px;
}
.stat-tile {
  background: #fff;
  border: 1px solid var(--park-border, #e4e9f0);
  border-radius: 8px;
  padding: 14px 8px;
  text-align: center;
  transition: transform 0.25s, box-shadow 0.25s;
}
.stat-tile:hover { transform: translateY(-2px); box-shadow: 0 6px 16px rgba(30, 80, 160, 0.1); }
.tile-num { font-size: 22px; font-weight: 700; font-variant-numeric: tabular-nums; display: block; }
.tile-label { font-size: 12px; color: #8b9bb0; }
.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px;
}
.chart-card {
  background: #fff;
  border: 1px solid var(--park-border, #e4e9f0);
  border-radius: 8px;
  padding: 14px 16px 8px;
}
.chart-title { font-size: 14px; font-weight: 600; color: #243342; margin-bottom: 4px; }
.chart-sub { font-size: 12px; font-weight: 400; color: #8b9bb0; margin-left: 8px; }
.chart-body { width: 100%; height: 280px; }
</style>
