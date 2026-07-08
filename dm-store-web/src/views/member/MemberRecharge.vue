<template>
  <div class="member-recharge">
    <el-page-header @back="$router.back()" content="会员充值" style="margin-bottom: 16px" />

    <el-row :gutter="20">
      <!-- Member Info -->
      <el-col :span="8">
        <el-card shadow="never" v-loading="infoLoading">
          <template #header>
            <span>会员信息</span>
          </template>
          <el-descriptions :column="1" border>
            <el-descriptions-item label="姓名">{{ member.name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ member.phone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="等级">
              <el-tag :type="levelTagType(member.level)" size="small">
                {{ MEMBER_LEVELS[member.level] || '未知' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="当前余额">
              <strong style="font-size: 18px">{{ formatMoney(member.balance) }}</strong>
            </el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>

      <!-- Recharge Form -->
      <el-col :span="16">
        <el-card shadow="never">
          <template #header>
            <span>充值信息</span>
          </template>
          <el-form
            ref="formRef"
            :model="form"
            :rules="rules"
            label-width="100px"
            style="max-width: 500px"
          >
            <el-form-item label="充值金额" prop="amount">
              <el-input
                v-model="form.amount"
                placeholder="请输入充值金额（元）"
                style="width: 240px"
              >
                <template #suffix>元</template>
              </el-input>
              <div style="margin-top: 6px">
                <el-button
                  v-for="amt in quickAmounts"
                  :key="amt"
                  size="small"
                  :type="form.amount === String(amt) ? 'primary' : ''"
                  @click="form.amount = String(amt)"
                >
                  {{ amt }}元
                </el-button>
              </div>
            </el-form-item>
            <el-form-item label="支付方式" prop="paymentMethod">
              <el-select
                v-model="form.paymentMethod"
                placeholder="请选择支付方式"
                style="width: 240px"
              >
                <el-option
                  v-for="(label, value) in PAYMENT_METHODS"
                  :key="value"
                  :label="label"
                  :value="Number(value)"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="备注" prop="remark">
              <el-input
                v-model="form.remark"
                type="textarea"
                :rows="3"
                placeholder="选填备注信息"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="submitting" size="large" @click="handleSubmit">
                确认充值
              </el-button>
              <el-button @click="$router.back()">取消</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getMemberDetail, rechargeMember } from '@/api/member'
import { formatMoney, yuanToCents } from '@/utils/money'
import { MEMBER_LEVELS, PAYMENT_METHODS } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const memberId = route.params.id

const infoLoading = ref(false)
const submitting = ref(false)
const formRef = ref(null)

const member = reactive({
  name: '',
  phone: '',
  level: 1,
  balance: 0,
})

const form = reactive({
  amount: '',
  paymentMethod: 2,
  remark: '',
})

const quickAmounts = [100, 200, 500, 1000, 2000, 5000]

const rules = {
  amount: [
    { required: true, message: '请输入充值金额', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        const num = parseFloat(value)
        if (isNaN(num) || num <= 0) {
          callback(new Error('请输入有效的充值金额'))
        } else {
          callback()
        }
      },
      trigger: 'blur',
    },
  ],
  paymentMethod: [
    { required: true, message: '请选择支付方式', trigger: 'change' },
  ],
}

async function fetchMember() {
  infoLoading.value = true
  try {
    const data = await getMemberDetail(memberId)
    Object.assign(member, data)
  } catch { /* handled */ } finally {
    infoLoading.value = false
  }
}

function levelTagType(level) {
  const map = { 1: 'info', 2: '', 3: 'warning', 4: 'danger' }
  return map[level] || 'info'
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    await rechargeMember(memberId, {
      amount: yuanToCents(form.amount),
      paymentMethod: form.paymentMethod,
      remark: form.remark,
    })
    ElMessage.success('充值成功')
    router.back()
  } catch { /* handled */ } finally {
    submitting.value = false
  }
}

onMounted(() => {
  fetchMember()
})
</script>

<style scoped>
.member-recharge {
  padding: 4px;
}
</style>
