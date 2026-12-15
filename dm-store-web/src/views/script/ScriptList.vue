<template>
  <div class="script-list">
    <el-card>
      <div class="filter-bar">
        <el-input
          v-model="filters.keyword"
          placeholder="搜索剧本名称"
          clearable
          style="width: 200px"
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="filters.type"
          placeholder="剧本类型"
          clearable
          style="width: 150px"
        >
          <el-option
            v-for="(label, value) in SCRIPT_TYPES"
            :key="value"
            :label="label"
            :value="Number(value)"
          />
        </el-select>
        <el-select
          v-model="filters.status"
          placeholder="状态"
          clearable
          style="width: 120px"
        >
          <el-option
            v-for="(label, value) in SCRIPT_STATUS"
            :key="value"
            :label="label"
            :value="Number(value)"
          />
        </el-select>
        <el-select
          v-model="filters.difficulty"
          placeholder="难度"
          clearable
          style="width: 120px"
        >
          <el-option
            v-for="i in 5"
            :key="i"
            :label="difficultyLabel(i)"
            :value="i"
          />
        </el-select>
        <el-button type="primary" @click="handleSearch">搜索</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>
    </el-card>

    <el-card style="margin-top: 16px">
      <div class="toolbar">
        <el-button type="primary" @click="handleCreate">添加剧本</el-button>
      </div>
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="name" label="剧本名称" min-width="160" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ SCRIPT_TYPES[row.type] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="140">
          <template #default="{ row }">
            <span class="stars">{{ starsHtml(row.difficulty) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="时长" width="100">
          <template #default="{ row }">
            {{ row.durationHours }}小时
          </template>
        </el-table-column>
        <el-table-column label="玩家人数" width="110">
          <template #default="{ row }">
            {{ row.playerMin }}-{{ row.playerMax }}人
          </template>
        </el-table-column>
        <el-table-column label="角色数 / 修仙角色" width="150">
          <template #default="{ row }">
            <span v-if="!row.characterCount" style="color: #e6a23c">待配置</span>
            <span v-else>{{ row.characterCount }} / {{ row.nightEligibleCount ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="可排班" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.schedulable ? 'success' : 'warning'" size="small">
              {{ row.schedulable ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ SCRIPT_STATUS[row.status] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170">
          <template #default="{ row }">
            {{ dayjs(row.createdAt).format('YYYY-MM-DD HH:mm') }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="handleView(row)">查看</el-button>
            <el-button link type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button
              link
              :type="row.status === 1 ? 'warning' : 'success'"
              size="small"
              @click="handleToggleStatus(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-popconfirm
              title="确定删除该剧本吗？"
              @confirm="handleDelete(row)"
            >
              <template #reference>
                <el-button link type="danger" size="small">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
      <Pagination
        :total="total"
        :page="pagination.page"
        :size="pagination.size"
        @change="handlePageChange"
      />
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { getScripts, deleteScript, disableScript, enableScript } from '@/api/script'
import { SCRIPT_TYPES, SCRIPT_STATUS } from '@/utils/constants'
import Pagination from '@/components/Pagination.vue'

const router = useRouter()

const list = ref([])
const loading = ref(false)
const total = ref(0)
const pagination = reactive({ page: 1, size: 20 })
const filters = reactive({
  keyword: '',
  type: null,
  status: null,
  difficulty: null,
})

function difficultyLabel(level) {
  return '⭐'.repeat(level)
}

function starsHtml(level) {
  return '⭐'.repeat(level || 0)
}

async function fetchList() {
  loading.value = true
  try {
    const res = await getScripts({
      ...filters,
      page: pagination.page,
      size: pagination.size,
    })
    list.value = res.records || []
    total.value = res.total || 0
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pagination.page = 1
  fetchList()
}

function handleReset() {
  filters.keyword = ''
  filters.type = null
  filters.status = null
  filters.difficulty = null
  pagination.page = 1
  fetchList()
}

function handlePageChange({ page, size }) {
  pagination.page = page
  pagination.size = size
  fetchList()
}

function handleCreate() {
  router.push('/scripts/create')
}

function handleView(row) {
  router.push(`/scripts/${row.scriptId}`)
}

function handleEdit(row) {
  router.push(`/scripts/${row.scriptId}`)
}

async function handleToggleStatus(row) {
  try {
    if (row.status === 1) {
      await disableScript(row.scriptId)
      ElMessage.success('已停用')
    } else {
      await enableScript(row.scriptId)
      ElMessage.success('已启用')
    }
    fetchList()
  } catch {
    // error handled by interceptor
  }
}

async function handleDelete(row) {
  try {
    await deleteScript(row.scriptId)
    ElMessage.success('已删除')
    fetchList()
  } catch {
    // error handled by interceptor
  }
}

onMounted(() => {
  fetchList()
})
</script>

<style scoped>
.filter-bar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
}
.toolbar {
  margin-bottom: 12px;
}
.stars {
  letter-spacing: 2px;
}
</style>
