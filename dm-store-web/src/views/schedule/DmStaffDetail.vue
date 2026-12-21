<template>
  <div class="dm-staff-detail" v-loading="loading">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>DM 详情</span>
          <div v-if="activeTab === 'info'">
            <el-button v-if="!isEditing" type="primary" @click="enterEdit">编辑</el-button>
            <template v-else>
              <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
              <el-button @click="cancelEdit">取消</el-button>
            </template>
          </div>
        </div>
      </template>

      <el-tabs v-model="activeTab" :before-leave="handleBeforeLeave" @tab-change="onTabChange">
        <el-tab-pane label="基本信息" name="info">
          <template v-if="!isEditing">
            <el-descriptions :column="2" border>
              <el-descriptions-item label="姓名">{{ staff.name }}</el-descriptions-item>
              <el-descriptions-item label="电话">{{ staff.phone }}</el-descriptions-item>
              <el-descriptions-item label="雇佣类型">
                <el-tag size="small">{{ EMPLOYMENT_TYPES[staff.employmentType] }}</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="状态">
                <el-tag
                  :type="staff.status === 1 ? 'success' : staff.status === 2 ? 'warning' : 'danger'"
                  size="small"
                >
                  {{ DM_STATUS[staff.status] }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="日基础薪资">
                {{ formatYuan(staff.dailyBasePay) }}
              </el-descriptions-item>
              <el-descriptions-item label="入职日期">
                {{ dayjs(staff.joinedAt).format('YYYY-MM-DD') }}
              </el-descriptions-item>
              <el-descriptions-item label="备注" :span="2">
                {{ staff.remark || '-' }}
              </el-descriptions-item>
            </el-descriptions>
          </template>
          <template v-else>
            <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" style="max-width: 600px">
              <el-form-item label="姓名" prop="name">
                <el-input v-model="form.name" />
              </el-form-item>
              <el-form-item label="电话" prop="phone">
                <el-input v-model="form.phone" />
              </el-form-item>
              <el-row :gutter="20">
                <el-col :span="12">
                  <el-form-item label="雇佣类型" prop="employmentType">
                    <el-select v-model="form.employmentType" style="width: 100%">
                      <el-option
                        v-for="(label, value) in EMPLOYMENT_TYPES"
                        :key="value"
                        :label="label"
                        :value="Number(value)"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="状态" prop="status">
                    <el-select v-model="form.status" style="width: 100%">
                      <el-option
                        v-for="(label, value) in DM_STATUS"
                        :key="value"
                        :label="label"
                        :value="Number(value)"
                      />
                    </el-select>
                  </el-form-item>
                </el-col>
              </el-row>
              <el-form-item label="日基础薪资(元)" prop="dailyBasePay">
                <el-input-number v-model="form.dailyBasePay" :min="0" :precision="2" style="width: 100%" />
              </el-form-item>
            </el-form>
          </template>
        </el-tab-pane>

        <el-tab-pane label="技能" name="skills">
          <div class="toolbar">
            <el-button type="primary" size="small" @click="showAddSkill = true">添加技能</el-button>
          </div>
          <el-table :data="staff.skills || []" stripe>
            <el-table-column label="技能类型" width="120">
              <template #default="{ row: skill }">
                <el-tag>{{ DM_SKILL_TYPES[skill.skillType] || skill.skillType }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="关联内容" min-width="260">
              <template #default="{ row: skill }">
                <template v-if="skill.skillType === 2">
                  《{{ skill.refName || skill.refId }}》· 全部角色
                </template>
                <template v-else-if="skill.skillType === 3 && skill.characterId">
                  角色: {{ skill.refName }}
                  <span class="sub-text">(剧本: {{ skill.scriptName || skill.refId }})</span>
                  <el-tag
                    v-if="coveredByWholeBook(skill)"
                    size="small"
                    type="info"
                    class="cover-tag"
                  >
                    也是整本技能覆盖的角色
                  </el-tag>
                </template>
                <template v-else>
                  {{ skill.refName || skill.refId || '-' }}
                </template>
              </template>
            </el-table-column>
            <el-table-column label="熟练度" width="220">
              <template #default="{ row: skill }">
                <el-progress
                  :percentage="proficiencyPercent(skill)"
                  :stroke-width="16"
                  :text-inside="true"
                >
                  <span>{{ '⭐'.repeat(Math.min(Math.max(skill.proficiency || 0, 0), 4)) }}</span>
                </el-progress>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ row: skill }">
                <el-popconfirm
                  :title="deleteSkillConfirmTitle(skill)"
                  confirm-button-text="确定"
                  cancel-button-text="取消"
                  @confirm="handleRemoveSkill(skill)"
                >
                  <template #reference>
                    <el-button link type="danger" size="small">删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="!staff.skills || staff.skills.length === 0" class="empty-hint">
            暂无技能记录
          </div>
        </el-tab-pane>

        <el-tab-pane label="排班记录" name="history">
          <el-table :data="scheduleHistory" stripe>
            <el-table-column prop="scheduleDate" label="日期" width="120">
              <template #default="{ row }">
                {{ dayjs(row.scheduleDate).format('YYYY-MM-DD') }}
              </template>
            </el-table-column>
            <el-table-column prop="scriptName" label="剧本" min-width="160" />
            <el-table-column label="时间段" width="180">
              <template #default="{ row }">
                {{ row.startTime }} ~ {{ row.endDate && row.endDate !== row.scheduleDate ? '次日 ' : '' }}{{ row.endTime }}
              </template>
            </el-table-column>
            <el-table-column prop="roomName" label="房间" width="100" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="scheduleStatusType(row.status)" size="small">
                  {{ SCHEDULE_STATUS[row.status] }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="scheduleHistory.length === 0" class="empty-hint">
            暂无排班记录
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- Add Skill Dialog（唯一可新增技能入口） -->
    <el-dialog
      v-model="showAddSkill"
      title="添加技能"
      width="760px"
      destroy-on-close
      @close="handleSkillDialogClose"
    >
      <el-form ref="skillFormRef" :model="skillForm" :rules="skillRules" label-width="100px">
        <el-form-item label="技能类型" prop="skillType">
          <el-select v-model="skillForm.skillType" placeholder="请选择技能类型" style="width: 100%" @change="onSkillTypeChange">
            <el-option
              v-for="(label, value) in DM_SKILL_TYPES"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>

        <!-- skillType=1: 剧本类型 -->
        <template v-if="skillForm.skillType === 1">
          <el-form-item label="剧本类型" prop="refId">
            <el-select v-model="skillForm.refId" placeholder="请选择剧本类型" style="width: 100%" @change="onSkillScriptTypeChange">
              <el-option
                v-for="(label, value) in SCRIPT_TYPES"
                :key="value"
                :label="label"
                :value="Number(value)"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="熟练度" prop="proficiency">
            <el-rate v-model="skillForm.proficiency" :max="4" :texts="PROFICIENCY_TEXTS" show-text />
          </el-form-item>
        </template>

        <!-- skillType=2: 具体剧本（全角色） -->
        <template v-else-if="skillForm.skillType === 2">
          <el-form-item label="关联剧本" prop="refId">
            <el-select
              :model-value="skillForm.refId"
              placeholder="请选择剧本"
              filterable
              remote
              clearable
              :remote-method="searchScripts"
              :loading="scriptLoading"
              style="width: 100%"
              @update:model-value="onType2ScriptChange"
            >
              <el-option
                v-for="s in displayScriptOptions"
                :key="s.scriptId"
                :label="s.name"
                :value="s.scriptId"
              />
              <el-option
                v-if="scriptHasMore"
                :value="LOAD_MORE_VALUE"
                :label="scriptLoading ? '加载中...' : '加载更多'"
              />
            </el-select>
            <div class="hint">保存即会演该剧本全部角色（含后续新增角色），无需逐个勾选。</div>
          </el-form-item>
          <el-form-item label="熟练度" prop="proficiency">
            <el-rate v-model="skillForm.proficiency" :max="4" :texts="PROFICIENCY_TEXTS" show-text />
          </el-form-item>
        </template>

        <!-- skillType=3: 具体角色（部分角色）批量多选 -->
        <template v-else-if="skillForm.skillType === 3">
          <el-form-item label="角色技能">
            <DmScriptSkillsEditor
              ref="skillsEditorRef"
              :existing-skills="staff.skills || []"
            />
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="showAddSkill = false">取消</el-button>
        <el-button type="primary" :loading="skillSaving" @click="handleAddSkill">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter, onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import {
  getDmStaffDetail,
  updateDmStaff,
  addDmSkill,
  addDmSkillBatch,
  removeDmSkill,
  getSchedules,
} from '@/api/schedule'
import { getScripts } from '@/api/script'
import {
  DM_STATUS,
  EMPLOYMENT_TYPES,
  SCHEDULE_STATUS,
  DM_SKILL_TYPES,
  SCRIPT_TYPES,
} from '@/utils/constants'
import { formatYuan, toYuanString } from '@/utils/money'
import DmScriptSkillsEditor from '@/components/DmScriptSkillsEditor.vue'

const route = useRoute()
const router = useRouter()

const LOAD_MORE_VALUE = '__LOAD_MORE__'
const PROFICIENCY_TEXTS = ['', '初学', '熟悉', '精通', '专家']
const SCRIPT_PAGE_SIZE = 20

const formRef = ref(null)
const skillsEditorRef = ref(null)

const loading = ref(false)
const saving = ref(false)
const activeTab = ref(route.query.tab === 'skills' ? 'skills' : 'info')
const isEditing = ref(false)
const staff = ref({})
const scheduleHistory = ref([])

const form = reactive({})
const rules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ required: true, message: '请输入电话', trigger: 'blur' }],
  employmentType: [{ required: true, message: '请选择雇佣类型', trigger: 'change' }],
}

// Skill dialog
const showAddSkill = ref(false)
const skillSaving = ref(false)
const skillFormRef = ref(null)

const skillForm = reactive({
  skillType: null,
  refId: null,
  characterId: null,
  refName: '',
  proficiency: 0,
})

const skillRules = {
  skillType: [{ required: true, message: '请选择技能类型', trigger: 'change' }],
}

// Type 2 script remote search + pagination
const scriptOptions = ref([])
const scriptLoading = ref(false)
const scriptHasMore = ref(false)
const scriptPage = ref(1)
const scriptKeyword = ref('')
let scriptReqToken = 0

const displayScriptOptions = computed(() => {
  const list = [...scriptOptions.value]
  if (
    skillForm.refId &&
    skillForm.refId !== LOAD_MORE_VALUE &&
    !list.some((s) => String(s.scriptId) === String(skillForm.refId))
  ) {
    list.push({ scriptId: skillForm.refId, name: skillForm.refName || String(skillForm.refId) })
  }
  return list
})

function scheduleStatusType(status) {
  const map = { 1: 'info', 2: 'primary', 3: 'warning', 4: 'success', 5: 'danger' }
  return map[status] || 'info'
}

function proficiencyPercent(skill) {
  const prof = Math.min(Math.max(Number(skill.proficiency || 0), 0), 4)
  return prof * 25
}

function coveredByWholeBook(skill) {
  if (Number(skill.skillType) !== 3) return false
  return (staff.value.skills || []).some(
    (s) => Number(s.skillType) === 2 && String(s.refId) === String(skill.refId)
  )
}

function deleteSkillConfirmTitle(skill) {
  if (Number(skill.skillType) === 2) {
    const remaining = (staff.value.skills || []).filter(
      (s) => Number(s.skillType) === 3 && String(s.refId) === String(skill.refId)
    )
    if (remaining.length) {
      const names = remaining.map((s) => s.refName).filter(Boolean).join('、')
      return `移除后仍保留单独登记的角色：${names}，确定移除整本技能？`
    }
    return `确定移除《${skill.refName || skill.refId}》· 全部角色技能？`
  }
  if (Number(skill.skillType) === 3 && coveredByWholeBook(skill)) {
    return '该角色仍可通过整本技能入选，确定删除此单独角色技能？'
  }
  return '确定删除该技能？'
}

async function fetchDetail() {
  loading.value = true
  try {
    staff.value = await getDmStaffDetail(route.params.id)
  } catch {
    // handled by interceptor
  } finally {
    loading.value = false
  }
}

async function fetchScheduleHistory() {
  try {
    const res = await getSchedules({ dmId: route.params.id, page: 1, size: 200 })
    scheduleHistory.value = res.records || []
  } catch {
    scheduleHistory.value = []
  }
}

function enterEdit() {
  Object.assign(form, {
    name: staff.value.name || '',
    phone: staff.value.phone || '',
    employmentType: staff.value.employmentType,
    status: staff.value.status,
    dailyBasePay: staff.value.dailyBasePay != null ? Number(staff.value.dailyBasePay) : null,
    rowVersion: staff.value.rowVersion,
  })
  isEditing.value = true
}

function cancelEdit() {
  isEditing.value = false
  Object.keys(form).forEach((k) => delete form[k])
  formRef.value?.clearValidate?.()
}

async function performSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return false
  saving.value = true
  try {
    // 字段白名单：完全省略 skills / scriptSkills
    const payload = {
      name: form.name.trim(),
      phone: form.phone,
      employmentType: form.employmentType,
      dailyBasePay: form.dailyBasePay != null ? toYuanString(form.dailyBasePay) : null,
      rowVersion: form.rowVersion,
    }
    await updateDmStaff(route.params.id, payload)
    ElMessage.success('保存成功')
    isEditing.value = false
    Object.keys(form).forEach((k) => delete form[k])
    await fetchDetail()
    return true
  } catch {
    return false
  } finally {
    saving.value = false
  }
}

async function handleSave() {
  await performSave()
}

async function handleBeforeLeave(activeName, oldActiveName) {
  if (oldActiveName !== 'info' || activeName === 'info' || !isEditing.value) {
    return true
  }
  try {
    await ElMessageBox.confirm('基本信息尚未保存，是否保存后切换？', '未保存提醒', {
      distinguishCancelAndClose: true,
      confirmButtonText: '保存',
      cancelButtonText: '放弃',
      type: 'warning',
    })
  } catch (action) {
    if (action === 'cancel') {
      cancelEdit()
      return true
    }
    return false
  }
  return await performSave()
}

function onTabChange(name) {
  const current = route.query.tab === 'skills' ? 'skills' : 'info'
  if (name !== current) {
    const query = { ...route.query }
    if (name === 'skills') {
      query.tab = 'skills'
    } else {
      delete query.tab
    }
    router.replace({ path: route.path, query }).catch(() => {})
  }
}

// ========== 技能弹窗 ==========

async function fetchScriptsPage({ keyword = '', page = 1, append = false } = {}) {
  if (append) {
    if (scriptLoading.value || !scriptHasMore.value) return
  } else {
    scriptKeyword.value = keyword || ''
    scriptPage.value = 1
  }
  const token = append ? scriptReqToken : ++scriptReqToken
  scriptLoading.value = true
  try {
    const res = await getScripts({
      page,
      size: SCRIPT_PAGE_SIZE,
      status: 1,
      keyword: keyword || undefined,
    })
    if (token !== scriptReqToken) return
    const records = res.records || []
    if (append) {
      if (keyword !== scriptKeyword.value) return
      const seen = new Set(scriptOptions.value.map((s) => String(s.scriptId)))
      scriptOptions.value = [...scriptOptions.value, ...records.filter((s) => !seen.has(String(s.scriptId)))]
    } else {
      scriptOptions.value = records
    }
    scriptPage.value = page
    scriptHasMore.value = scriptOptions.value.length < Number(res.total || 0)
  } catch {
    if (token === scriptReqToken && !append) {
      scriptOptions.value = []
      scriptHasMore.value = false
    }
  } finally {
    if (token === scriptReqToken) scriptLoading.value = false
  }
}

function searchScripts(keyword) {
  fetchScriptsPage({ keyword, page: 1, append: false })
}

function loadMoreScripts() {
  fetchScriptsPage({ keyword: scriptKeyword.value, page: scriptPage.value + 1, append: true })
}

function onType2ScriptChange(v) {
  if (v === LOAD_MORE_VALUE) {
    loadMoreScripts()
    return
  }
  skillForm.refId = v == null || v === '' ? null : v
  const opt = displayScriptOptions.value.find((s) => String(s.scriptId) === String(v))
  skillForm.refName = opt ? opt.name : ''
  skillFormRef.value?.clearValidate?.('refId')
}

function onSkillScriptTypeChange(refId) {
  skillForm.refName = SCRIPT_TYPES[refId] || ''
  skillFormRef.value?.clearValidate?.('refId')
}

function onSkillTypeChange() {
  skillForm.refId = null
  skillForm.characterId = null
  skillForm.refName = ''
  skillForm.proficiency = 0
  skillFormRef.value?.clearValidate?.()
  skillsEditorRef.value?.reset?.()
  if (skillForm.skillType === 2 && scriptOptions.value.length === 0 && !scriptLoading.value) {
    fetchScriptsPage({ keyword: '', page: 1, append: false })
  }
}

function isValidProficiency() {
  const p = Number(skillForm.proficiency)
  return Number.isInteger(p) && p >= 1 && p <= 4
}

async function handleAddSkill() {
  if (!skillForm.skillType) {
    ElMessage.warning('请选择技能类型')
    return
  }
  const valid = await skillFormRef.value.validate().catch(() => false)
  if (!valid) return

  if (skillForm.skillType === 3) {
    const check = skillsEditorRef.value?.validate()
    if (!check || !check.valid) {
      ElMessage.warning(check?.message || '请完善角色技能')
      return
    }
    const items = skillsEditorRef.value.buildItems()
    if (!items.length) {
      ElMessage.warning('请至少添加一个角色技能')
      return
    }
    skillSaving.value = true
    try {
      await addDmSkillBatch(route.params.id, {
        rowVersion: staff.value.rowVersion,
        items,
      })
      ElMessage.success('技能添加成功')
      showAddSkill.value = false
      await fetchDetail()
    } catch {
      // handled by interceptor；整批失败不部分写入
    } finally {
      skillSaving.value = false
    }
    return
  }

  if (!skillForm.refId) {
    ElMessage.warning(skillForm.skillType === 1 ? '请选择剧本类型' : '请选择关联剧本')
    return
  }
  if (!isValidProficiency()) {
    ElMessage.warning('请选择 1-4 星熟练度')
    return
  }

  skillSaving.value = true
  try {
    let body
    if (skillForm.skillType === 1) {
      body = {
        skillType: 1,
        refId: skillForm.refId,
        refName: SCRIPT_TYPES[skillForm.refId] || skillForm.refName || '',
        proficiency: Number(skillForm.proficiency),
      }
    } else {
      const opt = displayScriptOptions.value.find(
        (s) => String(s.scriptId) === String(skillForm.refId)
      )
      body = {
        skillType: 2,
        refId: skillForm.refId,
        refName: opt ? opt.name : skillForm.refName || '',
        proficiency: Number(skillForm.proficiency),
      }
    }
    await addDmSkill(route.params.id, body)
    ElMessage.success('技能添加成功')
    showAddSkill.value = false
    await fetchDetail()
  } catch {
    // handled by interceptor
  } finally {
    skillSaving.value = false
  }
}

async function handleRemoveSkill(skill) {
  try {
    await removeDmSkill(route.params.id, skill.skillId)
    ElMessage.success('技能已删除')
    await fetchDetail()
  } catch {
    // handled by interceptor
  }
}

function handleSkillDialogClose() {
  skillForm.skillType = null
  skillForm.refId = null
  skillForm.characterId = null
  skillForm.refName = ''
  skillForm.proficiency = 0
  skillFormRef.value?.clearValidate?.()
  skillsEditorRef.value?.reset?.()
}

function resetPageState() {
  cancelEdit()
  showAddSkill.value = false
  handleSkillDialogClose()
  staff.value = {}
  scheduleHistory.value = []
}

watch(
  () => route.params.id,
  (id, oldId) => {
    if (id && id !== oldId) {
      resetPageState()
      activeTab.value = route.query.tab === 'skills' ? 'skills' : 'info'
      fetchDetail()
      fetchScheduleHistory()
    }
  }
)

watch(
  () => route.query.tab,
  (tab) => {
    const next = tab === 'skills' ? 'skills' : 'info'
    if (next !== activeTab.value) {
      activeTab.value = next
    }
  }
)

onMounted(() => {
  fetchDetail()
  fetchScheduleHistory()
  fetchScriptsPage({ keyword: '', page: 1, append: false })
})

onBeforeRouteLeave(async () => {
  if (!isEditing.value) return true
  try {
    await ElMessageBox.confirm('基本信息尚未保存，是否保存后离开？', '未保存提醒', {
      distinguishCancelAndClose: true,
      confirmButtonText: '保存',
      cancelButtonText: '放弃',
      type: 'warning',
    })
  } catch (action) {
    if (action === 'cancel') {
      cancelEdit()
      return true
    }
    return false
  }
  return await performSave()
})
</script>

<style scoped>
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.toolbar {
  margin-bottom: 12px;
}
.empty-hint {
  color: #909399;
  text-align: center;
  padding: 40px 0;
}
.sub-text {
  color: #909399;
  font-size: 12px;
  margin-left: 4px;
}
.cover-tag {
  margin-left: 8px;
}
.hint {
  color: #909399;
  font-size: 12px;
  margin-top: 4px;
}
</style>
