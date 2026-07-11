<template>
  <div class="transaction-record">
    <!-- Filters -->
    <el-card shadow="never" class="filter-card">
      <el-form :inline="true" :model="filterForm" size="default">
        <el-form-item label="会员">
          <el-input
            v-model="filterForm.memberKeyword"
            placeholder="姓名/手机号"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="类型">
          <el-select
            v-model="filterForm.type"
            placeholder="全部"
            clearable
            style="width: 140px"
          >
            <el-option
              v-for="(label, value) in TRANSACTION_TYPES"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="支付方式">
          <el-select
            v-model="filterForm.paymentMethod"
            placeholder="全部"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="(label, value) in PAYMENT_METHODS"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="时间范围">
          <el-date-picker
            v-model="filterForm.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            style="width: 260px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- Table -->
    <el-card shadow="never" style="margin-top: 16px">
      <el-table :data="list" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="memberName" label="会员" min-width="100" />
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
          v-model:current-page="pager.page"
          v-model:page-size="pager.size"
          :page-sizes="[10, 20, 50, 100]"
          :total="pager.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="fetchList"
          @current-change="fetchList"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { getTransactions } from '@/api/member'
import { formatYuan } from '@/utils/money'
import { TRANSACTION_TYPES, PAYMENT_METHODS } from '@/utils/constants'

// --- Filter ---
const filterForm = reactive({
  memberKeyword: '',
  type: null,
  paymentMethod: null,
  dateRange: null,
})

// --- List ---
const list = ref([])
const loading = ref(false)
const pager = reactive({ page: 1, size: 20, total: 0 })

function buildParams() {
  const params = { page: pager.page, size: pager.size }
  if (filterForm.memberKeyword) params.keyword = filterForm.memberKeyword
  if (filterForm.type) params.type = filterForm.type
  if (filterForm.paymentMethod) params.paymentMethod = filterForm.paymentMethod
  if (filterForm.dateRange && filterForm.dateRange.length === 2) {
    params.startDate = filterForm.dateRange[0]
    params.endDate = filterForm.dateRange[1]
  }
  return params
}

async function fetchList() {
  loading.value = true
  try {
    const data = await getTransactions(buildParams())
    if (Array.isArray(data)) {
      list.value = data
      pager.total = data.length
    } else if (data) {
      list.value = data.list || data.records || []
      pager.total = data.total ?? list.value.length
    }
  } catch { /* handled */ } finally {
    loading.value = false
  }
}

function handleSearch() {
  pager.page = 1
  fetchList()
}

function handleReset() {
  filterForm.memberKeyword = ''
  filterForm.type = null
  filterForm.paymentMethod = null
  filterForm.dateRange = null
  pager.page = 1
  fetchList()
}

function txTypeTag(type) {
  if (type === 1 || type === 3 || type === 4) return 'success'
  if (type === 2 || type === 5 || type === 6) return 'danger'
  return 'info'
}

onMounted(() => {
  fetchList()
})
</script>

<style scoped>
.transaction-record {
  padding: 4px;
}

.filter-card {
  margin-bottom: 0;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
