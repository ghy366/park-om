<template>
  <div class="image-upload">
    <div v-for="(url, index) in modelValue" :key="url + index" class="thumb">
      <el-image
        :src="url"
        fit="cover"
        :preview-src-list="modelValue"
        :initial-index="index"
        preview-teleported
        hide-on-click-modal
      />
      <span class="thumb-remove" title="移除" @click="removeAt(index)">
        <el-icon><Close /></el-icon>
      </span>
    </div>

    <el-upload
      v-if="modelValue.length < limit"
      class="uploader"
      :show-file-list="false"
      :http-request="handleUpload"
      accept="image/jpeg,image/png,image/gif,image/webp"
    >
      <div class="thumb trigger" :class="{ uploading }">
        <el-icon v-if="!uploading"><Plus /></el-icon>
        <span v-else class="loading">上传中</span>
      </div>
    </el-upload>

    <div v-if="!modelValue.length" class="hint">{{ hint }}</div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Close, Plus } from '@element-plus/icons-vue'
import { uploadImage } from '@/api/order'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  limit: { type: Number, default: 4 },
  hint: { type: String, default: '支持 jpg / png / gif / webp，单张不超过 5MB' }
})

const emit = defineEmits(['update:modelValue'])

const uploading = ref(false)

const removeAt = (index) => {
  const next = [...props.modelValue]
  next.splice(index, 1)
  emit('update:modelValue', next)
}

const handleUpload = async (options) => {
  const file = options.file
  if (!file) return
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error('图片不能超过 5MB')
    return
  }
  uploading.value = true
  try {
    const res = await uploadImage(file)
    const url = res?.data?.url
    if (url) {
      emit('update:modelValue', [...props.modelValue, url])
    }
  } finally {
    uploading.value = false
  }
}
</script>

<style scoped>
.image-upload {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 10px;
}

.thumb {
  position: relative;
  width: 84px;
  height: 84px;
  border-radius: 6px;
  overflow: hidden;
  border: 1px solid var(--park-border);
  background: #f7f9fc;
}

.thumb :deep(.el-image) {
  width: 100%;
  height: 100%;
}

.thumb-remove {
  position: absolute;
  top: 2px;
  right: 2px;
  width: 18px;
  height: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: rgba(12, 23, 40, 0.65);
  color: #fff;
  font-size: 11px;
  cursor: pointer;
  opacity: 0;
  transition: opacity 0.2s;
}

.thumb:hover .thumb-remove {
  opacity: 1;
}

.trigger {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--park-text-placeholder);
  border-style: dashed;
  cursor: pointer;
  transition: all 0.2s;
  font-size: 20px;
}

.trigger:hover {
  color: var(--park-primary);
  border-color: var(--park-primary);
  background: #f2f7ff;
}

.trigger.uploading {
  cursor: wait;
}

.loading {
  font-size: 12px;
}

.hint {
  flex: 1;
  min-width: 180px;
  font-size: 12px;
  color: var(--park-text-placeholder);
  line-height: 84px;
}
</style>
