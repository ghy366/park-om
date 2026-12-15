<template>
  <el-tag :type="tone" size="small" effect="plain" disable-transitions>{{ label }}</el-tag>
</template>
<script setup>
import { computed } from 'vue'
import { statusLabel, statusTone } from '@/utils/alarm'
const props = defineProps({ status: { type: Number, default: 0 } })
const label = computed(() => statusLabel(props.status))
const tone = computed(() => statusTone(props.status))
</script>
