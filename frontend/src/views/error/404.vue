<template>
  <div class="err-page">
    <div class="code num-font">404</div>
    <div class="title">页面不存在</div>
    <div class="desc">访问的页面可能已被移除，或该功能模块尚未开放</div>
    <el-button type="primary" @click="$router.push('/dashboard')">返回监控首页</el-button>
  </div>
</template>

<script setup>
</script>

<style scoped>
.err-page {
  height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  background: #f4f7fb;
}

.code {
  font-size: 76px;
  font-weight: 700;
  color: #d5dfee;
  letter-spacing: 6px;
}

.title {
  font-size: 20px;
  font-weight: 600;
  color: #16233a;
}

.desc {
  font-size: 13px;
  color: #7b8aa1;
  margin-bottom: 12px;
}
</style>
