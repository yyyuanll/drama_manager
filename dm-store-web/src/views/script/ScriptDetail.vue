<template>
  <div class="script-detail" v-loading="loading">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>{{ isEditing ? '编辑剧本' : '剧本详情' }}</span>
          <div v-if="!isEditing">
            <el-button @click="goNightConfig">剧本修仙配置</el-button>
            <el-button type="primary" @click="enterEdit">编辑</el-button>
          </div>
          <div v-else>
            <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
            <el-button @click="cancelEdit">取消</el-button>
          </div>
        </div>
      </template>

      <template v-if="!isEditing">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="剧本名称">{{ script.name }}</el-descriptions-item>
          <el-descriptions-item label="类型">
            <el-tag size="small">{{ SCRIPT_TYPES[script.type] }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="难度">{{ '⭐'.repeat(script.difficulty || 0) }}</el-descriptions-item>
          <el-descriptions-item label="时长">{{ script.durationHours }}小时</el-descriptions-item>
          <el-descriptions-item label="最少玩家">{{ script.playerMin }}人</el-descriptions-item>
          <el-descriptions-item label="最多玩家">{{ script.playerMax }}人</el-descriptions-item>
          <el-descriptions-item label="主角/配角/客串">
            {{ script.leadCount }} / {{ script.supportCount }} / {{ script.cameoCount }}
          </el-descriptions-item>
          <el-descriptions-item label="角色数 / 修仙角色">
            {{ script.characterCount ?? 0 }} / {{ script.nightEligibleCount ?? 0 }}
          </el-descriptions-item>
          <el-descriptions-item label="购买成本">{{ formatYuan(script.purchaseCost) }}</el-descriptions-item>
          <el-descriptions-item label="版本号">v{{ script.rowVersion }}</el-descriptions-item>
          <el-descriptions-item label="发行方">{{ script.publisher || '-' }}</el-descriptions-item>
          <el-descriptions-item label="作者">{{ script.author || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="script.status === 1 ? 'success' : 'danger'">
              {{ SCRIPT_STATUS[script.status] }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="可排班状态">
            <el-tag :type="script.schedulable ? 'success' : 'warning'" size="small">
              {{ script.schedulable ? '可排班' : (script.unschedulableReason || '不可排班') }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="独家剧本">
            <el-tag :type="script.isExclusive ? 'warning' : 'info'" size="small">
              {{ script.isExclusive ? '是' : '否' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="创建时间">
            {{ dayjs(script.createdAt).format('YYYY-MM-DD HH:mm:ss') }}
          </el-descriptions-item>
          <el-descriptions-item label="更新时间">
            {{ dayjs(script.updatedAt).format('YYYY-MM-DD HH:mm:ss') }}
          </el-descriptions-item>
        </el-descriptions>

        <div style="margin-top: 16px">
          <h4 style="margin-bottom: 12px">角色设定（每场工资与修仙资格）</h4>
          <el-table v-if="(script.characters || []).length > 0" :data="script.characters" border size="small" style="max-width: 760px">
            <el-table-column prop="name" label="角色名" min-width="140" />
            <el-table-column label="类型" width="100">
              <template #default="{ row }">
                <el-tag :type="row.roleType === 1 ? 'danger' : row.roleType === 2 ? 'warning' : 'info'" size="small">
                  {{ CHARACTER_ROLE_TYPES[row.roleType] || row.roleTypeName }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="每场工资" width="130" align="right">
              <template #default="{ row }">{{ formatYuan(row.rolePay) }}</template>
            </el-table-column>
            <el-table-column label="参与修仙平分" width="120" align="center">
              <template #default="{ row }">
                <el-tag :type="row.nightEligible ? 'success' : 'info'" size="small">
                  {{ row.nightEligible ? '是' : '否' }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-else description="未配置角色（补齐前不可新排）" :image-size="60" />
        </div>

        <div style="margin-top: 16px" v-if="script.nightConfig && script.nightConfig.tiers && script.nightConfig.tiers.length">
          <h4 style="margin-bottom: 12px">修仙规则（每档为全场补贴金额）</h4>
          <el-descriptions :column="1" border>
            <el-descriptions-item v-for="t in script.nightConfig.tiers" :key="t.tierNo" :label="`第${t.tierNo}档`">
              {{ t.dayOffset === 1 ? '开场次日' : '开场当日' }} {{ (t.startTime || '').slice(0, 5) }} 起，全场
              <strong style="margin-left: 8px">{{ formatYuan(t.amount) }}</strong>
            </el-descriptions-item>
          </el-descriptions>
        </div>
        <div style="margin-top: 16px" v-else>
          <el-alert title="尚未配置修仙规则（不可新排班）" type="warning" :closable="false" show-icon />
        </div>

        <el-descriptions v-if="script.description" :column="1" border style="margin-top: 16px">
          <el-descriptions-item label="剧本简介">{{ script.description }}</el-descriptions-item>
        </el-descriptions>
        <div v-if="script.coverUrl" style="margin-top: 16px">
          <el-image :src="script.coverUrl" style="width: 200px" fit="cover" preview-teleported />
        </div>
      </template>

      <template v-else>
        <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" style="max-width: 900px">
          <el-divider content-position="left">基本信息</el-divider>
          <el-form-item label="剧本名称" prop="name">
            <el-input v-model="form.name" maxlength="50" show-word-limit />
          </el-form-item>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="类型" prop="type">
                <el-select v-model="form.type" style="width: 100%">
                  <el-option
                    v-for="(label, value) in SCRIPT_TYPES"
                    :key="value"
                    :label="label"
                    :value="Number(value)"
                  />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="难度" prop="difficulty">
                <el-select v-model="form.difficulty" style="width: 100%">
                  <el-option v-for="i in 5" :key="i" :label="difficultyLabel(i)" :value="i" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="时长(小时)" prop="durationHours">
                <el-input-number v-model="form.durationHours" :min="0" :precision="1" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="封面图URL">
                <el-input v-model="form.coverUrl" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">游戏参数</el-divider>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="最少玩家" prop="playerMin">
                <el-input-number v-model="form.playerMin" :min="1" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="最多玩家" prop="playerMax">
                <el-input-number v-model="form.playerMax" :min="1" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">角色设定（每场工资与修仙资格）</el-divider>
          <el-form-item>
            <el-button type="primary" plain size="small" @click="addCharacter">+ 添加角色</el-button>
            <span class="gen-tip">移除已被未结束场次引用的角色会被拒绝</span>
          </el-form-item>
          <el-empty v-if="form.characters.length === 0" description="至少保留一个角色" :image-size="60" />
          <div v-if="form.characters.length > 0" class="character-table">
            <div class="character-head">
              <span>角色名</span>
              <span>类型</span>
              <span>每场工资（元）</span>
              <span>参与修仙平分</span>
              <span></span>
            </div>
            <div v-for="(char, index) in form.characters" :key="char.characterId || 'new-' + index" class="character-row">
              <el-form-item label-width="0" :prop="`characters.${index}.name`"
                :rules="[{ required: true, message: '请输入角色名', trigger: 'blur' }]">
                <el-input v-model="char.name" maxlength="100" />
              </el-form-item>
              <el-form-item label-width="0">
                <el-select v-model="char.roleType" style="width: 100%">
                  <el-option
                    v-for="(label, value) in CHARACTER_ROLE_TYPES"
                    :key="value"
                    :label="label"
                    :value="Number(value)"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label-width="0">
                <el-input-number
                  v-model="char.rolePay"
                  :min="0"
                  :precision="2"
                  :step="10"
                  :controls="false"
                  placeholder="必填，0 元合法"
                  style="width: 100%"
                />
              </el-form-item>
              <el-form-item label-width="0" class="switch-cell">
                <el-switch v-model="char.nightEligible" />
              </el-form-item>
              <div class="row-actions">
                <el-button type="danger" :icon="Delete" circle @click="form.characters.splice(index, 1)" />
              </div>
            </div>
          </div>

          <el-divider content-position="left">修仙规则（每档为全场补贴金额，不是每人金额）</el-divider>
          <el-form-item label="修仙补贴">
            <NightTierEditor ref="nightTierRef" v-model="form.nightTiers" />
          </el-form-item>

          <el-divider content-position="left">费用信息(元)</el-divider>
          <el-form-item label="购买成本">
            <el-input-number v-model="form.purchaseCost" :min="0" :precision="2" style="width: 240px" />
          </el-form-item>

          <el-divider content-position="left">附加信息</el-divider>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="发行方"><el-input v-model="form.publisher" /></el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="作者"><el-input v-model="form.author" /></el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="独家剧本"><el-switch v-model="form.isExclusive" /></el-form-item>
          <el-form-item label="剧本简介">
            <el-input v-model="form.description" type="textarea" :rows="4" />
          </el-form-item>
        </el-form>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Delete } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { getScriptDetail, updateScript } from '@/api/script'
import { SCRIPT_TYPES, SCRIPT_STATUS, CHARACTER_ROLE_TYPES } from '@/utils/constants'
import { formatYuan, toYuanString } from '@/utils/money'
import NightTierEditor from '@/components/NightTierEditor.vue'

const route = useRoute()
const router = useRouter()
const formRef = ref(null)
const nightTierRef = ref(null)

const loading = ref(false)
const saving = ref(false)
const isEditing = ref(false)
const script = ref({})
const form = reactive({ characters: [], nightTiers: [] })

const rules = {
  name: [{ required: true, message: '请输入剧本名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择剧本类型', trigger: 'change' }],
  difficulty: [{ required: true, message: '请选择难度', trigger: 'change' }],
  durationHours: [{ required: true, message: '请输入时长', trigger: 'blur' }],
  playerMin: [{ required: true, message: '请输入最少玩家数', trigger: 'blur' }],
  playerMax: [{ required: true, message: '请输入最多玩家数', trigger: 'blur' }],
}

function difficultyLabel(level) {
  return '⭐'.repeat(level)
}

async function fetchDetail() {
  loading.value = true
  try {
    script.value = await getScriptDetail(route.params.id)
  } catch {
    // handled by interceptor
  } finally {
    loading.value = false
  }
}

function enterEdit() {
  const s = script.value
  const nc = s.nightConfig || {}
  Object.keys(form).forEach((k) => delete form[k])
  Object.assign(form, {
    name: s.name,
    type: s.type,
    difficulty: s.difficulty,
    durationHours: s.durationHours,
    coverUrl: s.coverUrl || '',
    playerMin: s.playerMin,
    playerMax: s.playerMax,
    purchaseCost: s.purchaseCost != null ? Number(s.purchaseCost) : null,
    publisher: s.publisher || '',
    author: s.author || '',
    isExclusive: !!s.isExclusive,
    description: s.description || '',
    characters: (s.characters || []).map((c) => ({
      characterId: c.characterId,
      name: c.name,
      roleType: c.roleType,
      sortOrder: c.sortOrder,
      rolePay: c.rolePay != null ? Number(c.rolePay) : null,
      nightEligible: !!c.nightEligible,
    })),
    nightTiers: (nc.tiers || []).map((t) => ({
      tierNo: t.tierNo,
      dayOffset: t.dayOffset,
      startTime: t.startTime,
      amount: t.amount != null ? Number(t.amount) : null,
    })),
  })
  if (form.nightTiers.length === 0) {
    form.nightTiers = [{ tierNo: 1, dayOffset: 0, startTime: '', amount: null }]
  }
  isEditing.value = true
}

function cancelEdit() {
  isEditing.value = false
  Object.keys(form).forEach((k) => delete form[k])
}

function addCharacter() {
  form.characters.push({
    characterId: null,
    name: '',
    roleType: 1,
    rolePay: null,
    nightEligible: false,
  })
}

function validateBusiness() {
  if (!form.characters || form.characters.length === 0) {
    ElMessage.warning('至少保留一个角色')
    return false
  }
  for (const c of form.characters) {
    if (!c.name || !c.name.trim()) {
      ElMessage.warning('角色名不能为空')
      return false
    }
    if (c.rolePay === null || c.rolePay === undefined || Number(c.rolePay) < 0) {
      ElMessage.warning(`角色「${c.name}」必须填写每场工资（0 元合法）`)
      return false
    }
  }
  if (Number(form.playerMin) > Number(form.playerMax)) {
    ElMessage.warning('最少玩家人数不能大于最多玩家人数')
    return false
  }
  const nightCheck = nightTierRef.value?.validate()
  if (nightCheck && !nightCheck.valid) {
    ElMessage.warning(nightCheck.message)
    return false
  }
  return true
}

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!validateBusiness()) return
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      type: form.type,
      difficulty: form.difficulty,
      durationHours: form.durationHours,
      playerMin: form.playerMin,
      playerMax: form.playerMax,
      purchaseCost: form.purchaseCost != null ? toYuanString(form.purchaseCost) : null,
      isExclusive: !!form.isExclusive,
      coverUrl: form.coverUrl,
      publisher: form.publisher,
      author: form.author,
      description: form.description,
      rowVersion: script.value.rowVersion,
      characters: form.characters.map((c, idx) => {
        const item = {
          name: c.name.trim(),
          roleType: c.roleType,
          sortOrder: idx,
          rolePay: toYuanString(c.rolePay),
          nightEligible: !!c.nightEligible,
        }
        if (c.characterId) item.characterId = c.characterId
        return item
      }),
      nightConfig: {
        tiers: form.nightTiers.map((t) => ({
          tierNo: t.tierNo,
          dayOffset: t.dayOffset,
          startTime: t.startTime,
          amount: toYuanString(t.amount),
        })),
      },
    }
    await updateScript(route.params.id, payload)
    ElMessage.success('保存成功')
    isEditing.value = false
    await fetchDetail()
  } catch {
    // 版本冲突等错误已由拦截器提示；保留当前输入便于核对
  } finally {
    saving.value = false
  }
}

function goNightConfig() {
  router.push({ path: '/night-shift-config', query: { scriptId: route.params.id } })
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
}
.card-header > div {
  display: flex;
  gap: 8px;
}
.el-divider {
  margin: 8px 0 20px;
}
.character-table {
  margin-left: 110px;
  margin-bottom: 16px;
}
.character-head,
.character-row {
  display: grid;
  grid-template-columns: minmax(160px, 2fr) 110px 170px 130px 44px;
  gap: 12px;
  align-items: start;
}
.character-head {
  padding: 8px 0;
  background: #f5f7fa;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  color: #606266;
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
}
.character-row {
  padding: 0 0 18px;
  margin-bottom: 6px;
  border-bottom: 1px dashed #ebeef5;
}
.character-row :deep(.el-form-item) {
  margin-bottom: 0;
}
.switch-cell {
  display: flex;
  align-items: center;
  height: 32px;
}
.switch-cell :deep(.el-form-item__content) {
  height: 32px;
  align-items: center;
}
.row-actions {
  display: flex;
  align-items: center;
  height: 32px;
}
.gen-tip {
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}
.night-row {
  margin-bottom: 2px;
}
.remark {
  margin-top: 8px;
  color: #606266;
  font-size: 13px;
}
</style>
