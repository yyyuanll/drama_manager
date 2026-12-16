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

      <el-tabs v-model="activeTab">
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
              <el-form-item label="会演的剧本和角色">
                <DmScriptSkillsEditor ref="skillsEditorRef" v-model="form.scriptSkills" />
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
            <el-table-column label="关联内容" min-width="200">
              <template #default="{ row: skill }">
                <template v-if="skill.skillType === 3 && skill.characterId">
                  角色: {{ skill.refName }} (剧本: {{ skill.scriptName || skill.refId }})
                </template>
                <template v-else>
                  {{ skill.refName || skill.refId || '-' }}
                </template>
              </template>
            </el-table-column>
            <el-table-column label="熟练度" width="180">
              <template #default="{ row: skill }">
                <el-progress
                  :percentage="(skill.proficiency || 0) * 20"
                  :stroke-width="16"
                  :text-inside="true"
                >
                  <span>{{ '⭐'.repeat(skill.proficiency || 0) }}</span>
                </el-progress>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ row: skill }">
                <el-popconfirm title="确定删除该技能？" @confirm="handleRemoveSkill(skill)">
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

    <!-- Add Skill Dialog -->
    <el-dialog
      v-model="showAddSkill"
      title="添加技能"
      width="500px"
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

        <!-- skillType=1: 剧本类型，选择类型 -->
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
        </template>

        <!-- skillType=2: 具体剧本，选择剧本 -->
        <template v-if="skillForm.skillType === 2">
          <el-form-item label="关联剧本" prop="refId">
            <el-select
              v-model="skillForm.refId"
              placeholder="请选择剧本"
              filterable
              style="width: 100%"
              @change="onSkillScriptChange"
            >
              <el-option
                v-for="s in scriptOptions"
                :key="s.scriptId"
                :label="s.name"
                :value="s.scriptId"
              />
            </el-select>
          </el-form-item>
        </template>

        <!-- skillType=3: 具体角色，先选剧本再选角色 -->
        <template v-if="skillForm.skillType === 3">
          <el-form-item label="关联剧本" prop="refId">
            <el-select
              v-model="skillForm.refId"
              placeholder="请选择剧本"
              filterable
              style="width: 100%"
              @change="onSkillScriptChange"
            >
              <el-option
                v-for="s in scriptOptions"
                :key="s.scriptId"
                :label="s.name"
                :value="s.scriptId"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="关联角色" prop="characterId">
            <el-select
              v-model="skillForm.characterId"
              placeholder="请选择角色"
              filterable
              style="width: 100%"
              :disabled="!skillForm.refId"
            >
              <el-option
                v-for="c in skillCharacterOptions"
                :key="c.characterId"
                :label="`${c.name} (${CHARACTER_ROLE_TYPES[c.roleType]})`"
                :value="c.characterId"
              />
            </el-select>
          </el-form-item>
        </template>

        <el-form-item label="熟练度" prop="proficiency">
          <el-rate v-model="skillForm.proficiency" :max="4" show-text />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAddSkill = false">取消</el-button>
        <el-button type="primary" :loading="skillSaving" @click="handleAddSkill">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { getDmStaffDetail, updateDmStaff, addDmSkill, removeDmSkill } from '@/api/schedule'
import { getSchedules } from '@/api/schedule'
import { getScripts, getScriptDetail } from '@/api/script'
import { DM_STATUS, EMPLOYMENT_TYPES, SCHEDULE_STATUS, DM_SKILL_TYPES, CHARACTER_ROLE_TYPES, SCRIPT_TYPES } from '@/utils/constants'
import { formatYuan, toYuanString } from '@/utils/money'
import DmScriptSkillsEditor from '@/components/DmScriptSkillsEditor.vue'

const route = useRoute()
const formRef = ref(null)
const skillsEditorRef = ref(null)

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('info')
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
const scriptOptions = ref([])
const skillCharacterOptions = ref([])

const skillForm = reactive({
  skillType: null,
  refId: null,
  characterId: null,
  refName: '',
  proficiency: 0,
})

const skillRules = {
  skillType: [{ required: true, message: '请选择技能类型', trigger: 'change' }],
  proficiency: [{ required: true, message: '请选择熟练度', trigger: 'change' }],
}

function scheduleStatusType(status) {
  const map = { 1: 'info', 2: 'primary', 3: 'warning', 4: 'success', 5: 'danger' }
  return map[status] || 'info'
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

async function loadScripts() {
  try {
    const res = await getScripts({ page: 1, size: 999, status: 1 })
    scriptOptions.value = res.records || []
  } catch {
    scriptOptions.value = []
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
    scriptSkills: (staff.value.scriptSkills || []).map((g) => ({
      scriptId: g.scriptId,
      characterIds: g.characterIds || [],
    })),
  })
  isEditing.value = true
}

function cancelEdit() {
  isEditing.value = false
  Object.keys(form).forEach((k) => delete form[k])
}

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  const skillsCheck = skillsEditorRef.value?.validate()
  if (skillsCheck && !skillsCheck.valid) {
    ElMessage.warning(skillsCheck.message)
    return
  }
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      phone: form.phone,
      employmentType: form.employmentType,
      dailyBasePay: form.dailyBasePay != null ? toYuanString(form.dailyBasePay) : null,
      rowVersion: form.rowVersion,
      scriptSkills: form.scriptSkills.map((g) => ({
        scriptId: g.scriptId,
        characterIds: g.characterIds,
      })),
    }
    await updateDmStaff(route.params.id, payload)
    ElMessage.success('保存成功')
    isEditing.value = false
    fetchDetail()
  } catch {
    // handled by interceptor
  } finally {
    saving.value = false
  }
}

function onSkillTypeChange() {
  skillForm.refId = null
  skillForm.characterId = null
  skillForm.refName = ''
  skillCharacterOptions.value = []
}

function onSkillScriptTypeChange(refId) {
  const label = SCRIPT_TYPES[refId] || ''
  skillForm.refName = label
}

async function onSkillScriptChange(scriptId) {
  skillForm.characterId = null
  skillCharacterOptions.value = []
  if (!scriptId) return

  // 更新 refName
  const script = scriptOptions.value.find((s) => s.scriptId === scriptId)
  if (script) {
    skillForm.refName = script.name
  }

  // 加载角色列表（skillType=3 需要）
  if (skillForm.skillType === 3) {
    try {
      const detail = await getScriptDetail(scriptId)
      skillCharacterOptions.value = detail.characters || []
    } catch {
      skillCharacterOptions.value = []
    }
  }
}

async function handleAddSkill() {
  const valid = await skillFormRef.value.validate().catch(() => false)
  if (!valid) return

  // 额外校验
  if (skillForm.skillType === 2 && !skillForm.refId) {
    ElMessage.warning('请选择关联剧本')
    return
  }
  if (skillForm.skillType === 3) {
    if (!skillForm.refId) {
      ElMessage.warning('请选择关联剧本')
      return
    }
    if (!skillForm.characterId) {
      ElMessage.warning('请选择关联角色')
      return
    }
  }

  skillSaving.value = true
  try {
    const body = {
      skillType: skillForm.skillType,
      proficiency: skillForm.proficiency,
    }
    if (skillForm.skillType === 1) {
      body.refId = skillForm.refId
      body.refName = SCRIPT_TYPES[skillForm.refId] || ''
    } else if (skillForm.skillType === 2) {
      body.refId = skillForm.refId
      body.refName = skillForm.refName
    } else if (skillForm.skillType === 3) {
      body.refId = skillForm.refId
      body.characterId = skillForm.characterId
      // 找到角色名称
      const char = skillCharacterOptions.value.find((c) => c.characterId === skillForm.characterId)
      body.refName = char ? char.name : ''
    }
    await addDmSkill(route.params.id, body)
    ElMessage.success('技能添加成功')
    showAddSkill.value = false
    fetchDetail()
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
    fetchDetail()
  } catch {
    // handled by interceptor
  }
}

function handleSkillDialogClose() {
  skillFormRef.value?.resetFields()
  skillCharacterOptions.value = []
}

onMounted(() => {
  fetchDetail()
  fetchScheduleHistory()
  loadScripts()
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
</style>
