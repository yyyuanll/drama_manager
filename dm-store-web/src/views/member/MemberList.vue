<template>
  <div class="member-list">
    <!-- Search & Filters -->
    <el-card shadow="never" class="filter-card">
      <el-form :inline="true" :model="filterForm" size="default">
        <el-form-item label="关键词">
          <el-input
            v-model="filterForm.keyword"
            placeholder="姓名/手机号"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="等级">
          <el-select
            v-model="filterForm.level"
            placeholder="全部"
            clearable
            style="width: 140px"
          >
            <el-option
              v-for="(label, value) in MEMBER_LEVELS"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="filterForm.status"
            placeholder="全部"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="(label, value) in MEMBER_STATUS"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
          <el-button type="success" @click="openAddDialog">添加会员</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- Table -->
    <el-card shadow="never" style="margin-top: 16px">
      <el-table :data="list" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="name" label="姓名" min-width="100" />
        <el-table-column prop="phone" label="手机号" min-width="130" />
        <el-table-column label="等级" width="110">
          <template #default="{ row }">
            <el-tag :type="levelTagType(row.level)" size="small">
              {{ MEMBER_LEVELS[row.level] || '未知' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="余额" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.balance) }}
          </template>
        </el-table-column>
        <el-table-column label="累计消费" width="120">
          <template #default="{ row }">
            {{ formatMoney(row.totalSpent) }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'warning'" size="small">
              {{ MEMBER_STATUS[row.status] || '未知' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="注册时间" min-width="160" />
        <el-table-column label="操作" min-width="280" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="viewDetail(row.memberId)">
              详情
            </el-button>
            <el-button size="small" type="success" link @click="goRecharge(row.memberId)">
              充值
            </el-button>
            <el-button size="small" type="danger" link @click="openDeductDialog(row)">
              扣费
            </el-button>
            <el-popconfirm
              v-if="row.status === 1"
              title="确定要冻结该会员吗？"
              @confirm="handleFreeze(row.memberId)"
            >
              <template #reference>
                <el-button size="small" type="warning" link>冻结</el-button>
              </template>
            </el-popconfirm>
            <el-popconfirm
              v-else
              title="确定要解冻该会员吗？"
              @confirm="handleUnfreeze(row.memberId)"
            >
              <template #reference>
                <el-button size="small" type="success" link>解冻</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="pager.page"
          v-model:page-size="pager.size"
          :page-sizes="[10, 20, 50, 100]"
          :total="pager.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="fetchList"
          @current-change="fetchList"
        />
      </div>
    </el-card>

    <!-- Add Member Dialog -->
    <el-dialog
      v-model="dialogVisible"
      title="添加会员"
      width="500px"
      :close-on-click-modal="false"
    >
      <el-form
        ref="addFormRef"
        :model="addForm"
        :rules="addRules"
        label-width="80px"
      >
        <el-form-item label="姓名" prop="name">
          <el-input v-model="addForm.name" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="addForm.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="会员等级" prop="level">
          <el-select v-model="addForm.level" style="width: 100%">
            <el-option
              v-for="(label, value) in MEMBER_LEVELS"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="addForm.remark"
            type="textarea"
            :rows="2"
            placeholder="选填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleAddMember">
          确定
        </el-button>
      </template>
    </el-dialog>

    <!-- Deduct Dialog -->
    <el-dialog
      v-model="deductVisible"
      title="会员扣费"
      width="480px"
      :close-on-click-modal="false"
    >
      <el-form
        ref="deductFormRef"
        :model="deductForm"
        :rules="deductRules"
        label-width="90px"
      >
        <el-form-item label="会员">
          <span>{{ deductTarget.name }}（当前余额 ¥{{ deductTargetBalance }}）</span>
        </el-form-item>
        <el-form-item label="扣费金额" prop="amount">
          <el-input-number
            v-model="deductForm.amount"
            :min="0.01"
            :precision="2"
            :step="1"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="支付方式" prop="paymentMethod">
          <el-select v-model="deductForm.paymentMethod" style="width: 100%">
            <el-option
              v-for="(label, value) in PAYMENT_METHODS"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="deductForm.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deductVisible = false">取消</el-button>
        <el-button type="danger" :loading="deducting" @click="handleDeduct">确认扣费</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  getMembers,
  createMember,
  freezeMember,
  unfreezeMember,
  deductMember,
} from '@/api/member'
import { formatMoney } from '@/utils/money'
import { MEMBER_LEVELS, MEMBER_STATUS, PAYMENT_METHODS } from '@/utils/constants'

const router = useRouter()

// --- Filter ---
const filterForm = reactive({
  keyword: '',
  level: null,
  status: null,
})

// --- List ---
const list = ref([])
const loading = ref(false)
const pager = reactive({ page: 1, size: 20, total: 0 })

function buildListParams() {
  const params = { page: pager.page, size: pager.size }
  if (filterForm.keyword) params.keyword = filterForm.keyword
  if (filterForm.level) params.level = filterForm.level
  if (filterForm.status) params.status = filterForm.status
  return params
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getMembers(buildListParams())
    if (Array.isArray(data)) {
      list.value = data
      pager.total = data.length
    } else if (data) {
      list.value = data.list || data.records || []
      pager.total = data.total ?? list.value.length
    }
  } catch {
    // Handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pager.page = 1
  fetchList()
}

function handleReset() {
  filterForm.keyword = ''
  filterForm.level = null
  filterForm.status = null
  pager.page = 1
  fetchList()
}

// --- Actions ---
function viewDetail(id) {
  router.push(`/members/${id}`)
}

function goRecharge(id) {
  router.push(`/members/${id}/recharge`)
}

async function handleFreeze(id) {
  try {
    await freezeMember(id)
    ElMessage.success('已冻结')
    fetchList()
  } catch { /* handled */ }
}

async function handleUnfreeze(id) {
  try {
    await unfreezeMember(id)
    ElMessage.success('已解冻')
    fetchList()
  } catch { /* handled */ }
}

// --- Level tag type ---
function levelTagType(level) {
  const map = { 1: 'info', 2: '', 3: 'warning', 4: 'danger' }
  return map[level] || 'info'
}

// --- Add Dialog ---
const dialogVisible = ref(false)
const addFormRef = ref(null)
const submitting = ref(false)

const addForm = reactive({
  name: '',
  phone: '',
  level: 1,
  remark: '',
})

const addRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  level: [{ required: true, message: '请选择等级', trigger: 'change' }],
}

function openAddDialog() {
  addForm.name = ''
  addForm.phone = ''
  addForm.level = 1
  addForm.remark = ''
  addFormRef.value?.resetFields()
  dialogVisible.value = true
}

async function handleAddMember() {
  const valid = await addFormRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    await createMember({ ...addForm })
    ElMessage.success('添加成功')
    dialogVisible.value = false
    fetchList()
  } catch { /* handled */ } finally {
    submitting.value = false
  }
}

// --- Deduct Dialog ---
const deductVisible = ref(false)
const deducting = ref(false)
const deductFormRef = ref(null)
const deductTarget = reactive({ memberId: null, name: '', balance: 0 })
const deductForm = reactive({ amount: null, paymentMethod: 5, remark: '' })
const deductRules = {
  amount: [{ required: true, message: '请输入扣费金额', trigger: 'blur' }],
  paymentMethod: [{ required: true, message: '请选择支付方式', trigger: 'change' }],
}
const deductTargetBalance = computed(() => {
  const n = Number(deductTarget.balance)
  return isNaN(n) ? '0.00' : n.toFixed(2)
})

function openDeductDialog(row) {
  deductTarget.memberId = row.memberId
  deductTarget.name = row.name
  deductTarget.balance = row.balance
  deductForm.amount = null
  deductForm.paymentMethod = 5
  deductForm.remark = ''
  deductFormRef.value?.resetFields()
  deductVisible.value = true
}

async function handleDeduct() {
  const valid = await deductFormRef.value.validate().catch(() => false)
  if (!valid) return
  if (Number(deductForm.amount) > Number(deductTarget.balance)) {
    ElMessage.warning('扣费金额不能超过当前余额')
    return
  }
  deducting.value = true
  try {
    await deductMember(deductTarget.memberId, {
      amount: deductForm.amount,
      paymentMethod: deductForm.paymentMethod,
      remark: deductForm.remark,
    })
    ElMessage.success('扣费成功')
    deductVisible.value = false
    fetchList()
  } catch { /* handled */ } finally {
    deducting.value = false
  }
}

onMounted(() => {
  fetchList()
})
</script>

<style scoped>
.member-list {
  padding: 4px;
}

.filter-card {
  margin-bottom: 0;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
