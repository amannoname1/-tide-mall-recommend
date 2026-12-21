<template>
  <!-- 用错误边界包裹路由视图：
       任何页面渲染异常时显示可读提示，而不是整屏空白 -->
  <ErrorBoundary>
    <router-view />
  </ErrorBoundary>
</template>

<script setup>
import ErrorBoundary from './components/ErrorBoundary.js'
// 全局样式统一在 main.js 引入的 styles/theme.css 中定义
</script>