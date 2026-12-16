<template>
  <div class="night-tier-editor">
    <div class="first-tier">
      <span class="tier-tag">第一档 *</span>
      <el-select v-model="first.dayOffset" class="offset" placeholder="起算日">
        <el-option label="开场当日" :value="0" />
        <el-option label="开场次日" :value="1" />
      </el-select>
      <el-time-picker
        v-model="first.startTime"
        format="HH:mm"
        value-format="HH:mm:ss"
        placeholder="起算时间"
        class="time"
      />
      <span class="sep">起</span>
      <el-input-number
        v-model="first.amount"
        :min="0"
        :precision="2"
        :step="1"
        :controls="false"
        placeholder="金额"
        class="amount"
      />
      <span class="sep">元</span>
    </div>
    <div class="hint">达到起算时间后按最高已达档发放，不累加。未到第一档不发。</div>

    <div class="more-row">
      <el-button text type="primary" @click="openDrawer">
        更多档位（{{ extraCount }}/2）
      </el-button>
      <span v-if="extraSummary" class="summary">{{ extraSummary }}</span>
      <span v-if="orderError" class="error">{{ orderError }}</span>
    </div>

    <el-drawer
      v-model="drawerVisible"
      title="更多修仙档位"
      size="440px"
      :before-close="handleBeforeClose"
    >
      <div class="drawer-body">
        <div class="drawer-top">
          <div class="first-summary">
            第一档：{{ firstText }}　{{ firstAmount ? '¥' + Number(firstAmount).toFixed(2) : '' }}
          </div>
        </div>

        <el-empty
          v-if="draftExtras.length === 0"
          description="尚未设置额外档位"
          :image-size="60"
        />

        <div v-for="(t, idx) in draftExtras" :key="t.tierNo" class="extra-tier">
          <div class="extra-head">
            <span class="tier-tag">第{{ t.tierNo }}档</span>
            <el-button
              v-if="t.tierNo === draftExtras.length + 1"
              text
              type="danger"
              size="small"
              @click="removeLastExtra"
            >
              删除本档
            </el-button>
          </div>
          <div class="extra-fields">
            <el-select v-model="t.dayOffset" class="offset">
              <el-option label="开场当日" :value="0" />
              <el-option label="开场次日" :value="1" />
            </el-select>
            <el-time-picker
              v-model="t.startTime"
              format="HH:mm"
              value-format="HH:mm:ss"
              placeholder="起算时间"
              class="time"
            />
            <span class="sep">起</span>
            <el-input-number
              v-model="t.amount"
              :min="0"
              :precision="2"
              :step="1"
              :controls="false"
              placeholder="金额"
              class="amount"
            />
            <span class="sep">元</span>
          </div>
          <div v-if="extraError(t)" class="field-error">{{ extraError(t) }}</div>
        </div>

        <el-button
          v-if="draftExtras.length < 2"
          type="primary"
          plain
          size="small"
          style="margin-top: 12px"
          @click="addExtra"
        >
          {{ draftExtras.length === 0 ? '添加第二档' : '添加第三档' }}
        </el-button>
      </div>
      <template #footer>
        <el-button @click="cancelDrawer">取消</el-button>
        <el-button type="primary" @click="confirmDrawer">确定</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
})
const emit = defineEmits(['update:modelValue'])

function defaultFirst() {
  return { tierNo: 1, dayOffset: 0, startTime: '', amount: null }
}

const tiers = ref(normalize(props.modelValue || []))

function normalize(list) {
  if (!list || list.length === 0) return [defaultFirst()]
  const sorted = [...list].sort((a, b) => a.tierNo - b.tierNo)
  if (!sorted.some((t) => t.tierNo === 1)) sorted.unshift(defaultFirst())
  return sorted
}

watch(
  () => props.modelValue,
  (val) => {
    const next = normalize(val || [])
    if (JSON.stringify(next) === JSON.stringify(tiers.value)) return
    tiers.value = next
  },
  { deep: true }
)

watch(
  tiers,
  (val) => {
    emit('update:modelValue', val.map((t) => ({ ...t })))
  },
  { deep: true }
)

const first = computed(() => tiers.value[0])

const drawerVisible = ref(false)
const draftExtras = ref([])
const draftDirty = ref(false)

function extraCount() {
  return tiers.value.length - 1
}

function extraSummary() {
  const ex = tiers.value.slice(1)
  if (ex.length === 0) return ''
  return ex
    .map((t) => {
      const day = t.dayOffset === 1 ? '次日' : '当日'
      const time = (t.startTime || '').slice(0, 5)
      const amt = t.amount != null ? Number(t.amount).toFixed(2) : ''
      return `${day} ${time} 起 ¥${amt}`
    })
    .join('，')
}

const firstText = computed(() => {
  const f = first.value
  const day = f.dayOffset === 1 ? '次日' : '当日'
  return `${day} ${(f.startTime || '').slice(0, 5) || '未填时间'}`
})

const firstAmount = computed(() => first.value.amount)

function secOf(t) {
  if (t.dayOffset == null || !t.startTime) return null
  const [h, m, s] = (t.startTime || '').split(':').map(Number)
  return t.dayOffset * 86400 + h * 3600 + m * 60 + (s || 0)
}

const orderError = computed(() => {
  const all = tiers.value.filter((t) => t.dayOffset != null && t.startTime)
  for (let i = 1; i < all.length; i++) {
    const prev = secOf(all[i - 1])
    const cur = secOf(all[i])
    if (prev != null && cur != null && cur <= prev) {
      return `第${all[i].tierNo}档起算点需晚于第${all[i - 1].tierNo}档`
    }
  }
  return ''
})

function openDrawer() {
  draftExtras.value = tiers.value.slice(1).map((t) => ({ ...t }))
  draftDirty.value = false
  drawerVisible.value = true
}

function watchDraft() {
  draftDirty.value = true
}

function addExtra() {
  if (draftExtras.value.length >= 2) return
  const tierNo = 2 + draftExtras.value.length
  draftExtras.value.push({ tierNo, dayOffset: 1, startTime: '', amount: null })
  draftDirty.value = true
}

function removeLastExtra() {
  draftExtras.value.pop()
  draftDirty.value = true
}

function extraError(t) {
  if (!t.dayOffset && t.dayOffset !== 0) return '请选择起算日'
  if (!t.startTime) return '请填写起算时间'
  if (t.amount == null || t.amount === '') return '请填写金额'
  return ''
}

function validateDraft() {
  for (const t of draftExtras.value) {
    const err = extraError(t)
    if (err) return { valid: false, message: `第${t.tierNo}档：${err}` }
  }
  const all = [first.value, ...draftExtras.value]
  for (let i = 1; i < all.length; i++) {
    const prev = secOf(all[i - 1])
    const cur = secOf(all[i])
    if (prev != null && cur != null && cur <= prev) {
      return { valid: false, message: `第${all[i].tierNo}档起算点需晚于第${all[i - 1].tierNo}档` }
    }
  }
  return { valid: true }
}

function confirmDrawer() {
  const r = validateDraft()
  if (!r.valid) {
    ElMessage.warning(r.message)
    return
  }
  tiers.value = [first.value, ...draftExtras.value.map((t) => ({ ...t }))]
  drawerVisible.value = false
}

function cancelDrawer() {
  drawerVisible.value = false
}

async function handleBeforeClose(done) {
  if (draftDirty.value && JSON.stringify(draftExtras.value) !== JSON.stringify(tiers.value.slice(1))) {
    try {
      await ElMessageBox.confirm('有未保存的档位修改，放弃这些修改？', '放弃确认', {
        type: 'warning',
        confirmButtonText: '放弃修改',
        cancelButtonText: '继续编辑',
      })
    } catch {
      done(false)
      return
    }
  }
  done(true)
}

/** 供父组件提交前校验第一档与整体 */
function validate() {
  const f = first.value
  if (!f.dayOffset && f.dayOffset !== 0) return { valid: false, message: '请选择第一档起算日' }
  if (!f.startTime) return { valid: false, message: '请填写第一档起算时间' }
  if (f.amount == null || f.amount === '') return { valid: false, message: '请填写第一档金额' }
  if (Number(f.amount) < 0) return { valid: false, message: '第一档金额不能为负数' }
  const r = validateDraft()
  if (!r.valid) return r
  return { valid: true }
}

defineExpose({ validate })
</script>

<style scoped>
.first-tier,
.extra-fields {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.tier-tag {
  color: #606266;
  font-size: 13px;
  font-weight: 600;
}
.offset {
  width: 110px;
}
.time {
  width: 120px;
}
.amount {
  width: 120px;
}
.sep {
  color: #909399;
  font-size: 13px;
}
.hint {
  color: #909399;
  font-size: 12px;
  margin-top: 4px;
}
.more-row {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.summary {
  color: #606266;
  font-size: 13px;
}
.error {
  color: #f56c6c;
  font-size: 12px;
}
.drawer-body {
  padding: 0 4px;
}
.drawer-top {
  padding: 8px 0 12px;
  border-bottom: 1px dashed #ebeef5;
  margin-bottom: 12px;
}
.first-summary {
  color: #606266;
  font-size: 13px;
}
.extra-tier {
  padding: 10px 0;
  border-bottom: 1px dashed #ebeef5;
}
.extra-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.field-error {
  color: #f56c6c;
  font-size: 12px;
  margin-top: 4px;
}
</style>
