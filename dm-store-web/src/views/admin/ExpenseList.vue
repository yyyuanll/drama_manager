<template>
  <div class="expense-list">
    <!-- Filters -->
    <el-card class="filter-card">
      <el-row :gutter="16" align="middle">
        <el-col :span="6">
          <el-select v-model="filterType" placeholder="支出类型" clearable @change="handleSearch">
            <el-option
              v-for="(label, val) in EXPENSE_TYPES"
              :key="val"
              :label="label"
              :value="Number(val)"
            />
          </el-select>
        </el-col>
        <el-col :span="10">
          <el-date-picker
            v-model="filterDateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            @change="handleSearch"
          />
        </el-col>
        <el-col :span="4">
          <el-button type="primary" @click="handleAdd">新增支出</el-button>
        </el-col>
      </el-row>
    </el-card>

    <!-- Table -->
    <el-card class="table-card">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag>{{ EXPENSE_TYPES[row.expenseType] || '其他' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="130" align="right">
          <template #default="{ row }">
            <strong>{{ formatMoney(row.amount) }}</strong>
          </template>
        </el-table-column>
        <el-table-column prop="expenseDate" label="支出日期" width="130" />
        <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
        <el-table-column prop="payee" label="收款方" width="140" />
        <el-table-column prop="createdBy" label="登记人" width="100" />
        <el-table-column label="操作" width="160" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button type="danger" link size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination :total="total" :page="page" :size="size" @change="onPageChange" />
    </el-card>

    <!-- Add/Edit Dialog -->
    <el-dialog
      v-model="showDialog"
      :title="dialogTitle"
      width="520px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="类型" prop="type">
          <el-select v-model="form.type" placeholder="请选择支出类型" style="width: 100%">
            <el-option
              v-for="(label, val) in EXPENSE_TYPES"
              :key="val"
              :label="label"
              :value="Number(val)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="金额(元)" prop="amount">
          <el-input-number
            v-model="form.amount"
            :precision="2"
            :min="0.01"
            :step="1"
            style="width: 100%"
            placeholder="请输入金额"
          />
        </el-form-item>
        <el-form-item label="支出日期" prop="expenseDate">
          <el-date-picker
            v-model="form.expenseDate"
            type="date"
            placeholder="选择日期"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input v-model="form.description" placeholder="请输入描述" />
        </el-form-item>
        <el-form-item label="收款方" prop="payee">
          <el-input v-model="form.payee" placeholder="请输入收款方" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showDialog = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitting">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getExpenses, createExpense, updateExpense, deleteExpense } from '@/api/admin'
import { formatMoney } from '@/utils/money'
import { EXPENSE_TYPES } from '@/utils/constants'
import Pagination from '@/components/Pagination.vue'

// ---- List ----
const list = ref([])
const loading = ref(false)
const total = ref(0)
const page = ref(1)
const size = ref(20)
const filterType = ref(null)
const filterDateRange = ref(null)

async function fetchList() {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (filterType.value) params.expenseType = filterType.value
    if (filterDateRange.value) {
      params.startDate = filterDateRange.value[0]
      params.endDate = filterDateRange.value[1]
    }
    const res = await getExpenses(params)
    list.value = res.list || []
    total.value = res.total || 0
  } catch {
    // error handled in interceptor
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  fetchList()
}

function onPageChange({ page: p, size: s }) {
  page.value = p
  size.value = s
  fetchList()
}

// ---- Dialog ----
const showDialog = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const editingId = ref(null)

const dialogTitle = computed(() => (editingId.value ? '编辑支出' : '新增支出'))

const form = ref({
  type: null,
  amount: null,
  expenseDate: '',
  description: '',
  payee: '',
})

const rules = {
  type: [{ required: true, message: '请选择支出类型', trigger: 'change' }],
  amount: [{ required: true, message: '请输入金额', trigger: 'blur' }],
  expenseDate: [{ required: true, message: '请选择支出日期', trigger: 'change' }],
  description: [{ required: true, message: '请输入描述', trigger: 'blur' }],
  payee: [{ required: true, message: '请输入收款方', trigger: 'blur' }],
}

function handleAdd() {
  editingId.value = null
  form.value = { type: null, amount: null, expenseDate: '', description: '', payee: '' }
  showDialog.value = true
}

function handleEdit(row) {
  editingId.value = row.expenseId
  form.value = {
    type: row.expenseType,
    amount: row.amount ? parseFloat(row.amount) : null,
    expenseDate: row.expenseDate,
    description: row.description || '',
    payee: row.payee || '',
  }
  showDialog.value = true
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const data = {
      expenseType: form.value.type,
      amount: Math.round(form.value.amount * 100),
      expenseDate: form.value.expenseDate,
      description: form.value.description,
      payee: form.value.payee,
    }
    if (editingId.value) {
      await updateExpense(editingId.value, data)
      ElMessage.success('编辑成功')
    } else {
      await createExpense(data)
      ElMessage.success('新增成功')
    }
    showDialog.value = false
    fetchList()
  } catch {
    // error handled in interceptor
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除该支出记录？金额：${formatMoney(row.amount)}`, '删除确认', {
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await deleteExpense(row.expenseId)
    ElMessage.success('删除成功')
    fetchList()
  } catch {
    // error handled in interceptor
  }
}

onMounted(() => {
  fetchList()
})
</script>

<style scoped>
.expense-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.filter-card {
  margin-bottom: 0;
}
</style>
