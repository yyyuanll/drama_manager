<template>
  <div class="schedule-create">
    <el-card>
      <template #header>
        <span>{{ isEdit ? '编辑排班' : '创建排班' }}</span>
      </template>
      <el-alert
        v-if="loadError"
        :title="loadError"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 16px"
      />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" style="max-width: 860px">
        <el-form-item label="选择剧本" prop="scriptId">
          <el-select
            v-model="form.scriptId"
            placeholder="请选择剧本"
            filterable
            style="width: 100%"
            @change="handleScriptChange"
          >
            <el-option
              v-for="s in scriptOptions"
              :key="s.scriptId"
              :label="`${s.name} (${s.playerMin}-${s.playerMax}人)${s.schedulable === false ? ' [不可排]' : ''}`"
              :value="s.scriptId"
              :disabled="s.schedulable === false"
            />
          </el-select>
          <div v-if="selectedScript && selectedScript.schedulable === false" class="hint warn">
            {{ selectedScript.unschedulableReason || '该剧本当前不可排班' }}
          </div>
        </el-form-item>

        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="开场日期" prop="scheduleDate">
              <el-date-picker
                v-model="form.scheduleDate"
                type="date"
                placeholder="选择开场日期"
                value-format="YYYY-MM-DD"
                style="width: 100%"
                @change="handleScheduleDateChange"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="开始时间" prop="startTime">
              <el-time-picker
                v-model="form.startTime"
                placeholder="开始时间"
                format="HH:mm"
                value-format="HH:mm"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="结束日期" prop="endDate">
              <el-date-picker
                v-model="form.endDate"
                type="date"
                placeholder="结束日期（跨夜为次日）"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束时间" prop="endTime">
              <el-time-picker
                v-model="form.endTime"
                placeholder="结束时间"
                format="HH:mm"
                value-format="HH:mm"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="玩家人数" prop="playerCount">
          <el-input-number
            v-model="form.playerCount"
            :min="selectedScript?.playerMin || 1"
            :max="selectedScript?.playerMax || 99"
            style="width: 200px"
          />
          <span class="hint" v-if="selectedScript">
            剧本要求: {{ selectedScript.playerMin }}-{{ selectedScript.playerMax }}人
          </span>
        </el-form-item>
        <el-form-item label="房间名">
          <el-input v-model="form.roomName" placeholder="可留空（空白房间不校验撞档）" maxlength="50" />
        </el-form-item>

        <el-divider content-position="left">角色分配（主角必选，其余可选；同一 DM 可在同场兼任多个角色）</el-divider>
        <el-alert
          v-if="form.scriptId && !loadError && scriptCharacters.length === 0"
          title="该剧本未配置角色，补齐前不可排班"
          type="warning"
          :closable="false"
          show-icon
          style="margin-bottom: 12px"
        />
        <el-form-item
          v-for="char in scriptCharacters"
          :key="char.characterId"
          :label="`${char.name}（${CHARACTER_ROLE_TYPES[char.roleType]}）`"
        >
          <div class="char-row">
            <span class="char-meta">
              {{ formatYuan(char.rolePay) }}
              <el-tag v-if="char.nightEligible" type="warning" size="small" style="margin-left: 6px">修仙</el-tag>
            </span>
            <el-select
              v-model="assignments[char.characterId]"
              :placeholder="char.roleType === 1 ? '选择DM（必选）' : '可选'"
              :clearable="char.roleType !== 1"
              filterable
              style="flex: 1"
              @change="(v) => onAssignmentChange(char, v)"
            >
              <el-option
                v-for="dm in candidateOptions(char)"
                :key="dm.dmId"
                :label="candidateLabel(dm)"
                :value="dm.dmId"
              />
            </el-select>
          </div>
          <div v-if="char.roleType === 1" class="lead-hint">
            <el-tag v-if="autoFilled(char)" size="small" type="success">自动匹配</el-tag>
            <span v-else-if="reasonCodes[char.characterId] === 'NO_SKILL'" class="lead-warn">
              尚未配置会演此角色的 DM
            </span>
            <span v-else-if="reasonCodes[char.characterId] === 'NO_AVAILABLE_DM'" class="lead-warn">
              会演的 DM 当前均不可用，请调整时间或配置技能
            </span>
          </div>
        </el-form-item>

        <el-divider content-position="left">修仙补贴预览（按结束时间自动判定）</el-divider>
        <div v-if="previewData" class="preview-box">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="时间来源">
              <el-tag size="small" :type="previewData.timeSource === 'ACTUAL' ? 'success' : 'info'">
                {{ previewData.timeSource === 'ACTUAL' ? '实际结束' : '预计结束' }}
              </el-tag>
              {{ previewData.effectiveEndAt || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="命中档位">
              <span v-if="previewData.tier">{{ previewData.tier }} 档</span>
              <span v-else>未命中</span>
            </el-descriptions-item>
            <el-descriptions-item label="该档总池">{{ formatYuan(previewData.poolAmount) }}</el-descriptions-item>
            <el-descriptions-item label="平分人数">{{ previewData.recipientCount }}</el-descriptions-item>
            <el-descriptions-item label="实际发放合计">{{ formatYuan(previewData.distributedAmount) }}</el-descriptions-item>
            <el-descriptions-item label="提示">
              <el-tag v-for="h in previewData.hints || []" :key="h" type="warning" size="small" style="margin-right: 4px">
                {{ h }}
              </el-tag>
              <span v-if="!(previewData.hints || []).length">-</span>
            </el-descriptions-item>
          </el-descriptions>
          <div v-if="(previewData.shares || []).length" class="shares">
            <span v-for="sh in previewData.shares" :key="sh.dmId" class="share-item">
              {{ sh.dmName || ('DM' + sh.dmId) }}：{{ formatYuan(sh.amount) }}
            </span>
          </div>
        </div>
        <div v-else class="hint">选择角色 DM 且填写完整时间后显示预览</div>

        <el-form-item label="备注" prop="remark" style="margin-top: 16px">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="备注信息" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" :disabled="!!loadError || !!candidateError" @click="handleSubmit">
            保存
          </el-button>
          <el-button @click="handleCancel">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  createSchedule,
  updateSchedule,
  getScheduleDetail,
  getDmStaffs,
  getAvailableDms,
  previewNight,
} from '@/api/schedule'
import { getScripts, getScriptDetail } from '@/api/script'
import { CHARACTER_ROLE_TYPES } from '@/utils/constants'
import { formatYuan } from '@/utils/money'

const router = useRouter()
const route = useRoute()
const formRef = ref(null)
const submitting = ref(false)

const editId = route.query.id ? String(route.query.id) : null
const isEdit = !!editId

const scriptOptions = ref([])
const dmStaffOptions = ref([])
const selectedScript = ref(null)
const scriptCharacters = ref([])
const scriptVersion = ref(null)
const availableDms = ref({})
const reasonCodes = ref({})
const selectionSource = reactive({})
const assignments = reactive({})
const previewData = ref(null)
const loadError = ref('')
const candidateError = ref('')
const rowVersion = ref(0)

let candidateToken = 0
let previewToken = 0

const form = reactive({
  scriptId: null,
  scheduleDate: '',
  startTime: '',
  endDate: '',
  endTime: '',
  playerCount: null,
  roomName: '',
  remark: '',
})

const rules = {
  scriptId: [{ required: true, message: '请选择剧本', trigger: 'change' }],
  scheduleDate: [{ required: true, message: '请选择开场日期', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
  playerCount: [{ required: true, message: '请输入玩家人数', trigger: 'blur' }],
}

const dmNameCache = computed(() => {
  const map = {}
  for (const dm of dmStaffOptions.value) map[dm.dmId] = dm.name
  return map
})

function candidateLabel(dm) {
  const stars = dm.proficiency ? ' ' + '⭐'.repeat(dm.proficiency) : ''
  return dm.dmName + stars
}

function candidateOptions(char) {
  const list = availableDms.value[char.characterId] || []
  const current = assignments[char.characterId]
  if (current != null && current !== '' && !list.some((d) => String(d.dmId) === String(current))) {
    const name = dmNameCache.value[current] || `DM ${current}`
    return [...list, { dmId: current, dmName: name, proficiency: null }]
  }
  return list
}

function autoFilled(char) {
  return selectionSource[char.characterId] === 'AUTO'
}

function onAssignmentChange(char, val) {
  selectionSource[char.characterId] = val == null || val === '' ? 'EMPTY' : 'MANUAL'
  schedulePreview()
}

function handleScheduleDateChange(val) {
  if (!val) return
  if (!form.endDate || form.endDate < val) {
    form.endDate = val
  }
}

async function loadScripts() {
  try {
    const res = await getScripts({ page: 1, size: 999, status: 1 })
    scriptOptions.value = res.records || []
  } catch {
    scriptOptions.value = []
  }
}

async function loadDmStaff() {
  try {
    const res = await getDmStaffs({ page: 1, size: 999 })
    dmStaffOptions.value = res.records || []
  } catch {
    dmStaffOptions.value = []
  }
}

async function handleScriptChange(scriptId) {
  selectedScript.value = scriptOptions.value.find((s) => String(s.scriptId) === String(scriptId)) || null
  form.playerCount = null
  scriptCharacters.value = []
  scriptVersion.value = null
  availableDms.value = {}
  reasonCodes.value = {}
  previewData.value = null
  loadError.value = ''
  candidateError.value = ''
  Object.keys(assignments).forEach((k) => delete assignments[k])
  Object.keys(selectionSource).forEach((k) => delete selectionSource[k])
  if (!scriptId) return
  await loadScriptCharacters(scriptId)
  await refreshCandidates()
  schedulePreview()
}

async function loadScriptCharacters(scriptId) {
  try {
    const detail = await getScriptDetail(scriptId)
    scriptCharacters.value = detail.characters || []
    scriptVersion.value = detail.rowVersion
    loadError.value = ''
  } catch {
    scriptCharacters.value = []
    scriptVersion.value = null
    loadError.value = '剧本详情加载失败，请刷新页面重试'
  }
}

function hasCompleteTime() {
  return !!(form.scheduleDate && form.startTime && form.endDate && form.endTime)
}

async function refreshCandidates() {
  if (!form.scriptId || !scriptCharacters.value.length || !hasCompleteTime()) {
    availableDms.value = {}
    reasonCodes.value = {}
    return
  }
  const token = ++candidateToken
  try {
    const res = await getAvailableDms({
      scriptId: form.scriptId,
      scheduleDate: form.scheduleDate,
      startTime: form.startTime,
      endDate: form.endDate,
      endTime: form.endTime,
      excludeScheduleId: editId,
    })
    if (token !== candidateToken) return
    const map = {}
    const reasons = {}
    ;(res || []).forEach((char) => {
      map[char.characterId] = char.availableDms || []
      reasons[char.characterId] = char.reasonCode || null
    })
    availableDms.value = map
    reasonCodes.value = reasons
    candidateError.value = ''
    applyAutoFill()
  } catch {
    if (token === candidateToken) {
      candidateError.value = '候选加载失败，请重试'
    }
  }
}

function applyAutoFill() {
  for (const char of scriptCharacters.value) {
    if (char.roleType !== 1) continue
    const charId = char.characterId
    const list = availableDms.value[charId] || []
    const current = assignments[charId]
    const source = selectionSource[charId] || 'EMPTY'
    if (source === 'MANUAL' || source === 'EXISTING') {
      continue
    }
    if (current == null || current === '') {
      if (list.length === 1) {
        assignments[charId] = list[0].dmId
        selectionSource[charId] = 'AUTO'
      } else {
        selectionSource[charId] = 'EMPTY'
      }
    } else if (source === 'AUTO' && list.length !== 1) {
      delete assignments[charId]
      selectionSource[charId] = 'EMPTY'
    }
  }
}

function buildAssignments() {
  const list = []
  for (const char of scriptCharacters.value) {
    const dmId = assignments[char.characterId]
    if (dmId != null && dmId !== '') {
      list.push({ characterId: char.characterId, dmId })
    }
  }
  return list
}

function buildPreviewPayload() {
  const list = buildAssignments()
  if (!form.scriptId || !list.length || !hasCompleteTime() || scriptVersion.value == null) return null
  return {
    scriptId: form.scriptId,
    scriptVersion: Number(scriptVersion.value),
    scheduleDate: form.scheduleDate,
    startTime: form.startTime,
    endDate: form.endDate,
    endTime: form.endTime,
    playerCount: form.playerCount || 1,
    roomName: form.roomName,
    remark: form.remark,
    characterAssignments: list,
    ...(editId ? { scheduleId: editId } : {}),
  }
}

async function schedulePreview() {
  const payload = buildPreviewPayload()
  if (!payload) {
    previewData.value = null
    return
  }
  const token = ++previewToken
  try {
    const res = await previewNight(payload)
    if (token !== previewToken) return
    previewData.value = res
  } catch {
    if (token === previewToken) previewData.value = null
  }
}

watch(
  () => [form.scheduleDate, form.startTime, form.endDate, form.endTime],
  () => {
    if (form.scriptId && scriptCharacters.value.length > 0) {
      refreshCandidates()
      schedulePreview()
    }
  }
)

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (loadError.value || candidateError.value) return
  if (!scriptCharacters.value.length) {
    ElMessage.warning('该剧本未配置角色，无法排班')
    return
  }
  let autoCount = 0
  let missingCount = 0
  for (const char of scriptCharacters.value) {
    if (char.roleType !== 1) continue
    if (!assignments[char.characterId]) {
      missingCount++
    } else if (autoFilled(char)) {
      autoCount++
    }
  }
  if (missingCount > 0) {
    ElMessage.warning(`仍有 ${missingCount} 个主角未选择 DM`)
    return
  }
  const list = buildAssignments()
  if (!list.length) {
    ElMessage.warning('至少需要一条有效的角色分配')
    return
  }
  submitting.value = true
  try {
    const payload = {
      scriptId: form.scriptId,
      scriptVersion: Number(scriptVersion.value),
      scheduleDate: form.scheduleDate,
      startTime: form.startTime,
      endDate: form.endDate,
      endTime: form.endTime,
      playerCount: form.playerCount,
      roomName: form.roomName,
      remark: form.remark,
      characterAssignments: list,
    }
    if (isEdit) {
      payload.rowVersion = rowVersion.value
      await updateSchedule(editId, payload)
    } else {
      await createSchedule(payload)
    }
    ElMessage.success(isEdit ? '排班更新成功' : '排班创建成功')
    router.push(isEdit ? `/schedules/${editId}` : '/schedules')
  } catch {
    // handled by interceptor
  } finally {
    submitting.value = false
  }
}

function handleCancel() {
  router.push(isEdit ? `/schedules/${editId}` : '/schedules')
}

onMounted(async () => {
  await Promise.all([loadScripts(), loadDmStaff()])
  if (isEdit) {
    await loadForEdit()
  }
})

async function loadForEdit() {
  try {
    const detail = await getScheduleDetail(editId)
    form.scriptId = detail.scriptId
    form.scheduleDate = detail.scheduleDate
    form.startTime = (detail.startTime || '').slice(0, 5)
    form.endDate = detail.endDate
    form.endTime = (detail.endTime || '').slice(0, 5)
    form.playerCount = detail.playerCount
    form.roomName = detail.roomName || ''
    form.remark = detail.remark || ''
    rowVersion.value = detail.rowVersion
    selectedScript.value = scriptOptions.value.find((s) => String(s.scriptId) === String(detail.scriptId)) || null

    Object.keys(assignments).forEach((k) => delete assignments[k])
    Object.keys(selectionSource).forEach((k) => delete selectionSource[k])
    if (detail.characterAssignments) {
      for (const a of detail.characterAssignments) {
        assignments[a.characterId] = a.dmId
        selectionSource[a.characterId] = 'EXISTING'
      }
    }
    await loadScriptCharacters(detail.scriptId)
    await refreshCandidates()
    await schedulePreview()
  } catch {
    loadError.value = '排班详情加载失败，无法编辑或提交'
  }
}
</script>

<style scoped>
.hint {
  margin-left: 12px;
  color: #909399;
  font-size: 13px;
}
.hint.warn {
  color: #e6a23c;
  display: block;
  margin-left: 0;
  margin-top: 4px;
}
.char-row {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
}
.char-meta {
  width: 140px;
  color: #606266;
  font-size: 13px;
  flex-shrink: 0;
}
.lead-hint {
  margin-top: 4px;
}
.lead-warn {
  color: #e6a23c;
  font-size: 12px;
}
.preview-box {
  background: #f5f7fa;
  border-radius: 6px;
  padding: 12px;
}
.shares {
  margin-top: 8px;
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  font-size: 13px;
  color: #303133;
}
</style>
