<template>
  <el-dialog
    v-model="visible"
    width="680px"
    top="9vh"
    :show-close="false"
    append-to-body
    class="search-dialog"
    @closed="handleClosed"
  >
    <div class="search-box">
      <el-icon class="search-icon"><Search /></el-icon>
      <input
        ref="inputRef"
        v-model="query"
        class="search-input"
        placeholder="搜索文档标题与正文…"
        autocomplete="off"
        @keydown="handleKeydown"
      />
      <el-icon v-if="loading" class="is-loading loading-icon"><Loading /></el-icon>
      <button class="esc-btn" @click="visible = false">ESC</button>
    </div>

    <div class="search-options">
      <label v-if="currentSpaceId" class="scope-check">
        <input type="checkbox" v-model="onlyCurrent" />
        <span>仅在「{{ currentSpaceName || '当前空间' }}」中搜索</span>
      </label>
      <span v-else class="scope-hint">搜索你有权限访问的全部空间</span>
      <span v-if="searched && query.trim()" class="result-count">{{ results.length }} 条结果</span>
    </div>

    <div class="search-body">
      <div v-if="!query.trim()" class="search-placeholder">
        <div class="placeholder-icon"><el-icon><Search /></el-icon></div>
        <p class="placeholder-title">在团队知识里找答案</p>
        <p class="placeholder-desc">输入文档标题或正文中的关键词，支持中文与英文。结果仅包含你有权限访问的文档。</p>
      </div>

      <div v-else-if="searched && !loading && !results.length" class="search-placeholder">
        <div class="placeholder-icon muted"><el-icon><DocumentDelete /></el-icon></div>
        <p class="placeholder-title">没有找到相关文档</p>
        <p class="placeholder-desc">试试更短的关键词，或关闭「仅当前空间」扩大搜索范围。</p>
      </div>

      <div v-else class="result-list">
        <button
          v-for="(item, index) in results"
          :key="item.docId"
          class="result-item"
          :class="{ active: index === activeIndex }"
          @mouseenter="activeIndex = index"
          @click="openResult(item)"
        >
          <span class="result-icon"><el-icon><Document /></el-icon></span>
          <span class="result-main">
            <span class="result-title" v-html="highlightText(item.title, query)"></span>
            <span class="result-snippet" v-html="highlightText(item.snippet, query)"></span>
            <span class="result-meta">
              <span class="meta-space">{{ item.spaceName }}</span>
              <i></i>
              <span>{{ item.updatedByName }} 更新于 {{ relativeTime(item.updatedAt) }}</span>
            </span>
          </span>
          <el-icon class="result-arrow"><Right /></el-icon>
        </button>
      </div>
    </div>

    <div class="search-foot">
      <span><kbd>↑</kbd><kbd>↓</kbd> 选择</span>
      <span><kbd>Enter</kbd> 打开</span>
      <span><kbd>Esc</kbd> 关闭</span>
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Document, DocumentDelete, Loading, Right, Search } from '@element-plus/icons-vue'
import { useWorkspaceStore } from '../stores/workspace'
import * as api from '../api'
import { highlightText, relativeTime } from '../utils/format'

const route = useRoute()
const router = useRouter()
const ws = useWorkspaceStore()

const inputRef = ref()
const query = ref('')
const results = ref([])
const loading = ref(false)
const searched = ref(false)
const onlyCurrent = ref(false)
const activeIndex = ref(0)

let debounceTimer = null
let requestSeq = 0

const visible = computed({
  get: () => ws.searchOpen,
  set: (value) => { ws.searchOpen = value },
})

const currentSpaceId = computed(() => Number(route.params.spaceId) || null)
const currentSpaceName = computed(() => ws.findSpace(currentSpaceId.value)?.name || '')

watch(visible, async (open) => {
  if (!open) return
  query.value = ''
  results.value = []
  searched.value = false
  onlyCurrent.value = false
  loading.value = false
  activeIndex.value = 0
  await nextTick()
  inputRef.value?.focus()
})

watch([query, onlyCurrent], () => {
  clearTimeout(debounceTimer)
  debounceTimer = setTimeout(runSearch, 260)
})

async function runSearch() {
  const text = query.value.trim()
  const seq = ++requestSeq
  if (!text) {
    results.value = []
    searched.value = false
    loading.value = false
    return
  }
  loading.value = true
  try {
    const params = { searchText: text }
    if (onlyCurrent.value && currentSpaceId.value) params.spaceId = currentSpaceId.value
    const res = await api.searchDocs(params)
    if (seq !== requestSeq) return
    results.value = res.data || []
    searched.value = true
    activeIndex.value = 0
  } catch (error) {
    if (seq !== requestSeq) return
    results.value = []
    searched.value = true
    if (error.config?.silent) {
      // 静默搜索失败时保持空结果，不打断输入
    }
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function handleKeydown(event) {
  if (event.key === 'Escape') {
    visible.value = false
    return
  }
  if (!results.value.length) return
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    activeIndex.value = (activeIndex.value + 1) % results.value.length
  } else if (event.key === 'ArrowUp') {
    event.preventDefault()
    activeIndex.value = (activeIndex.value - 1 + results.value.length) % results.value.length
  } else if (event.key === 'Enter') {
    event.preventDefault()
    const item = results.value[activeIndex.value]
    if (item) openResult(item)
  }
}

function openResult(item) {
  ws.searchOpen = false
  router.push(`/app/spaces/${item.spaceId}/docs/${item.docId}`)
}

function handleClosed() {
  clearTimeout(debounceTimer)
  requestSeq++
  loading.value = false
}

onBeforeUnmount(() => clearTimeout(debounceTimer))
</script>

<style scoped>
.search-box {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 6px 14px;
  border-bottom: 1px solid var(--line);
}

.search-icon {
  font-size: 20px;
  color: var(--accent);
  flex-shrink: 0;
}

.search-input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 18px;
  color: var(--text);
  line-height: 1.6;
}

.search-input::placeholder {
  color: var(--text-3);
  font-weight: 400;
}

.loading-icon {
  color: var(--accent);
  font-size: 16px;
}

.esc-btn {
  border: 1px solid var(--line);
  background: var(--paper);
  color: var(--text-3);
  border-radius: 5px;
  font-size: 10px;
  letter-spacing: 0.06em;
  padding: 2px 6px;
}

.search-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 34px;
  padding: 6px 2px 2px;
  font-size: 12.5px;
  color: var(--text-3);
}

.scope-check {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  cursor: pointer;
  user-select: none;
}

.scope-check input {
  accent-color: var(--accent);
  width: 14px;
  height: 14px;
}

.result-count {
  color: var(--text-3);
}

.search-body {
  height: min(52vh, 430px);
  overflow-y: auto;
  margin-top: 6px;
  padding-right: 2px;
}

.search-placeholder {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 20px 50px;
}

.placeholder-icon {
  width: 52px;
  height: 52px;
  border-radius: 15px;
  background: var(--accent-soft);
  color: var(--accent);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  margin-bottom: 14px;
}

.placeholder-icon.muted {
  background: var(--paper-2);
  color: var(--text-3);
}

.placeholder-title {
  margin: 0 0 6px;
  font-family: var(--font-serif);
  font-size: 17px;
  font-weight: 700;
  color: var(--text);
}

.placeholder-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.75;
  color: var(--text-3);
  max-width: 380px;
}

.result-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.result-item {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  width: 100%;
  border: none;
  background: transparent;
  text-align: left;
  padding: 11px 10px;
  border-radius: 10px;
  transition: background 0.12s;
}

.result-item.active {
  background: var(--accent-softer);
}

.result-icon {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: var(--paper-2);
  color: var(--text-2);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 1px;
}

.result-item.active .result-icon {
  background: var(--accent-soft);
  color: var(--accent-dark);
}

.result-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.result-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.result-snippet {
  font-size: 12.5px;
  color: var(--text-2);
  line-height: 1.65;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.result-meta {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 11.5px;
  color: var(--text-3);
  margin-top: 1px;
}

.result-meta i {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: var(--text-3);
}

.result-arrow {
  color: var(--text-3);
  opacity: 0;
  margin-top: 8px;
  transition: opacity 0.12s, transform 0.12s;
}

.result-item.active .result-arrow {
  opacity: 1;
  transform: translateX(2px);
  color: var(--accent);
}

.search-foot {
  display: flex;
  align-items: center;
  gap: 16px;
  border-top: 1px solid var(--line);
  padding-top: 10px;
  margin-top: 6px;
  font-size: 11.5px;
  color: var(--text-3);
}

kbd {
  display: inline-block;
  font-family: var(--font-sans);
  font-size: 10.5px;
  background: var(--paper-2);
  border: 1px solid var(--line);
  border-bottom-width: 2px;
  border-radius: 4px;
  padding: 0 5px;
  margin-right: 3px;
  color: var(--text-2);
}

:deep(mark) {
  background: rgba(197, 103, 67, 0.22);
  color: var(--accent-dark);
  border-radius: 3px;
  padding: 0 1px;
}
</style>

<style>
.search-dialog .el-dialog__header {
  display: none;
}

.search-dialog .el-dialog__body {
  padding: 18px 22px 16px;
}
</style>