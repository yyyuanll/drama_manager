<template>
  <div class="schedule-create">
    <!-- 已取消场次：不可编辑，提供返回详情路径 -->
    <el-card v-if="cancelledBlock">
      <el-alert
        title="该排班已取消，不可编辑"
        type="warning"
        :closable="false"
        show-icon
      />
      <div style="margin-top: 16px">
        <el-button type="primary" @click="goDetail">返回详情</el-button>
      </div>
    </el-card>

    <el-card v-else>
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
                @change="handleStartTimeChange"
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
          v-if="form.scriptId && !loadError && !scriptLoading && scriptCharacters.length === 0"
          title="该剧本未配置角色，补齐前不可排班"
          type="warning"
          :closable="false"
          show-icon
          style="margin-bottom: 12px"
        />
        <div v-if="candidateError" class="candidate-error">
          <span>{{ candidateError }}</span>
          <el-button link type="primary" size="small" @click="retryCandidates">重试</el-button>
        </div>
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
              clearable
              filterable
              style="flex: 1"
              @change="(v) => onAssignmentChange(char, v)"
            >
              <el-option
                v-for="dm in candidateOptions(char)"
                :key="dm.dmId"
                :label="candidateLabel(dm)"
                :value="dm.dmId"
                :disabled="!!dm.disabled"
              />
            </el-select>
            <el-button
              v-if="hasAssignment(char)"
              link
              type="danger"
              size="small"
              @click="clearAssignment(char)"
            >
              移除
            </el-button>
          </div>
          <div v-if="char.roleType === 1" class="lead-hint">
            <el-tag v-if="isInvalidAssignment(char)" size="small" type="danger">原选择不可用，请重新选择</el-tag>
            <el-tag v-else-if="autoFilled(char)" size="small" type="success">自动匹配</el-tag>
            <span v-else-if="reasonCodes[char.characterId] === 'NO_SKILL'" class="lead-warn">
              请在 DM 技能中添加本剧本（全角色）或对应角色
            </span>
            <span v-else-if="reasonCodes[char.characterId] === 'NO_AVAILABLE_DM'" class="lead-warn">
              会演的 DM 当前均不可用，请检查时间、请假和撞档
            </span>
          </div>
          <div v-else-if="isInvalidAssignment(char)" class="lead-hint">
            <el-tag size="small" type="danger">原选择不可用，可重新选择或清除</el-tag>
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
          <el-button type="primary" :loading="submitting" :disabled="!canSubmit" @click="handleSubmit">
            保存
          </el-button>
          <el-button @click="handleCancel">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, nextTick, onMounted, onBeforeUnmount } from 'vue'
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
const candidateLoading = ref(false)
const scriptLoading = ref(false)
const editLoading = ref(false)
const candidateLoadedKey = ref('')
const rowVersion = ref(0)
const cancelledBlock = ref(false)

let scriptDetailToken = 0
let editDetailToken = 0
let candidateToken = 0
let previewToken = 0
let suppressTimeWatcher = false
let disposed = false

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
  for (const dm of dmStaffOptions.value) map[String(dm.dmId)] = dm.name
  for (const list of Object.values(availableDms.value)) {
    for (const dm of list || []) {
      if (map[String(dm.dmId)] == null) map[String(dm.dmId)] = dm.dmName
    }
  }
  return map
})

function hasCompleteTime() {
  return !!(form.scheduleDate && form.startTime && form.endDate && form.endTime)
}

function candidateKey() {
  return [
    form.scriptId,
    form.scheduleDate,
    form.startTime,
    form.endDate,
    form.endTime,
    editId || '',
  ].join('|')
}

function isCandidateFresh() {
  return (
    !candidateLoading.value &&
    !candidateError.value &&
    !scriptLoading.value &&
    !editLoading.value &&
    scriptCharacters.value.length > 0 &&
    hasCompleteTime() &&
    candidateLoadedKey.value === candidateKey()
  )
}

function candidateLabel(dm) {
  if (dm.placeholder) return dm.dmName
  const stars = dm.proficiency ? ' ' + '⭐'.repeat(dm.proficiency) : ''
  return dm.dmName + stars
}

function findCandidate(charId, dmId) {
  const list = availableDms.value[charId] || []
  return list.find((d) => String(d.dmId) === String(dmId))
}

function isInvalidAssignment(char) {
  const current = assignments[char.characterId]
  if (current == null || current === '') return false
  if (!isCandidateFresh()) return false
  return !findCandidate(char.characterId, current)
}

function candidateOptions(char) {
  const list = availableDms.value[char.characterId] || []
  const current = assignments[char.characterId]
  if (current == null || current === '') return list
  if (list.some((d) => String(d.dmId) === String(current))) return list
  const name = dmNameCache.value[String(current)] || `DM ${current}`
  const label = isInvalidAssignment(char) ? `${name}（当前不可用）` : name
  return [...list, { dmId: current, dmName: label, proficiency: null, disabled: true, placeholder: true }]
}

function autoFilled(char) {
  return selectionSource[char.characterId] === 'AUTO' && !isInvalidAssignment(char)
}

function hasAssignment(char) {
  const v = assignments[char.characterId]
  return v != null && v !== ''
}

function onAssignmentChange(char, val) {
  const charId = char.characterId
  if (val == null || val === '') {
    delete assignments[charId]
    // 用户主动清空后不自动回填，避免选错后无法叉掉更改
    selectionSource[charId] = 'CLEARED'
  } else {
    assignments[charId] = val
    selectionSource[charId] = 'MANUAL'
  }
  applyAutoFill()
  schedulePreview()
}

function clearAssignment(char) {
  delete assignments[char.characterId]
  selectionSource[char.characterId] = 'CLEARED'
  schedulePreview()
}

function handleScheduleDateChange(val) {
  if (!val) return
  if (!form.endDate || form.endDate < val) {
    form.endDate = val
  }
}

function addDays(dateStr, days) {
  if (!dateStr || !days) return dateStr
  const d = new Date(dateStr + 'T00:00:00')
  d.setDate(d.getDate() + days)
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

// 根据剧本时长计算结束时间（支持跨夜）
function computeEndFromStart(startTime) {
  const duration = selectedScript.value ? Number(selectedScript.value.durationHours) : null
  if (!startTime || duration == null || !isFinite(duration) || duration <= 0) return null
  const parts = String(startTime).split(':')
  const h = Number(parts[0])
  const m = Number(parts[1])
  if (!isFinite(h) || !isFinite(m)) return null
  const totalMinutes = h * 60 + m + Math.round(duration * 60)
  const dayOffset = Math.floor(totalMinutes / 1440)
  const remain = totalMinutes - dayOffset * 1440
  const eh = Math.floor(remain / 60)
  const em = remain % 60
  return {
    endTime: String(eh).padStart(2, '0') + ':' + String(em).padStart(2, '0'),
    dayOffset,
  }
}

// 开始时间填写后，按剧本时长自动填预期结束时间（可再手动修改）
function handleStartTimeChange(val) {
  if (!val) return
  const r = computeEndFromStart(val)
  if (!r) return
  form.endTime = r.endTime
  if (form.scheduleDate) {
    form.endDate = addDays(form.scheduleDate, r.dayOffset)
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
  if (disposed) return
  // 先作废全部在途请求，再清理状态（不能 early return 后才递增）
  scriptDetailToken += 1
  candidateToken += 1
  previewToken += 1
  selectedScript.value = scriptOptions.value.find((s) => String(s.scriptId) === String(scriptId)) || null
  if (form.startTime) handleStartTimeChange(form.startTime)
  form.playerCount = null
  scriptCharacters.value = []
  scriptVersion.value = null
  availableDms.value = {}
  reasonCodes.value = {}
  candidateError.value = ''
  candidateLoading.value = false
  candidateLoadedKey.value = ''
  scriptLoading.value = false
  previewData.value = null
  loadError.value = ''
  Object.keys(assignments).forEach((k) => delete assignments[k])
  Object.keys(selectionSource).forEach((k) => delete selectionSource[k])
  if (!scriptId) return
  const ok = await loadScriptCharacters(scriptId)
  if (!ok || String(form.scriptId) !== String(scriptId)) return
  await refreshCandidates()
  schedulePreview()
}

async function loadScriptCharacters(scriptId) {
  if (disposed) return false
  const token = ++scriptDetailToken
  scriptLoading.value = true
  loadError.value = ''
  scriptCharacters.value = []
  scriptVersion.value = null
  try {
    const detail = await getScriptDetail(scriptId)
    if (token !== scriptDetailToken || String(form.scriptId) !== String(scriptId)) return false
    scriptCharacters.value = detail.characters || []
    scriptVersion.value = detail.rowVersion
    loadError.value = ''
    return true
  } catch {
    if (token !== scriptDetailToken || String(form.scriptId) !== String(scriptId)) return false
    scriptCharacters.value = []
    scriptVersion.value = null
    loadError.value = '剧本详情加载失败，请刷新页面重试'
    return false
  } finally {
    if (token === scriptDetailToken) scriptLoading.value = false
  }
}

async function refreshCandidates() {
  if (disposed) return false
  const token = ++candidateToken
  const scriptId = form.scriptId
  candidateError.value = ''
  if (!scriptId || !scriptCharacters.value.length || !hasCompleteTime() || scriptVersion.value == null) {
    availableDms.value = {}
    reasonCodes.value = {}
    candidateLoadedKey.value = ''
    candidateLoading.value = false
    return false
  }
  const key = candidateKey()
  candidateLoading.value = true
  try {
    const res = await getAvailableDms({
      scriptId: form.scriptId,
      scheduleDate: form.scheduleDate,
      startTime: form.startTime,
      endDate: form.endDate,
      endTime: form.endTime,
      excludeScheduleId: editId,
    })
    if (token !== candidateToken || String(form.scriptId) !== String(scriptId) || key !== candidateKey()) {
      return false
    }
    const map = {}
    const reasons = {}
    ;(res || []).forEach((char) => {
      map[char.characterId] = char.availableDms || []
      reasons[char.characterId] = char.reasonCode || null
    })
    availableDms.value = map
    reasonCodes.value = reasons
    candidateError.value = ''
    candidateLoadedKey.value = key
    applyAutoFill()
    return true
  } catch {
    if (token === candidateToken && String(form.scriptId) === String(scriptId) && key === candidateKey()) {
      candidateError.value = '候选加载失败，请重试'
      availableDms.value = {}
      reasonCodes.value = {}
      candidateLoadedKey.value = ''
    }
    return false
  } finally {
    if (token === candidateToken) candidateLoading.value = false
  }
}

function applyAutoFill() {
  for (const char of scriptCharacters.value) {
    if (char.roleType !== 1) continue
    const charId = char.characterId
    const list = availableDms.value[charId] || []
    const source = selectionSource[charId] || 'EMPTY'
    if (source === 'AUTO' || source === 'EMPTY') {
      if (list.length === 1) {
        // 唯一候选：人数为 1 时即使旧 AUTO 是甲、新候选是乙也更新
        assignments[charId] = list[0].dmId
        selectionSource[charId] = 'AUTO'
      } else {
        if (source === 'AUTO') delete assignments[charId]
        selectionSource[charId] = 'EMPTY'
      }
    }
    // MANUAL / EXISTING 不静默替换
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

function previewKey(payload) {
  if (!payload) return ''
  return JSON.stringify({
    s: payload.scriptId,
    v: payload.scriptVersion,
    d: payload.scheduleDate,
    st: payload.startTime,
    ed: payload.endDate,
    et: payload.endTime,
    a: payload.characterAssignments.map((x) => `${x.characterId}:${x.dmId}`),
  })
}

async function schedulePreview() {
  if (disposed) return
  const token = ++previewToken
  const payload = buildPreviewPayload()
  if (!payload) {
    previewData.value = null
    return
  }
  const key = previewKey(payload)
  try {
    const res = await previewNight(payload)
    if (token !== previewToken || key !== previewKey(buildPreviewPayload())) return
    previewData.value = res
  } catch {
    if (token === previewToken && key === previewKey(buildPreviewPayload())) {
      previewData.value = null
    }
  }
}

async function retryCandidates() {
  await refreshCandidates()
  schedulePreview()
}

watch(
  () => [form.scheduleDate, form.startTime, form.endDate, form.endTime],
  async () => {
    if (suppressTimeWatcher || disposed) return
    // 时间变化先作废旧预览，避免旧分配搭配新时间展示
    previewToken += 1
    previewData.value = null
    if (!form.scriptId || scriptCharacters.value.length === 0 || !hasCompleteTime()) {
      candidateToken += 1
      candidateLoading.value = false
      availableDms.value = {}
      reasonCodes.value = {}
      candidateError.value = ''
      candidateLoadedKey.value = ''
      return
    }
    await refreshCandidates()
    schedulePreview()
  }
)

const canSubmit = computed(() => {
  return (
    !submitting.value &&
    !cancelledBlock.value &&
    !editLoading.value &&
    !scriptLoading.value &&
    !loadError.value &&
    !candidateError.value &&
    !candidateLoading.value &&
    scriptCharacters.value.length > 0 &&
    hasCompleteTime() &&
    isCandidateFresh()
  )
})

async function handleSubmit() {
  if (!canSubmit.value) {
    if (candidateError.value) {
      ElMessage.warning('候选加载失败，请重试')
    } else if (candidateLoading.value) {
      ElMessage.warning('候选仍在加载，请稍候')
    } else if (isCandidateFresh() === false) {
      ElMessage.warning('候选尚未就绪，请稍候或重试')
    }
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (loadError.value || candidateError.value) return
  if (!scriptCharacters.value.length) {
    ElMessage.warning('该剧本未配置角色，无法排班')
    return
  }
  for (const char of scriptCharacters.value) {
    const dmId = assignments[char.characterId]
    if (char.roleType === 1 && (dmId == null || dmId === '')) {
      ElMessage.warning(`主角「${char.name}」尚未选择 DM`)
      return
    }
  }
  // 按与当前表单匹配的最新候选逐项校验所有非空分配
  for (const char of scriptCharacters.value) {
    const dmId = assignments[char.characterId]
    if (dmId != null && dmId !== '' && !findCandidate(char.characterId, dmId)) {
      ElMessage.warning(`角色「${char.name}」的 DM 分配已失效，请重新选择`)
      return
    }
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

function goDetail() {
  router.push(`/schedules/${editId}`)
}

onMounted(async () => {
  await Promise.all([loadScripts(), loadDmStaff()])
  if (isEdit) {
    await loadForEdit()
  }
})

async function loadForEdit() {
  const token = ++editDetailToken
  scriptDetailToken += 1
  candidateToken += 1
  previewToken += 1
  editLoading.value = true
  loadError.value = ''
  cancelledBlock.value = false
  try {
    const detail = await getScheduleDetail(editId)
    if (token !== editDetailToken) return
    if (Number(detail.status) === 5) {
      cancelledBlock.value = true
      loadError.value = '已取消排班不可编辑'
      return
    }
    suppressTimeWatcher = true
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
    await nextTick()
    suppressTimeWatcher = false
    const ok = await loadScriptCharacters(detail.scriptId)
    if (!ok || String(form.scriptId) !== String(detail.scriptId)) return
    await refreshCandidates()
    schedulePreview()
  } catch {
    if (token === editDetailToken) {
      loadError.value = '排班详情加载失败，无法编辑或提交'
    }
  } finally {
    if (token === editDetailToken) editLoading.value = false
  }
}

onBeforeUnmount(() => {
  disposed = true
  scriptDetailToken += 1
  editDetailToken += 1
  candidateToken += 1
  previewToken += 1
})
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
.candidate-error {
  color: #f56c6c;
  font-size: 13px;
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 8px;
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
