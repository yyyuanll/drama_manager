<template>
  <div class="leave-record">
    <el-card>
      <div class="filter-bar">
        <el-input
          v-model="filters.keyword"
          placeholder="DM姓名搜索"
          clearable
          style="width: 180px"
        />
        <el-select
          v-model="filters.status"
          placeholder="状态"
          clearable
          style="width: 130px"
        >
          <el-option
            v-for="(label, value) in LEAVE_STATUS"
            :key="value"
            :label="label"
            :value="Number(value)"
          />
        </el-select>
        <el-date-picker
          v-model="filters.dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
        />
        <el-button type="primary" @click="handleSearch">搜索</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>
    </el-card>

    <el-card style="margin-top: 16px">
      <div class="toolbar">
        <el-button type="primary" @click="showCreateDialog = true">添加请假</el-button>
      </div>
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="dmName" label="DM姓名" min-width="120" />
        <el-table-column label="请假类型" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ LEAVE_TYPES[row.leaveType] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="日期范围" width="210">
          <template #default="{ row }">
            {{ dayjs(row.startDate).format('YYYY-MM-DD') }} ~ {{ dayjs(row.endDate).format('YYYY-MM-DD') }}
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag
              :type="leaveStatusTagType(row.status)"
              size="small"
            >
              {{ LEAVE_STATUS[row.status] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="danger" size="small" @click="handleDelete(row)">
              删除
            </el-button>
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

    <!-- Create Leave Dialog -->
    <el-dialog
      v-model="showCreateDialog"
      title="添加请假"
      width="550px"
      @close="handleDialogClose"
    >
      <el-form ref="dialogFormRef" :model="dialogForm" :rules="dialogRules" label-width="100px">
        <el-form-item label="DM" prop="dmId">
          <el-select v-model="dialogForm.dmId" placeholder="请选择DM" filterable style="width: 100%">
            <el-option
              v-for="dm in dmStaffOptions"
              :key="dm.dmId"
              :label="dm.name"
              :value="dm.dmId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="请假类型" prop="leaveType">
          <el-select v-model="dialogForm.leaveType" placeholder="请选择" style="width: 100%">
            <el-option
              v-for="(label, value) in LEAVE_TYPES"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="开始日期" prop="startDate">
              <el-date-picker
                v-model="dialogForm.startDate"
                type="date"
                placeholder="开始日期"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束日期" prop="endDate">
              <el-date-picker
                v-model="dialogForm.endDate"
                type="date"
                placeholder="结束日期"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="原因" prop="reason">
          <el-input v-model="dialogForm.reason" type="textarea" :rows="3" placeholder="请输入请假原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button type="primary" :loading="dialogSaving" @click="handleDialogConfirm">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import { getLeaves, createLeave, deleteLeave } from '@/api/schedule'
import { getDmStaffs } from '@/api/schedule'
import { LEAVE_TYPES, LEAVE_STATUS } from '@/utils/constants'
import Pagination from '@/components/Pagination.vue'

const list = ref([])
const loading = ref(false)
const total = ref(0)
const pagination = reactive({ page: 1, size: 20 })
const filters = reactive({
  keyword: '',
  status: null,
  dateRange: null,
})

// Create dialog
const showCreateDialog = ref(false)
const dialogSaving = ref(false)
const dialogFormRef = ref(null)
const dmStaffOptions = ref([])
const dialogForm = reactive({
  dmId: null,
  leaveType: null,
  startDate: '',
  endDate: '',
  reason: '',
})

const dialogRules = {
  dmId: [{ required: true, message: '请选择DM', trigger: 'change' }],
  leaveType: [{ required: true, message: '请选择请假类型', trigger: 'change' }],
  startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }],
  reason: [{ required: true, message: '请输入原因', trigger: 'blur' }],
}

// Reject dialog
function leaveStatusTagType(status) {
  const map = { 1: 'success', 2: 'info' }
  return map[status] || 'info'
}

async function fetchList() {
  loading.value = true
  try {
    const params = {
      ...filters,
      page: pagination.page,
      size: pagination.size,
    }
    if (filters.dateRange) {
      params.startDate = filters.dateRange[0]
      params.endDate = filters.dateRange[1]
    }
    delete params.dateRange
    const res = await getLeaves(params)
    list.value = res.records || []
    total.value = res.total || 0
  } catch {
    // handled by interceptor
  } finally {
    loading.value = false
  }
}

async function loadDmStaff() {
  try {
    const res = await getDmStaffs({ page: 1, size: 999, status: 1 })
    dmStaffOptions.value = res.records || []
  } catch {
    // handled by interceptor
  }
}

function handleSearch() {
  pagination.page = 1
  fetchList()
}

function handleReset() {
  filters.keyword = ''
  filters.status = null
  filters.dateRange = null
  pagination.page = 1
  fetchList()
}

function handlePageChange({ page, size }) {
  pagination.page = page
  pagination.size = size
  fetchList()
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定删除该请假记录吗？', '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteLeave(row.leaveId)
    ElMessage.success('已删除')
    fetchList()
  } catch {
    // handled by interceptor
  }
}

async function handleDialogConfirm() {
  const valid = await dialogFormRef.value.validate().catch(() => false)
  if (!valid) return
  dialogSaving.value = true
  try {
    await createLeave({ ...dialogForm })
    ElMessage.success('请假申请已添加')
    showCreateDialog.value = false
    fetchList()
  } catch {
    // handled by interceptor
  } finally {
    dialogSaving.value = false
  }
}

function handleDialogClose() {
  dialogFormRef.value?.resetFields()
  Object.assign(dialogForm, {
    dmId: null,
    leaveType: null,
    startDate: '',
    endDate: '',
    reason: '',
  })
}

onMounted(() => {
  fetchList()
  loadDmStaff()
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
</style>
