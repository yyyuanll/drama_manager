<template>
  <div class="seat-activity">
    <el-tabs v-model="activeTab">
      <!-- Tab 1: Activity List -->
      <el-tab-pane label="活动管理" name="activities">
        <el-card shadow="never">
          <div style="margin-bottom: 16px">
            <el-button type="primary" @click="openActivityDialog()">创建活动</el-button>
          </div>

          <div class="filter-row" style="margin-bottom: 16px">
            <el-input
              v-model="activityFilter.keyword"
              placeholder="搜索活动名称"
              clearable
              style="width: 200px; margin-right: 12px"
              @keyup.enter="fetchActivities"
            />
            <el-select
              v-model="activityFilter.status"
              placeholder="状态筛选"
              clearable
              style="width: 140px; margin-right: 12px"
            >
              <el-option
                v-for="(label, value) in ACTIVITY_STATUS"
                :key="value"
                :label="label"
                :value="Number(value)"
              />
            </el-select>
            <el-button type="primary" @click="handleActivitySearch">查询</el-button>
          </div>

          <el-table :data="activityList" v-loading="activityLoading" stripe style="width: 100%">
            <el-table-column prop="name" label="活动名称" min-width="140" />
            <el-table-column label="类型" width="100">
              <template #default="{ row }">
                {{ ACTIVITY_TYPES[row.type] || '未知' }}
              </template>
            </el-table-column>
            <el-table-column label="活动时间" min-width="200">
              <template #default="{ row }">
                {{ row.startDate }} ~ {{ row.endDate }}
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="activityStatusTag(row.status)" size="small">
                  {{ ACTIVITY_STATUS[row.status] || '未知' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="规则" min-width="200">
              <template #default="{ row }">
                <template v-if="row.rules">
                  <span
                    v-for="(count, level) in parseRules(row.rules)"
                    :key="level"
                    style="margin-right: 8px; font-size: 12px"
                  >
                    {{ MEMBER_LEVELS[level] || level }}: {{ count }}席
                  </span>
                </template>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" min-width="220" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" link @click="openActivityDialog(row)">
                  编辑
                </el-button>
                <el-popconfirm
                  title="确定要删除该活动吗？"
                  @confirm="handleDeleteActivity(row.activityId)"
                >
                  <template #reference>
                    <el-button size="small" type="danger" link>删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-wrapper">
            <el-pagination
              v-model:current-page="activityPager.page"
              v-model:page-size="activityPager.size"
              :page-sizes="[10, 20, 50]"
              :total="activityPager.total"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="fetchActivities"
              @current-change="fetchActivities"
            />
          </div>
        </el-card>
      </el-tab-pane>

      <!-- Tab 2: Grant Seats -->
      <el-tab-pane label="发放席次" name="grant">
        <el-card shadow="never">
          <el-form
            ref="grantFormRef"
            :model="grantForm"
            :rules="grantRules"
            label-width="100px"
            style="max-width: 500px"
          >
            <el-form-item label="选择会员" prop="memberId">
              <el-select
                v-model="grantForm.memberId"
                filterable
                remote
                reserve-keyword
                placeholder="搜索会员姓名/手机号"
                :remote-method="searchMembers"
                :loading="memberSearchLoading"
                style="width: 100%"
              >
                <el-option
                  v-for="m in memberOptions"
                  :key="m.memberId"
                  :label="`${m.name} (${m.phone})`"
                  :value="m.memberId"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="选择活动" prop="activityId">
              <el-select
                v-model="grantForm.activityId"
                placeholder="请选择进行中的活动"
                style="width: 100%"
              >
                <el-option
                  v-for="act in activeActivities"
                  :key="act.activityId"
                  :label="act.name"
                  :value="act.activityId"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="发放数量" prop="count">
              <el-input-number
                v-model="grantForm.count"
                :min="1"
                :max="999"
                style="width: 200px"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="grantSubmitting" @click="handleGrant">
                确认发放
              </el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <!-- Grant Records -->
        <el-card shadow="never" style="margin-top: 16px">
          <template #header>
            <span>发放记录</span>
          </template>
          <el-table :data="grantList" v-loading="grantLoading" stripe style="width: 100%">
            <el-table-column prop="memberName" label="会员" min-width="100" />
            <el-table-column prop="activityName" label="活动" min-width="140" />
            <el-table-column prop="count" label="席次数" width="80" />
            <el-table-column prop="createdAt" label="发放时间" min-width="160" />
          </el-table>
          <div class="pagination-wrapper">
            <el-pagination
              v-model:current-page="grantPager.page"
              v-model:page-size="grantPager.size"
              :page-sizes="[10, 20, 50]"
              :total="grantPager.total"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="fetchGrantRecords"
              @current-change="fetchGrantRecords"
            />
          </div>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- Activity Dialog -->
    <el-dialog
      v-model="activityDialogVisible"
      :title="editingActivity ? '编辑活动' : '创建活动'"
      width="650px"
      :close-on-click-modal="false"
    >
      <el-form
        ref="activityFormRef"
        :model="activityForm"
        :rules="activityRules"
        label-width="100px"
      >
        <el-form-item label="活动名称" prop="name">
          <el-input v-model="activityForm.name" placeholder="请输入活动名称" />
        </el-form-item>
        <el-form-item label="活动类型" prop="type">
          <el-select v-model="activityForm.type" style="width: 100%">
            <el-option
              v-for="(label, value) in ACTIVITY_TYPES"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="活动时间" prop="dateRange">
          <el-date-picker
            v-model="activityForm.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="活动状态" prop="status" v-if="editingActivity">
          <el-select v-model="activityForm.status" style="width: 100%">
            <el-option
              v-for="(label, value) in ACTIVITY_STATUS"
              :key="value"
              :label="label"
              :value="Number(value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="活动描述" prop="description">
          <el-input
            v-model="activityForm.description"
            type="textarea"
            :rows="3"
            placeholder="请输入活动描述"
          />
        </el-form-item>
        <el-form-item label="席次规则" prop="rules">
          <div class="rules-container">
            <div
              v-for="(label, level) in MEMBER_LEVELS"
              :key="level"
              class="rule-row"
            >
              <span class="rule-label">{{ label }}</span>
              <el-input-number
                v-model="activityForm.rules[level]"
                :min="0"
                :max="999"
                style="width: 160px"
              />
              <span class="rule-suffix">席次</span>
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="activityDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="activitySubmitting" @click="handleSaveActivity">
          确定
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  getActivities,
  createActivity,
  updateActivity,
  deleteActivity,
  grantSeats,
  getGrantRecords,
} from '@/api/activity'
import { getMembers } from '@/api/member'
import { formatMoney } from '@/utils/money'
import {
  MEMBER_LEVELS,
  ACTIVITY_TYPES,
  ACTIVITY_STATUS,
} from '@/utils/constants'

const activeTab = ref('activities')

// ===================== Activities Tab =====================
const activityList = ref([])
const activityLoading = ref(false)
const activityPager = reactive({ page: 1, size: 20, total: 0 })
const activityFilter = reactive({ keyword: '', status: null })

function buildActivityParams() {
  const params = { page: activityPager.page, size: activityPager.size }
  if (activityFilter.keyword) params.keyword = activityFilter.keyword
  if (activityFilter.status) params.status = activityFilter.status
  return params
}

async function fetchActivities() {
  activityLoading.value = true
  try {
    const data = await getActivities(buildActivityParams())
    if (Array.isArray(data)) {
      activityList.value = data
      activityPager.total = data.length
    } else if (data) {
      activityList.value = data.list || data.records || []
      activityPager.total = data.total ?? activityList.value.length
    }
  } catch { /* handled */ } finally {
    activityLoading.value = false
  }
}

function handleActivitySearch() {
  activityPager.page = 1
  fetchActivities()
}

function parseRules(rules) {
  if (typeof rules === 'string') {
    try { return JSON.parse(rules) } catch { return {} }
  }
  return rules || {}
}

function activityStatusTag(status) {
  const map = { 1: 'info', 2: 'success', 3: '', 4: 'danger' }
  return map[status] || 'info'
}

// --- Active activities list for grant tab ---
const activeActivities = ref([])

async function fetchActiveActivities() {
  try {
    const data = await getActivities({ status: 2, size: 200 })
    if (Array.isArray(data)) {
      activeActivities.value = data
    } else if (data) {
      activeActivities.value = data.list || data.records || []
    }
  } catch { /* handled */ }
}

// --- Activity CRUD ---
const activityDialogVisible = ref(false)
const activityFormRef = ref(null)
const editingActivity = ref(null)
const activitySubmitting = ref(false)

const activityForm = reactive({
  name: '',
  type: 1,
  dateRange: null,
  status: 1,
  description: '',
  rules: { 1: 0, 2: 0, 3: 0, 4: 0 },
})

const activityRules = {
  name: [{ required: true, message: '请输入活动名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择活动类型', trigger: 'change' }],
  dateRange: [{ required: true, message: '请选择活动时间', trigger: 'change' }],
}

function resetActivityForm() {
  activityForm.name = ''
  activityForm.type = 1
  activityForm.dateRange = null
  activityForm.status = 1
  activityForm.description = ''
  activityForm.rules = { 1: 0, 2: 0, 3: 0, 4: 0 }
}

function openActivityDialog(row) {
  resetActivityForm()
  editingActivity.value = row || null

  if (row) {
    activityForm.name = row.name || ''
    activityForm.type = row.type ?? 1
    activityForm.dateRange = row.startDate && row.endDate ? [row.startDate, row.endDate] : null
    activityForm.status = row.status ?? 1
    activityForm.description = row.description || ''
    activityForm.rules = { ...{ 1: 0, 2: 0, 3: 0, 4: 0 }, ...parseRules(row.rules) }
  }

  activityFormRef.value?.resetFields()
  activityDialogVisible.value = true
}

async function handleSaveActivity() {
  const valid = await activityFormRef.value.validate().catch(() => false)
  if (!valid) return

  const payload = {
    name: activityForm.name,
    type: activityForm.type,
    description: activityForm.description,
    rules: activityForm.rules,
  }
  if (activityForm.dateRange && activityForm.dateRange.length === 2) {
    payload.startDate = activityForm.dateRange[0]
    payload.endDate = activityForm.dateRange[1]
  }
  if (editingActivity.value) {
    payload.status = activityForm.status
  }

  activitySubmitting.value = true
  try {
    if (editingActivity.value) {
      await updateActivity(editingActivity.value.activityId, payload)
      ElMessage.success('更新成功')
    } else {
      await createActivity(payload)
      ElMessage.success('创建成功')
    }
    activityDialogVisible.value = false
    fetchActivities()
    fetchActiveActivities()
  } catch { /* handled */ } finally {
    activitySubmitting.value = false
  }
}

async function handleDeleteActivity(id) {
  try {
    await deleteActivity(id)
    ElMessage.success('已删除')
    fetchActivities()
    fetchActiveActivities()
  } catch { /* handled */ }
}

// ===================== Grant Tab =====================
const grantFormRef = ref(null)
const grantSubmitting = ref(false)

const grantForm = reactive({
  memberId: null,
  activityId: null,
  count: 1,
})

const grantRules = {
  memberId: [{ required: true, message: '请选择会员', trigger: 'change' }],
  activityId: [{ required: true, message: '请选择活动', trigger: 'change' }],
  count: [{ required: true, message: '请输入发放数量', trigger: 'blur' }],
}

// --- Member remote search ---
const memberOptions = ref([])
const memberSearchLoading = ref(false)

async function searchMembers(query) {
  if (!query) {
    memberOptions.value = []
    return
  }
  memberSearchLoading.value = true
  try {
    const data = await getMembers({ keyword: query, size: 20 })
    if (Array.isArray(data)) {
      memberOptions.value = data
    } else if (data) {
      memberOptions.value = data.list || data.records || []
    }
  } catch { /* handled */ } finally {
    memberSearchLoading.value = false
  }
}

async function handleGrant() {
  const valid = await grantFormRef.value.validate().catch(() => false)
  if (!valid) return

  grantSubmitting.value = true
  try {
    await grantSeats({
      memberId: grantForm.memberId,
      activityId: grantForm.activityId,
      count: grantForm.count,
    })
    ElMessage.success('发放成功')
    grantForm.memberId = null
    grantForm.activityId = null
    grantForm.count = 1
    grantFormRef.value?.resetFields()
    fetchGrantRecords()
  } catch { /* handled */ } finally {
    grantSubmitting.value = false
  }
}

// --- Grant records ---
const grantList = ref([])
const grantLoading = ref(false)
const grantPager = reactive({ page: 1, size: 20, total: 0 })

async function fetchGrantRecords() {
  grantLoading.value = true
  try {
    const data = await getGrantRecords({ page: grantPager.page, size: grantPager.size })
    if (Array.isArray(data)) {
      grantList.value = data
      grantPager.total = data.length
    } else if (data) {
      grantList.value = data.list || data.records || []
      grantPager.total = data.total ?? grantList.value.length
    }
  } catch { /* handled */ } finally {
    grantLoading.value = false
  }
}

// --- Tab switch ---
watch(activeTab, (tab) => {
  if (tab === 'activities') {
    fetchActivities()
  } else if (tab === 'grant') {
    fetchActiveActivities()
    fetchGrantRecords()
  }
})

onMounted(() => {
  fetchActivities()
  fetchActiveActivities()
})
</script>

<style scoped>
.seat-activity {
  padding: 4px;
}

.filter-row {
  display: flex;
  align-items: center;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.rules-container {
  width: 100%;
}

.rule-row {
  display: flex;
  align-items: center;
  margin-bottom: 8px;
}

.rule-label {
  width: 80px;
  font-size: 13px;
  color: #606266;
}

.rule-suffix {
  margin-left: 6px;
  font-size: 13px;
  color: #909399;
}
</style>
