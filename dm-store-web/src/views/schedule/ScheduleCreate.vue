<template>
  <div class="schedule-create">
    <el-card>
      <template #header>
        <span>{{ isEdit ? '编辑排班' : '创建排班' }}</span>
      </template>
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="110px"
        style="max-width: 800px"
      >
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
              :label="`${s.name} (${s.playerMin}-${s.playerMax}人)`"
              :value="s.scriptId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="排班日期" prop="scheduleDate">
          <el-date-picker
            v-model="form.scheduleDate"
            type="date"
            placeholder="选择日期"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-row :gutter="20">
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
            :min="1"
            :max="selectedScript?.playerMax || 99"
            style="width: 200px"
          />
          <span class="hint" v-if="selectedScript">
            剧本要求: {{ selectedScript.playerMin }}-{{ selectedScript.playerMax }}人
          </span>
        </el-form-item>

        <!-- 角色分配（当剧本有角色数据时显示） -->
        <template v-if="leadCharacters.length > 0">
          <el-divider content-position="left">角色分配 (主角必须分配)</el-divider>
          <el-form-item
            v-for="char in leadCharacters"
            :key="char.characterId"
            :label="char.name + ' (主角)'"
          >
            <el-select
              v-model="characterAssignments[char.characterId]"
              placeholder="选择DM"
              filterable
              style="width: 100%"
              @change="onCharacterDmChange"
            >
              <el-option
                v-for="dm in (availableDms[char.characterId] || [])"
                :key="dm.dmId"
                :label="dm.dmName + (dm.proficiency ? ' [' + '⭐'.repeat(dm.proficiency) + ']' : '') + (dm.hasConflict ? ' (冲突)' : '')"
                :value="dm.dmId"
                :disabled="dm.hasConflict"
              />
            </el-select>
          </el-form-item>

          <template v-if="supportCharacters.length > 0 || cameoCharacters.length > 0">
            <el-divider content-position="left">配角/客串分配 (可选)</el-divider>
            <el-form-item
              v-for="char in [...supportCharacters, ...cameoCharacters]"
              :key="char.characterId"
              :label="char.name + ' (' + CHARACTER_ROLE_TYPES[char.roleType] + ')'"
            >
              <el-select
                v-model="characterAssignments[char.characterId]"
                placeholder="可选（当天灵活安排）"
                filterable
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="dm in dmStaffOptions"
                  :key="dm.dmId"
                  :label="dm.name"
                  :value="dm.dmId"
                />
              </el-select>
            </el-form-item>
          </template>
        </template>

        <!-- 旧版DM下拉（当剧本没有角色数据时回退） -->
        <template v-else>
        <el-form-item label="领队DM" prop="leadDmId">
          <el-select v-model="form.leadDmId" placeholder="请选择领队DM" filterable style="width: 100%">
            <el-option
              v-for="dm in dmStaffOptions"
              :key="dm.dmId"
              :label="dm.name"
              :value="dm.dmId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="辅助DM" prop="supportDmIds">
          <el-select v-model="form.supportDmIds" placeholder="请选择辅助DM" multiple filterable style="width: 100%">
            <el-option
              v-for="dm in dmStaffOptions"
              :key="dm.dmId"
              :label="dm.name"
              :value="dm.dmId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="客串DM" prop="cameoDmIds">
          <el-select v-model="form.cameoDmIds" placeholder="请选择客串DM" multiple filterable style="width: 100%">
            <el-option
              v-for="dm in dmStaffOptions"
              :key="dm.dmId"
              :label="dm.name"
              :value="dm.dmId"
            />
          </el-select>
        </el-form-item>
        </template>

        <el-form-item label="房间名" prop="roomName">
          <el-input v-model="form.roomName" placeholder="请输入房间名" />
        </el-form-item>
        <el-form-item label="修仙场" prop="isNightShift">
          <el-switch v-model="form.isNightShift" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="备注信息" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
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
import { createSchedule, updateSchedule, getScheduleDetail, getDmStaffs, getAvailableDms } from '@/api/schedule'
import { getScripts, getScriptDetail } from '@/api/script'
import { CHARACTER_ROLE_TYPES } from '@/utils/constants'

const router = useRouter()
const route = useRoute()
const formRef = ref(null)
const submitting = ref(false)

const editId = route.query.id ? Number(route.query.id) : null
const isEdit = !!editId

const scriptOptions = ref([])
const dmStaffOptions = ref([])
const selectedScript = ref(null)
const scriptCharacters = ref([])
const availableDms = ref({})
const characterAssignments = reactive({})

const leadCharacters = computed(() =>
  scriptCharacters.value.filter((c) => c.roleType === 1)
)
const supportCharacters = computed(() =>
  scriptCharacters.value.filter((c) => c.roleType === 2)
)
const cameoCharacters = computed(() =>
  scriptCharacters.value.filter((c) => c.roleType === 3)
)

const form = reactive({
  scriptId: null,
  scheduleDate: '',
  startTime: '',
  endTime: '',
  playerCount: null,
  leadDmId: null,
  supportDmIds: [],
  cameoDmIds: [],
  roomName: '',
  isNightShift: 0,
  remark: '',
})

const rules = {
  scriptId: [{ required: true, message: '请选择剧本', trigger: 'change' }],
  scheduleDate: [{ required: true, message: '请选择日期', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
  playerCount: [{ required: true, message: '请输入玩家人数', trigger: 'blur' }],
  leadDmId: [{
    validator: (_rule, value, callback) => {
      if (scriptCharacters.value.length === 0 && !value) {
        callback(new Error('请选择领队DM'))
      } else {
        callback()
      }
    },
    trigger: 'change',
  }],
}

async function loadScripts() {
  try {
    const res = await getScripts({ page: 1, size: 999, status: 1 })
    scriptOptions.value = res.records || []
  } catch {
    // handled by interceptor
  }
}

async function loadDmStaff() {
  try {
    const res = await getDmStaffs({ page: 1, size: 999, status: 1 })
    dmStaffOptions.value = res.records || []
  } catch {
    // handled by interceptor
  }
}

async function handleScriptChange(scriptId) {
  selectedScript.value = scriptOptions.value.find((s) => s.scriptId === scriptId) || null
  form.playerCount = null
  scriptCharacters.value = []
  availableDms.value = {}
  Object.keys(characterAssignments).forEach((k) => delete characterAssignments[k])

  if (!scriptId) return

  try {
    const detail = await getScriptDetail(scriptId)
    scriptCharacters.value = detail.characters || []
  } catch {
    scriptCharacters.value = []
  }

  if (scriptCharacters.value.length > 0) {
    await refreshAvailableDms()
  }
}

function onCharacterDmChange() {
  // handled via v-model binding; this is for side effects if needed
}

async function refreshAvailableDms() {
  if (!form.scriptId || !form.scheduleDate || !form.startTime || !form.endTime) return
  if (leadCharacters.value.length === 0) return
  try {
    const res = await getAvailableDms({
      scriptId: form.scriptId,
      scheduleDate: form.scheduleDate,
      startTime: form.startTime,
      endTime: form.endTime,
    })
    const map = {}
    ;(res || []).forEach((char) => {
      map[char.characterId] = char.availableDms || []
    })
    availableDms.value = map
  } catch {
    availableDms.value = {}
  }
}

// 当日期或时间变化时刷新可用DM
watch(
  () => [form.scheduleDate, form.startTime, form.endTime],
  () => {
    if (scriptCharacters.value.length > 0) {
      refreshAvailableDms()
    }
  }
)

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  // 手动校验主角角色分配（characterAssignments 不在 form 中，el-form 无法自动校验）
  if (leadCharacters.value.length > 0) {
    for (const char of leadCharacters.value) {
      if (!characterAssignments[char.characterId]) {
        ElMessage.warning('请为 ' + char.name + ' 选择DM')
        return
      }
    }
  }

  submitting.value = true
  try {
    const data = { ...form }

    if (scriptCharacters.value.length > 0) {
      // 构建角色分配列表
      const assignments = []
      for (const charId of Object.keys(characterAssignments)) {
        const dmId = characterAssignments[charId]
        if (dmId != null) {
          assignments.push({ characterId: charId, dmId: dmId })
        }
      }
      data.characterAssignments = assignments

      // 推导遗留字段（向后兼容）
      const leadChar = leadCharacters.value[0]
      data.leadDmId = leadChar ? (characterAssignments[leadChar.characterId] || null) : null
      data.supportDmIds = supportCharacters.value
        .map((c) => characterAssignments[c.characterId])
        .filter(Boolean)
      data.cameoDmIds = cameoCharacters.value
        .map((c) => characterAssignments[c.characterId])
        .filter(Boolean)
    }

    if (isEdit) {
      await updateSchedule(editId, data)
    } else {
      await createSchedule(data)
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
  router.push('/schedules')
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
    form.startTime = detail.startTime
    form.endTime = detail.endTime
    form.playerCount = detail.playerCount
    form.leadDmId = detail.leadDmId
    form.roomName = detail.roomName || ''
    form.isNightShift = detail.isNightShift || 0
    form.remark = detail.remark || ''

    selectedScript.value = scriptOptions.value.find((s) => s.scriptId === detail.scriptId) || null
    try {
      const scriptDetail = await getScriptDetail(detail.scriptId)
      scriptCharacters.value = scriptDetail.characters || []
    } catch {
      scriptCharacters.value = []
    }

    // 回填角色分配
    Object.keys(characterAssignments).forEach((k) => delete characterAssignments[k])
    if (detail.characterAssignments && detail.characterAssignments.length > 0) {
      for (const a of detail.characterAssignments) {
        characterAssignments[a.characterId] = a.dmId
      }
    } else {
      // 旧版字段回填
      form.supportDmIds = []
      form.cameoDmIds = []
    }

    if (scriptCharacters.value.length > 0) {
      await refreshAvailableDms()
    }
  } catch {
    // handled by interceptor
  }
}
</script>

<style scoped>
.hint {
  margin-left: 12px;
  color: #909399;
  font-size: 13px;
}
</style>
