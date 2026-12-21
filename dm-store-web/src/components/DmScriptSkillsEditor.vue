<template>
  <div class="dm-script-skills-editor">
    <div v-for="(row, ri) in rows" :key="row.key" class="skill-row-block">
      <div class="skill-row">
        <el-select
          :model-value="row.scriptId"
          placeholder="选择剧本"
          filterable
          remote
          clearable
          :remote-method="searchScripts"
          :loading="scriptLoading"
          class="script-select"
          @update:model-value="(v) => onScriptChange(row, v)"
        >
          <el-option
            v-for="s in displayScriptOptions"
            :key="s.scriptId"
            :label="s.name"
            :value="s.scriptId"
          />
          <el-option
            v-if="scriptHasMore"
            :value="LOAD_MORE_VALUE"
            :label="scriptLoading ? '加载中...' : '加载更多'"
            class="load-more-option"
          />
        </el-select>
        <el-select
          :model-value="row.selectedChars.map((c) => c.characterId)"
          multiple
          filterable
          collapse-tags
          collapse-tags-tooltip
          :disabled="!row.scriptId"
          :loading="row.charLoadState === 'loading'"
          placeholder="选择角色（至少一个）"
          class="char-select"
          @update:model-value="(ids) => onCharsChange(row, ids)"
        >
          <el-option
            v-for="c in row.charOptions"
            :key="c.characterId"
            :label="`${c.name}（${CHARACTER_ROLE_TYPES[c.roleType]}）`"
            :value="c.characterId"
            :disabled="isExistingCharacter(c.characterId)"
          />
        </el-select>
        <el-button text type="danger" @click="removeRow(ri)">移除本行</el-button>
      </div>
      <div v-if="row.charLoadState === 'error'" class="error">
        角色加载失败，请重试
        <el-button link type="primary" size="small" @click="loadCharacters(row)">重试</el-button>
      </div>
      <div
        v-else-if="row.charLoadState === 'loaded' && row.charOptions.length === 0"
        class="hint warn"
      >
        此剧本暂无角色，请先在剧本管理添加
      </div>
      <div v-if="row.selectedChars.length" class="char-rates">
        <div v-for="ch in row.selectedChars" :key="ch.characterId" class="char-rate">
          <span class="char-name">{{ ch.name }}</span>
          <el-rate
            v-model="ch.proficiency"
            :max="4"
            :texts="PROFICIENCY_TEXTS"
            show-text
          />
        </div>
      </div>
    </div>

    <el-button type="primary" plain size="small" @click="addRow">＋添加剧本</el-button>
    <div class="hint">
      会演全本请选择具体剧本；只会部分角色请在这里选择。
      <template v-if="rows.length">
        已选择 {{ scriptCount }} 个剧本、{{ characterCount }} 个角色。
      </template>
    </div>
    <div v-if="scriptError" class="error">
      剧本加载失败，请重试
    </div>
    <div v-if="lastError" class="error">{{ lastError }}</div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessageBox } from 'element-plus'
import { getScripts, getScriptDetail } from '@/api/script'
import { CHARACTER_ROLE_TYPES } from '@/utils/constants'

const props = defineProps({
  /** 已有技能明细（用于禁止重复新增同一具体角色技能；整本覆盖不算已有独立记录） */
  existingSkills: { type: Array, default: () => [] },
})

const LOAD_MORE_VALUE = '__LOAD_MORE__'
const PROFICIENCY_TEXTS = ['', '初学', '熟悉', '精通', '专家']
const SCRIPT_PAGE_SIZE = 20

let keySeq = 0
let scriptReqToken = 0

const rows = ref([])
const lastError = ref('')

const scriptOptions = ref([])
const scriptLoading = ref(false)
const scriptHasMore = ref(false)
const scriptPage = ref(1)
const scriptKeyword = ref('')
const scriptError = ref(false)

const existingCharacterIds = computed(() => {
  const set = new Set()
  for (const s of props.existingSkills || []) {
    if (Number(s.skillType) === 3 && s.characterId != null) {
      set.add(String(s.characterId))
    }
  }
  return set
})

const displayScriptOptions = computed(() => {
  const list = [...scriptOptions.value]
  const seen = new Set(list.map((s) => String(s.scriptId)))
  for (const row of rows.value) {
    if (row.scriptId && row.scriptName && !seen.has(String(row.scriptId))) {
      list.push({ scriptId: row.scriptId, name: row.scriptName })
      seen.add(String(row.scriptId))
    }
  }
  return list
})

const scriptCount = computed(
  () => new Set(rows.value.map((r) => r.scriptId).filter(Boolean).map(String)).size
)
const characterCount = computed(
  () =>
    new Set(
      rows.value.flatMap((r) => r.selectedChars.map((c) => `${r.scriptId}:${c.characterId}`))
    ).size
)

function isExistingCharacter(characterId) {
  return existingCharacterIds.value.has(String(characterId))
}

function findScriptName(scriptId) {
  const opt = displayScriptOptions.value.find((s) => String(s.scriptId) === String(scriptId))
  return opt ? opt.name : ''
}

async function fetchScriptsPage({ keyword = '', page = 1, append = false } = {}) {
  if (append) {
    if (scriptLoading.value || !scriptHasMore.value) return
  } else {
    scriptKeyword.value = keyword || ''
    scriptPage.value = 1
    scriptError.value = false
  }
  const token = append ? scriptReqToken : ++scriptReqToken
  scriptLoading.value = true
  try {
    const res = await getScripts({
      page,
      size: SCRIPT_PAGE_SIZE,
      status: 1,
      keyword: keyword || undefined,
    })
    if (token !== scriptReqToken) return
    if (append && keyword !== scriptKeyword.value) return
    const records = res.records || []
    if (append) {
      const seen = new Set(scriptOptions.value.map((s) => String(s.scriptId)))
      const next = records.filter((s) => !seen.has(String(s.scriptId)))
      scriptOptions.value = [...scriptOptions.value, ...next]
    } else {
      scriptOptions.value = records
    }
    scriptPage.value = page
    const total = Number(res.total || 0)
    scriptHasMore.value = scriptOptions.value.length < total
    scriptError.value = false
  } catch {
    if (token === scriptReqToken) {
      if (!append) {
        scriptOptions.value = []
        scriptHasMore.value = false
        scriptError.value = true
      }
    }
  } finally {
    if (token === scriptReqToken) {
      scriptLoading.value = false
    }
  }
}

function searchScripts(keyword) {
  fetchScriptsPage({ keyword, page: 1, append: false })
}

function loadMoreScripts() {
  fetchScriptsPage({ keyword: scriptKeyword.value, page: scriptPage.value + 1, append: true })
}

function addRow() {
  lastError.value = ''
  rows.value.push({
    key: ++keySeq,
    scriptId: null,
    scriptName: '',
    selectedChars: [],
    charOptions: [],
    charLoadState: 'idle',
    charLoadError: '',
    loadToken: 0,
  })
}

function removeRow(ri) {
  // 仅移除本次新增草稿，不调用删除接口
  rows.value.splice(ri, 1)
  lastError.value = ''
}

async function onScriptChange(row, newValue) {
  if (newValue === LOAD_MORE_VALUE) {
    loadMoreScripts()
    return
  }
  const nextId = newValue == null || newValue === '' ? null : newValue
  if (String(nextId ?? '') === String(row.scriptId ?? '')) return
  if (row.selectedChars.length > 0) {
    try {
      await ElMessageBox.confirm('切换剧本将清空该行已选角色和星级，是否继续？', '清空确认', {
        type: 'warning',
        confirmButtonText: '清空并切换',
        cancelButtonText: '取消',
      })
    } catch {
      // 取消切换：保持原剧本、角色及星级不变
      return
    }
  }
  row.scriptId = nextId
  row.scriptName = nextId ? findScriptName(nextId) : ''
  row.selectedChars = []
  row.charOptions = []
  row.charLoadState = 'idle'
  row.charLoadError = ''
  row.loadToken += 1
  lastError.value = ''
  if (nextId) {
    await loadCharacters(row)
  }
}

async function loadCharacters(row) {
  if (!row.scriptId) return
  const scriptId = row.scriptId
  const token = ++row.loadToken
  row.charLoadState = 'loading'
  row.charLoadError = ''
  try {
    const detail = await getScriptDetail(scriptId)
    if (row.loadToken !== token || String(row.scriptId) !== String(scriptId)) return
    row.charOptions = detail.characters || []
    row.charLoadState = 'loaded'
    const validIds = new Set(row.charOptions.map((c) => String(c.characterId)))
    row.selectedChars = row.selectedChars.filter((c) => validIds.has(String(c.characterId)))
  } catch {
    if (row.loadToken !== token || String(row.scriptId) !== String(scriptId)) return
    row.charOptions = []
    row.charLoadState = 'error'
    row.charLoadError = '角色加载失败'
  }
}

function onCharsChange(row, ids) {
  const nextIds = (ids || []).map(String)
  const oldMap = new Map(row.selectedChars.map((c) => [String(c.characterId), c]))
  const result = []
  for (const id of nextIds) {
    if (result.some((c) => String(c.characterId) === id)) continue
    const existing = oldMap.get(id)
    if (existing) {
      result.push(existing)
      continue
    }
    const opt = row.charOptions.find((c) => String(c.characterId) === id)
    if (!opt || isExistingCharacter(id)) continue
    result.push({
      characterId: opt.characterId,
      name: opt.name,
      roleType: opt.roleType,
      proficiency: 2,
    })
  }
  row.selectedChars = result
  lastError.value = ''
}

function validate() {
  const seenScripts = new Set()
  const seenChars = new Set()
  for (let i = 0; i < rows.value.length; i++) {
    const row = rows.value[i]
    if (!row.scriptId) {
      return { valid: false, message: `第${i + 1}行未选择剧本` }
    }
    if (seenScripts.has(String(row.scriptId))) {
      return { valid: false, message: '同一剧本不能重复添加' }
    }
    seenScripts.add(String(row.scriptId))
    if (!row.selectedChars.length) {
      return { valid: false, message: `第${i + 1}行请选择至少一个角色，或移除该剧本` }
    }
    for (const ch of row.selectedChars) {
      const key = `${row.scriptId}:${ch.characterId}`
      if (seenChars.has(key)) {
        return { valid: false, message: '同一角色不能重复选择' }
      }
      seenChars.add(key)
      if (isExistingCharacter(ch.characterId)) {
        return { valid: false, message: `角色「${ch.name}」已有具体角色技能，不能重复添加` }
      }
      const prof = Number(ch.proficiency)
      if (!Number.isInteger(prof) || prof < 1 || prof > 4) {
        return { valid: false, message: `角色「${ch.name}」熟练度需为 1-4 星` }
      }
    }
  }
  return { valid: true }
}

function buildItems() {
  const items = []
  for (const row of rows.value) {
    for (const ch of row.selectedChars) {
      items.push({
        refId: row.scriptId,
        characterId: ch.characterId,
        proficiency: Number(ch.proficiency),
      })
    }
  }
  return items
}

function reset() {
  rows.value = []
  lastError.value = ''
}

defineExpose({ validate, buildItems, reset })

fetchScriptsPage({ keyword: '', page: 1, append: false })
</script>

<style scoped>
.skill-row-block {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px;
  margin-bottom: 10px;
}
.skill-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.script-select {
  width: 200px;
}
.char-select {
  flex: 1;
  min-width: 240px;
}
.char-rates {
  margin-top: 8px;
  padding-left: 4px;
}
.char-rate {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 4px;
}
.char-name {
  width: 120px;
  color: #606266;
  font-size: 13px;
  flex-shrink: 0;
}
.hint {
  color: #909399;
  font-size: 12px;
  margin-top: 6px;
}
.hint.warn {
  color: #e6a23c;
}
.error {
  color: #f56c6c;
  font-size: 12px;
  margin-top: 6px;
}
</style>
