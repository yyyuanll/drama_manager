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
          <span>修仙档位与金额配置（每档金额为该档全场补贴总额，不是每人金额）</span>
          <el-tag v-if="selectedScriptId" size="small">剧本版本 v{{ rowVersion }}</el-tag>
        </div>
      </template>
      <el-alert
        v-if="selectedScriptId && !hasConfig"
        title="该剧本尚未配置修仙档位，请先配置第一档后保存"
        type="warning"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
      />
      <el-form label-width="110px" :disabled="!selectedScriptId" style="max-width: 900px">
        <el-form-item label="修仙档位">
          <NightTierEditor ref="tierEditorRef" v-model="tiers" />
        </el-form-item>
        <el-form-item>
          <el-button
            type="primary"
            :loading="saving"
            :disabled="!selectedScriptId"
            @click="handleSaveConfig"
          >
            保存修仙档位
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card v-loading="loadingOverrides">
      <template #header>
        <div class="card-header">
          <span>特殊日期覆盖（按开场日生效，未列档沿用该本基础价，0 元表示明确不发）</span>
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
        <el-table-column prop="openDate" label="开场日期" width="140" />
        <el-table-column label="覆盖内容" min-width="280">
          <template #default="{ row }">
            <span v-if="(row.amounts || []).length === 0" class="inherit-text">无覆盖（全部沿用平日价）</span>
            <el-tag
              v-for="a in row.amounts"
              :key="a.tierNo"
              size="small"
              style="margin-right: 6px"
            >
              第{{ a.tierNo }}档 {{ Number(a.amount) === 0 ? '¥0.00（不发）' : formatYuan(a.amount) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEditOverride(row)">编辑</el-button>
            <el-button type="danger" link size="small" @click="handleDeleteOverride(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="overrides.length === 0" description="当月暂无特殊日期覆盖" :image-size="60" />
    </el-card>

    <el-dialog v-model="showOverrideDialog" :title="editingOverrideDate ? '编辑特殊日期覆盖' : '新增特殊日期覆盖'" width="560px" destroy-on-close>
      <el-form ref="overrideFormRef" :model="overrideForm" :rules="overrideRules" label-width="100px">
        <el-form-item label="开场日期" prop="openDate">
          <el-date-picker
            v-model="overrideForm.openDate"
            type="date"
            placeholder="开场日期"
            value-format="YYYY-MM-DD"
            :disabled="!!editingOverrideDate"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item v-for="t in enabledTiers" :key="t.tierNo" :label="`第${t.tierNo}档`">
          <div class="tier-override">
            <el-radio-group v-model="overrideForm.tiers[t.tierNo].inherit">
              <el-radio :value="true">沿用本剧本平日价</el-radio>
              <el-radio :value="false">自定义金额</el-radio>
            </el-radio-group>
            <el-input-number
              v-if="!overrideForm.tiers[t.tierNo].inherit"
              v-model="overrideForm.tiers[t.tierNo].amount"
              :min="0"
              :precision="2"
              :step="1"
              placeholder="0.00 表示明确不发"
            />
          </div>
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
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import {
  getScripts,
  getScriptDetail,
  saveNightShiftConfig,
  getNightOverrides,
  replaceNightOverride,
} from '@/api/script'
import { formatYuan, toYuanString } from '@/utils/money'
import NightTierEditor from '@/components/NightTierEditor.vue'

const route = useRoute()
const scriptOptions = ref([])
const selectedScriptId = ref(null)
const rowVersion = ref(0)
const hasConfig = ref(false)
const loading = ref(false)
const saving = ref(false)
const tiers = ref([])
const tierEditorRef = ref(null)

let configToken = 0
let overrideToken = 0

const enabledTiers = computed(() => tiers.value.filter((t) => t.tierNo))

async function loadScripts() {
  try {
    const res = await getScripts({ page: 1, size: 999 })
    scriptOptions.value = res.records || []
  } catch {
    scriptOptions.value = []
  }
}

async function handleScriptChange(scriptId) {
  selectedScriptId.value = scriptId
  if (!scriptId) {
    resetState()
    return
  }
  resetState()
  await Promise.all([fetchConfig(scriptId), fetchOverrides()])
}

function resetState() {
  configToken++
  overrideToken++
  tiers.value = [{ tierNo: 1, dayOffset: 0, startTime: '', amount: null }]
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
    const nc = detail.nightConfig
    hasConfig.value = !!(nc && nc.tiers && nc.tiers.length)
    tiers.value = (nc && nc.tiers && nc.tiers.length
      ? nc.tiers.map((t) => ({
          tierNo: t.tierNo,
          dayOffset: t.dayOffset,
          startTime: t.startTime,
          amount: t.amount != null ? Number(t.amount) : null,
        }))
      : [{ tierNo: 1, dayOffset: 0, startTime: '', amount: null }])
  } catch {
    if (token === configToken) {
      tiers.value = [{ tierNo: 1, dayOffset: 0, startTime: '', amount: null }]
      hasConfig.value = false
    }
  } finally {
    if (token === configToken) loading.value = false
  }
}

async function handleSaveConfig() {
  if (!selectedScriptId.value) return
  const check = tierEditorRef.value?.validate()
  if (check && !check.valid) {
    ElMessage.warning(check.message)
    return
  }
  saving.value = true
  try {
    const resp = await saveNightShiftConfig(selectedScriptId.value, {
      rowVersion: rowVersion.value,
      nightConfig: {
        tiers: tiers.value.map((t) => ({
          tierNo: t.tierNo,
          dayOffset: t.dayOffset,
          startTime: t.startTime,
          amount: toYuanString(t.amount),
        })),
      },
    })
    rowVersion.value = resp.rowVersion
    hasConfig.value = true
    ElMessage.success('修仙档位保存成功')
    await fetchOverrides()
  } catch {
    // handled by interceptor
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
    const res = await getNightOverrides(scriptId, { yearMonth: overrideMonth.value })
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
const editingOverrideDate = ref(null)

function emptyOverrideTiers() {
  const map = {}
  for (const t of enabledTiers.value) {
    map[t.tierNo] = { inherit: true, amount: 0 }
  }
  return map
}

const overrideForm = reactive({ openDate: '', tiers: {} })
const overrideRules = {
  openDate: [{ required: true, message: '请选择开场日期', trigger: 'change' }],
}

function handleAddOverride() {
  if (!selectedScriptId.value) return
  editingOverrideDate.value = null
  overrideForm.openDate = ''
  overrideForm.tiers = emptyOverrideTiers()
  showOverrideDialog.value = true
}

function handleEditOverride(row) {
  editingOverrideDate.value = row.openDate
  overrideForm.openDate = row.openDate
  const map = emptyOverrideTiers()
  for (const a of row.amounts || []) {
    if (map[a.tierNo]) {
      map[a.tierNo] = { inherit: false, amount: Number(a.amount) }
    }
  }
  overrideForm.tiers = map
  showOverrideDialog.value = true
}

async function handleDeleteOverride(row) {
  try {
    await ElMessageBox.confirm(`确认删除 ${row.openDate} 的覆盖配置？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    const res = await replaceNightOverride(selectedScriptId.value, row.openDate, {
      rowVersion: rowVersion.value,
      amounts: [],
    })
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
    const amounts = []
    for (const t of enabledTiers.value) {
      const cell = overrideForm.tiers[t.tierNo]
      if (cell && !cell.inherit) {
        amounts.push({ tierNo: t.tierNo, amount: toYuanString(cell.amount) })
      }
    }
    const res = await replaceNightOverride(selectedScriptId.value, overrideForm.openDate, {
      rowVersion: rowVersion.value,
      amounts,
    })
    if (res?.rowVersion != null) rowVersion.value = res.rowVersion
    ElMessage.success(editingOverrideDate.value ? '编辑成功' : '新增成功')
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
