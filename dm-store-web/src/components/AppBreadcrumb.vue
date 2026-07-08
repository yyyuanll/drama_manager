<template>
  <div class="breadcrumb-wrapper" v-if="breadcrumbs.length">
    <el-breadcrumb separator="/">
      <el-breadcrumb-item v-for="item in breadcrumbs" :key="item.path" :to="item.path">
        {{ item.title }}
      </el-breadcrumb-item>
    </el-breadcrumb>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const breadcrumbs = computed(() => {
  const matched = route.matched.filter(r => r.meta?.title)
  return matched.map(r => ({ path: r.path, title: r.meta.title }))
})
</script>

<style scoped>
.breadcrumb-wrapper {
  padding: 12px 20px;
  background: #fff;
  border-bottom: 1px solid #e6e6e6;
}
</style>
