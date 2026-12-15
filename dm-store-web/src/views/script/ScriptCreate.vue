<template>
  <div class="script-create">
    <el-card>
      <template #header>
        <span>添加剧本</span>
      </template>
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="110px"
        style="max-width: 900px"
      >
        <el-divider content-position="left">基本信息</el-divider>
        <el-form-item label="剧本名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入剧本名称" maxlength="50" show-word-limit />
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="类型" prop="type">
              <el-select v-model="form.type" placeholder="请选择类型" style="width: 100%">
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
              <el-select v-model="form.difficulty" placeholder="请选择难度" style="width: 100%">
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
            <el-form-item label="封面图URL" prop="coverUrl">
              <el-input v-model="form.coverUrl" placeholder="请输入封面图地址" />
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
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="主角人数">
              <el-input-number v-model="form.leadCount" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="配角人数">
              <el-input-number v-model="form.supportCount" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="客串人数">
              <el-input-number v-model="form.cameoCount" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">角色设定（每个角色独立设置每场工资与修仙资格）</el-divider>
        <el-form-item>
          <el-button type="primary" plain size="small" @click="generateCharacters">
            按人数生成角色列表
          </el-button>
          <el-button plain size="small" @click="addCharacter">+ 手动添加角色</el-button>
          <span class="gen-tip">重新生成将覆盖当前角色编辑内容</span>
        </el-form-item>
        <el-empty v-if="form.characters.length === 0" description="请先添加至少一个角色" :image-size="60" />
        <div v-if="form.characters.length > 0" class="character-table">
          <div class="character-head">
            <span>角色名</span>
            <span>类型</span>
            <span>每场工资（元）</span>
            <span>参与修仙平分</span>
            <span></span>
          </div>
          <div v-for="(char, index) in form.characters" :key="index" class="character-row">
            <el-form-item
              :prop="`characters.${index}.name`"
              :rules="[{ required: true, message: '请输入角色名', trigger: 'blur' }]"
              label-width="0"
            >
              <el-input v-model="char.name" :placeholder="char._placeholder || '角色名称'" maxlength="100" />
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
              <el-button type="danger" :icon="Delete" circle @click="removeCharacter(index)" />
            </div>
          </div>
        </div>

        <el-divider content-position="left">修仙规则（每个剧本独立设置；金额为该档全场补贴总额，不是每人金额）</el-divider>
        <el-row :gutter="12" v-for="tier in 3" :key="tier" class="night-row">
          <el-col :span="7">
            <el-form-item :label="`第${tier}档开始`">
              <el-time-picker
                v-model="form.nightConfig[`tier${tier}Start`]"
                format="HH:mm:ss"
                value-format="HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="7">
            <el-form-item label="结束">
              <el-time-picker
                v-model="form.nightConfig[`tier${tier}End`]"
                format="HH:mm:ss"
                value-format="HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="全额(元)">
              <el-input-number
                v-model="form.nightConfig[`tier${tier}Amount`]"
                :min="0"
                :precision="2"
                :step="1"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="规则备注">
          <el-input v-model="form.nightConfig.remark" placeholder="可选" maxlength="255" />
        </el-form-item>

        <el-divider content-position="left">费用信息(元)</el-divider>
        <el-form-item label="购买成本" prop="purchaseCost">
          <el-input-number v-model="form.purchaseCost" :min="0" :precision="2" style="width: 240px" />
        </el-form-item>

        <el-divider content-position="left">附加信息</el-divider>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="发行方">
              <el-input v-model="form.publisher" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="作者">
              <el-input v-model="form.author" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="独家剧本">
          <el-switch v-model="form.isExclusive" />
        </el-form-item>
        <el-form-item label="剧本简介">
          <el-input v-model="form.description" type="textarea" :rows="4" />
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
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete } from '@element-plus/icons-vue'
import { createScript } from '@/api/script'
import { SCRIPT_TYPES, CHARACTER_ROLE_TYPES } from '@/utils/constants'
import { toYuanString } from '@/utils/money'

const router = useRouter()
const formRef = ref(null)
const submitting = ref(false)

function defaultNightConfig() {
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

const form = reactive({
  name: '',
  type: null,
  difficulty: null,
  durationHours: null,
  coverUrl: '',
  playerMin: null,
  playerMax: null,
  leadCount: 0,
  supportCount: 0,
  cameoCount: 0,
  purchaseCost: null,
  publisher: '',
  author: '',
  isExclusive: false,
  description: '',
  characters: [],
  nightConfig: defaultNightConfig(),
})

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

function newCharacter(roleType, index, placeholder) {
  return {
    characterId: null,
    name: '',
    roleType,
    sortOrder: index,
    rolePay: null,
    nightEligible: false,
    _placeholder: placeholder,
  }
}

function addCharacter() {
  form.characters.push(newCharacter(1, form.characters.length, ''))
}

async function generateCharacters() {
  const lead = form.leadCount || 0
  const support = form.supportCount || 0
  const cameo = form.cameoCount || 0
  const total = lead + support + cameo
  if (total === 0) {
    ElMessage.warning('请先填写主角/配角/客串人数')
    return
  }
  if (form.characters.length > 0) {
    try {
      await ElMessageBox.confirm(
        '当前已存在角色列表，重新生成将覆盖现有角色编辑内容（含已填写的工资与修仙勾选），是否继续？',
        '覆盖确认',
        { type: 'warning', confirmButtonText: '覆盖生成', cancelButtonText: '取消' }
      )
    } catch {
      return
    }
  }
  const list = []
  let order = 0
  const pushRole = (count, roleType, prefix) => {
    for (let i = 1; i <= count; i++) {
      list.push(newCharacter(roleType, order++, `${prefix}${i}`))
    }
  }
  pushRole(lead, 1, '主角')
  pushRole(support, 2, '配角')
  pushRole(cameo, 3, '客串')
  form.characters = list
  ElMessage.success(`已生成 ${total} 个角色，请填写角色名与每场工资`)
}

function removeCharacter(index) {
  form.characters.splice(index, 1)
}

function validateBusiness() {
  if (!form.characters || form.characters.length === 0) {
    ElMessage.warning('新建剧本必须至少配置一个角色')
    return false
  }
  for (let i = 0; i < form.characters.length; i++) {
    const c = form.characters[i]
    if (!c.name || !c.name.trim()) {
      ElMessage.warning(`第 ${i + 1} 个角色名不能为空`)
      return false
    }
    if (c.rolePay === null || c.rolePay === undefined || c.rolePay === '' || Number(c.rolePay) < 0) {
      ElMessage.warning(`角色「${c.name}」必须填写每场工资`)
      return false
    }
    if (c.nightEligible === null || c.nightEligible === undefined) {
      ElMessage.warning(`角色「${c.name}」缺少参与修仙平分标记`)
      return false
    }
  }
  if (Number(form.playerMin) > Number(form.playerMax)) {
    ElMessage.warning('最少玩家人数不能大于最多玩家人数')
    return false
  }
  const nc = form.nightConfig
  for (let t = 1; t <= 3; t++) {
    if (!nc[`tier${t}Start`] || !nc[`tier${t}End`]) {
      ElMessage.warning(`请填写第${t}档修仙时段`)
      return false
    }
    if (nc[`tier${t}Amount`] === null || nc[`tier${t}Amount`] === undefined) {
      ElMessage.warning(`请填写第${t}档修仙金额`)
      return false
    }
  }
  return true
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!validateBusiness()) return
  submitting.value = true
  try {
    const nc = form.nightConfig
    const payload = {
      name: form.name.trim(),
      type: form.type,
      difficulty: form.difficulty,
      durationHours: form.durationHours,
      playerMin: form.playerMin,
      playerMax: form.playerMax,
      purchaseCost: form.purchaseCost != null ? toYuanString(form.purchaseCost) : null,
      isExclusive: form.isExclusive,
      coverUrl: form.coverUrl,
      publisher: form.publisher,
      author: form.author,
      description: form.description,
      characters: form.characters.map((c, idx) => ({
        name: c.name.trim(),
        roleType: c.roleType,
        sortOrder: idx,
        rolePay: toYuanString(c.rolePay),
        nightEligible: !!c.nightEligible,
      })),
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
    }
    await createScript(payload)
    ElMessage.success('剧本创建成功')
    router.push('/scripts')
  } catch {
    // error handled by interceptor
  } finally {
    submitting.value = false
  }
}

function handleCancel() {
  router.push('/scripts')
}
</script>

<style scoped>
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
</style>
