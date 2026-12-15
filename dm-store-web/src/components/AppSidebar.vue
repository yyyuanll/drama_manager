<template>
  <el-menu
    :default-active="activeMenu"
    :collapse="collapsed"
    background-color="#304156"
    text-color="#bfcbd9"
    active-text-color="#409EFF"
    router
    class="sidebar-menu"
  >
    <el-menu-item index="/dashboard">
      <el-icon><DataAnalysis /></el-icon>
      <template #title>工作台</template>
    </el-menu-item>

    <el-sub-menu index="member-group">
      <template #title>
        <el-icon><User /></el-icon>
        <span>会员管理</span>
      </template>
      <el-menu-item index="/members">会员列表</el-menu-item>
      <el-menu-item index="/member-level-config">等级配置</el-menu-item>
      <el-menu-item index="/member-transactions">交易流水</el-menu-item>
      <el-menu-item index="/seat-activities">席次活动</el-menu-item>
    </el-sub-menu>

    <el-sub-menu index="script-group">
      <template #title>
        <el-icon><Document /></el-icon>
        <span>剧本管理</span>
      </template>
      <el-menu-item index="/scripts">剧本列表</el-menu-item>
    </el-sub-menu>

    <el-sub-menu index="schedule-group">
      <template #title>
        <el-icon><Calendar /></el-icon>
        <span>排班管理</span>
      </template>
      <el-menu-item index="/schedules">排班日历</el-menu-item>
      <el-menu-item index="/dm-staff">DM管理</el-menu-item>
      <el-menu-item index="/leaves">请假管理</el-menu-item>
    </el-sub-menu>

    <el-sub-menu index="payroll-group">
      <template #title>
        <el-icon><Money /></el-icon>
        <span>工资管理</span>
      </template>
      <el-menu-item index="/payslips">工资列表</el-menu-item>
      <el-menu-item index="/tiered-base-pay">阶梯底薪配置</el-menu-item>
    </el-sub-menu>

    <el-sub-menu index="admin-group">
      <template #title>
        <el-icon><Setting /></el-icon>
        <span>系统管理</span>
      </template>
      <el-menu-item index="/store-settings">门店设置</el-menu-item>
      <el-menu-item index="/night-shift-config">剧本修仙配置</el-menu-item>
      <el-menu-item index="/expenses">支出管理</el-menu-item>
      <el-menu-item index="/reports">数据报表</el-menu-item>
    </el-sub-menu>
  </el-menu>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

defineProps({ collapsed: Boolean })

const route = useRoute()
const activeMenu = computed(() => route.path)
</script>

<style scoped>
.sidebar-menu {
  border-right: none;
  height: 100%;
}
.sidebar-menu:not(.el-menu--collapse) {
  width: 220px;
}
</style>
