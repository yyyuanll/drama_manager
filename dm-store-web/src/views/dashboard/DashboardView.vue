<template>
  <div class="dashboard">
    <el-row :gutter="20">
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-icon member-icon">
              <el-icon :size="32"><UserFilled /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">会员总数</div>
              <div class="stat-value">{{ stats.totalMembers ?? '-' }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-icon revenue-icon">
              <el-icon :size="32"><Money /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">累计营收</div>
              <div class="stat-value">{{ formatMoney(stats.totalRevenue) }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-icon session-icon">
              <el-icon :size="32"><Calendar /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">今日场次</div>
              <div class="stat-value">{{ stats.todaySessions ?? '-' }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-content">
            <div class="stat-icon script-icon">
              <el-icon :size="32"><Collection /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">剧本数量</div>
              <div class="stat-value">{{ stats.totalScripts ?? '-' }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20" style="margin-top: 20px">
      <el-col :span="12">
        <el-card shadow="hover">
          <template #header>
            <span>最近充值记录</span>
          </template>
          <el-table :data="recentRecharges" v-loading="loading" style="width: 100%" size="small">
            <el-table-column prop="memberName" label="会员" min-width="100" />
            <el-table-column label="金额" width="120">
              <template #default="{ row }">
                {{ formatMoney(row.amount) }}
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="时间" min-width="160" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="hover">
          <template #header>
            <span>快捷入口</span>
          </template>
          <el-row :gutter="12">
            <el-col :span="8" v-for="item in shortcuts" :key="item.path">
              <el-button
                class="shortcut-btn"
                @click="$router.push(item.path)"
              >
                <el-icon :size="20"><component :is="item.icon" /></el-icon>
                <span>{{ item.label }}</span>
              </el-button>
            </el-col>
          </el-row>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { UserFilled, Money, Calendar, Collection, Plus, User, Coin } from '@element-plus/icons-vue'
import { getDashboard } from '@/api/admin'
import { getTransactions } from '@/api/member'
import { formatMoney } from '@/utils/money'

const loading = ref(false)

const stats = reactive({
  totalMembers: 0,
  totalRevenue: 0,
  todaySessions: 0,
  totalScripts: 0,
})

const recentRecharges = ref([])

const shortcuts = [
  { label: '添加会员', path: '/members', icon: 'Plus' },
  { label: '会员列表', path: '/members', icon: 'User' },
  { label: '会员充值', path: '/members', icon: 'Coin' },
  { label: '交易流水', path: '/member-transactions', icon: 'Money' },
  { label: '等级配置', path: '/member-level-config', icon: 'Collection' },
  { label: '席次活动', path: '/seat-activities', icon: 'Calendar' },
]

async function fetchDashboard() {
  loading.value = true
  try {
    const data = await getDashboard()
    // Handle both array-style and object-style responses
    if (Array.isArray(data) && data.length > 0) {
      const dash = data[0]
      stats.totalMembers = dash.totalMembers ?? 0
      stats.totalRevenue = dash.totalRevenue ?? 0
      stats.todaySessions = dash.todaySessions ?? 0
      stats.totalScripts = dash.totalScripts ?? 0
    } else if (data && typeof data === 'object') {
      stats.totalMembers = data.totalMembers ?? 0
      stats.totalRevenue = data.totalRevenue ?? 0
      stats.todaySessions = data.todaySessions ?? 0
      stats.totalScripts = data.totalScripts ?? 0
    }
  } catch {
    // Error handled by interceptor
  } finally {
    loading.value = false
  }
}

async function fetchRecentRecharges() {
  try {
    const data = await getTransactions({ type: 1, page: 1, size: 5 })
    if (Array.isArray(data)) {
      recentRecharges.value = data
    } else if (data && data.list) {
      recentRecharges.value = data.list
    } else if (data && data.records) {
      recentRecharges.value = data.records
    }
  } catch {
    // Silently fail for recent transactions
  }
}

onMounted(() => {
  fetchDashboard()
  fetchRecentRecharges()
})
</script>

<style scoped>
.dashboard {
  padding: 4px;
}

.stat-card {
  cursor: default;
}

.stat-content {
  display: flex;
  align-items: center;
  gap: 16px;
}

.stat-icon {
  width: 56px;
  height: 56px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
}

.member-icon { background: linear-gradient(135deg, #667eea, #764ba2); }
.revenue-icon { background: linear-gradient(135deg, #f093fb, #f5576c); }
.session-icon { background: linear-gradient(135deg, #4facfe, #00f2fe); }
.script-icon { background: linear-gradient(135deg, #43e97b, #38f9d7); }

.stat-info {
  flex: 1;
}

.stat-label {
  font-size: 13px;
  color: #909399;
  margin-bottom: 4px;
}

.stat-value {
  font-size: 24px;
  font-weight: 700;
  color: #303133;
}

.shortcut-btn {
  width: 100%;
  height: 72px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-bottom: 12px;
  font-size: 12px;
}
</style>
