<template>
  <div class="payslip-detail" v-loading="loading">
    <!-- Summary Card -->
    <el-card class="summary-card">
      <template #header>
        <div class="card-header">
          <span>工资汇总</span>
          <div>
            <el-tag v-if="detail.status" :type="statusTagType(detail.status)" style="margin-right: 8px">
              {{ statusLabel(detail.status) }}
            </el-tag>
            <el-tag v-if="detail.rowVersion != null" type="info" size="small">v{{ detail.rowVersion }}</el-tag>
          </div>
        </div>
      </template>
      <el-descriptions :column="4" border>
        <el-descriptions-item label="DM姓名">{{ detail.dmName }}</el-descriptions-item>
        <el-descriptions-item label="月份">{{ detail.yearMonth }}</el-descriptions-item>
        <el-descriptions-item label="出勤天数">{{ detail.workDays }}</el-descriptions-item>
        <el-descriptions-item label="出场场次">{{ detail.sessionCount }}</el-descriptions-item>
        <el-descriptions-item label="阶梯底薪">
          <strong>{{ formatYuan(detail.totalBasePay) }}</strong>
        </el-descriptions-item>
        <el-descriptions-item label="角色工资">{{ formatYuan(detail.totalRolePay) }}</el-descriptions-item>
        <el-descriptions-item label="修仙补贴">{{ formatYuan(detail.totalNightExtra) }}</el-descriptions-item>
        <el-descriptions-item label="修仙补贴场次">{{ detail.nightShiftCount }}</el-descriptions-item>
        <el-descriptions-item label="工龄奖">{{ formatYuan(detail.totalSeniorityBonus) }}</el-descriptions-item>
        <el-descriptions-item label="人工调整">
          <span :class="{ negative: Number(detail.totalAdjustment) < 0 }">
            {{ formatYuan(detail.totalAdjustment) }}
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="计算截止">
          {{ fmtDateTime(detail.calculatedAt) }}
        </el-descriptions-item>
        <el-descriptions-item label="应发合计">
          <strong class="total-amount">{{ formatYuan(detail.totalAmount) }}</strong>
        </el-descriptions-item>
      </el-descriptions>
    </el-card>

    <!-- Detail Items Table -->
    <el-card class="detail-card">
      <template #header>
        <span>当月明细（逐角色工资、修仙分摊与底薪/工龄，全部取自计算时快照）</span>
      </template>
      <el-table :data="detailItems" stripe>
        <el-table-column label="日期" width="110">
          <template #default="{ row }">{{ row.scheduleDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="剧本" min-width="130">
          <template #default="{ row }">{{ row.scriptName || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" min-width="130">
          <template #default="{ row }">
            <template v-if="row.characterName">
              <span>{{ row.characterName }}</span>
              <el-tag v-if="row.roleTypeName" size="small" :type="roleTagType(row.roleType)" style="margin-left: 4px">
                {{ row.roleTypeName }}
              </el-tag>
            </template>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="时段" width="190">
          <template #default="{ row }">
            <template v-if="row.startsAt">
              <div>{{ fmtTime(row.startsAt) }} ~ {{ fmtTime(row.endsAt) }}</div>
              <div :class="row.actualEndAt ? 'actual-end' : 'estimated-end'">
                {{ row.actualEndAt ? '实际结束 ' + fmtTime(row.actualEndAt) : '预计结束' }}
              </div>
            </template>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="修仙信息" min-width="170">
          <template #default="{ row }">
            <template v-if="row.detailType === 5 || row.nightTier">
              <div>
                第{{ row.nightTier ?? '-' }}档 / 总池 {{ formatYuan(row.nightPoolAmount) }} /
                {{ row.recipientCount ?? 0 }}人
              </div>
              <div v-if="row.detailType === 5" class="share-amount">本人份额 {{ formatYuan(row.amount) }}</div>
            </template>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ payTypeLabel(row.detailType) }}</template>
        </el-table-column>
        <el-table-column label="金额" width="120" align="right">
          <template #default="{ row }">{{ formatYuan(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="180" show-overflow-tooltip />
      </el-table>
      <el-empty v-if="detailItems.length === 0" description="暂无明细" :image-size="80" />
    </el-card>

    <!-- Adjustments Card -->
    <el-card class="adjustment-card">
      <template #header>
        <div class="card-header">
          <span>人工调整（奖惩，独立展示，不重复计入明细）</span>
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
            <span :class="{ negative: Number(row.amount) < 0 }">{{ formatYuan(row.amount) }}</span>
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
import dayjs from 'dayjs'
import { getPayslipDetail, confirmPayroll, markPaid, addAdjustment, removeAdjustment } from '@/api/payroll'
import { PAYSLIP_STATUS } from '@/utils/constants'
import { formatYuan, toYuanString } from '@/utils/money'

const route = useRoute()

const id = computed(() => route.params.id)
const loading = ref(false)
const detail = ref({})

const payTypeLabels = {
  1: '阶梯底薪',
  5: '修仙补贴',
  6: '工龄奖',
  8: '角色工资',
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

function fmtTime(v) {
  if (!v) return '-'
  const d = dayjs(v)
  return d.isValid() ? d.format('HH:mm') : v
}

function fmtDateTime(v) {
  if (!v) return '-'
  const d = dayjs(v)
  return d.isValid() ? d.format('YYYY-MM-DD HH:mm:ss') : v
}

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
    await ElMessageBox.confirm('确认该工资单无误？确认后不可再重算或修改调整。', '确认工资', { type: 'warning' })
  } catch {
    return
  }
  try {
    const versions = { [detail.value.payslipId]: detail.value.rowVersion }
    await confirmPayroll({ payslipIds: [detail.value.payslipId], versions })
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
  if (!adjustForm.value.amount) {
    ElMessage.warning('调整金额不能为 0')
    return
  }
  adjustSubmitting.value = true
  try {
    await addAdjustment(detail.value.payslipId, {
      amount: toYuanString(adjustForm.value.amount),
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
.actual-end {
  color: #67c23a;
  font-size: 12px;
}
.estimated-end {
  color: #909399;
  font-size: 12px;
}
.share-amount {
  color: #e6a23c;
  font-size: 12px;
}
</style>
