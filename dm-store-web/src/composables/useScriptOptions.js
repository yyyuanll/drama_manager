import { ref } from 'vue'
import { getScripts } from '@/api/script'

const PAGE_SIZE = 20

/**
 * 启用剧本远程搜索分页：列表滚动到底部时自动加载下一页（配合 el-select 的 end-reached 事件），
 * 不显示“加载更多”选项。
 */
export function useScriptOptions() {
  const options = ref([])
  const loading = ref(false)
  const hasMore = ref(false)
  const error = ref(false)
  const page = ref(1)
  const keyword = ref('')

  let reqToken = 0

  async function fetchPage({ keyword: kw = '', page: p = 1, append = false } = {}) {
    if (append) {
      if (loading.value || !hasMore.value) return
    } else {
      keyword.value = kw || ''
      page.value = 1
      error.value = false
    }
    const token = append ? reqToken : ++reqToken
    loading.value = true
    try {
      const res = await getScripts({
        page: p,
        size: PAGE_SIZE,
        status: 1,
        keyword: kw || undefined,
      })
      if (token !== reqToken) return
      if (append && kw !== keyword.value) return
      const records = res.records || []
      if (append) {
        const seen = new Set(options.value.map((s) => String(s.scriptId)))
        options.value = [
          ...options.value,
          ...records.filter((s) => !seen.has(String(s.scriptId))),
        ]
      } else {
        options.value = records
      }
      page.value = p
      const total = Number(res.total || 0)
      hasMore.value = options.value.length < total
      error.value = false
    } catch {
      if (token === reqToken) {
        if (!append) {
          options.value = []
          hasMore.value = false
          error.value = true
        }
      }
    } finally {
      if (token === reqToken) {
        loading.value = false
      }
    }
  }

  function search(kw) {
    fetchPage({ keyword: kw, page: 1, append: false })
  }

  function loadMore() {
    if (loading.value || !hasMore.value) return
    fetchPage({ keyword: keyword.value, page: page.value + 1, append: true })
  }

  function reset() {
    reqToken += 1
    options.value = []
    loading.value = false
    hasMore.value = false
    error.value = false
    page.value = 1
    keyword.value = ''
  }

  return {
    options,
    loading,
    hasMore,
    error,
    fetchPage,
    search,
    loadMore,
    reset,
  }
}
