<template>
  <div class="dm-script-skills-editor">
    <div v-for="(group, gi) in groups" :key="group.key" class="skill-row">
      <el-select
        v-model="group.scriptId"
        placeholder="选择剧本"
        filterable
        clearable
        class="script-select"
        @change="(v) => onScriptChange(gi, v)"
      >
        <el-option v-for="s in scriptOptions" :key="s.scriptId" :label="s.name" :value="s.scriptId" />
      </el-select>
      <el-select
        v-model="group.characterIds"
        multiple
        filterable
        collapse-tags
        collapse-tags-tooltip
        :disabled="!group.scriptId"
        placeholder="选择角色（至少一个）"
        class="char-select"
      >
        <el-option
          v-for="c in characterOptions(group.scriptId)"
          :key="c.characterId"
          :label="`${c.name}（${CHARACTER_ROLE_TYPES[c.roleType]}）`"
          :value="c.characterId"
        />
      </el-select>
      <el-button text type="danger" @click="removeGroup(gi)">移除本行</el-button>
    </div>

    <el-button type="primary" plain size="small" @click="addGroup">＋添加剧本</el-button>
    <div class="hint">
      已选择 {{ scriptCount }} 个剧本、{{ characterCount }} 个角色。仅勾选具体主角，才会出现在该主角的排班候选中。
    </div>
    <div v-if="lastError" class="error">{{ lastError }}</div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getScripts, getScriptDetail } from '@/api/script'
import { CHARACTER_ROLE_TYPES } from '@/utils/constants'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
})
const emit = defineEmits(['update:modelValue'])

let keySeq = 0
const scriptOptions = ref([])
const charCache = ref({})

const groups = ref(normalize(props.modelValue || []))

function normalize(list) {
  return (list || []).map((g) => ({
    key: ++keySeq,
    scriptId: g.scriptId || null,
    characterIds: Array.isArray(g.characterIds) ? [...g.characterIds] : [],
  }))
}

function sameContent(a, b) {
  if (a.length !== b.length) return false
  return a.every(
    (g, i) =>
      g.scriptId === b[i].scriptId &&
      JSON.stringify(g.characterIds) === JSON.stringify(b[i].characterIds)
  )
}

watch(
  () => props.modelValue,
  (val) => {
    const next = normalize(val || [])
    if (sameContent(next, groups.value)) return
    groups.value = next
  },
  { deep: true }
)

watch(
  groups,
  (val) => {
    emit(
      'update:modelValue',
      val.map((g) => ({ scriptId: g.scriptId, characterIds: [...g.characterIds] }))
    )
  },
  { deep: true }
)

const scriptCount = computed(() => new Set(groups.value.map((g) => g.scriptId).filter(Boolean)).size)
const characterCount = computed(
  () => new Set(groups.value.flatMap((g) => g.characterIds)).size
)
const lastError = ref('')

async function loadScripts() {
  try {
    const res = await getScripts({ page: 1, size: 999, status: 1 })
    scriptOptions.value = res.records || []
  } catch {
    scriptOptions.value = []
  }
}

function characterOptions(scriptId) {
  if (!scriptId) return []
  return charCache.value[scriptId] || []
}

async function loadCharacters(scriptId) {
  if (charCache.value[scriptId]) return charCache.value[scriptId]
  try {
    const detail = await getScriptDetail(scriptId)
    const chars = detail.characters || []
    charCache.value[scriptId] = chars
    return chars
  } catch {
    ElMessage.warning('角色加载失败，请重试')
    return []
  }
}

async function onScriptChange(gi, scriptId) {
  const group = groups.value[gi]
  if (!scriptId) {
    group.characterIds = []
    return
  }
  // 已有角色时切换剧本需确认
  if (group.characterIds.length > 0) {
    try {
      await ElMessageBox.confirm('切换剧本将清空该行已选角色，是否继续？', '清空确认', {
        type: 'warning',
        confirmButtonText: '清空并切换',
        cancelButtonText: '取消',
      })
    } catch {
      group.scriptId = null
      return
    }
  }
  group.characterIds = []
  const chars = await loadCharacters(scriptId)
  if (chars.length === 0) {
    ElMessage.warning('此剧本暂无角色，请先在剧本管理添加')
  }
}

function addGroup() {
  groups.value.push({ key: ++keySeq, scriptId: null, characterIds: [] })
}

function removeGroup(gi) {
  groups.value.splice(gi, 1)
}

function validate() {
  const seenScripts = new Set()
  const seenChars = new Set()
  for (let i = 0; i < groups.value.length; i++) {
    const g = groups.value[i]
    if (!g.scriptId) {
      return { valid: false, message: `第${i + 1}行未选择剧本` }
    }
    if (seenScripts.has(g.scriptId)) {
      return { valid: false, message: '同一剧本不能重复添加' }
    }
    seenScripts.add(g.scriptId)
    if (!g.characterIds.length) {
      return { valid: false, message: `第${i + 1}行请选择至少一个角色，或移除该剧本` }
    }
    for (const cid of g.characterIds) {
      if (seenChars.has(cid)) {
        return { valid: false, message: '同一角色不能重复选择' }
      }
      seenChars.add(cid)
    }
  }
  return { valid: true }
}

defineExpose({ validate })

loadScripts()
</script>

<style scoped>
.skill-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.script-select {
  width: 220px;
}
.char-select {
  flex: 1;
  min-width: 260px;
}
.hint {
  color: #909399;
  font-size: 12px;
  margin-top: 4px;
}
.error {
  color: #f56c6c;
  font-size: 12px;
  margin-top: 4px;
}
</style>
