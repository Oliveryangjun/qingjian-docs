<template>
  <el-dialog
    v-model="visible"
    title="历史版本"
    width="920px"
    top="6vh"
    append-to-body
    class="version-dialog"
    @closed="handleClosed"
  >
    <div class="version-body">
      <aside class="version-list" v-loading="loadingList">
        <div class="list-head">
          <div class="list-head-top">
            <el-checkbox
              :model-value="allSelectableSelected"
              :indeterminate="partiallySelected"
              :disabled="!selectableVersions.length || deleting"
              @change="toggleSelectAll"
            >全选</el-checkbox>
            <span class="list-count">共 {{ versions.length }} 个版本</span>
          </div>
          <div class="list-head-actions">
            <span class="selected-hint">{{ selectedNos.length ? `已选 ${selectedNos.length} 个` : '可勾选多个历史版本' }}</span>
            <el-button
              type="danger"
              plain
              size="small"
              :disabled="!selectedNos.length || deleting"
              :loading="deleting"
              @click="deleteSelected"
            >删除所选</el-button>
          </div>
        </div>
        <div
          v-for="version in versions"
          :key="version.versionNo"
          class="version-row"
          :class="{ active: selectedNo === version.versionNo, checked: isSelected(version) }"
          @click="selectVersion(version)"
        >
          <span class="v-check" @click.stop>
            <el-checkbox
              :model-value="isSelected(version)"
              :disabled="version.versionNo === currentVersion || deleting"
              :title="version.versionNo === currentVersion ? '当前版本不可删除' : '勾选后可批量删除'"
              @change="(checked) => toggleVersion(version, checked)"
            />
          </span>
          <div class="v-main">
            <div class="v-top">
              <span class="v-no">v{{ version.versionNo }}</span>
              <span class="v-type" :class="version.changeType.toLowerCase()">{{ changeLabel(version.changeType) }}</span>
              <span v-if="version.versionNo === currentVersion" class="v-current">当前</span>
            </div>
            <div class="v-title">{{ version.title || '未命名文档' }}</div>
            <div class="v-meta">{{ version.createdByName }} · {{ relativeTime(version.createdAt) }}</div>
            <div v-if="version.changeNote" class="v-note">{{ version.changeNote }}</div>
          </div>
        </div>
        <div v-if="!loadingList && !versions.length" class="v-empty">还没有历史版本</div>
      </aside>

      <section class="version-preview" v-loading="loadingDetail">
        <template v-if="selectedDetail">
          <div class="preview-head">
            <div class="preview-info">
              <div class="preview-title-line">
                <h3>{{ selectedDetail.title || '未命名文档' }}</h3>
                <span class="v-no big">v{{ selectedDetail.versionNo }}</span>
              </div>
              <p>{{ selectedDetail.createdByName }} 保存于 {{ formatTime(selectedDetail.createdAt) }} · 约 {{ (selectedDetail.content || '').length }} 字</p>
            </div>
            <div class="tab-switch">
              <button :class="{ active: tab === 'diff' }" @click="tab = 'diff'">差异对比</button>
              <button :class="{ active: tab === 'content' }" @click="tab = 'content'">版本内容</button>
            </div>
          </div>

          <div class="preview-body">
            <template v-if="tab === 'diff'">
              <div class="diff-legend">
                <span class="legend removed">删除</span>
                <span class="legend added">新增</span>
                <span class="legend-hint">对比基准：编辑器中的当前内容（含标题）</span>
              </div>
              <div v-if="!hasChanges" class="no-diff">
                <el-icon><CircleCheck /></el-icon>
                <span>此版本与当前内容一致</span>
              </div>
              <div v-else class="diff-view">
                <template v-for="(part, i) in diffParts" :key="i">
                  <div
                    v-for="(line, j) in part.lines"
                    :key="`${i}-${j}`"
                    class="diff-line"
                    :class="{ added: part.added, removed: part.removed, empty: line === '' }"
                  >
                    <span class="diff-sign">{{ part.added ? '+' : part.removed ? '-' : ' ' }}</span>
                    <span class="diff-text">{{ line || ' ' }}</span>
                  </div>
                </template>
              </div>
            </template>

            <div v-else class="version-content">
              <h1 class="doc-preview-title">{{ selectedDetail.title || '未命名文档' }}</h1>
              <div class="markdown-body" v-html="renderedVersion"></div>
              <p v-if="!selectedDetail.content" class="blank-tip">这个版本没有正文内容。</p>
            </div>
          </div>
        </template>
        <div v-else class="preview-empty">选择左侧版本查看内容与差异</div>
      </section>
    </div>

    <template #footer>
      <div class="version-footer">
        <span>回滚会生成一条新的版本记录，不会丢失任何历史</span>
        <div class="footer-actions">
          <el-button @click="visible = false">关闭</el-button>
          <el-button
            type="primary"
            :disabled="!selectedDetail || selectedDetail.versionNo === currentVersion"
            :loading="rollingBack"
            @click="rollback"
          >回滚到此版本</el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { CircleCheck } from '@element-plus/icons-vue'
import { diffLines } from 'diff'
import * as api from '../api'
import { CHANGE_TYPE_LABELS, formatTime, isCancel, relativeTime } from '../utils/format'
import { renderMarkdown } from '../utils/markdown'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  docId: { type: [Number, String], default: null },
  currentTitle: { type: String, default: '' },
  currentContent: { type: String, default: '' },
  currentVersion: { type: Number, default: 1 },
})
const emit = defineEmits(['update:modelValue', 'rolled-back'])

const loadingList = ref(false)
const loadingDetail = ref(false)
const rollingBack = ref(false)
const deleting = ref(false)
const versions = ref([])
const selectedNos = ref([])
const selectedNo = ref(null)
const selectedDetail = ref(null)
const tab = ref('diff')

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value),
})

const diffParts = computed(() => {
  if (!selectedDetail.value) return []
  const oldText = `# ${selectedDetail.value.title || ''}\n\n${selectedDetail.value.content || ''}`
  const newText = `# ${props.currentTitle || ''}\n\n${props.currentContent || ''}`
  return diffLines(oldText, newText).map((part) => ({
    added: Boolean(part.added),
    removed: Boolean(part.removed),
    lines: part.value.replace(/\n$/, '').split('\n'),
  }))
})

const hasChanges = computed(() => diffParts.value.some((part) => part.added || part.removed))
const renderedVersion = computed(() => renderMarkdown(selectedDetail.value?.content || ''))
const selectableVersions = computed(() => versions.value.filter((version) => version.versionNo !== props.currentVersion))
const allSelectableSelected = computed(() => selectableVersions.value.length > 0
  && selectableVersions.value.every((version) => selectedNos.value.includes(version.versionNo)))
const partiallySelected = computed(() => selectedNos.value.length > 0 && !allSelectableSelected.value)

function changeLabel(type) {
  return CHANGE_TYPE_LABELS[type] || type
}

function isSelected(version) {
  return selectedNos.value.includes(version.versionNo)
}

function toggleVersion(version, checked) {
  if (version.versionNo === props.currentVersion) return
  if (checked) {
    if (!selectedNos.value.includes(version.versionNo)) selectedNos.value.push(version.versionNo)
  } else {
    selectedNos.value = selectedNos.value.filter((versionNo) => versionNo !== version.versionNo)
  }
}

function toggleSelectAll(checked) {
  selectedNos.value = checked ? selectableVersions.value.map((version) => version.versionNo) : []
}

async function loadVersions(preferredNo = null) {
  if (!props.docId) return
  loadingList.value = true
  versions.value = []
  selectedNos.value = []
  selectedNo.value = null
  selectedDetail.value = null
  tab.value = 'diff'
  try {
    const res = await api.listVersions(props.docId)
    versions.value = res.data || []
    const target = versions.value.find((version) => version.versionNo === preferredNo) || versions.value[0]
    if (target) {
      await selectVersion(target)
    }
  } catch {
    versions.value = []
  } finally {
    loadingList.value = false
  }
}

async function deleteSelected() {
  if (!selectedNos.value.length || deleting.value) return
  const versionNos = [...selectedNos.value].sort((a, b) => b - a)
  const label = versionNos.slice(0, 8).map((versionNo) => `v${versionNo}`).join('、')
    + (versionNos.length > 8 ? ` 等 ${versionNos.length} 个` : '')
  try {
    await ElMessageBox.confirm(
      `确认删除选中的 ${versionNos.length} 个历史版本（${label}）吗？删除后不可恢复，不会影响当前文档内容。`,
      '删除历史版本',
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' },
    )
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  deleting.value = true
  try {
    const res = await api.deleteVersions(props.docId, versionNos)
    const deletedSet = new Set(versionNos)
    const keepNo = selectedNo.value && !deletedSet.has(selectedNo.value) ? selectedNo.value : null
    ElMessage.success(`已删除 ${res.data ?? versionNos.length} 个历史版本`)
    await loadVersions(keepNo)
  } catch {
    // 拦截器已提示
  } finally {
    deleting.value = false
  }
}

async function selectVersion(version) {
  selectedNo.value = version.versionNo
  tab.value = 'diff'
  loadingDetail.value = true
  try {
    const res = await api.getVersion(props.docId, version.versionNo)
    if (selectedNo.value === version.versionNo) {
      selectedDetail.value = res.data
    }
  } catch {
    selectedDetail.value = null
  } finally {
    loadingDetail.value = false
  }
}

async function rollback() {
  if (!selectedDetail.value) return
  const versionNo = selectedDetail.value.versionNo
  try {
    await ElMessageBox.confirm(
      `回滚后，文档当前内容将被替换为 v${versionNo} 的快照，并生成一条新的回滚记录。确认回滚吗？`,
      '回滚版本',
      { type: 'warning', confirmButtonText: '确认回滚', cancelButtonText: '取消' },
    )
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  rollingBack.value = true
  try {
    const res = await api.rollbackDoc(props.docId, versionNo)
    emit('rolled-back', res.data)
    visible.value = false
    ElMessage.success(`已回滚到 v${versionNo}`)
  } catch {
    // 拦截器已提示
  } finally {
    rollingBack.value = false
  }
}

function handleClosed() {
  versions.value = []
  selectedNos.value = []
  selectedNo.value = null
  selectedDetail.value = null
  tab.value = 'diff'
}

watch(
  () => [props.modelValue, props.docId],
  ([open]) => {
    if (open) loadVersions()
  },
)
</script>

<style scoped>
.version-body {
  display: flex;
  height: min(66vh, 620px);
  border: 1px solid var(--line);
  border-radius: 12px;
  overflow: hidden;
  background: #fffefa;
}

.version-list {
  width: 252px;
  flex-shrink: 0;
  border-right: 1px solid var(--line);
  background: #f8f5ee;
  overflow-y: auto;
  padding: 8px;
}

.list-head {
  padding: 4px 8px 8px;
  font-size: 11.5px;
  letter-spacing: 0.06em;
  color: var(--text-3);
}

.list-head-top,
.list-head-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.list-head-top {
  min-height: 24px;
}

.list-head-top :deep(.el-checkbox) {
  height: 22px;
  margin-right: 0;
}

.list-head-top :deep(.el-checkbox__label) {
  font-size: 11.5px;
  color: var(--text-2);
}

.list-count {
  white-space: nowrap;
}

.list-head-actions {
  margin-top: 6px;
}

.selected-hint {
  font-size: 11px;
  color: var(--text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.version-row {
  width: 100%;
  display: flex;
  align-items: flex-start;
  gap: 7px;
  border: 1px solid transparent;
  background: transparent;
  border-radius: 9px;
  padding: 9px 8px 9px 6px;
  text-align: left;
  margin-bottom: 3px;
  cursor: pointer;
  transition: background 0.14s, border-color 0.14s;
}

.version-row.checked {
  background: rgba(197, 103, 67, 0.06);
}

.version-row:hover {
  background: rgba(255, 255, 255, 0.7);
}

.version-row.active {
  background: #fffefa;
  border-color: var(--accent);
  box-shadow: 0 3px 12px rgba(197, 103, 67, 0.12);
}

.v-check {
  flex-shrink: 0;
  padding-top: 1px;
}

.v-check :deep(.el-checkbox) {
  height: 16px;
  margin-right: 0;
}

.v-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.v-top {
  display: flex;
  align-items: center;
  gap: 6px;
}

.v-no {
  font-family: var(--font-mono);
  font-size: 12px;
  font-weight: 700;
  color: var(--text);
}

.v-no.big {
  font-size: 12.5px;
  background: var(--paper-2);
  padding: 1px 7px;
  border-radius: 5px;
  color: var(--text-2);
}

.v-type {
  font-size: 10.5px;
  font-weight: 600;
  padding: 1px 6px;
  border-radius: 4px;
  background: #e9edeb;
  color: var(--text-2);
}

.v-type.create { background: var(--green-soft); color: var(--green); }
.v-type.edit { background: var(--blue-soft); color: var(--blue); }
.v-type.rollback { background: var(--amber-soft); color: var(--amber); }

.v-current {
  margin-left: auto;
  font-size: 10px;
  font-weight: 600;
  color: var(--accent-dark);
  background: var(--accent-soft);
  padding: 1px 6px;
  border-radius: 4px;
}

.v-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.v-meta {
  font-size: 11.5px;
  color: var(--text-3);
}

.v-note {
  font-size: 11.5px;
  color: var(--amber);
}

.v-empty {
  padding: 30px 10px;
  text-align: center;
  font-size: 12.5px;
  color: var(--text-3);
}

.version-preview {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.preview-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 18px;
  border-bottom: 1px solid var(--line);
  flex-shrink: 0;
}

.preview-info {
  min-width: 0;
}

.preview-title-line {
  display: flex;
  align-items: center;
  gap: 8px;
}

.preview-title-line h3 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.preview-info p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--text-3);
}

.tab-switch {
  display: inline-flex;
  background: var(--paper-2);
  border-radius: 8px;
  padding: 3px;
  flex-shrink: 0;
}

.tab-switch button {
  border: none;
  background: transparent;
  font-size: 12px;
  color: var(--text-2);
  padding: 4px 10px;
  border-radius: 6px;
  transition: all 0.14s;
}

.tab-switch button.active {
  background: #fffefa;
  color: var(--text);
  font-weight: 600;
  box-shadow: var(--shadow-sm);
}

.preview-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 14px 18px 18px;
  background: #fffefa;
}

.diff-legend {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  font-size: 11px;
}

.legend {
  padding: 1px 7px;
  border-radius: 4px;
  font-weight: 600;
}

.legend.removed { background: #fbe9e7; color: #b5463b; }
.legend.added { background: #e8f4ed; color: #2f7458; }

.legend-hint {
  color: var(--text-3);
  margin-left: auto;
}

.diff-view {
  font-family: var(--font-mono);
  font-size: 12.5px;
  line-height: 1.65;
  border: 1px solid var(--line);
  border-radius: 9px;
  overflow: hidden;
  background: #fcfbf8;
}

.diff-line {
  display: flex;
  gap: 8px;
  padding: 0 10px;
  white-space: pre-wrap;
  word-break: break-word;
  min-height: 21px;
}

.diff-line.added {
  background: #e9f5ee;
  color: #235b45;
}

.diff-line.removed {
  background: #fbeceb;
  color: #9c3b33;
}

.diff-sign {
  width: 10px;
  flex-shrink: 0;
  user-select: none;
  opacity: 0.75;
  text-align: center;
}

.diff-text {
  flex: 1;
  min-width: 0;
}

.no-diff {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 70%;
  color: var(--text-3);
  font-size: 13px;
}

.no-diff .el-icon {
  font-size: 30px;
  color: var(--green);
}

.version-content {
  max-width: 760px;
  margin: 0 auto;
  padding: 4px 8px 20px;
}

.doc-preview-title {
  font-family: var(--font-serif);
  font-size: 26px;
  margin: 4px 0 18px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
  color: var(--text);
}

.blank-tip {
  color: var(--text-3);
  font-size: 13px;
  margin-top: 14px;
}

.preview-empty {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-3);
  font-size: 13px;
}

.version-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  font-size: 12px;
  color: var(--text-3);
}

.footer-actions {
  display: flex;
  gap: 8px;
}

@media (max-width: 800px) {
  .version-body {
    flex-direction: column;
    height: 70vh;
  }

  .version-list {
    width: 100%;
    max-height: 180px;
    border-right: none;
    border-bottom: 1px solid var(--line);
  }

  .version-footer > span {
    display: none;
  }

  .version-footer {
    justify-content: flex-end;
  }
}
</style>

<style>
.version-dialog .el-dialog__body {
  padding-top: 8px;
}
</style>