<template>
  <div class="tiered-base-pay-config" v-loading="loading">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>阶梯式底薪配置</span>
          <span class="header-tip">按 DM 每月出场次数分档，匹配规则：取「最少场次 ≤ 当月场次」中最高档</span>
        </div>
      </template>

      <el-table :data="tiers" stripe border>
        <el-table-column label="档位" type="index" width="70" align="center" />
        <el-table-column label="最少出场场次" width="180">
          <template #default="{ row }">
            <el-input-number v-model="row.minSessions" :min="0" :step="1" controls-position="right" style="width: 140px" />
            <span class="unit">场</span>
          </template>
        </el-table-column>
        <el-table-column label="底薪金额(元)" width="200">
          <template #default="{ row }">
            <el-input-number v-model="row.basePay" :min="0" :precision="2" :step="100" style="width: 160px" />
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="200">
          <template #default="{ row }">
            <el-input v-model="row.remark" placeholder="如：基础档/进阶档/全勤档" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ $index }">
            <el-button type="danger" link size="small" @click="removeTier($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="actions">
        <el-button type="primary" plain size="small" @click="addTier">+ 新增档位</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
      </div>

      <el-alert
        class="example"
        type="info"
        :closable="false"
        show-icon
        title="示例"
        description="配置：0场→2000元、10场→3000元、20场→4000元。DM 当月出场 15 场，匹配「10场」档，底薪 3000 元。"
      />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getTieredBasePayConfig, saveTieredBasePayConfig } from '@/api/salary'

const loading = ref(false)
const saving = ref(false)
const tiers = ref([])

async function fetchConfig() {
  loading.value = true
  try {
    const data = await getTieredBasePayConfig()
    tiers.value = (data || []).map((t) => ({
      minSessions: t.minSessions ?? 0,
      basePay: Number(t.basePay || 0),
      remark: t.remark || '',
    }))
    if (tiers.value.length === 0) {
      addTier()
    }
  } catch {
    // handled by interceptor
  } finally {
    loading.value = false
  }
}

function addTier() {
  tiers.value.push({ minSessions: 0, basePay: 0, remark: '' })
}

function removeTier(index) {
  tiers.value.splice(index, 1)
}

async function handleSave() {
  if (tiers.value.length === 0) {
    ElMessage.warning('至少配置一档底薪')
    return
  }
  for (const t of tiers.value) {
    if (t.minSessions == null || t.basePay == null) {
      ElMessage.warning('请完整填写每档的最少场次与底薪金额')
      return
    }
  }
  saving.value = true
  try {
    await saveTieredBasePayConfig({
      tiers: tiers.value.map((t) => ({
        minSessions: t.minSessions,
        basePay: t.basePay,
        remark: t.remark || null,
      })),
    })
    ElMessage.success('配置保存成功')
    fetchConfig()
  } catch {
    // handled by interceptor
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  fetchConfig()
})
</script>

<style scoped>
.tiered-base-pay-config {
  max-width: 1000px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.header-tip {
  color: #909399;
  font-size: 12px;
}
.unit {
  margin-left: 6px;
  color: #909399;
}
.actions {
  margin-top: 16px;
  display: flex;
  gap: 12px;
}
.example {
  margin-top: 16px;
}
</style>
