<template>
  <div class="schedule-detail" v-loading="loading">
    <el-page-header @back="$router.back()" content="排班详情" style="margin-bottom: 16px" />

    <el-card v-if="detail">
      <template #header>
        <div class="card-header">
          <span>{{ detail.scriptName || '未命名剧本' }}</span>
          <div>
            <el-button type="primary" size="small" @click="handleEdit">编辑</el-button>
            <el-button type="danger" size="small" @click="handleDelete">删除</el-button>
          </div>
        </div>
      </template>

      <el-descriptions :column="2" border>
        <el-descriptions-item label="剧本">{{ detail.scriptName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="排班日期">{{ detail.scheduleDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ detail.startTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="预计结束">{{ detail.endTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="实际结束">{{ detail.actualEndTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="玩家人数">{{ detail.playerCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="房间">{{ detail.roomName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="是否修仙">
          <el-tag :type="detail.isNightShift ? 'warning' : 'info'" size="small">
            {{ detail.isNightShift ? '是' : '否' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="修仙加收">
          {{ detail.isNightShift ? ('¥' + detail.nightExtra) : '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag size="small">{{ detail.statusName || SCHEDULE_STATUS[detail.status] || '-' }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ detail.remark || '-' }}</el-descriptions-item>
      </el-descriptions>

      <el-divider content-position="left">角色分配</el-divider>
      <el-table v-if="hasCharacterAssignments" :data="detail.characterAssignments" stripe border>
        <el-table-column label="角色名" prop="characterName" min-width="140" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="roleTagType(row.roleType)">
              {{ CHARACTER_ROLE_TYPES[row.roleType] || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="担任DM" prop="dmName" min-width="140" />
      </el-table>
      <el-descriptions v-else :column="3" border>
        <el-descriptions-item label="主角DM">{{ detail.leadDmName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="配角DM">{{ (detail.supportDmNames || []).join('、') || '-' }}</el-descriptions-item>
        <el-descriptions-item label="客串DM">{{ (detail.cameoDmNames || []).join('、') || '-' }}</el-descriptions-item>
      </el-descriptions>

      <div class="meta-footer">
        <span>创建时间：{{ detail.createdAt || '-' }}</span>
        <span>更新时间：{{ detail.updatedAt || '-' }}</span>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getScheduleDetail, deleteSchedule } from '@/api/schedule'
import { SCHEDULE_STATUS, CHARACTER_ROLE_TYPES } from '@/utils/constants'

const route = useRoute()
const router = useRouter()
const scheduleId = route.params.id

const loading = ref(false)
const detail = ref(null)

const hasCharacterAssignments = computed(
  () => detail.value?.characterAssignments && detail.value.characterAssignments.length > 0
)

function roleTagType(roleType) {
  const map = { 1: 'danger', 2: 'warning', 3: 'info' }
  return map[roleType] || 'info'
}

async function fetchDetail() {
  loading.value = true
  try {
    detail.value = await getScheduleDetail(scheduleId)
  } catch {
    // handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleEdit() {
  router.push({ path: '/schedules/create', query: { id: scheduleId } })
}

async function handleDelete() {
  try {
    await ElMessageBox.confirm('确定删除该排班吗？删除后不可恢复。', '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await deleteSchedule(scheduleId)
    ElMessage.success('已删除')
    router.push('/schedules')
  } catch {
    // handled by interceptor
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
.meta-footer {
  margin-top: 16px;
  display: flex;
  gap: 24px;
  color: #909399;
  font-size: 12px;
}
</style>
