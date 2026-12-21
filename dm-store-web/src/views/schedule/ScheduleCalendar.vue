<template>
  <div class="schedule-calendar">
    <el-card>
      <div class="toolbar">
        <el-date-picker
          v-model="monthPicker"
          type="month"
          placeholder="选择月份"
          format="YYYY-MM"
          value-format="YYYY-MM"
          @change="handleMonthPickerChange"
        />
        <el-button type="primary" @click="handleCreate">创建排班</el-button>
      </div>
    </el-card>

    <el-card style="margin-top: 16px">
      <el-calendar v-model="calendarDate" @update:model-value="handleCalendarSelect">
        <template #date-cell="{ data }">
          <div class="date-cell" :class="{ 'has-schedule': scheduleCount(data.day) > 0 }">
            <div class="date-top">
              <span>{{ data.day.split('-').pop() }}</span>
              <span v-if="scheduleCount(data.day) > 0" class="badge">
                {{ scheduleCount(data.day) }}
              </span>
            </div>
            <div
              v-if="isCurrentMonthDay(data.day) && leaveCellText(data.day)"
              class="leave-cell"
            >
              {{ leaveCellText(data.day) }}
            </div>
          </div>
        </template>
      </el-calendar>
    </el-card>

    <el-card style="margin-top: 16px" v-if="selectedDate">
      <template #header>
        <span>{{ selectedDate }} 排班列表 (共 {{ dailySchedules.length }} 条)</span>
      </template>

      <div class="leave-detail">
        <template v-if="leavesLoading">请假名单加载中...</template>
        <template v-else-if="leavesError">
          <span class="error-text">请假名单加载失败，可重试</span>
          <el-button link type="primary" size="small" @click="retryLeaves">重试</el-button>
        </template>
        <template v-else-if="selectedLeaves.length > 0">
          请假 DM（{{ selectedLeaves.length }} 人）：{{ selectedLeaves.map((d) => d.dmName).join('、') }}
        </template>
        <template v-else>
          <span class="empty-leave">当天无请假</span>
        </template>
      </div>

      <div v-if="schedulesLoading" class="empty-hint">排班加载中...</div>
      <div v-else-if="schedulesError" class="error-block">
        <span class="error-text">排班加载失败，可重试</span>
        <el-button link type="primary" size="small" @click="retrySchedules">重试</el-button>
      </div>
      <div v-else-if="dailySchedules.length === 0" class="empty-hint">暂无排班</div>
      <div v-else class="schedule-list">
        <el-card
          v-for="item in dailySchedules"
          :key="item.scheduleId"
          shadow="hover"
          class="schedule-card"
          @click="goDetail(item)"
        >
          <div class="schedule-summary">
            <div class="schedule-info">
              <el-tag type="primary">
                {{ item.startTime }} - {{ item.endDate && item.endDate !== item.scheduleDate ? '次日 ' : '' }}{{ item.endTime }}
              </el-tag>
              <span class="script-name">{{ item.scriptNameSnapshot || item.scriptName }}</span>
              <span v-if="leadDmNames(item)" class="dm-name">主角: {{ leadDmNames(item) }}</span>
              <span v-if="item.roomName" class="room">
                <el-tag size="small" effect="plain">{{ item.roomName }}</el-tag>
              </span>
              <el-tag
                v-if="item.isNightShift"
                type="warning"
                size="small"
              >
                修仙
              </el-tag>
            </div>
            <div class="schedule-actions" @click.stop>
              <el-button type="primary" link size="small" @click="goDetail(item)">详情</el-button>
            </div>
          </div>
        </el-card>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import { getScheduleCalendar, getScheduleCalendarLeaves } from '@/api/schedule'

const router = useRouter()

const initialMonth = dayjs().format('YYYY-MM')
const initialDate = dayjs().format('YYYY-MM-DD')

const monthPicker = ref(initialMonth)
const currentMonth = ref(initialMonth)
const selectedDate = ref(initialDate)
// el-calendar 使用 Date 类型模型
const calendarDate = ref(dayjs(initialDate).toDate())

const schedules = ref([])
const schedulesLoading = ref(false)
const schedulesError = ref(false)
const leavesByDate = ref({})
const leavesLoading = ref(false)
const leavesError = ref(false)

let scheduleToken = 0
let leaveToken = 0

function scheduleOccursOn(item, day) {
  if (!day) return false
  const start = dayjs(`${item.scheduleDate} ${item.startTime || '00:00:00'}`)
  const end = dayjs(`${item.endDate || item.scheduleDate} ${item.endTime || '00:00:00'}`)
  if (!start.isValid() || !end.isValid()) return false
  const dayStart = dayjs(day).startOf('day')
  const dayEnd = dayStart.add(1, 'day')
  return start.isBefore(dayEnd) && end.isAfter(dayStart)
}

function leadDmNames(item) {
  const names = []
  for (const a of item.characterAssignments || []) {
    if (a.roleType === 1 && a.dmName && !names.includes(a.dmName)) {
      names.push(a.dmName)
    }
  }
  return names.join('、')
}

const dailySchedules = computed(() => {
  if (!selectedDate.value) return []
  return schedules.value.filter((s) => scheduleOccursOn(s, selectedDate.value))
})

const selectedLeaves = computed(() => {
  if (!selectedDate.value) return []
  return leavesByDate.value[selectedDate.value] || []
})

function scheduleCount(day) {
  return schedules.value.filter((s) => scheduleOccursOn(s, day)).length
}

function isCurrentMonthDay(day) {
  return typeof day === 'string' && day.startsWith(`${currentMonth.value}-`)
}

function leaveCellText(day) {
  const dms = leavesByDate.value[day] || []
  if (!dms.length) return ''
  const names = dms.slice(0, 2).map((d) => d.dmName).join('、')
  return `请假：${names}${dms.length > 2 ? ` +${dms.length - 2}` : ''}`
}

async function fetchSchedulesForMonth(month, token) {
  const [y, m] = month.split('-')
  try {
    const res = await getScheduleCalendar({ year: Number(y), month: Number(m) })
    if (token !== scheduleToken || month !== currentMonth.value) return
    schedules.value = res || []
    schedulesError.value = false
  } catch {
    if (token !== scheduleToken || month !== currentMonth.value) return
    schedules.value = []
    schedulesError.value = true
  } finally {
    if (token === scheduleToken && month === currentMonth.value) {
      schedulesLoading.value = false
    }
  }
}

async function fetchLeavesForMonth(month, token) {
  const [y, m] = month.split('-')
  try {
    const res = await getScheduleCalendarLeaves({ year: Number(y), month: Number(m) })
    if (token !== leaveToken || month !== currentMonth.value) return
    const map = {}
    for (const day of res || []) {
      if (!day || !day.date) continue
      map[day.date] = day.dms || []
    }
    leavesByDate.value = map
    leavesError.value = false
  } catch {
    if (token !== leaveToken || month !== currentMonth.value) return
    leavesByDate.value = {}
    leavesError.value = true
  } finally {
    if (token === leaveToken && month === currentMonth.value) {
      leavesLoading.value = false
    }
  }
}

function loadMonth(month) {
  // 切月立即作废旧请求并清除旧数据
  const sToken = ++scheduleToken
  const lToken = ++leaveToken
  schedules.value = []
  leavesByDate.value = {}
  schedulesError.value = false
  leavesError.value = false
  schedulesLoading.value = true
  leavesLoading.value = true
  fetchSchedulesForMonth(month, sToken)
  fetchLeavesForMonth(month, lToken)
}

function retryLeaves() {
  if (leavesLoading.value) return
  const month = currentMonth.value
  const token = ++leaveToken
  leavesLoading.value = true
  leavesError.value = false
  fetchLeavesForMonth(month, token)
}

function retrySchedules() {
  if (schedulesLoading.value) return
  const month = currentMonth.value
  const token = ++scheduleToken
  schedulesLoading.value = true
  schedulesError.value = false
  fetchSchedulesForMonth(month, token)
}

function switchMonth(month, dayToSelect) {
  if (month !== currentMonth.value) {
    currentMonth.value = month
    monthPicker.value = month
    loadMonth(month)
  }
  if (dayToSelect) {
    selectedDate.value = dayToSelect
    const d = dayjs(dayToSelect).toDate()
    if (!calendarDate.value || dayjs(calendarDate.value).format('YYYY-MM-DD') !== dayToSelect) {
      calendarDate.value = d
    }
  }
}

function handleMonthPickerChange(val) {
  if (!val) return
  const month = val
  const firstDay = `${month}-01`
  currentMonth.value = month
  selectedDate.value = firstDay
  calendarDate.value = dayjs(firstDay).toDate()
  loadMonth(month)
}

function handleCalendarSelect(date) {
  if (!date) return
  const d = date instanceof Date ? date : dayjs(date).toDate()
  const day = dayjs(d).format('YYYY-MM-DD')
  const month = day.slice(0, 7)
  calendarDate.value = d
  switchMonth(month, day)
}

function handleCreate() {
  router.push('/schedules/create')
}

function goDetail(item) {
  router.push(`/schedules/${item.scheduleId}`)
}

onMounted(() => {
  loadMonth(currentMonth.value)
})
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  align-items: center;
}
.date-cell {
  position: relative;
  min-height: 58px;
  cursor: pointer;
}
.date-cell.has-schedule {
  font-weight: bold;
}
.date-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.badge {
  background: #409eff;
  color: #fff;
  font-size: 11px;
  border-radius: 10px;
  padding: 0 5px;
  line-height: 17px;
}
.leave-cell {
  margin-top: 4px;
  font-size: 11px;
  color: #e6a23c;
  line-height: 1.3;
  word-break: break-all;
}
.leave-detail {
  margin-bottom: 12px;
  padding: 8px 12px;
  background: #fdf6ec;
  border-radius: 4px;
  font-size: 13px;
  color: #606266;
}
.empty-leave {
  color: #909399;
}
.error-text {
  color: #f56c6c;
  font-size: 13px;
  margin-right: 8px;
}
.error-block {
  text-align: center;
  padding: 20px 0;
}
.schedule-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.schedule-card {
  cursor: pointer;
}
.schedule-summary {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.schedule-info {
  display: flex;
  gap: 10px;
  align-items: center;
  flex-wrap: wrap;
}
.script-name {
  font-weight: 600;
  color: #303133;
}
.dm-name {
  color: #606266;
  font-size: 13px;
}
.empty-hint {
  color: #909399;
  text-align: center;
  padding: 40px 0;
}
</style>
