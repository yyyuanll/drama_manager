<template>
  <div class="payslip-detail" v-loading="loading">
    <!-- Summary Card -->
    <el-card class="summary-card">
      <template #header>
        <div class="card-header">
          <span>工资汇总</span>
          <el-tag v-if="detail.status" :type="statusTagType(detail.status)">
            {{ statusLabel(detail.status) }}
          </el-tag>
        </div>
      </template>
      <el-descriptions :column="4" border>
        <el-descriptions-item label="DM姓名">{{ detail.dmName }}</el-descriptions-item>
        <el-descriptions-item label="月份">{{ detail.yearMonth }}</el-descriptions-item>
        <el-descriptions-item label="出勤天数">{{ detail.workDays }}</el-descriptions-item>
        <el-descriptions-item label="修仙次数">{{ detail.nightShiftCount }}</el-descriptions-item>
        <el-descriptions-item label="阶梯底薪">
          <strong>{{ yuan(detail.totalBasePay) }}</strong>
        </el-descriptions-item>
        <el-descriptions-item label="主带费">{{ yuan(detail.totalLeadPay) }}</el-descriptions-item>
        <el-descriptions-item label="协助费">{{ yuan(detail.totalSupportPay) }}</el-descriptions-item>
        <el-descriptions-item label="客串费">{{ yuan(detail.totalCameoPay) }}</el-descriptions-item>
        <el-descriptions-item label="修仙补贴">{{ yuan(detail.totalNightExtra) }}</el-descriptions-item>
        <el-descriptions-item label="工龄奖">{{ yuan(detail.totalSeniorityBonus) }}</el-descriptions-item>
        <el-descriptions-item label="人工调整">
          <span :class="{ negative: Number(detail.totalAdjustment) < 0 }">
            {{ yuan(detail.totalAdjustment) }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="应发合计">
          <strong class="total-amount">{{ yuan(detail.totalAmount) }}</strong>
        </el-descriptions-item>
      </el-descriptions>
    </el-card>

    <!-- Detail Items Table -->
    <el-card class="detail-card">
      <template #header>
        <span>当月排班明细（每场剧本 / 角色 / 修仙）</span>
      </template>
      <el-table :data="detailItems" stripe>
        <el-table-column label="日期" width="120">
          <template #default="{ row }">{{ row.scheduleDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="剧本" min-width="150">
          <template #default="{ row }">{{ row.scriptName || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.roleTypeName" size="small" :type="roleTagType(row.roleType)">
              {{ row.roleTypeName }}
            </el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="时段" width="160">
          <template #default="{ row }">
            {{ row.startTime && row.endTime ? (row.startTime + ' ~ ' + row.endTime) : '-' }}
          </template>
        </el-table-column>
        <el-table-column label="修仙" width="80" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.isNightShift" type="warning" size="small">是</el-tag>
            <span v-else-if="row.scheduleId">否</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="修仙时长" width="100" align="center">
          <template #default="{ row }">
            <span v-if="row.nightShiftHours">{{ row.nightShiftHours }}h</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ payTypeLabel(row.detailType) }}</template>
        </el-table-column>
        <el-table-column label="金额" width="120" align="right">
          <template #default="{ row }">{{ yuan(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="160" show-overflow-tooltip />
      </el-table>
      <el-empty v-if="detailItems.length === 0" description="暂无明细" :image-size="80" />
    </el-card>

    <!-- Adjustments Card -->
    <el-card class="adjustment-card">
      <template #header>
        <div class="card-header">
          <span>人工调整（奖惩）</span>
          <el-button
            v-if="detail.status === 1"
            type="primary"
            size="small"
            @click="showAdjustDialog = true"
          >
            + 添加调整
          </el-button>
        </div>
      </template>
      <el-table :data="detail.adjustments || []" stripe v-if="(detail.adjustments || []).length > 0">
        <el-table-column label="调整金额" width="140" align="right">
          <template #default="{ row }">
            <span :class="{ negative: Number(row.amount) < 0 }">{{ yuan(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="200" />
        <el-table-column prop="createdAt" label="时间" width="180" />
        <el-table-column label="操作" width="100" align="center">
          <template #default="{ row }">
            <el-button
              v-if="detail.status === 1"
              type="danger"
              link
              size="small"
              @click="handleRemoveAdjustment(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else description="暂无调整记录" :image-size="80" />
    </el-card>

    <!-- Action Buttons -->
    <div class="action-buttons">
      <el-button
        v-if="detail.status === 1"
        type="warning"
        size="large"
        @click="handleConfirm"
      >确认工资</el-button>
      <el-button
        v-if="detail.status === 2"
        type="success"
        size="large"
        @click="handleMarkPaid"
      >标记已发放</el-button>
      <el-button size="large" @click="$router.back()">返回</el-button>
    </div>

    <!-- Add Adjustment Dialog -->
    <el-dialog v-model="showAdjustDialog" title="添加调整" width="450px" destroy-on-close>
      <el-form ref="adjustFormRef" :model="adjustForm" :rules="adjustRules" label-width="80px">
        <el-form-item label="调整金额" prop="amount">
          <el-input-number
            v-model="adjustForm.amount"
            :precision="2"
            :step="1"
            placeholder="正数为增加，负数为扣减（单位：元）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="原因" prop="reason">
          <el-input v-model="adjustForm.reason" type="textarea" :rows="3" placeholder="请输入调整原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAdjustDialog = false">取消</el-button>
        <el-button type="primary" @click="handleAddAdjustment" :loading="adjustSubmitting">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPayslipDetail, confirmPayroll, markPaid, addAdjustment, removeAdjustment } from '@/api/payroll'
import { PAYSLIP_STATUS } from '@/utils/constants'

const route = useRoute()

const id = computed(() => route.params.id)
const loading = ref(false)
const detail = ref({})

const payTypeLabels = {
  1: '阶梯底薪',
  2: '主带',
  3: '协助',
  4: '客串',
  5: '修仙补贴',
  6: '工龄奖',
  7: '调整',
}

function payTypeLabel(type) {
  return payTypeLabels[type] || '其他'
}

function statusLabel(status) {
  return PAYSLIP_STATUS[status] || '未知'
}

function statusTagType(status) {
  const map = { 1: 'info', 2: 'warning', 3: 'success' }
  return map[status] || 'info'
}

function roleTagType(roleType) {
  const map = { 1: 'danger', 2: 'warning', 3: 'info' }
  return map[roleType] || 'info'
}

/** 后端金额字段已是元字符串，直接格式化展示 */
function yuan(v) {
  if (v == null || v === '') return '¥0.00'
  const n = Number(v)
  return '¥' + (isNaN(n) ? '0.00' : n.toFixed(2))
}

// Bug G 修复：后端返回字段为 details（原误用 items 导致明细永远为空）
const detailItems = computed(() => detail.value.details || [])

async function fetchDetail() {
  loading.value = true
  try {
    detail.value = await getPayslipDetail(id.value)
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

// ---- Confirm ----
async function handleConfirm() {
  try {
    await ElMessageBox.confirm('确认该工资单无误？', '确认工资', { type: 'warning' })
  } catch {
    return
  }
  try {
    await confirmPayroll({ payslipIds: [detail.value.payslipId] })
    ElMessage.success('工资已确认')
    fetchDetail()
  } catch {
    // error handled by interceptor
  }
}

// ---- Mark Paid ----
async function handleMarkPaid() {
  try {
    await ElMessageBox.confirm('确认已发放该工资？', '标记已发', { type: 'warning' })
  } catch {
    return
  }
  try {
    await markPaid(detail.value.payslipId)
    ElMessage.success('已标记为已发放')
    fetchDetail()
  } catch {
    // error handled by interceptor
  }
}

// ---- Adjustments ----
const showAdjustDialog = ref(false)
const adjustSubmitting = ref(false)
const adjustFormRef = ref(null)
const adjustForm = ref({
  amount: 0,
  reason: '',
})

const adjustRules = {
  amount: [{ required: true, message: '请输入调整金额', trigger: 'blur' }],
  reason: [{ required: true, message: '请输入调整原因', trigger: 'blur' }],
}

async function handleAddAdjustment() {
  const valid = await adjustFormRef.value.validate().catch(() => false)
  if (!valid) return
  adjustSubmitting.value = true
  try {
    // 金额单位为元，后端 yuanToCents 转分
    await addAdjustment(detail.value.payslipId, {
      amount: adjustForm.value.amount,
      reason: adjustForm.value.reason,
    })
    ElMessage.success('调整已添加')
    showAdjustDialog.value = false
    adjustForm.value = { amount: 0, reason: '' }
    fetchDetail()
  } catch {
    // error handled by interceptor
  } finally {
    adjustSubmitting.value = false
  }
}

async function handleRemoveAdjustment(row) {
  try {
    await ElMessageBox.confirm('确认删除该调整记录？', '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await removeAdjustment(detail.value.payslipId, row.adjustmentId)
    ElMessage.success('调整已删除')
    fetchDetail()
  } catch {
    // error handled by interceptor
  }
}

onMounted(() => {
  fetchDetail()
})
</script>

<style scoped>
.payslip-detail {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-bottom: 24px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.total-amount {
  color: #e6a23c;
  font-size: 16px;
}
.negative {
  color: #f56c6c;
}
.action-buttons {
  display: flex;
  justify-content: center;
  gap: 16px;
}
.adjustment-card :deep(.el-empty) {
  padding: 24px 0;
}
</style>
