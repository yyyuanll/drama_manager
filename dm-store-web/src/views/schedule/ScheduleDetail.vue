<template>
  <div class="schedule-detail" v-loading="loading">
    <el-page-header @back="$router.back()" content="排班详情" style="margin-bottom: 16px" />

    <el-card v-if="detail">
      <template #header>
        <div class="card-header">
          <span>{{ detail.scriptNameSnapshot || detail.scriptName || '未命名剧本' }}</span>
          <div class="header-actions">
            <el-button
              v-if="detail.status !== 5"
              type="warning"
              size="small"
              @click="handleOpenActualDialog"
            >
              实际结束核对
            </el-button>
            <el-button v-if="detail.status !== 5" type="primary" size="small" @click="handleEdit">
              编辑
            </el-button>
            <el-button v-if="detail.status !== 5" type="warning" size="small" plain @click="handleCancel">
              取消排班
            </el-button>
            <el-button type="danger" size="small" @click="handleDelete">删除</el-button>
          </div>
        </div>
      </template>

      <el-descriptions :column="2" border>
        <el-descriptions-item label="剧本">{{ detail.scriptNameSnapshot || detail.scriptName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="版本号">v{{ detail.rowVersion }}</el-descriptions-item>
        <el-descriptions-item label="开场日期">{{ detail.scheduleDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ detail.startTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="预计结束">
          {{ detail.endDate }} {{ detail.endTime }}
          <el-tag v-if="detail.endDate !== detail.scheduleDate" size="small" type="info" style="margin-left: 4px">
            次日
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="实际结束">{{ fmtDateTime(detail.actualEndAt) }}</el-descriptions-item>
        <el-descriptions-item label="玩家人数">{{ detail.playerCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="房间">{{ detail.roomName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag size="small">{{ detail.statusName || SCHEDULE_STATUS[detail.status] || '-' }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="是否修仙">
          <el-tag :type="detail.isNightShift ? 'warning' : 'info'" size="small">
            {{ detail.isNightShift ? '命中修仙时段' : '否' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="修仙补贴总额">{{ formatYuan(detail.nightExtra) }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ detail.remark || '-' }}</el-descriptions-item>
      </el-descriptions>

      <el-divider content-position="left">修仙补贴明细</el-divider>
      <template v-if="detail.nightSummary">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="时间来源">
            <el-tag size="small" :type="detail.nightSummary.timeSource === 'ACTUAL' ? 'success' : 'info'">
              {{ detail.nightSummary.timeSource === 'ACTUAL' ? '实际结束' : '预计结束' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="生效结束时间">
            {{ fmtDateTime(detail.nightSummary.effectiveEndAt) }}
          </el-descriptions-item>
          <el-descriptions-item label="命中档位">
            {{ detail.nightSummary.tier ? `第 ${detail.nightSummary.tier} 档` : '未命中' }}
          </el-descriptions-item>
          <el-descriptions-item label="该档总池">{{ formatYuan(detail.nightSummary.poolAmount) }}</el-descriptions-item>
          <el-descriptions-item label="平分人数">{{ detail.nightSummary.recipientCount }}</el-descriptions-item>
          <el-descriptions-item label="实际发放合计">
            {{ formatYuan(detail.nightSummary.distributedAmount) }}
          </el-descriptions-item>
          <el-descriptions-item label="提示" :span="3">
            <el-tag
              v-for="h in detail.nightSummary.hints || []"
              :key="h"
              type="warning"
              size="small"
              style="margin-right: 6px"
            >
              {{ h }}
            </el-tag>
            <span v-if="!(detail.nightSummary.hints || []).length">-</span>
          </el-descriptions-item>
        </el-descriptions>
        <el-table
          v-if="(detail.nightSummary.shares || []).length"
          :data="detail.nightSummary.shares"
          size="small"
          border
          style="margin-top: 12px; max-width: 520px"
        >
          <el-table-column prop="dmName" label="参与DM" />
          <el-table-column label="本人份额" align="right">
            <template #default="{ row }">{{ formatYuan(row.amount) }}</template>
          </el-table-column>
        </el-table>
      </template>

      <el-divider content-position="left">角色分配明细（均为排班时锁定的快照）</el-divider>
      <el-table v-if="hasCharacterAssignments" :data="detail.characterAssignments" stripe border>
        <el-table-column label="角色名" prop="characterName" min-width="140" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="roleTagType(row.roleType)">
              {{ CHARACTER_ROLE_TYPES[row.roleType] || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="担任DM" prop="dmName" min-width="140" />
        <el-table-column label="参与修仙平分" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="row.nightEligible ? 'success' : 'info'" size="small">
              {{ row.nightEligible ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else description="暂无角色分配" :image-size="60" />

      <div class="meta-footer">
        <span>创建时间：{{ fmtDateTime(detail.createdAt) }}</span>
        <span>更新时间：{{ fmtDateTime(detail.updatedAt) }}</span>
      </div>
    </el-card>

    <el-dialog v-model="showActualDialog" title="实际结束时间核对" width="540px" destroy-on-close>
      <el-alert
        title="实际结束时间用于修仙补贴定档，不会提前计薪；已确认或已发放的工资单会被拦截，需另做差额调整。"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <el-form ref="actualFormRef" :model="actualForm" :rules="actualRules" label-width="100px">
        <el-form-item label="实际结束" prop="actualEndAt">
          <el-date-picker
            v-model="actualForm.actualEndAt"
            type="datetime"
            placeholder="选择实际结束日期与时间"
            format="YYYY-MM-DD HH:mm:ss"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="核对原因" prop="reason">
          <el-input v-model="actualForm.reason" type="textarea" :rows="2" placeholder="必填，如：散场核对" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showActualDialog = false">取消</el-button>
        <el-button :loading="actualSaving" @click="handleWithdrawActual">撤回实际结束（恢复预计）</el-button>
        <el-button type="primary" :loading="actualSaving" @click="handleSaveActual">保存核对</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import { getScheduleDetail, deleteSchedule, cancelSchedule, updateActualEnd } from '@/api/schedule'
import { SCHEDULE_STATUS, CHARACTER_ROLE_TYPES } from '@/utils/constants'
import { formatYuan } from '@/utils/money'

const route = useRoute()
const router = useRouter()
const scheduleId = String(route.params.id)

const loading = ref(false)
const detail = ref(null)

const hasCharacterAssignments = computed(
  () => detail.value?.characterAssignments && detail.value.characterAssignments.length > 0
)

function roleTagType(roleType) {
  const map = { 1: 'danger', 2: 'warning', 3: 'info' }
  return map[roleType] || 'info'
}

function fmtDateTime(v) {
  if (!v) return '-'
  const d = dayjs(v)
  return d.isValid() ? d.format('YYYY-MM-DD HH:mm:ss') : v
}

async function fetchDetail() {
  loading.value = true
  try {
    detail.value = await getScheduleDetail(scheduleId)
  } catch {
    // handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleEdit() {
  router.push({ path: '/schedules/create', query: { id: scheduleId } })
}

async function handleCancel() {
  try {
    await ElMessageBox.confirm('确定取消该排班吗？取消后不计薪且不占用房间/DM冲突。', '取消排班', {
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await cancelSchedule(scheduleId)
    ElMessage.success('排班已取消')
    fetchDetail()
  } catch {
    // handled by interceptor
  }
}

async function handleDelete() {
  try {
    await ElMessageBox.confirm('确定删除该排班吗？删除后历史角色分配将不再生效。', '删除确认', {
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await deleteSchedule(scheduleId)
    ElMessage.success('已删除')
    router.push('/schedules')
  } catch {
    // handled by interceptor
  }
}

// ---- 实际结束核对 ----
const showActualDialog = ref(false)
const actualSaving = ref(false)
const actualFormRef = ref(null)
const actualForm = reactive({ actualEndAt: '', reason: '' })
const actualRules = {
  reason: [{ required: true, message: '请填写核对原因', trigger: 'blur' }],
}

function handleOpenActualDialog() {
  const d = detail.value
  actualForm.actualEndAt = d.actualEndAt ? dayjs(d.actualEndAt).format('YYYY-MM-DDTHH:mm:ss') : ''
  actualForm.reason = d.actualEndAt ? '实际结束时间修正' : '散场核对'
  showActualDialog.value = true
}

async function submitActual(actualEndAt, allowNull = false) {
  const valid = await actualFormRef.value.validate().catch(() => false)
  if (!valid) return
  if (!allowNull && !actualEndAt) {
    ElMessage.warning('请选择实际结束时间，或使用撤回按钮')
    return
  }
  actualSaving.value = true
  try {
    await updateActualEnd(scheduleId, {
      actualEndAt: actualEndAt || null,
      rowVersion: detail.value.rowVersion,
      reason: actualForm.reason,
    })
    ElMessage.success('实际结束核对已保存')
    showActualDialog.value = false
    fetchDetail()
  } catch {
    // 版本冲突/工资单锁定等由拦截器提示
  } finally {
    actualSaving.value = false
  }
}

async function handleSaveActual() {
  await submitActual(actualForm.actualEndAt || null)
}

async function handleWithdrawActual() {
  try {
    await ElMessageBox.confirm('确认撤回已录入的实际结束时间并恢复预计结束时间？', '撤回确认', {
      type: 'warning',
    })
  } catch {
    return
  }
  await submitActual(null, true)
}

onMounted(() => {
  fetchDetail()
})
</script>

<style scoped>
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.header-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.meta-footer {
  margin-top: 16px;
  display: flex;
  gap: 24px;
  color: #909399;
  font-size: 12px;
}
</style>
