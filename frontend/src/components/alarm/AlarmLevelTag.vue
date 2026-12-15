<template>
  <el-tag :type="tone" size="small" effect="light" disable-transitions>
    <span class="dot" :style="{ background: color }"></span>{{ label }}
  </el-tag>
</template>
<script setup>
import { computed } from 'vue'
import { levelLabel, levelTone, levelColor } from '@/utils/alarm'
const props = defineProps({ level: { type: Number, default: 3 } })
const label = computed(() => levelLabel(props.level))
const tone = computed(() => levelTone(props.level))
const color = computed(() => levelColor(props.level))
</script>
<style scoped>
.dot { display: inline-block; width: 6px; height: 6px; border-radius: 50%; margin-right: 5px; vertical-align: middle; }
</style>
