<template>
  <div class="chart-card" :style="{ height: height + 'px' }">
    <div ref="el" class="chart-canvas" :style="{ height: height + 'px' }"></div>
    <!-- 环形图中心文字：HTML 覆盖层精确对中，避免 canvas 文字被容器裁切 -->
    <div v-if="type === 'ring' && centerValue !== '' && centerValue !== null"
         class="ring-center" :style="{ left: centerLeft }">
      <b>{{ centerValue }}</b>
      <i v-if="centerText">{{ centerText }}</i>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch, nextTick } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  type: { type: String, default: 'line' }, // ring | line | bar | hbar | gauge
  data: { type: Array, default: () => [] },
  height: { type: Number, default: 120 },
  color: { type: String, default: '#2f9de0' },
  colors: { type: Array, default: () => [] },
  unit: { type: String, default: '' },
  centerText: { type: String, default: '' },
  centerValue: { type: [Number, String], default: '' },
  showAxis: { type: Boolean, default: true }
})

const el = ref(null)
const centerLeft = ref('26%')
let chart = null
const AXIS = '#5c7ea6'
const SPLIT = 'rgba(90, 140, 200, 0.14)'

function rows() {
  return (props.data || []).filter((d) => d && d.name !== undefined)
}

function baseOption() {
  return {
    backgroundColor: 'transparent',
    animationDuration: 700,
    animationEasing: 'cubicOut',
    textStyle: { color: AXIS, fontSize: 11 },
    tooltip: {
      trigger: props.type === 'ring' || props.type === 'gauge' ? 'item' : 'axis',
      backgroundColor: 'rgba(8, 24, 44, 0.94)',
      borderColor: 'rgba(79, 162, 240, 0.45)',
      textStyle: { color: '#dcecff', fontSize: 11 },
      axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(47, 157, 224, 0.08)' } },
      valueFormatter: (v) => `${v}${props.unit}`
    }
  }
}

function build() {
  const r = rows()
  const names = r.map((d) => d.name)
  const values = r.map((d) => Number(d.value) || 0)
  const palette = props.colors.length ? props.colors : ['#2f9de0', '#17d3c4', '#f7a13b', '#f05a5a', '#7c7bff', '#42c9ff']
  const opt = baseOption()

  if (props.type === 'ring' || props.type === 'gauge') {
    // 窄容器（双列小图）自动切换紧凑模式：环体缩小、图例精简，避免溢出裁切
    const w = chart ? chart.getWidth() : 240
    const compact = w < 170
    centerLeft.value = compact ? '30%' : '26%'
    opt.color = palette
    opt.legend = {
      orient: 'vertical', right: 0, top: 'center', itemWidth: compact ? 6 : 7, itemHeight: 7, itemGap: compact ? 6 : 8,
      textStyle: { color: '#91b3d6', fontSize: compact ? 9 : 10 },
      formatter: (name) => {
        const hit = r.find((d) => String(d.name) === name)
        return compact ? `${name} ${hit ? hit.value : 0}` : `${name}  ${hit ? hit.value : 0}${props.unit}`
      }
    }
    opt.series = [{
      type: 'pie',
      radius: props.type === 'gauge' ? ['56%', '74%'] : (compact ? ['46%', '62%'] : ['56%', '76%']),
      center: [compact ? '30%' : '26%', '50%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: 'rgba(7, 22, 40, 0.9)', borderWidth: 2, borderRadius: 3 },
      label: { show: false },
      labelLine: { show: false },
      data: r.map((d, i) => ({ name: d.name, value: Number(d.value) || 0, itemStyle: { color: palette[i % palette.length] } }))
    }]
  } else if (props.type === 'hbar') {
    opt.grid = { left: 4, right: 24, top: 6, bottom: 4, containLabel: true }
    opt.xAxis = { type: 'value', show: false, max: (v) => Math.max(v.max * 1.15, 1) }
    opt.yAxis = {
      type: 'category', inverse: true, data: names,
      axisLine: { show: false }, axisTick: { show: false },
      axisLabel: { color: '#9fc0e0', fontSize: 10, margin: 6 }
    }
    opt.series = [{
      type: 'bar', data: values, barWidth: 8,
      itemStyle: {
        borderRadius: [0, 4, 4, 0],
        color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
          { offset: 0, color: props.color }, { offset: 1, color: '#22d3c5' }
        ])
      },
      label: { show: true, position: 'right', color: '#b9d6f2', fontSize: 10, formatter: `{c}${props.unit}` }
    }]
  } else if (props.type === 'bar') {
    opt.grid = { left: 6, right: 8, top: 12, bottom: 4, containLabel: true }
    opt.xAxis = {
      type: 'category', data: names,
      axisLine: { lineStyle: { color: SPLIT } }, axisTick: { show: false },
      axisLabel: { color: AXIS, fontSize: 9, interval: 0, rotate: names.some((n) => String(n).length > 4) ? 22 : 0 }
    }
    opt.yAxis = {
      type: 'value', minInterval: 1,
      axisLine: { show: false }, axisTick: { show: false },
      axisLabel: { color: AXIS, fontSize: 9, show: props.showAxis },
      splitLine: { lineStyle: { color: SPLIT } }
    }
    opt.series = [{
      type: 'bar', data: values, barMaxWidth: 14,
      itemStyle: {
        borderRadius: [3, 3, 0, 0],
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: props.color }, { offset: 1, color: 'rgba(47, 157, 224, 0.18)' }
        ])
      }
    }]
  } else {
    opt.grid = { left: 6, right: 10, top: 12, bottom: 4, containLabel: true }
    opt.xAxis = {
      type: 'category', boundaryGap: false, data: names,
      axisLine: { lineStyle: { color: SPLIT } }, axisTick: { show: false },
      axisLabel: { color: AXIS, fontSize: 9, interval: Math.max(0, Math.floor(names.length / 5) - 1), hideOverlap: true }
    }
    opt.yAxis = {
      type: 'value', minInterval: 1,
      axisLine: { show: false }, axisTick: { show: false },
      axisLabel: { color: AXIS, fontSize: 9, show: props.showAxis },
      splitLine: { lineStyle: { color: SPLIT } }
    }
    const gradient = new echarts.graphic.LinearGradient(0, 0, 0, 1, [
      { offset: 0, color: 'rgba(47, 157, 224, 0.36)' },
      { offset: 1, color: 'rgba(47, 157, 224, 0.01)' }
    ])
    opt.series = [{
      type: 'line', smooth: true, symbol: 'circle', symbolSize: 5, data: values,
      lineStyle: { width: 2, color: props.color },
      itemStyle: { color: '#8ee7ff', borderColor: props.color, borderWidth: 1 },
      areaStyle: { color: gradient }
    }]
  }
  return opt
}

function render() {
  if (!el.value) return
  if (!chart) chart = echarts.init(el.value, null, { renderer: 'canvas' })
  chart.setOption(build(), true)
  chart.resize()
}

onMounted(() => nextTick(render))
watch(() => [props.data, props.type, props.color, props.centerValue], () => nextTick(render), { deep: true })
onBeforeUnmount(() => { if (chart) { chart.dispose(); chart = null } })

defineExpose({
  resize: () => chart && chart.resize()
})
</script>

<style scoped>
.chart-card { position: relative; width: 100%; }
.chart-canvas { width: 100%; height: 100%; }
.ring-center {
  position: absolute; top: 50%; transform: translate(-50%, -50%);
  text-align: center; pointer-events: none; line-height: 1.2; white-space: nowrap;
}
.ring-center b { display: block; font-size: 14px; font-weight: 600; color: #e9f5ff; font-variant-numeric: tabular-nums; }
.ring-center i { display: block; font-style: normal; font-size: 10px; color: #6f9bc6; white-space: nowrap; }
</style>
