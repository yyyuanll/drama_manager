<template>
  <div class="data-report" v-loading="loading">
    <!-- Month Picker -->
    <el-card class="picker-card">
      <el-row align="middle" :gutter="16">
        <el-col :span="4">
          <span class="label">选择月份：</span>
        </el-col>
        <el-col :span="6">
          <el-date-picker
            v-model="selectedMonth"
            type="month"
            placeholder="选择月份"
            format="YYYY-MM"
            value-format="YYYY-MM"
            @change="handleMonthChange"
          />
        </el-col>
      </el-row>
    </el-card>

    <!-- Summary Cards -->
    <el-row :gutter="16" class="summary-row">
      <el-col :span="6">
        <el-card class="summary-card">
          <el-statistic title="总收入" :value-style="{ color: '#67c23a' }">
            <template #default>
              {{ formatYuan(dashboard.totalRevenue) }}
            </template>
          </el-statistic>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="summary-card">
          <el-statistic title="总支出" :value-style="{ color: '#f56c6c' }">
            <template #default>
              {{ formatYuan(dashboard.totalExpense) }}
            </template>
          </el-statistic>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="summary-card">
          <el-statistic title="总工资" :value-style="{ color: '#e6a23c' }">
            <template #default>
              {{ formatYuan(dashboard.totalPayroll) }}
            </template>
          </el-statistic>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card class="summary-card">
          <el-statistic title="利润" :value-style="profitValueStyle">
            <template #default>
              {{ formatYuan(profit) }}
            </template>
          </el-statistic>
        </el-card>
      </el-col>
    </el-row>

    <!-- Monthly Revenue Trend -->
    <el-card class="chart-card">
      <template #header>
        <span>月度收入趋势</span>
      </template>
      <div class="monthly-bars" v-if="monthlySummary.length > 0">
        <div
          v-for="item in monthlySummary"
          :key="item.month"
          class="bar-item"
        >
          <div class="bar-label">{{ item.month }}</div>
          <div class="bar-wrapper">
            <div
              class="bar-fill"
              :style="{ width: barWidth(item.revenue), backgroundColor: '#409eff' }"
              :title="formatYuan(item.revenue)"
            ></div>
          </div>
          <div class="bar-value">{{ formatYuan(item.revenue) }}</div>
        </div>
      </div>
      <el-empty v-else description="暂无月度数据" :image-size="80" />
    </el-card>

    <!-- Stats Row -->
    <el-row :gutter="16" class="stats-row">
      <el-col :span="12">
        <el-card>
          <template #header>
            <span>会员统计</span>
          </template>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="会员总数">
              <strong>{{ dashboard.totalMembers || 0 }}</strong>
            </el-descriptions-item>
            <el-descriptions-item label="本月新增">
              <el-tag type="success">{{ dashboard.newMembersThisMonth || 0 }}</el-tag>
            </el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <template #header>
            <span>场次统计</span>
          </template>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="本月场次">
              <strong>{{ dashboard.sessionsThisMonth || 0 }}</strong>
            </el-descriptions-item>
            <el-descriptions-item label="总场次">
              <el-tag>{{ dashboard.totalSessions || 0 }}</el-tag>
            </el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getDashboard, getMonthlySummary } from '@/api/admin'
import { formatMoney } from '@/utils/money'

const loading = ref(false)
const selectedMonth = ref(dayjs().format('YYYY-MM'))
const dashboard = ref({
  totalRevenue: 0,
  totalExpense: 0,
  totalPayroll: 0,
  totalMembers: 0,
  newMembersThisMonth: 0,
  sessionsThisMonth: 0,
  totalSessions: 0,
})
const monthlySummary = ref([])

const profit = computed(() => {
  const rev = Number(dashboard.value.totalRevenue || 0)
  const exp = Number(dashboard.value.totalExpense || 0) + Number(dashboard.value.totalPayroll || 0)
  return rev - exp
})

const profitValueStyle = computed(() => ({
  color: profit.value >= 0 ? '#67c23a' : '#f56c6c',
}))

function barWidth(revenue) {
  const max = Math.max(...monthlySummary.value.map((m) => Number(m.revenue) || 0), 1)
  return Math.round(((Number(revenue) || 0) / max) * 100) + '%'
}

async function fetchDashboard() {
  loading.value = true
  try {
    const res = await getDashboard()
    if (res) {
      dashboard.value = {
        ...dashboard.value,
        totalRevenue: res.totalRevenue || 0,
        totalMembers: res.totalMembers || 0,
        totalSessions: res.totalSessions || 0,
      }
      monthlySummary.value = (res.monthlyRevenue || []).map((item) => ({
        month: item.month,
        revenue: item.amount,
      }))
    }
  } catch {
    // error handled in interceptor
  } finally {
    loading.value = false
  }
}

async function fetchMonthlySummary() {
  try {
    const res = await getMonthlySummary({ yearMonth: selectedMonth.value })
    if (res) {
      dashboard.value = {
        ...dashboard.value,
        totalRevenue: res.totalRevenue || 0,
        totalExpense: res.totalExpense || 0,
        totalPayroll: res.totalPayroll || 0,
        sessionsThisMonth: res.sessionCount || 0,
        newMembersThisMonth: res.newMemberCount || 0,
      }
    }
  } catch {
    // error handled in interceptor
  }
}

function handleMonthChange() {
  fetchMonthlySummary()
}

onMounted(async () => {
  await fetchDashboard()
  await fetchMonthlySummary()
})
</script>

<style scoped>
.data-report {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding-bottom: 24px;
}
.picker-card {
  margin-bottom: 0;
}
.label {
  font-size: 14px;
  color: #606266;
}
.summary-row {
  margin-bottom: 0;
}
.summary-card {
  text-align: center;
}
.chart-card {
  margin-bottom: 0;
}
.monthly-bars {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 8px 0;
}
.bar-item {
  display: flex;
  align-items: center;
  gap: 12px;
}
.bar-label {
  width: 70px;
  font-size: 13px;
  color: #606266;
  text-align: right;
  flex-shrink: 0;
}
.bar-wrapper {
  flex: 1;
  height: 28px;
  background: #f0f2f5;
  border-radius: 4px;
  overflow: hidden;
}
.bar-fill {
  height: 100%;
  border-radius: 4px;
  transition: width 0.3s ease;
  min-width: 4px;
}
.bar-value {
  width: 100px;
  font-size: 13px;
  color: #303133;
  flex-shrink: 0;
}
.stats-row {
  margin-bottom: 0;
}
</style>
