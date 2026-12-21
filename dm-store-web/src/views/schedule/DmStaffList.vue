<template>
  <div class="dm-staff-list">
    <el-card>
      <div class="filter-bar">
        <el-select
          v-model="filters.status"
          placeholder="状态"
          clearable
          style="width: 130px"
        >
          <el-option
            v-for="(label, value) in DM_STATUS"
            :key="value"
            :label="label"
            :value="Number(value)"
          />
        </el-select>
        <el-select
          v-model="filters.employmentType"
          placeholder="雇佣类型"
          clearable
          style="width: 130px"
        >
          <el-option
            v-for="(label, value) in EMPLOYMENT_TYPES"
            :key="value"
            :label="label"
            :value="Number(value)"
          />
        </el-select>
        <el-button type="primary" @click="handleSearch">搜索</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>
    </el-card>

    <el-card style="margin-top: 16px">
      <div class="toolbar">
        <el-button type="primary" @click="showCreateDialog = true">添加DM</el-button>
      </div>
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="name" label="姓名" min-width="120" />
        <el-table-column prop="phone" label="电话" min-width="130" />
        <el-table-column label="雇佣类型" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ EMPLOYMENT_TYPES[row.employmentType] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag
              :type="row.status === 1 ? 'success' : row.status === 2 ? 'warning' : 'danger'"
              size="small"
            >
              {{ DM_STATUS[row.status] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="日基础薪资" width="120">
          <template #default="{ row }">
            {{ formatYuan(row.dailyBasePay) }}
          </template>
        </el-table-column>
        <el-table-column label="入职日期" width="130">
          <template #default="{ row }">
            {{ dayjs(row.joinedAt).format('YYYY-MM-DD') }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="handleView(row)">查看</el-button>
            <el-button link type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
            <el-popconfirm
              title="确定删除该DM？离职DM将从排班选项中移除"
              confirm-button-text="确定"
              cancel-button-text="取消"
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

    <!-- Create / Edit Dialog -->
    <el-dialog
      v-model="showCreateDialog"
      :title="isEditing ? '编辑DM' : '添加DM'"
      width="600px"
      @close="handleDialogClose"
    >
      <el-form ref="dialogFormRef" :model="dialogForm" :rules="dialogRules" label-width="110px">
        <el-form-item label="姓名" prop="name">
          <el-input v-model="dialogForm.name" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="电话" prop="phone">
          <el-input v-model="dialogForm.phone" placeholder="请输入电话" />
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="雇佣类型" prop="employmentType">
              <el-select v-model="dialogForm.employmentType" placeholder="请选择" style="width: 100%">
                <el-option
                  v-for="(label, value) in EMPLOYMENT_TYPES"
                  :key="value"
                  :label="label"
                  :value="Number(value)"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-select v-model="dialogForm.status" placeholder="请选择" style="width: 100%">
                <el-option
                  v-for="(label, value) in DM_STATUS"
                  :key="value"
                  :label="label"
                  :value="Number(value)"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="日基础薪资(元)" prop="dailyBasePay">
          <el-input-number
            v-model="dialogForm.dailyBasePay"
            :min="0"
            :precision="2"
            placeholder="日基础薪资"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreateDialog = false">取消</el-button>
        <el-button
          type="primary"
          :loading="dialogSaving"
          :disabled="dialogLoading || dialogSaving"
          @click="handleDialogConfirm(false)"
        >
          保存
        </el-button>
        <el-button
          type="primary"
          plain
          :loading="dialogSaving"
          :disabled="dialogLoading || dialogSaving"
          @click="handleDialogConfirm(true)"
        >
          保存并配置技能
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { getDmStaffs, getDmStaffDetail, createDmStaff, updateDmStaff, deleteDmStaff } from '@/api/schedule'
import { DM_STATUS, EMPLOYMENT_TYPES } from '@/utils/constants'
import { formatYuan, toYuanString } from '@/utils/money'
import Pagination from '@/components/Pagination.vue'

const router = useRouter()

const list = ref([])
const loading = ref(false)
const total = ref(0)
const pagination = reactive({ page: 1, size: 20 })
const filters = reactive({
  status: null,
  employmentType: null,
})

// Dialog
const showCreateDialog = ref(false)
const isEditing = ref(false)
const editingId = ref(null)
const dialogSaving = ref(false)
const dialogLoading = ref(false)
const dialogFormRef = ref(null)
const dialogForm = reactive({
  name: '',
  phone: '',
  employmentType: null,
  status: 1,
  dailyBasePay: null,
  rowVersion: null,
})

const dialogRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ required: true, message: '请输入电话', trigger: 'blur' }],
  employmentType: [{ required: true, message: '请选择雇佣类型', trigger: 'change' }],
}

async function fetchList() {
  loading.value = true
  try {
    const res = await getDmStaffs({
      ...filters,
      page: pagination.page,
      size: pagination.size,
    })
    list.value = res.records || []
    total.value = res.total || 0
  } catch {
    // handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pagination.page = 1
  fetchList()
}

function handleReset() {
  filters.status = null
  filters.employmentType = null
  pagination.page = 1
  fetchList()
}

function handlePageChange({ page, size }) {
  pagination.page = page
  pagination.size = size
  fetchList()
}

function handleView(row) {
  router.push(`/dm-staff/${row.dmId}`)
}

async function handleEdit(row) {
  isEditing.value = true
  editingId.value = row.dmId
  showCreateDialog.value = true
  dialogLoading.value = true
  try {
    const d = await getDmStaffDetail(row.dmId)
    Object.assign(dialogForm, {
      name: d.name || '',
      phone: d.phone || '',
      employmentType: d.employmentType,
      status: d.status,
      dailyBasePay: d.dailyBasePay != null ? Number(d.dailyBasePay) : null,
      rowVersion: d.rowVersion,
    })
  } catch {
    showCreateDialog.value = false
  } finally {
    dialogLoading.value = false
  }
}

function handleDialogClose() {
  isEditing.value = false
  editingId.value = null
  dialogFormRef.value?.resetFields()
  Object.assign(dialogForm, {
    name: '',
    phone: '',
    employmentType: null,
    status: 1,
    dailyBasePay: null,
    rowVersion: null,
  })
}

async function handleDelete(row) {
  try {
    await deleteDmStaff(row.dmId)
    ElMessage.success('已标记为离职')
    fetchList()
  } catch {
    // handled by interceptor
  }
}

async function handleDialogConfirm(goSkills = false) {
  if (dialogSaving.value || dialogLoading.value) return
  const valid = await dialogFormRef.value.validate().catch(() => false)
  if (!valid) return
  dialogSaving.value = true
  try {
    const payload = {
      name: dialogForm.name.trim(),
      phone: dialogForm.phone,
      employmentType: dialogForm.employmentType,
      dailyBasePay: dialogForm.dailyBasePay != null ? toYuanString(dialogForm.dailyBasePay) : null,
    }
    let targetId
    if (isEditing.value) {
      payload.rowVersion = dialogForm.rowVersion
      await updateDmStaff(editingId.value, payload)
      targetId = editingId.value
      ElMessage.success('更新成功')
    } else {
      const created = await createDmStaff(payload)
      targetId = created?.dmId
      ElMessage.success('添加成功')
    }
    showCreateDialog.value = false
    fetchList()
    if (goSkills) {
      if (!targetId) {
        ElMessage.warning('保存成功，请从 DM 详情继续配置技能')
        return
      }
      try {
        await router.push({ path: `/dm-staff/${targetId}`, query: { tab: 'skills' } })
      } catch {
        ElMessage.warning('已保存，但跳转失败，请从 DM 详情继续配置技能')
      }
    }
  } catch {
    // handled by interceptor；人员保存失败不跳转
  } finally {
    dialogSaving.value = false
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
</style>
