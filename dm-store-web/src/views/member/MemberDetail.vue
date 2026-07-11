<template>
  <div class="member-detail">
    <el-page-header @back="$router.back()" content="会员详情" style="margin-bottom: 16px" />

    <el-tabs v-model="activeTab">
      <!-- Info Tab -->
      <el-tab-pane label="会员信息" name="info">
        <el-card shadow="never" v-loading="loading">
          <template #header>
            <div class="card-header">
              <span>基本信息</span>
              <span>
                <el-tag :type="member.status === 1 ? 'success' : 'warning'" size="small">
                  {{ MEMBER_STATUS[member.status] || '未知' }}
                </el-tag>
              </span>
            </div>
          </template>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="姓名">{{ member.name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ member.phone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="会员等级">
              <el-tag :type="levelTagType(member.level)" size="small">
                {{ MEMBER_LEVELS[member.level] || '未知' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="账户余额">
              <strong>{{ formatYuan(member.balance) }}</strong>
            </el-descriptions-item>
            <el-descriptions-item label="累计消费">{{ formatYuan(member.totalSpent) }}</el-descriptions-item>
            <el-descriptions-item label="锁人次数">
              <div class="seat-lock-control">
                <el-input-number
                  v-model="seatLockInput"
                  :min="0"
                  :step="1"
                  size="small"
                  style="width: 140px"
                  :disabled="seatLockLoading"
                />
                <el-button
                  size="small"
                  type="primary"
                  :disabled="seatLockInput === member.seatLockCount"
                  :loading="seatLockLoading"
                  @click="saveSeatLock"
                  style="margin-left: 8px"
                >
                  保存
                </el-button>
              </div>
            </el-descriptions-item>
            <el-descriptions-item label="注册时间">{{ member.createdAt || '-' }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">{{ member.remark || '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- Level Config Info -->
        <el-card shadow="never" style="margin-top: 16px" v-if="levelConfig">
          <template #header>
            <span>当前等级配置</span>
          </template>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="等级名称">
              {{ MEMBER_LEVELS[member.level] || '未知' }}
            </el-descriptions-item>
            <el-descriptions-item label="折扣率">
              {{ formatDiscount(levelConfig.discountRate) }}
            </el-descriptions-item>
            <el-descriptions-item label="最低消费门槛">
              {{ formatYuan(levelConfig.minSpent) }}
            </el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- Seat Lock History -->
        <el-card shadow="never" style="margin-top: 16px">
          <template #header>
            <span>锁人次数修改记录</span>
          </template>
          <el-table :data="lockHistory" v-loading="lockHistoryLoading" stripe size="small" max-height="300">
            <el-table-column prop="oldCount" label="修改前" width="90" />
            <el-table-column prop="newCount" label="修改后" width="90" />
            <el-table-column label="变化量" width="100">
              <template #default="{ row }">
                <span :style="{ color: row.delta > 0 ? '#67c23a' : '#f56c6c', fontWeight: 'bold' }">
                  {{ row.delta > 0 ? '+' : '' }}{{ row.delta }}
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="操作时间" min-width="160" />
          </el-table>
        </el-card>
      </el-tab-pane>

      <!-- Transactions Tab -->
      <el-tab-pane label="交易记录" name="transactions">
        <el-card shadow="never">
          <el-table :data="transactionList" v-loading="txLoading" stripe style="width: 100%">
            <el-table-column label="类型" width="120">
              <template #default="{ row }">
                <el-tag :type="txTypeTag(row.transType)" size="small">
                  {{ TRANSACTION_TYPES[row.transType] || '未知' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="金额" width="130">
              <template #default="{ row }">
                <span :style="{ color: row.transType === 1 || row.transType === 3 || row.transType === 4 ? '#67c23a' : '#f56c6c' }">
                  {{ (row.transType === 1 || row.transType === 3 || row.transType === 4 ? '+' : '-') + formatYuan(row.amount) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="交易前余额" width="130">
              <template #default="{ row }">
                {{ formatYuan(row.balanceBefore) }}
              </template>
            </el-table-column>
            <el-table-column label="交易后余额" width="130">
              <template #default="{ row }">
                {{ formatYuan(row.balanceAfter) }}
              </template>
            </el-table-column>
            <el-table-column label="支付方式" width="100">
              <template #default="{ row }">
                {{ row.paymentMethod ? PAYMENT_METHODS[row.paymentMethod] || '未知' : '-' }}
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
            <el-table-column prop="createdAt" label="时间" min-width="160" />
          </el-table>

          <div class="pagination-wrapper">
            <el-pagination
              v-model:current-page="txPager.page"
              v-model:page-size="txPager.size"
              :page-sizes="[10, 20, 50]"
              :total="txPager.total"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="fetchTransactions"
              @current-change="fetchTransactions"
            />
          </div>
        </el-card>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getMemberDetail, getMemberTransactions, getLevelConfigs, adjustSeatLock as adjustSeatLockApi, getSeatLockHistory } from '@/api/member'
import { formatYuan } from '@/utils/money'
import { MEMBER_LEVELS, MEMBER_STATUS, TRANSACTION_TYPES, PAYMENT_METHODS } from '@/utils/constants'

const route = useRoute()
const memberId = route.params.id

const activeTab = ref('info')
const loading = ref(false)

// --- Member Info ---
const member = reactive({
  name: '',
  phone: '',
  level: 1,
  balance: 0,
  totalSpent: 0,
  seatLockCount: 0,
  status: 1,
  createdAt: '',
  remark: '',
})

const levelConfig = ref(null)
const seatLockLoading = ref(false)
const seatLockInput = ref(0)
const lockHistory = ref([])
const lockHistoryLoading = ref(false)

// 同步 member.seatLockCount 到输入框
watch(() => member.seatLockCount, (val) => {
  seatLockInput.value = val ?? 0
})

async function saveSeatLock() {
  const newCount = seatLockInput.value
  const delta = newCount - (member.seatLockCount ?? 0)
  if (delta === 0) return
  seatLockLoading.value = true
  try {
    const after = await adjustSeatLockApi(memberId, delta)
    member.seatLockCount = after
    ElMessage.success(`锁人次数已更新（当前 ${after}）`)
    fetchLockHistory()
  } catch (e) {
    ElMessage.error(e?.message || '操作失败')
    seatLockInput.value = member.seatLockCount ?? 0
  } finally {
    seatLockLoading.value = false
  }
}

async function fetchMember() {
  loading.value = true
  try {
    const data = await getMemberDetail(memberId)
    Object.assign(member, data)
  } catch { /* handled */ } finally {
    loading.value = false
  }
}

async function fetchLockHistory() {
  lockHistoryLoading.value = true
  try {
    lockHistory.value = await getSeatLockHistory(memberId)
  } catch { /* handled */ } finally {
    lockHistoryLoading.value = false
  }
}

async function fetchLevelConfig() {
  try {
    const configs = await getLevelConfigs()
    const list = Array.isArray(configs) ? configs : (configs?.list || configs?.records || [])
    levelConfig.value = list.find((c) => c.level === member.level) || null
  } catch { /* handled */ }
}

function levelTagType(level) {
  const map = { 1: 'info', 2: '', 3: 'warning', 4: 'danger' }
  return map[level] || 'info'
}

function formatDiscount(rate) {
  if (rate == null) return '-'
  return (rate / 100).toFixed(2) + '%'
}

// --- Transactions ---
const transactionList = ref([])
const txLoading = ref(false)
const txPager = reactive({ page: 1, size: 20, total: 0 })

async function fetchTransactions() {
  txLoading.value = true
  try {
    const data = await getMemberTransactions(memberId, {
      page: txPager.page,
      size: txPager.size,
    })
    if (Array.isArray(data)) {
      transactionList.value = data
      txPager.total = data.length
    } else if (data) {
      transactionList.value = data.list || data.records || []
      txPager.total = data.total ?? transactionList.value.length
    }
  } catch { /* handled */ } finally {
    txLoading.value = false
  }
}

function txTypeTag(type) {
  if (type === 1 || type === 3 || type === 4) return 'success'
  if (type === 2 || type === 5 || type === 6) return 'danger'
  return 'info'
}

// --- Watchers ---
watch(activeTab, (tab) => {
  if (tab === 'transactions') {
    fetchTransactions()
  }
})

onMounted(() => {
  fetchMember().then(() => { fetchLevelConfig(); fetchLockHistory() })
})
</script>

<style scoped>
.member-detail {
  padding: 4px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.seat-lock-control {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.seat-lock-value {
  font-size: 18px;
  min-width: 28px;
  text-align: center;
}

.seat-lock-tip {
  color: #909399;
  font-size: 12px;
  margin-left: 4px;
}
</style>
