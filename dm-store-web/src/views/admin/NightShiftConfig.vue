<template>
  <div class="night-shift-config" v-loading="loading">
    <!-- Tier Configuration -->
    <el-card class="tier-card">
      <template #header>
        <span>修仙时段费率配置</span>
      </template>
      <el-form ref="tierFormRef" :model="tierForm" label-width="120px">
        <el-divider content-position="left">T1 (22:00 - 24:00)</el-divider>
        <el-row :gutter="16">
          <el-col :span="6">
            <el-form-item label="开始时间" prop="t1Start">
              <el-time-picker
                v-model="tierForm.t1Start"
                format="HH:mm"
                value-format="HH:mm"
                placeholder="开始时间"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="结束时间" prop="t1End">
              <el-time-picker
                v-model="tierForm.t1End"
                format="HH:mm"
                value-format="HH:mm"
                placeholder="结束时间"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="金额(元)" prop="t1Amount">
              <el-input-number v-model="tierForm.t1Amount" :precision="2" :min="0" :step="1" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">T2 (00:00 - 02:00)</el-divider>
        <el-row :gutter="16">
          <el-col :span="6">
            <el-form-item label="开始时间" prop="t2Start">
              <el-time-picker
                v-model="tierForm.t2Start"
                format="HH:mm"
                value-format="HH:mm"
                placeholder="开始时间"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="结束时间" prop="t2End">
              <el-time-picker
                v-model="tierForm.t2End"
                format="HH:mm"
                value-format="HH:mm"
                placeholder="结束时间"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="金额(元)" prop="t2Amount">
              <el-input-number v-model="tierForm.t2Amount" :precision="2" :min="0" :step="1" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">T3 (02:00 - 06:00)</el-divider>
        <el-row :gutter="16">
          <el-col :span="6">
            <el-form-item label="开始时间" prop="t3Start">
              <el-time-picker
                v-model="tierForm.t3Start"
                format="HH:mm"
                value-format="HH:mm"
                placeholder="开始时间"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="结束时间" prop="t3End">
              <el-time-picker
                v-model="tierForm.t3End"
                format="HH:mm"
                value-format="HH:mm"
                placeholder="结束时间"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="金额(元)" prop="t3Amount">
              <el-input-number v-model="tierForm.t3Amount" :precision="2" :min="0" :step="1" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item>
          <el-button type="primary" @click="handleSaveTiers" :loading="saving">保存费率配置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- Special Date Overrides -->
    <el-card class="override-card">
      <template #header>
        <div class="card-header">
          <span>特殊日期覆盖</span>
          <el-button type="primary" size="small" @click="handleAddOverride">+ 新增覆盖</el-button>
        </div>
      </template>
      <el-table :data="overrides" stripe>
        <el-table-column prop="date" label="日期" width="140" />
        <el-table-column prop="startTime" label="开始时间" width="120" />
        <el-table-column prop="endTime" label="结束时间" width="120" />
        <el-table-column label="金额" width="120" align="right">
          <template #default="{ row }">{{ formatMoney(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="160" />
        <el-table-column label="操作" width="160" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEditOverride(row)">编辑</el-button>
            <el-button type="danger" link size="small" @click="handleDeleteOverride(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pagination :total="overrideTotal" :page="overridePage" :size="overrideSize" @change="onOverridePageChange" />
    </el-card>

    <!-- Add/Edit Override Dialog -->
    <el-dialog
      v-model="showOverrideDialog"
      :title="overrideDialogTitle"
      width="480px"
      destroy-on-close
    >
      <el-form ref="overrideFormRef" :model="overrideForm" :rules="overrideRules" label-width="80px">
        <el-form-item label="日期" prop="date">
          <el-date-picker
            v-model="overrideForm.date"
            type="date"
            placeholder="选择日期"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="开始时间" prop="startTime">
          <el-time-picker
            v-model="overrideForm.startTime"
            format="HH:mm"
            value-format="HH:mm"
            placeholder="开始时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="结束时间" prop="endTime">
          <el-time-picker
            v-model="overrideForm.endTime"
            format="HH:mm"
            value-format="HH:mm"
            placeholder="结束时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="金额(元)" prop="amount">
          <el-input-number
            v-model="overrideForm.amount"
            :precision="2"
            :min="0"
            :step="1"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="原因" prop="reason">
          <el-input v-model="overrideForm.reason" placeholder="如：节假日双倍" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showOverrideDialog = false">取消</el-button>
        <el-button type="primary" @click="handleSaveOverride" :loading="overrideSaving">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getNightShiftConfig,
  updateNightShiftConfig,
  getSpecialDateOverrides,
  createSpecialDateOverride,
  updateSpecialDateOverride,
  deleteSpecialDateOverride,
} from '@/api/admin'
import { formatMoney } from '@/utils/money'
import Pagination from '@/components/Pagination.vue'

// ---- Tiers ----
const loading = ref(false)
const saving = ref(false)
const tierFormRef = ref(null)

const tierForm = ref({
  t1Start: '22:00',
  t1End: '24:00',
  t1Amount: 0,
  t2Start: '00:00',
  t2End: '02:00',
  t2Amount: 0,
  t3Start: '02:00',
  t3End: '06:00',
  t3Amount: 0,
})

async function fetchConfig() {
  loading.value = true
  try {
    const data = await getNightShiftConfig()
    if (data) {
      if (data.tiers) {
        const t1 = data.tiers.find((t) => t.level === 1)
        const t2 = data.tiers.find((t) => t.level === 2)
        const t3 = data.tiers.find((t) => t.level === 3)
        if (t1) {
          tierForm.value.t1Start = t1.startTime || '22:00'
          tierForm.value.t1End = t1.endTime || '24:00'
          tierForm.value.t1Amount = (t1.amount || 0) / 100
        }
        if (t2) {
          tierForm.value.t2Start = t2.startTime || '00:00'
          tierForm.value.t2End = t2.endTime || '02:00'
          tierForm.value.t2Amount = (t2.amount || 0) / 100
        }
        if (t3) {
          tierForm.value.t3Start = t3.startTime || '02:00'
          tierForm.value.t3End = t3.endTime || '06:00'
          tierForm.value.t3Amount = (t3.amount || 0) / 100
        }
      }
    }
  } catch {
    // error handled in interceptor
  } finally {
    loading.value = false
  }
}

async function handleSaveTiers() {
  saving.value = true
  try {
    await updateNightShiftConfig({
      tiers: [
        {
          level: 1,
          startTime: tierForm.value.t1Start,
          endTime: tierForm.value.t1End,
          amount: Math.round(tierForm.value.t1Amount * 100),
        },
        {
          level: 2,
          startTime: tierForm.value.t2Start,
          endTime: tierForm.value.t2End,
          amount: Math.round(tierForm.value.t2Amount * 100),
        },
        {
          level: 3,
          startTime: tierForm.value.t3Start,
          endTime: tierForm.value.t3End,
          amount: Math.round(tierForm.value.t3Amount * 100),
        },
      ],
    })
    ElMessage.success('费率配置保存成功')
  } catch {
    // error handled in interceptor
  } finally {
    saving.value = false
  }
}

// ---- Overrides ----
const overrides = ref([])
const overrideTotal = ref(0)
const overridePage = ref(1)
const overrideSize = ref(20)

const showOverrideDialog = ref(false)
const overrideSaving = ref(false)
const overrideFormRef = ref(null)
const editingOverrideId = ref(null)

const overrideDialogTitle = computed(() => (editingOverrideId.value ? '编辑特殊日期覆盖' : '新增特殊日期覆盖'))

const overrideForm = ref({
  date: '',
  startTime: '',
  endTime: '',
  amount: 0,
  reason: '',
})

const overrideRules = {
  date: [{ required: true, message: '请选择日期', trigger: 'blur' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'blur' }],
  endTime: [{ required: true, message: '请选择结束时间', trigger: 'blur' }],
  amount: [{ required: true, message: '请输入金额', trigger: 'blur' }],
  reason: [{ required: true, message: '请输入原因', trigger: 'blur' }],
}

async function fetchOverrides() {
  try {
    const res = await getSpecialDateOverrides({
      page: overridePage.value,
      size: overrideSize.value,
    })
    overrides.value = res.records || []
    overrideTotal.value = res.total || 0
  } catch {
    // error handled in interceptor
  }
}

function onOverridePageChange({ page, size }) {
  overridePage.value = page
  overrideSize.value = size
  fetchOverrides()
}

function handleAddOverride() {
  editingOverrideId.value = null
  overrideForm.value = { date: '', startTime: '', endTime: '', amount: 0, reason: '' }
  showOverrideDialog.value = true
}

function handleEditOverride(row) {
  editingOverrideId.value = row.overrideId
  overrideForm.value = {
    date: row.date,
    startTime: row.startTime,
    endTime: row.endTime,
    amount: (row.amount || 0) / 100,
    reason: row.reason || '',
  }
  showOverrideDialog.value = true
}

async function handleDeleteOverride(row) {
  try {
    await ElMessageBox.confirm(`确认删除 ${row.date} 的覆盖配置？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteSpecialDateOverride(row.overrideId)
    ElMessage.success('删除成功')
    fetchOverrides()
  } catch {
    // error handled in interceptor
  }
}

async function handleSaveOverride() {
  const valid = await overrideFormRef.value.validate().catch(() => false)
  if (!valid) return
  overrideSaving.value = true
  try {
    const data = {
      date: overrideForm.value.date,
      startTime: overrideForm.value.startTime,
      endTime: overrideForm.value.endTime,
      amount: Math.round(overrideForm.value.amount * 100),
      reason: overrideForm.value.reason,
    }
    if (editingOverrideId.value) {
      await updateSpecialDateOverride(editingOverrideId.value, data)
      ElMessage.success('编辑成功')
    } else {
      await createSpecialDateOverride(data)
      ElMessage.success('新增成功')
    }
    showOverrideDialog.value = false
    fetchOverrides()
  } catch {
    // error handled in interceptor
  } finally {
    overrideSaving.value = false
  }
}

onMounted(() => {
  fetchConfig()
  fetchOverrides()
})
</script>

<style scoped>
.night-shift-config {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 1000px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
