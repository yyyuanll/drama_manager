<template>
  <div class="schedule-calendar">
    <el-card>
      <div class="toolbar">
        <el-date-picker
          v-model="currentMonth"
          type="month"
          placeholder="选择月份"
          format="YYYY-MM"
          value-format="YYYY-MM"
          @change="handleMonthChange"
        />
        <el-button type="primary" @click="handleCreate">创建排班</el-button>
      </div>
    </el-card>

    <el-card style="margin-top: 16px">
      <el-calendar v-model="selectedDate" @update:model-value="handleDateChange">
        <template #date-cell="{ data }">
          <div class="date-cell" :class="{ 'has-schedule': scheduleCount(data.day) > 0 }">
            <span>{{ data.day.split('-').pop() }}</span>
            <span v-if="scheduleCount(data.day) > 0" class="badge">
              {{ scheduleCount(data.day) }}
            </span>
          </div>
        </template>
      </el-calendar>
    </el-card>

    <el-card style="margin-top: 16px" v-if="selectedDate">
      <template #header>
        <span>{{ selectedDate }} 排班列表 (共 {{ dailySchedules.length }} 条)</span>
      </template>
      <div v-if="dailySchedules.length === 0" class="empty-hint">暂无排班</div>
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
import { getScheduleCalendar } from '@/api/schedule'

const router = useRouter()

const currentMonth = ref(dayjs().format('YYYY-MM'))
const selectedDate = ref(dayjs().format('YYYY-MM-DD'))
const schedules = ref([])
const loading = ref(false)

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

function scheduleCount(day) {
  return schedules.value.filter((s) => scheduleOccursOn(s, day)).length
}

async function fetchSchedules() {
  loading.value = true
  try {
    const [y, m] = currentMonth.value.split('-')
    const res = await getScheduleCalendar({ year: Number(y), month: Number(m) })
    schedules.value = res || []
  } catch {
    // handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleMonthChange() {
  selectedDate.value = ''
  fetchSchedules()
}

function handleDateChange(date) {
  selectedDate.value = dayjs(date).format('YYYY-MM-DD')
}

function handleCreate() {
  router.push('/schedules/create')
}

function goDetail(item) {
  router.push(`/schedules/${item.scheduleId}`)
}

onMounted(() => {
  fetchSchedules()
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
  min-height: 40px;
  cursor: pointer;
}
.date-cell.has-schedule {
  font-weight: bold;
}
.badge {
  position: absolute;
  top: 2px;
  right: 6px;
  background: #409eff;
  color: #fff;
  font-size: 11px;
  border-radius: 10px;
  padding: 0 5px;
  line-height: 17px;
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
