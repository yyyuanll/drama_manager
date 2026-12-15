<template>
  <div class="night-shift-config">
    <el-card>
      <el-form label-width="110px" style="max-width: 720px">
        <el-form-item label="选择剧本">
          <el-select
            v-model="selectedScriptId"
            placeholder="请先选择剧本（每个剧本独立配置）"
            filterable
            style="width: 100%"
            @change="handleScriptChange"
          >
            <el-option
              v-for="s in scriptOptions"
              :key="s.scriptId"
              :label="`${s.name}${s.status === 2 ? '（停用）' : ''}`"
              :value="s.scriptId"
            />
          </el-select>
        </el-form-item>
        <div v-if="!selectedScriptId" class="unselected-tip">
          未选择剧本时不可编辑修仙规则与特殊日期
        </div>
      </el-form>
    </el-card>

    <el-card v-loading="loading">
      <template #header>
        <div class="card-header">
          <span>修仙时段与金额配置（每档金额为该档全场补贴总额，不是每人金额）</span>
          <el-tag v-if="selectedScriptId" size="small">剧本版本 v{{ rowVersion }}</el-tag>
        </div>
      </template>
      <el-alert
        v-if="selectedScriptId && !hasConfig"
        title="该剧本尚未配置修仙规则，请填写三档后保存"
        type="warning"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <el-form
        ref="configFormRef"
        :model="configForm"
        label-width="110px"
        :disabled="!selectedScriptId"
        style="max-width: 900px"
      >
        <el-row :gutter="12" v-for="tier in 3" :key="tier" class="night-row">
          <el-col :span="7">
            <el-form-item :label="`第${tier}档开始`">
              <el-time-picker
                v-model="configForm[`tier${tier}Start`]"
                format="HH:mm:ss"
                value-format="HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="7">
            <el-form-item label="结束">
              <el-time-picker
                v-model="configForm[`tier${tier}End`]"
                format="HH:mm:ss"
                value-format="HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="全场金额(元)">
              <el-input-number
                v-model="configForm[`tier${tier}Amount`]"
                :min="0"
                :precision="2"
                :step="1"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="规则备注">
          <el-input v-model="configForm.remark" maxlength="255" :disabled="!selectedScriptId" />
        </el-form-item>
        <el-form-item>
          <el-button
            type="primary"
            :loading="saving"
            :disabled="!selectedScriptId"
            @click="handleSaveConfig"
          >
            保存常规配置
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card v-loading="loadingOverrides">
      <template #header>
        <div class="card-header">
          <span>特殊日期覆盖（按开场日生效，金额留空沿用本剧本平日价）</span>
          <div class="header-actions">
            <el-date-picker
              v-model="overrideMonth"
              type="month"
              placeholder="选择月份"
              format="YYYY-MM"
              value-format="YYYY-MM"
              :clearable="false"
              style="width: 140px"
              :disabled="!selectedScriptId"
              @change="fetchOverrides"
            />
            <el-button
              type="primary"
              size="small"
              :disabled="!selectedScriptId"
              @click="handleAddOverride"
            >
              + 新增覆盖
            </el-button>
          </div>
        </div>
      </template>
      <el-table :data="overrides" stripe>
        <el-table-column prop="overrideDate" label="日期" width="130" />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ OVERRIDE_TYPES[row.overrideType] || '-' }}</template>
        </el-table-column>
        <el-table-column v-for="tier in 3" :key="tier" :label="`第${tier}档`" width="120" align="right">
          <template #default="{ row }">
            <span v-if="row[`tier${tier}Amount`] == null" class="inherit-text">沿用平日</span>
            <span v-else>{{ formatYuan(row[`tier${tier}Amount`]) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="150" />
        <el-table-column label="操作" width="140" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEditOverride(row)">编辑</el-button>
            <el-button type="danger" link size="small" @click="handleDeleteOverride(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="overrides.length === 0" description="当月暂无特殊日期覆盖" :image-size="60" />
    </el-card>

    <el-dialog v-model="showOverrideDialog" :title="overrideDialogTitle" width="560px" destroy-on-close>
      <el-form ref="overrideFormRef" :model="overrideForm" :rules="overrideRules" label-width="100px">
        <el-form-item label="日期" prop="overrideDate">
          <el-date-picker
            v-model="overrideForm.overrideDate"
            type="date"
            placeholder="开场日期"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="类型" prop="overrideType">
          <el-select v-model="overrideForm.overrideType" style="width: 100%">
            <el-option v-for="(label, value) in OVERRIDE_TYPES" :key="value" :label="label" :value="Number(value)" />
          </el-select>
        </el-form-item>
        <el-form-item v-for="tier in 3" :key="tier" :label="`第${tier}档金额`">
          <div class="tier-override">
            <el-radio-group v-model="overrideForm.tiers[tier].inherit">
              <el-radio :value="true">沿用本剧本平日价</el-radio>
              <el-radio :value="false">自定义金额</el-radio>
            </el-radio-group>
            <el-input-number
              v-if="!overrideForm.tiers[tier].inherit"
              v-model="overrideForm.tiers[tier].amount"
              :min="0"
              :precision="2"
              :step="1"
              placeholder="0.00 表示明确不发"
            />
          </div>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="overrideForm.description" maxlength="255" placeholder="如：跨年" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showOverrideDialog = false">取消</el-button>
        <el-button type="primary" :loading="overrideSaving" @click="handleSaveOverride">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import { getScripts, getScriptDetail, saveNightShiftConfig } from '@/api/script'
import {
  getNightShiftOverrides,
  createNightShiftOverride,
  updateNightShiftOverride,
  deleteNightShiftOverride,
} from '@/api/script'
import { formatYuan, toYuanString } from '@/utils/money'

const route = useRoute()
const OVERRIDE_TYPES = { 1: '节假日加收', 2: '店庆优惠', 3: '自定义' }

const scriptOptions = ref([])
const selectedScriptId = ref(null)
const rowVersion = ref(0)
const hasConfig = ref(false)
const loading = ref(false)
const saving = ref(false)
const dirty = ref(false)
const lastLoadedScriptId = ref(null)
let configToken = 0
let overrideToken = 0

function defaultConfigForm() {
  return {
    tier1Start: '22:00:00',
    tier1End: '23:59:59',
    tier1Amount: 5,
    tier2Start: '00:00:00',
    tier2End: '01:59:59',
    tier2Amount: 10,
    tier3Start: '02:00:00',
    tier3End: '05:59:59',
    tier3Amount: 15,
    remark: '',
  }
}

const configForm = reactive(defaultConfigForm())
const configFormRef = ref(null)
let baselineConfig = JSON.stringify(configForm)

watch(
  configForm,
  () => {
    dirty.value = JSON.stringify(configForm) !== baselineConfig
  },
  { deep: true }
)

function applyConfigForm(nc) {
  const next = nc
    ? {
        tier1Start: nc.tier1Start,
        tier1End: nc.tier1End,
        tier1Amount: Number(nc.tier1Amount),
        tier2Start: nc.tier2Start,
        tier2End: nc.tier2End,
        tier2Amount: Number(nc.tier2Amount),
        tier3Start: nc.tier3Start,
        tier3End: nc.tier3End,
        tier3Amount: Number(nc.tier3Amount),
        remark: nc.remark || '',
      }
    : defaultConfigForm()
  Object.assign(configForm, next)
  baselineConfig = JSON.stringify(configForm)
  dirty.value = false
}

async function loadScripts() {
  try {
    const res = await getScripts({ page: 1, size: 999 })
    scriptOptions.value = res.records || []
  } catch {
    scriptOptions.value = []
  }
}

async function handleScriptChange(scriptId) {
  if (!scriptId) {
    selectedScriptId.value = null
    resetState()
    return
  }
  if (dirty.value) {
    try {
      await ElMessageBox.confirm(
        '当前剧本有未保存的修仙配置修改，切换剧本将丢弃这些修改，是否继续？',
        '未保存确认',
        { type: 'warning', confirmButtonText: '放弃并切换', cancelButtonText: '取消' }
      )
    } catch {
      // 恢复原选择
      selectedScriptId.value = lastLoadedScriptId.value
      return
    }
  }
  selectedScriptId.value = scriptId
  lastLoadedScriptId.value = scriptId
  resetState()
  await Promise.all([fetchConfig(scriptId), fetchOverrides()])
}

function resetState() {
  configToken++
  overrideToken++
  applyConfigForm(null)
  hasConfig.value = false
  rowVersion.value = 0
  overrides.value = []
  showOverrideDialog.value = false
}

async function fetchConfig(scriptId) {
  const token = ++configToken
  loading.value = true
  try {
    const detail = await getScriptDetail(scriptId)
    if (token !== configToken || selectedScriptId.value !== scriptId) return
    rowVersion.value = detail.rowVersion ?? 0
    hasConfig.value = !!detail.nightConfig
    applyConfigForm(detail.nightConfig)
  } catch {
    if (token === configToken) {
      applyConfigForm(null)
      hasConfig.value = false
    }
  } finally {
    if (token === configToken) loading.value = false
  }
}

async function handleSaveConfig() {
  if (!selectedScriptId.value) return
  const nc = configForm
  for (let t = 1; t <= 3; t++) {
    if (!nc[`tier${t}Start`] || !nc[`tier${t}End`]) {
      ElMessage.warning(`请填写第${t}档修仙时段`)
      return
    }
    if (nc[`tier${t}Amount`] == null) {
      ElMessage.warning(`请填写第${t}档金额`)
      return
    }
  }
  saving.value = true
  try {
    const resp = await saveNightShiftConfig(selectedScriptId.value, {
      rowVersion: rowVersion.value,
      nightConfig: {
        tier1Start: nc.tier1Start,
        tier1End: nc.tier1End,
        tier1Amount: toYuanString(nc.tier1Amount),
        tier2Start: nc.tier2Start,
        tier2End: nc.tier2End,
        tier2Amount: toYuanString(nc.tier2Amount),
        tier3Start: nc.tier3Start,
        tier3End: nc.tier3End,
        tier3Amount: toYuanString(nc.tier3Amount),
        remark: nc.remark || null,
      },
    })
    rowVersion.value = resp.rowVersion
    hasConfig.value = true
    applyConfigForm(resp)
    ElMessage.success('修仙配置保存成功')
  } catch {
    // 版本过期等错误已由拦截器提示
  } finally {
    saving.value = false
  }
}

// ---- 特殊日期覆盖 ----
const overrideMonth = ref(dayjs().format('YYYY-MM'))
const overrides = ref([])
const loadingOverrides = ref(false)

async function fetchOverrides() {
  const scriptId = selectedScriptId.value
  if (!scriptId) {
    overrides.value = []
    return
  }
  const token = ++overrideToken
  loadingOverrides.value = true
  try {
    const res = await getNightShiftOverrides(scriptId, { yearMonth: overrideMonth.value })
    if (token !== overrideToken || selectedScriptId.value !== scriptId) return
    overrides.value = res?.overrides || []
    if (res?.rowVersion != null) rowVersion.value = res.rowVersion
  } catch {
    if (token === overrideToken) overrides.value = []
  } finally {
    if (token === overrideToken) loadingOverrides.value = false
  }
}

const showOverrideDialog = ref(false)
const overrideSaving = ref(false)
const overrideFormRef = ref(null)
const editingOverrideId = ref(null)
const overrideDialogTitle = computed(() =>
  editingOverrideId.value ? '编辑特殊日期覆盖' : '新增特殊日期覆盖'
)

function emptyOverrideForm() {
  return {
    overrideDate: '',
    overrideType: 1,
    description: '',
    tiers: {
      1: { inherit: true, amount: 0 },
      2: { inherit: true, amount: 0 },
      3: { inherit: true, amount: 0 },
    },
  }
}
const overrideForm = reactive(emptyOverrideForm())
const overrideRules = {
  overrideDate: [{ required: true, message: '请选择日期', trigger: 'change' }],
  overrideType: [{ required: true, message: '请选择类型', trigger: 'change' }],
}

function handleAddOverride() {
  if (!selectedScriptId.value) return
  editingOverrideId.value = null
  Object.assign(overrideForm, emptyOverrideForm())
  showOverrideDialog.value = true
}

function handleEditOverride(row) {
  editingOverrideId.value = row.overrideId
  const tiers = {}
  for (let t = 1; t <= 3; t++) {
    const val = row[`tier${t}Amount`]
    tiers[t] = { inherit: val == null, amount: val != null ? Number(val) : 0 }
  }
  Object.assign(overrideForm, {
    overrideDate: row.overrideDate,
    overrideType: row.overrideType || 1,
    description: row.description || '',
    tiers,
  })
  showOverrideDialog.value = true
}

async function handleDeleteOverride(row) {
  try {
    await ElMessageBox.confirm(`确认删除 ${row.overrideDate} 的覆盖配置？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    const res = await deleteNightShiftOverride(selectedScriptId.value, row.overrideId, rowVersion.value)
    if (res?.rowVersion != null) rowVersion.value = res.rowVersion
    ElMessage.success('删除成功')
    fetchOverrides()
  } catch {
    // handled by interceptor
  }
}

async function handleSaveOverride() {
  const valid = await overrideFormRef.value.validate().catch(() => false)
  if (!valid) return
  overrideSaving.value = true
  try {
    const tiers = overrideForm.tiers
    const payload = {
      rowVersion: rowVersion.value,
      overrideDate: overrideForm.overrideDate,
      overrideType: overrideForm.overrideType,
      tier1Amount: tiers[1].inherit ? null : toYuanString(tiers[1].amount),
      tier2Amount: tiers[2].inherit ? null : toYuanString(tiers[2].amount),
      tier3Amount: tiers[3].inherit ? null : toYuanString(tiers[3].amount),
      description: overrideForm.description || null,
    }
    let resp
    if (editingOverrideId.value) {
      resp = await updateNightShiftOverride(selectedScriptId.value, editingOverrideId.value, payload)
      ElMessage.success('编辑成功')
    } else {
      resp = await createNightShiftOverride(selectedScriptId.value, payload)
      ElMessage.success('新增成功')
    }
    if (resp?.rowVersion != null) rowVersion.value = resp.rowVersion
    showOverrideDialog.value = false
    fetchOverrides()
  } catch {
    // handled by interceptor
  } finally {
    overrideSaving.value = false
  }
}

onMounted(async () => {
  await loadScripts()
  const queryId = route.query.scriptId
  if (queryId && scriptOptions.value.some((s) => String(s.scriptId) === String(queryId))) {
    selectedScriptId.value = scriptOptions.value.find((s) => String(s.scriptId) === String(queryId)).scriptId
    lastLoadedScriptId.value = selectedScriptId.value
    await Promise.all([fetchConfig(selectedScriptId.value), fetchOverrides()])
  }
})
</script>

<style scoped>
.night-shift-config {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 1100px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.header-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}
.unselected-tip {
  color: #909399;
  font-size: 13px;
  padding-left: 110px;
}
.night-row {
  margin-bottom: 2px;
}
.inherit-text {
  color: #909399;
}
.tier-override {
  display: flex;
  gap: 12px;
  align-items: center;
  flex-wrap: wrap;
}
</style>
