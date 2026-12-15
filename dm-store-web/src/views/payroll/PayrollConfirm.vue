<template>
  <div class="payroll-confirm">
    <!-- Summary Cards -->
    <el-row :gutter="16" class="summary-row">
      <el-col :span="8">
        <el-card>
          <el-statistic title="本次确认工资单数" :value="selectedList.length" />
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card>
          <el-statistic title="涉及DM人数" :value="uniqueDmCount" />
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card>
          <el-statistic title="工资金额合计">
            <template #default>
              <span class="total-summary-amount">{{ '¥' + formatCentsYuan(totalCents) }}</span>
            </template>
          </el-statistic>
        </el-card>
      </el-col>
    </el-row>

    <!-- Selected Payslips Table -->
    <el-card class="table-card">
      <template #header>
        <div class="card-header">
          <span>待确认工资单明细</span>
          <el-button @click="handleClearAll">清空全部</el-button>
        </div>
      </template>
      <el-table :data="selectedList" stripe>
        <el-table-column prop="dmName" label="DM姓名" min-width="100" />
        <el-table-column prop="yearMonth" label="月份" width="100" />
        <el-table-column prop="workDays" label="出勤天数" width="90" align="center" />
        <el-table-column prop="sessionCount" label="出场数" width="80" align="center" />
        <el-table-column label="阶梯底薪" width="120" align="right">
          <template #default="{ row }">{{ formatYuan(row.totalBasePay) }}</template>
        </el-table-column>
        <el-table-column label="角色工资" width="120" align="right">
          <template #default="{ row }">{{ formatYuan(row.totalRolePay) }}</template>
        </el-table-column>
        <el-table-column label="修仙补贴" width="120" align="right">
          <template #default="{ row }">{{ formatYuan(row.totalNightExtra) }}</template>
        </el-table-column>
        <el-table-column label="工龄奖" width="110" align="right">
          <template #default="{ row }">{{ formatYuan(row.totalSeniorityBonus) }}</template>
        </el-table-column>
        <el-table-column label="调整" width="100" align="right">
          <template #default="{ row }">{{ formatYuan(row.totalAdjustment) }}</template>
        </el-table-column>
        <el-table-column label="合计" width="140" align="right">
          <template #default="{ row }">
            <strong class="highlight-amount">{{ formatYuan(row.totalAmount) }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="版本" width="70" align="center">
          <template #default="{ row }">v{{ row.rowVersion }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center" fixed="right">
          <template #default="{ row, $index }">
            <el-button type="danger" link size="small" @click="handleRemove($index)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="selectedList.length === 0" description="暂无待确认的工资单，请从列表中选择" :image-size="100" />
    </el-card>

    <!-- Confirm Button -->
    <div class="action-bar" v-if="selectedList.length > 0">
      <el-button type="primary" size="large" @click="handleFinalConfirm" :loading="confirming">
        确认工资单
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { confirmPayroll, getPayslipDetail } from '@/api/payroll'
import { formatYuan, parseYuanToCents, formatCentsYuan } from '@/utils/money'

const router = useRouter()

const selectedList = ref([])
const confirming = ref(false)

const totalCents = computed(() =>
  selectedList.value.reduce((sum, item) => sum + parseYuanToCents(item.totalAmount), 0)
)

const uniqueDmCount = computed(() => {
  const ids = new Set(selectedList.value.map((item) => item.dmId).filter((v) => v != null))
  return ids.size
})

function toRow(detail) {
  return {
    payslipId: detail.payslipId,
    dmId: detail.dmId,
    dmName: detail.dmName,
    yearMonth: detail.yearMonth,
    workDays: detail.workDays,
    sessionCount: detail.sessionCount,
    nightShiftCount: detail.nightShiftCount,
    totalBasePay: detail.totalBasePay,
    totalRolePay: detail.totalRolePay,
    totalNightExtra: detail.totalNightExtra,
    totalSeniorityBonus: detail.totalSeniorityBonus,
    totalAdjustment: detail.totalAdjustment,
    totalAmount: detail.totalAmount,
    rowVersion: detail.rowVersion,
    status: detail.status,
  }
}

function isSameAsCached(cached, fresh) {
  if (cached.rowVersion != null && cached.rowVersion !== fresh.rowVersion) return false
  if (cached.totalAmount != null
    && parseYuanToCents(cached.totalAmount) !== parseYuanToCents(fresh.totalAmount)) return false
  return true
}

/**
 * 回读最新工资单：缓存只作为选中凭证，提交前以服务器状态与版本为准。
 * 返回数据是否发生变化。
 */
async function refreshSelected() {
  const fresh = []
  let changed = false
  let dropped = false
  for (const item of selectedList.value) {
    try {
      const detail = await getPayslipDetail(item.payslipId)
      if (detail.status !== 1) {
        dropped = true
        continue
      }
      const row = toRow(detail)
      if (!isSameAsCached(item, row)) changed = true
      fresh.push(row)
    } catch {
      changed = true
    }
  }
  if (changed || dropped) {
    selectedList.value = fresh
  }
  return { changed, dropped }
}

function handleRemove(index) {
  selectedList.value.splice(index, 1)
}

function handleClearAll() {
  if (selectedList.value.length === 0) return
  ElMessageBox.confirm('确认清空所有待确认的工资单？', '提示', { type: 'warning' })
    .then(() => {
      selectedList.value = []
    })
    .catch(() => {})
}

async function handleFinalConfirm() {
  // 提交前回读状态、版本与金额
  const { changed, dropped } = await refreshSelected()
  if (dropped && selectedList.value.length === 0) {
    ElMessage.warning('选中的工资单已不是草稿状态，请返回列表重新选择')
    return
  }
  if (changed) {
    ElMessage.warning('工资单金额或版本已变化，已更新为最新数据，请重新核对')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认 ${selectedList.value.length} 条工资单，合计 ${'¥' + formatCentsYuan(totalCents.value)}？（确认后仍可单独标记已发放）`,
      '确认工资单',
      {
        type: 'warning',
        confirmButtonText: '确认工资单',
        cancelButtonText: '再想想',
      }
    )
  } catch {
    return
  }
  confirming.value = true
  try {
    const ids = selectedList.value.map((item) => item.payslipId)
    const versions = {}
    for (const item of selectedList.value) {
      versions[item.payslipId] = item.rowVersion
    }
    await confirmPayroll({ payslipIds: ids, versions })
    ElMessage.success('工资单已确认')
    selectedList.value = []
    sessionStorage.removeItem('payroll_confirm_list')
    router.push('/payslips')
  } catch {
    // error handled in interceptor
  } finally {
    confirming.value = false
  }
}

onMounted(async () => {
  const stored = sessionStorage.getItem('payroll_confirm_list')
  if (!stored) return
  try {
    const parsed = JSON.parse(stored)
    if (Array.isArray(parsed)) {
      selectedList.value = parsed.map((v) =>
        typeof v === 'object' && v !== null ? v : { payslipId: String(v) }
      )
    }
  } catch {
    selectedList.value = []
  }
  if (selectedList.value.length > 0) {
    const { changed, dropped } = await refreshSelected()
    if (changed || dropped) {
      ElMessage.warning('部分工资单状态/金额已变化，已更新为最新数据，请重新核对')
    }
  }
})
</script>

<style scoped>
.payroll-confirm {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-bottom: 24px;
}
.summary-row {
  margin-bottom: 0;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.highlight-amount {
  color: #e6a23c;
}
.total-summary-amount {
  color: #e6a23c;
  font-size: 24px;
  font-weight: bold;
}
.action-bar {
  display: flex;
  justify-content: center;
  margin-top: 8px;
}
</style>
