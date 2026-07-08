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
        style="max-width: 800px"
      >
        <el-divider content-position="left">基本信息</el-divider>
        <el-form-item label="剧本名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入剧本名称" />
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
                <el-option
                  v-for="i in 5"
                  :key="i"
                  :label="difficultyLabel(i)"
                  :value="i"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="时长(小时)" prop="durationHours">
              <el-input-number
                v-model="form.durationHours"
                :min="0"
                :precision="1"
                placeholder="请输入时长"
                style="width: 100%"
              />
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
              <el-input-number
                v-model="form.playerMin"
                :min="0"
                placeholder="最少玩家数"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最多玩家" prop="playerMax">
              <el-input-number
                v-model="form.playerMax"
                :min="0"
                placeholder="最多玩家数"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="8">
            <el-form-item label="主角人数" prop="leadCount">
              <el-input-number
                v-model="form.leadCount"
                :min="0"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="配角人数" prop="supportCount">
              <el-input-number
                v-model="form.supportCount"
                :min="0"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="客串人数" prop="cameoCount">
              <el-input-number
                v-model="form.cameoCount"
                :min="0"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">角色设定</el-divider>
        <el-form-item>
          <el-button type="primary" plain size="small" @click="generateCharacters">
            按人数生成角色列表
          </el-button>
          <el-button plain size="small" @click="addCharacter">
            + 手动添加角色
          </el-button>
          <span class="gen-tip">填写主角/配角/客串人数后点击生成，可直接编辑角色名</span>
        </el-form-item>
        <div
          v-for="(char, index) in form.characters"
          :key="index"
          class="character-row"
        >
          <el-row :gutter="12">
            <el-col :span="10">
              <el-form-item
                :prop="`characters.${index}.name`"
                :rules="[{ required: true, message: '请输入角色名', trigger: 'blur' }]"
                label="角色名"
              >
                <el-input v-model="char.name" :placeholder="char._placeholder || '角色名称'" />
              </el-form-item>
            </el-col>
            <el-col :span="9">
              <el-form-item label="类型">
                <el-select v-model="char.roleType" placeholder="角色类型" style="width: 100%">
                  <el-option
                    v-for="(label, value) in CHARACTER_ROLE_TYPES"
                    :key="value"
                    :label="label"
                    :value="Number(value)"
                  />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="5">
              <el-button type="danger" :icon="Delete" circle @click="removeCharacter(index)" />
            </el-col>
          </el-row>
        </div>

        <el-divider content-position="left">费用信息(元)</el-divider>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="领队费" prop="leadPay">
              <el-input-number
                v-model="form.leadPay"
                :min="0"
                :precision="2"
                placeholder="领队费用(元)"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="辅助DM费" prop="supportPay">
              <el-input-number
                v-model="form.supportPay"
                :min="0"
                :precision="2"
                placeholder="辅助DM费(元)"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="客串DM费" prop="cameoPay">
              <el-input-number
                v-model="form.cameoPay"
                :min="0"
                :precision="2"
                placeholder="客串DM费(元)"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="购买成本" prop="purchaseCost">
              <el-input-number
                v-model="form.purchaseCost"
                :min="0"
                :precision="2"
                placeholder="购买成本(元)"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">附加信息</el-divider>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="发行方" prop="publisher">
              <el-input v-model="form.publisher" placeholder="请输入发行方" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="作者" prop="author">
              <el-input v-model="form.author" placeholder="请输入作者" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="独家剧本" prop="isExclusive">
          <el-switch v-model="form.isExclusive" />
        </el-form-item>
        <el-form-item label="剧本简介" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="4"
            placeholder="请输入剧本简介"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">
            保存
          </el-button>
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

const ROLE_TYPE_LABEL = { 1: '主角', 2: '配角', 3: '客串' }

const router = useRouter()
const formRef = ref(null)
const submitting = ref(false)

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
  leadPay: null,
  supportPay: null,
  cameoPay: null,
  purchaseCost: null,
  publisher: '',
  author: '',
  isExclusive: false,
  description: '',
  characters: [],
})

const rules = {
  name: [{ required: true, message: '请输入剧本名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择剧本类型', trigger: 'change' }],
  difficulty: [{ required: true, message: '请选择难度', trigger: 'change' }],
  durationHours: [{ required: true, message: '请输入时长', trigger: 'blur' }],
  playerMin: [{ required: true, message: '请输入最少玩家数', trigger: 'blur' }],
  playerMax: [{ required: true, message: '请输入最多玩家数', trigger: 'blur' }],
  leadPay: [{ required: true, message: '请输入领队费', trigger: 'blur' }],
}

function difficultyLabel(level) {
  return '⭐'.repeat(level)
}

function addCharacter() {
  form.characters.push({ characterId: null, name: '', roleType: 1, sortOrder: form.characters.length })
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
        '当前已存在角色列表，生成将覆盖现有角色，是否继续？',
        '覆盖确认',
        { type: 'warning', confirmButtonText: '覆盖生成', cancelButtonText: '取消' }
      )
    } catch {
      return
    }
  }
  const list = []
  let order = 0
  const pushRole = (count, roleType, placeholderPrefix) => {
    for (let i = 1; i <= count; i++) {
      list.push({
        characterId: null,
        name: '',
        roleType,
        sortOrder: order++,
        _placeholder: `${placeholderPrefix}${i}`,
      })
    }
  }
  pushRole(lead, 1, '主角')
  pushRole(support, 2, '配角')
  pushRole(cameo, 3, '客串')
  form.characters = list
  ElMessage.success(`已生成 ${total} 个角色，请填写角色名`)
}

function removeCharacter(index) {
  form.characters.splice(index, 1)
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    const data = { ...form }
    // 从角色列表推导人数
    if (data.characters && data.characters.length > 0) {
      data.leadCount = data.characters.filter((c) => c.roleType === 1).length
      data.supportCount = data.characters.filter((c) => c.roleType === 2).length
      data.cameoCount = data.characters.filter((c) => c.roleType === 3).length
      // 清理前端临时字段，避免提交给后端
      data.characters = data.characters.map(({ _placeholder, ...rest }) => rest)
    }
    await createScript(data)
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
.character-row {
  margin-bottom: 4px;
}
.gen-tip {
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}
</style>
