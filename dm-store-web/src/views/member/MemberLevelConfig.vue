<template>
  <div class="level-config">
    <el-card shadow="never">
      <template #header>
        <span>会员等级配置</span>
      </template>
      <el-table :data="configs" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="level" label="等级" width="80" />
        <el-table-column label="等级名称" width="140">
          <template #default="{ row }">
            <el-tag :type="levelTagType(row.level)" size="small">
              {{ row.name || MEMBER_LEVELS[row.level] || '未知' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="折扣率" min-width="200">
          <template #default="{ row }">
            <template v-if="editingId === row.configId">
              <el-input-number
                v-model="editForm.discountPercent"
                :min="0"
                :max="100"
                :precision="2"
                :step="1"
                style="width: 160px"
              />
              <span style="margin-left: 4px">%</span>
            </template>
            <template v-else>
              {{ discountDisplay(row.discountRate) }}
            </template>
          </template>
        </el-table-column>
        <el-table-column label="最低消费门槛" min-width="200">
          <template #default="{ row }">
            <template v-if="editingId === row.configId">
              <el-input-number
                v-model="editForm.minSpentYuan"
                :min="0"
                :precision="2"
                :step="10"
                style="width: 180px"
              />
              <span style="margin-left: 4px">元</span>
            </template>
            <template v-else>
              {{ formatMoney(row.minSpent) }}
            </template>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <template v-if="editingId === row.configId">
              <el-button size="small" type="primary" :loading="saving[row.configId]" @click="saveRow(row)">
                保存
              </el-button>
              <el-button size="small" @click="cancelEdit">取消</el-button>
            </template>
            <template v-else>
              <el-button size="small" type="primary" link @click="startEdit(row)">
                编辑
              </el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getLevelConfigs, updateLevelConfig } from '@/api/member'
import { formatMoney } from '@/utils/money'
import { MEMBER_LEVELS } from '@/utils/constants'

const configs = ref([])
const loading = ref(false)
const editingId = ref(null)
const saving = reactive({})

const editForm = reactive({
  discountPercent: 0,
  minSpentYuan: 0,
})

function discountDisplay(rate) {
  if (rate == null) return '-'
  // rate is stored as per-ten-thousand (万分比), display as percentage
  return (rate / 100).toFixed(2) + '%'
}

function levelTagType(level) {
  const map = { 1: 'info', 2: '', 3: 'warning', 4: 'danger' }
  return map[level] || 'info'
}

async function fetchConfigs() {
  loading.value = true
  try {
    const data = await getLevelConfigs()
    if (Array.isArray(data)) {
      configs.value = data
    } else if (data) {
      configs.value = data.list || data.records || []
    }
  } catch { /* handled */ } finally {
    loading.value = false
  }
}

function startEdit(row) {
  editingId.value = row.configId
  // Convert stored values to display/edit values
  editForm.discountPercent = (row.discountRate || 0) / 100
  editForm.minSpentYuan = (row.minSpent || 0) / 100
}

function cancelEdit() {
  editingId.value = null
}

async function saveRow(row) {
  saving[row.configId] = true
  try {
    // Convert edit values back to stored format
    await updateLevelConfig(row.configId, {
      discountRate: Math.round(editForm.discountPercent * 100),  // percentage * 100 = per-ten-thousand
      minSpent: Math.round(editForm.minSpentYuan * 100),          // yuan * 100 = cents
    })
    ElMessage.success('保存成功')
    editingId.value = null
    await fetchConfigs()
  } catch { /* handled */ } finally {
    saving[row.configId] = false
  }
}

onMounted(() => {
  fetchConfigs()
})
</script>

<style scoped>
.level-config {
  padding: 4px;
}
</style>
