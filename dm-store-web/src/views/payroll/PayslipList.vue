<template>
  <div class="payslip-list">
    <el-card class="filter-card">
      <el-row :gutter="16" align="middle">
        <el-col :span="6">
          <el-date-picker
            v-model="filterMonth"
            type="month"
            placeholder="选择月份"
            format="YYYY-MM"
            value-format="YYYY-MM"
            clearable
            @change="handleSearch"
          />
        </el-col>
        <el-col :span="6">
          <el-select
            v-model="generateDmId"
            placeholder="全部DM（不选则全店生成）"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="dm in dmOptions"
              :key="dm.dmId"
              :label="dm.name"
              :value="dm.dmId"
            />
          </el-select>
        </el-col>
        <el-col :span="6">
          <el-button type="primary" @click="handleGenerate" :loading="generating">
            {{ generateDmId ? '生成/重算该DM' : '生成工资单' }}
          </el-button>
          <el-button
            v-if="selectedIds.length > 0"
            type="success"
            @click="handleBatchConfirm"
            :loading="batchConfirming"
          >
            批量确认 ({{ selectedIds.length }})
          </el-button>
        </el-col>
      </el-row>
    </el-card>

    <el-card class="table-card">
      <el-table :data="list" v-loading="loading" @selection-change="handleSelectionChange" stripe>
        <el-table-column type="selection" width="50" :selectable="(row) => row.status === 1" />
        <el-table-column prop="dmName" label="DM姓名" min-width="100" />
        <el-table-column prop="yearMonth" label="月份" width="100" />
        <el-table-column prop="workDays" label="出勤天数" width="90" align="center" />
        <el-table-column prop="sessionCount" label="出场数" width="90" align="center" />
        <el-table-column prop="nightShiftCount" label="修仙补贴场次" width="110" align="center" />
        <el-table-column label="阶梯底薪" width="120" align="right">
          <template #default="{ row }">{{ yuan(row.totalBasePay) }}</template>
        </el-table-column>
        <el-table-column label="角色工资" width="120" align="right">
          <template #default="{ row }">{{ yuan(row.totalRolePay) }}</template>
        </el-table-column>
        <el-table-column label="修仙补贴" width="120" align="right">
          <template #default="{ row }">{{ yuan(row.totalNightExtra) }}</template>
        </el-table-column>
        <el-table-column label="工龄奖" width="110" align="right">
          <template #default="{ row }">{{ yuan(row.totalSeniorityBonus) }}</template>
        </el-table-column>
        <el-table-column label="调整" width="100" align="right">
          <template #default="{ row }">{{ yuan(row.totalAdjustment) }}</template>
        </el-table-column>
        <el-table-column label="合计" width="130" align="right">
          <template #default="{ row }">
            <span class="total-amount">{{ yuan(row.totalAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleView(row.payslipId)">详情</el-button>
            <el-button
              v-if="row.status === 1"
              type="warning"
              link
              size="small"
              @click="handleRegenerate(row)"
            >重新生成</el-button>
            <el-button
              v-if="row.status === 2"
              type="success"
              link
              size="small"
              @click="handleMarkPaid(row)"
            >标记已发</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination :total="total" :page="page" :size="size" @change="onPageChange" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { generatePayroll, getPayslips, confirmPayroll, markPaid } from '@/api/payroll'
import { getDmStaffs } from '@/api/schedule'
import { PAYSLIP_STATUS } from '@/utils/constants'
import Pagination from '@/components/Pagination.vue'

const router = useRouter()

const list = ref([])
const loading = ref(false)
const generating = ref(false)
const batchConfirming = ref(false)
const total = ref(0)
const page = ref(1)
const size = ref(20)
const filterMonth = ref('')
const selectedIds = ref([])
const selectedRows = ref([])
const generateDmId = ref(null)
const dmOptions = ref([])

/** 后端金额字段已是元字符串，直接格式化展示 */
function yuan(v) {
  if (v == null || v === '') return '¥0.00'
  const n = Number(v)
  return '¥' + (isNaN(n) ? '0.00' : n.toFixed(2))
}

function statusLabel(status) {
  return PAYSLIP_STATUS[status] || '未知'
}

function statusTagType(status) {
  const map = { 1: 'info', 2: 'warning', 3: 'success' }
  return map[status] || 'info'
}

async function fetchList() {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (filterMonth.value) {
      params.yearMonth = filterMonth.value
    }
    const res = await getPayslips(params)
    list.value = res.records || []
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

async function handleGenerate() {
  const month = filterMonth.value
  if (!month) {
    ElMessage.warning('请先选择月份')
    return
  }
  const dmId = generateDmId.value
  const tip = dmId
    ? `确认为该DM重新生成 ${month} 的工资单吗？草稿将保留人工调整并刷新，非草稿工资单会被拦截。`
    : `确认生成 ${month} 全店工资单吗？缺失草稿将新建，已有草稿保留人工调整刷新，已确认/已发放单将跳过。`
  try {
    await ElMessageBox.confirm(tip, '确认生成', { type: 'warning' })
  } catch {
    return
  }
  generating.value = true
  try {
    const payload = { yearMonth: month }
    if (dmId) payload.dmId = dmId
    const res = await generatePayroll(payload)
    if (!res || res.length === 0) {
      ElMessage.info('无可处理项（数据无变化或均为非草稿单）')
    } else {
      ElMessage.success(`工资单处理完成（${res.length} 条）`)
    }
    fetchList()
  } catch {
    // error handled by interceptor
  } finally {
    generating.value = false
  }
}

async function handleRegenerate(row) {
  try {
    await ElMessageBox.confirm(
      `确认为 ${row.dmName} 重新生成 ${row.yearMonth} 工资单吗？草稿将保留人工调整并刷新。`,
      '重新生成',
      { type: 'warning' }
    )
  } catch {
    return
  }
  generating.value = true
  try {
    await generatePayroll({ yearMonth: row.yearMonth, dmId: row.dmId })
    ElMessage.success('已重新生成')
    fetchList()
  } catch {
    // error handled by interceptor
  } finally {
    generating.value = false
  }
}

async function loadDmOptions() {
  try {
    const res = await getDmStaffs({ page: 1, size: 999, status: 1 })
    dmOptions.value = res.records || []
  } catch {
    // handled by interceptor
  }
}

function handleView(id) {
  router.push(`/payslips/${id}`)
}

async function handleMarkPaid(row) {
  try {
    await ElMessageBox.confirm(`确认将 ${row.dmName} 的工资标记为已发放？`, '确认操作', { type: 'warning' })
  } catch {
    return
  }
  try {
    await markPaid(row.payslipId)
    ElMessage.success('已标记为已发放')
    fetchList()
  } catch {
    // error handled in interceptor
  }
}

function handleSelectionChange(rows) {
  selectedRows.value = rows
  selectedIds.value = rows.map((r) => r.payslipId)
}

async function handleBatchConfirm() {
  try {
    await ElMessageBox.confirm(
      `确认将选中的 ${selectedIds.value.length} 条工资单批量确认？`,
      '批量确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  batchConfirming.value = true
  try {
    const versions = {}
    for (const row of selectedRows.value) {
      versions[row.payslipId] = row.rowVersion
    }
    await confirmPayroll({ payslipIds: selectedIds.value, versions })
    ElMessage.success('批量确认成功')
    selectedIds.value = []
    selectedRows.value = []
    fetchList()
  } catch {
    // error handled in interceptor
  } finally {
    batchConfirming.value = false
  }
}

onMounted(() => {
  fetchList()
  loadDmOptions()
})
</script>

<style scoped>
.payslip-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.filter-card {
  margin-bottom: 0;
}
.total-amount {
  font-weight: bold;
  color: #e6a23c;
}
</style>
