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
              <span class="total-summary-amount">{{ formatMoney(totalAmount) }}</span>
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
        <el-table-column prop="yearMonth" label="月份" width="110" />
        <el-table-column prop="workDays" label="出勤天数" width="90" align="center" />
        <el-table-column prop="nightShiftCount" label="修仙次数" width="90" align="center" />
        <el-table-column label="基础工资" width="120" align="right">
          <template #default="{ row }">{{ formatMoney(row.totalBasePay) }}</template>
        </el-table-column>
        <el-table-column label="主带工资" width="120" align="right">
          <template #default="{ row }">{{ formatMoney(row.totalLeadPay) }}</template>
        </el-table-column>
        <el-table-column label="协助工资" width="120" align="right">
          <template #default="{ row }">{{ formatMoney(row.totalSupportPay) }}</template>
        </el-table-column>
        <el-table-column label="客串工资" width="120" align="right">
          <template #default="{ row }">{{ formatMoney(row.totalCameoPay) }}</template>
        </el-table-column>
        <el-table-column label="修仙补贴" width="120" align="right">
          <template #default="{ row }">{{ formatMoney(row.totalNightExtra) }}</template>
        </el-table-column>
        <el-table-column label="工龄奖" width="110" align="right">
          <template #default="{ row }">{{ formatMoney(row.totalSeniorityBonus) }}</template>
        </el-table-column>
        <el-table-column label="调整" width="100" align="right">
          <template #default="{ row }">{{ formatMoney(row.totalAdjustment) }}</template>
        </el-table-column>
        <el-table-column label="合计" width="140" align="right">
          <template #default="{ row }">
            <strong class="highlight-amount">{{ formatMoney(row.totalAmount) }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center" fixed="right">
          <template #default="{ row, $index }">
            <el-button type="danger" link size="small" @click="handleRemove($index)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="selectedList.length === 0" description="暂无待确认的工资单，请从列表中勾选" :image-size="100" />
    </el-card>

    <!-- Confirm Button -->
    <div class="action-bar" v-if="selectedList.length > 0">
      <el-button type="primary" size="large" @click="handleFinalConfirm" :loading="confirming">
        确认发放以上工资单
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { confirmPayroll } from '@/api/payroll'
import { formatMoney } from '@/utils/money'

const router = useRouter()

const selectedList = ref([])
const confirming = ref(false)

const totalAmount = computed(() => {
  return selectedList.value.reduce((sum, item) => sum + (item.totalAmount || 0), 0)
})

const uniqueDmCount = computed(() => {
  const names = new Set(selectedList.value.map((item) => item.dmName))
  return names.size
})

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
  try {
    await ElMessageBox.confirm(
      `确认发放 ${selectedList.value.length} 条工资单，合计 ${formatMoney(totalAmount.value)}？`,
      '最终确认',
      {
        type: 'warning',
        confirmButtonText: '确认发放',
        cancelButtonText: '再想想',
      }
    )
  } catch {
    return
  }
  confirming.value = true
  try {
    const ids = selectedList.value.map((item) => item.payslipId)
    await confirmPayroll({ payslipIds: ids })
    ElMessage.success('工资单已全部确认')
    selectedList.value = []
    router.push('/payslips')
  } catch {
    // error handled in interceptor
  } finally {
    confirming.value = false
  }
}

onMounted(() => {
  // Restore selected items from session storage (passed from PayslipList)
  const stored = sessionStorage.getItem('payroll_confirm_list')
  if (stored) {
    try {
      selectedList.value = JSON.parse(stored)
    } catch {
      selectedList.value = []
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
