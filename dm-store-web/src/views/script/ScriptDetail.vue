<template>
  <div class="script-detail" v-loading="loading">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>{{ isEditing ? '编辑剧本' : '剧本详情' }}</span>
          <el-button v-if="!isEditing" type="primary" @click="enterEdit">编辑</el-button>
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
          <el-descriptions-item label="难度">
            {{ '⭐'.repeat(script.difficulty || 0) }}
          </el-descriptions-item>
          <el-descriptions-item label="时长">{{ script.durationHours }}小时</el-descriptions-item>
          <el-descriptions-item label="最少玩家">{{ script.playerMin }}人</el-descriptions-item>
          <el-descriptions-item label="最多玩家">{{ script.playerMax }}人</el-descriptions-item>
          <el-descriptions-item label="领队人数">{{ script.leadCount }}</el-descriptions-item>
          <el-descriptions-item label="辅助DM数">{{ script.supportCount }}</el-descriptions-item>
          <el-descriptions-item label="客串DM数">{{ script.cameoCount }}</el-descriptions-item>
          <el-descriptions-item label="领队费">{{ formatMoney(script.leadPay) }}</el-descriptions-item>
          <el-descriptions-item label="辅助DM费">{{ formatMoney(script.supportPay) }}</el-descriptions-item>
          <el-descriptions-item label="客串DM费">{{ formatMoney(script.cameoPay) }}</el-descriptions-item>
          <el-descriptions-item label="购买成本">{{ formatMoney(script.purchaseCost) }}</el-descriptions-item>
          <el-descriptions-item label="发行方">{{ script.publisher || '-' }}</el-descriptions-item>
          <el-descriptions-item label="作者">{{ script.author || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="script.status === 1 ? 'success' : 'danger'">
              {{ SCRIPT_STATUS[script.status] }}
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
        <div v-if="script.characters && script.characters.length > 0" style="margin-top: 16px">
          <h4 style="margin-bottom: 12px">角色设定</h4>
          <el-table :data="script.characters" border size="small" style="max-width: 600px">
            <el-table-column prop="name" label="角色名" width="150" />
            <el-table-column label="类型" width="120">
              <template #default="{ row }">
                <el-tag :type="row.roleType === 1 ? 'danger' : row.roleType === 2 ? 'warning' : 'info'" size="small">
                  {{ CHARACTER_ROLE_TYPES[row.roleType] || row.roleTypeName }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <el-descriptions v-if="script.description" :column="1" border style="margin-top: 16px">
          <el-descriptions-item label="剧本简介">
            {{ script.description }}
          </el-descriptions-item>
        </el-descriptions>
        <div v-if="script.coverUrl" style="margin-top: 16px">
          <el-image
            :src="script.coverUrl"
            style="width: 200px"
            fit="cover"
            preview-teleported
          />
        </div>
      </template>

      <template v-else>
        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-width="110px"
          style="max-width: 800px"
        >
          <el-divider content-position="left">基本信息</el-divider>
          <el-form-item label="剧本名称" prop="name">
            <el-input v-model="form.name" />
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
                <el-input-number v-model="form.durationHours" :min="0" :precision="1" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="封面图URL" prop="coverUrl">
                <el-input v-model="form.coverUrl" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">游戏参数</el-divider>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="最少玩家" prop="playerMin">
                <el-input-number v-model="form.playerMin" :min="0" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="最多玩家" prop="playerMax">
                <el-input-number v-model="form.playerMax" :min="0" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="20">
            <el-col :span="8">
              <el-form-item label="领队人数" prop="leadCount">
                <el-input-number v-model="form.leadCount" :min="0" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="辅助DM数" prop="supportCount">
                <el-input-number v-model="form.supportCount" :min="0" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="客串DM数" prop="cameoCount">
                <el-input-number v-model="form.cameoCount" :min="0" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">费用信息(元)</el-divider>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="领队费" prop="leadPay">
                <el-input-number v-model="form.leadPay" :min="0" :precision="2" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="辅助DM费" prop="supportPay">
                <el-input-number v-model="form.supportPay" :min="0" :precision="2" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="20">
            <el-col :span="12">
              <el-form-item label="客串DM费" prop="cameoPay">
                <el-input-number v-model="form.cameoPay" :min="0" :precision="2" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="购买成本" prop="purchaseCost">
                <el-input-number v-model="form.purchaseCost" :min="0" :precision="2" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>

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
        </el-form>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { getScriptDetail, updateScript } from '@/api/script'
import { SCRIPT_TYPES, SCRIPT_STATUS, CHARACTER_ROLE_TYPES } from '@/utils/constants'
import { formatMoney } from '@/utils/money'

const route = useRoute()
const router = useRouter()
const formRef = ref(null)

const loading = ref(false)
const saving = ref(false)
const isEditing = ref(false)
const script = ref({})
const form = reactive({})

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
  Object.assign(form, { ...script.value })
  isEditing.value = true
}

function cancelEdit() {
  isEditing.value = false
  Object.keys(form).forEach((k) => delete form[k])
}

async function handleSave() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await updateScript(route.params.id, { ...form })
    ElMessage.success('保存成功')
    isEditing.value = false
    fetchDetail()
  } catch {
    // handled by interceptor
  } finally {
    saving.value = false
  }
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
.el-divider {
  margin: 8px 0 20px;
}
</style>
