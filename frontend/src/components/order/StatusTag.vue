<template>
  <span class="order-status-tag" :class="`tone-${tone}`">
    <i class="dot" />
    {{ label }}
  </span>
</template>

<script setup>
import { computed } from 'vue'
import { statusLabel, statusTone } from '@/utils/order'

const props = defineProps({
  status: { type: Number, default: null }
})

const label = computed(() => statusLabel(props.status))
const tone = computed(() => statusTone(props.status))
</script>

<style scoped>
.order-status-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 8px;
  border-radius: 4px;
  font-size: 12px;
  line-height: 1;
  white-space: nowrap;
  border: 1px solid transparent;
}

.dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
}

.tone-audit {
  color: #b25e00;
  background: #fff5e6;
  border-color: #ffdfae;
}

.tone-dispatch {
  color: #5b3fd1;
  background: #f1edff;
  border-color: #dcd2ff;
}

.tone-accept {
  color: #1a5fd0;
  background: #eaf2ff;
  border-color: #c9ddff;
}

.tone-processing {
  color: #0b7c93;
  background: #e6f8fb;
  border-color: #b8e9f2;
}

.tone-verify {
  color: #b54708;
  background: #fff4ed;
  border-color: #ffd6bd;
}

.tone-done {
  color: #0a7a4a;
  background: #e8f8f0;
  border-color: #b7e8ce;
}

.tone-rejected {
  color: #b42318;
  background: #fdecea;
  border-color: #fbd0cc;
}

.tone-cancelled {
  color: #667085;
  background: #f2f4f7;
  border-color: #e0e4ea;
}

.tone-returned {
  color: #a15c07;
  background: #fef3e2;
  border-color: #fadfae;
}
</style>
