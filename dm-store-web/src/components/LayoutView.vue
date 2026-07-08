<template>
  <el-container class="layout-container">
    <el-aside :width="isCollapsed ? '64px' : '220px'" class="layout-aside">
      <AppSidebar :collapsed="isCollapsed" />
    </el-aside>
    <el-container>
      <el-header class="layout-header">
        <AppHeader @toggle="isCollapsed = !isCollapsed" />
      </el-header>
      <AppBreadcrumb />
      <el-main class="layout-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref } from 'vue'
import AppHeader from './AppHeader.vue'
import AppSidebar from './AppSidebar.vue'
import AppBreadcrumb from './AppBreadcrumb.vue'

const isCollapsed = ref(false)
</script>

<style scoped>
.layout-container {
  height: 100vh;
}
.layout-aside {
  background-color: #304156;
  transition: width 0.3s;
  overflow: hidden;
}
.layout-header {
  background: #fff;
  border-bottom: 1px solid #e6e6e6;
  padding: 0 20px;
  height: 60px;
  display: flex;
  align-items: center;
}
.layout-main {
  background: #f0f2f5;
  padding: 20px;
  min-height: calc(100vh - 60px - 40px);
}
</style>
