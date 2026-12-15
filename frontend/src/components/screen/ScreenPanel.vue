<template>
  <section class="screen-panel" :class="{ dense }">
    <span class="corner tl"></span><span class="corner tr"></span>
    <span class="corner bl"></span><span class="corner br"></span>
    <header v-if="title" class="panel-head">
      <span class="head-bar"></span>
      <span class="head-title">{{ title }}</span>
      <span v-if="tag" class="head-tag">{{ tag }}</span>
      <span v-if="$slots.extra" class="head-extra"><slot name="extra" /></span>
    </header>
    <div class="panel-body">
      <slot />
    </div>
  </section>
</template>

<script setup>
defineProps({
  title: { type: String, default: '' },
  tag: { type: String, default: '' },
  dense: { type: Boolean, default: false }
})
</script>

<style scoped>
.screen-panel {
  position: relative;
  background: linear-gradient(180deg, rgba(13, 34, 62, 0.86), rgba(7, 22, 40, 0.9));
  border: 1px solid rgba(66, 139, 224, 0.24);
  border-radius: 6px;
  padding: 10px 12px 12px;
  backdrop-filter: blur(6px);
  box-shadow: inset 0 0 24px rgba(20, 80, 160, 0.12);
  min-height: 0;
}
.screen-panel.dense { padding: 8px 10px 10px; }
.corner { position: absolute; width: 10px; height: 10px; border-color: #2f9de0; border-style: solid; opacity: 0.85; pointer-events: none; }
.corner.tl { top: -1px; left: -1px; border-width: 2px 0 0 2px; }
.corner.tr { top: -1px; right: -1px; border-width: 2px 2px 0 0; }
.corner.bl { bottom: -1px; left: -1px; border-width: 0 0 2px 2px; }
.corner.br { bottom: -1px; right: -1px; border-width: 0 2px 2px 0; }
.panel-head { display: flex; align-items: center; gap: 8px; height: 20px; margin-bottom: 8px; }
.head-bar { width: 3px; height: 12px; background: linear-gradient(180deg, #4fd0ff, #1e6fff); border-radius: 2px; }
.head-title { font-size: 13px; font-weight: 600; letter-spacing: 0.4px; color: #dcecff; white-space: nowrap; }
.head-tag { font-size: 11px; color: #4fd0ff; border: 1px solid rgba(79, 208, 255, 0.35); border-radius: 3px; padding: 0 5px; line-height: 16px; }
.head-extra { margin-left: auto; font-size: 11px; color: #7fa3cc; }
.panel-body { min-height: 0; }
</style>
