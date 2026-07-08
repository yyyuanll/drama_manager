<template>
  <div class="pagination-wrapper" v-if="total > 0">
    <el-pagination
      v-model:current-page="current"
      v-model:page-size="pageSize"
      :page-sizes="[10, 20, 50, 100]"
      :total="total"
      layout="total, sizes, prev, pager, next, jumper"
      @size-change="emitChange"
      @current-change="emitChange"
    />
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  total: { type: Number, default: 0 },
  page: { type: Number, default: 1 },
  size: { type: Number, default: 20 },
})

const emit = defineEmits(['change'])
const current = ref(props.page)
const pageSize = ref(props.size)

watch(() => props.page, (v) => { current.value = v })
watch(() => props.size, (v) => { pageSize.value = v })

function emitChange() {
  emit('change', { page: current.value, size: pageSize.value })
}
</script>

<style scoped>
.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
