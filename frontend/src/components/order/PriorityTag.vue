<template>
  <span class="priority-tag" :class="`tone-${tone}`">{{ label }}</span>
</template>

<script setup>
import { computed } from 'vue'
import { priorityLabel, priorityTone } from '@/utils/order'

const props = defineProps({
  priority: { type: Number, default: 3 }
})

const label = computed(() => priorityLabel(props.priority))
const tone = computed(() => priorityTone(props.priority))
</script>

<style scoped>
.priority-tag {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 3px;
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.3px;
}

.tone-urgent {
  color: #fff;
  background: #f04438;
}

.tone-high {
  color: #b54708;
  background: #ffe9cf;
}

.tone-normal {
  color: #1a5fd0;
  background: #eaf2ff;
}

.tone-low {
  color: #667085;
  background: #f2f4f7;
}
</style>
