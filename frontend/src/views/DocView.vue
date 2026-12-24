<template>
  <div class="doc-view">
    <template v-if="doc">
      <header class="doc-header">
        <div class="header-left">
          <button class="menu-btn" title="展开/收起侧栏" @click="ws.toggleSidebar()">
            <el-icon><Expand /></el-icon>
          </button>
          <nav class="crumbs" aria-label="文档路径">
            <template v-for="(crumb, index) in doc.breadcrumbs || []" :key="crumb.id">
              <button
                class="crumb-btn"
                :class="{ current: index === (doc.breadcrumbs || []).length - 1, folder: crumb.folder }"
                :title="crumb.folder ? `${crumb.title}（文件夹）` : crumb.title"
                @click="goBreadcrumb(crumb, index)"
              >{{ crumb.title || (crumb.folder ? '未命名文件夹' : '未命名文档') }}</button>
              <el-icon v-if="index < (doc.breadcrumbs || []).length - 1" class="crumb-sep"><ArrowRight /></el-icon>
            </template>
          </nav>
        </div>

        <div class="header-right">
          <button v-if="doc.editable" class="save-state" :class="saveState" :title="saveTitle" @click="handleSaveStateClick">
            <el-icon v-if="saveState === 'saving'" class="is-loading"><Loading /></el-icon>
            <el-icon v-else-if="saveState === 'saved'"><CircleCheck /></el-icon>
            <el-icon v-else-if="saveState === 'conflict'"><WarningFilled /></el-icon>
            <el-icon v-else-if="saveState === 'error'"><CircleClose /></el-icon>
            <el-icon v-else><EditPen /></el-icon>
            <span>{{ saveLabel }}</span>
          </button>

          <div class="header-actions">
            <button class="hdr-btn" :class="{ active: panel === 'outline' }" title="文档目录" @click="togglePanel('outline')">
              <el-icon><ListIcon /></el-icon>
              <span>目录</span>
              <em v-if="headings.length">{{ headings.length }}</em>
            </button>
            <button class="hdr-btn" title="历史版本" @click="openHistory">
              <el-icon><Clock /></el-icon>
              <span>历史</span>
              <em v-if="doc.version > 1">{{ doc.version }}</em>
            </button>
            <button class="hdr-btn" :class="{ active: panel === 'comments' }" title="评论" @click="togglePanel('comments')">
              <el-icon><ChatDotRound /></el-icon>
              <span>评论</span>
              <em v-if="doc.commentCount">{{ doc.commentCount }}</em>
            </button>
            <button class="hdr-btn" :class="{ active: panel === 'attachments' }" title="附件" @click="togglePanel('attachments')">
              <el-icon><Paperclip /></el-icon>
              <span>附件</span>
              <em v-if="doc.attachmentCount">{{ doc.attachmentCount }}</em>
            </button>
            <button class="hdr-btn" title="导出文档（带附件时打包为 zip）" @click="exportMarkdown">
              <el-icon><Download /></el-icon>
              <span>导出</span>
            </button>
            <el-dropdown v-if="doc.editable" trigger="click" @command="handleDocCommand">
              <button class="hdr-icon" title="更多操作">
                <el-icon><MoreFilled /></el-icon>
              </button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="delete">
                    <span class="danger-item"><el-icon><Delete /></el-icon>删除文档</span>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </div>
      </header>

      <div
        class="doc-body"
        :style="{ '--outline-width': `${outlineWidth}px`, '--right-panel-width': `${rightPanelWidth}px` }"
      >
        <transition name="slide-panel">
          <aside v-if="panel === 'outline'" class="side-panel outline-side">
            <DocOutline
              :headings="headings"
              @select="scrollToHeading"
              @close="closePanel"
            />
          </aside>
        </transition>
        <div
          v-if="panel === 'outline'"
          class="panel-resizer"
          :class="{ dragging: dragSide === 'outline' }"
          :style="{ left: `${outlineWidth - 4}px` }"
          role="separator"
          aria-orientation="vertical"
          aria-label="左右拖动调整目录宽度，双击恢复默认"
          title="左右拖动调整目录宽度，双击恢复默认"
          tabindex="0"
          @pointerdown="startResize('outline', $event)"
          @dblclick="resetPanelWidth('outline')"
          @keydown="handleResizeKey('outline', $event)"
        ></div>

        <section class="editor-area">
          <div v-if="!doc.editable" class="readonly-bar">
            <el-icon><View /></el-icon>
            <span>只读模式 · 你可以浏览内容、查看历史版本并下载附件</span>
          </div>

          <RichEditor
            v-if="doc.editable"
            :key="doc.id"
            ref="richEditorRef"
            v-model="content"
            :doc-id="doc.id"
            :comments="comments"
            @uploaded="handleAttachmentUploaded"
            @attachment-unlinked="handleAttachmentsUnlinked"
            @save-request="flushSave"
            @comment-selection="handleCommentSelection"
            @comment-click="openCommentById"
          >
            <template #title>
              <input
                v-model="title"
                class="title-input"
                placeholder="文档标题"
                maxlength="120"
                aria-label="文档标题"
              />
            </template>
          </RichEditor>

          <div v-else ref="readerScrollRef" class="reader-scroll">
            <div class="reader-inner">
              <h1 class="preview-title">{{ title.trim() || '未命名文档' }}</h1>
              <div
                v-if="content.trim()"
                ref="readerBodyRef"
                class="markdown-body"
                v-html="renderedHtml"
                @click="handleReaderClick"
              ></div>
              <div v-else class="preview-empty">
                <div class="preview-empty-icon"><el-icon><Document /></el-icon></div>
                <p>这篇文档还没有内容</p>
                <span>有编辑权限的成员可以在线补充正文</span>
              </div>
            </div>
          </div>
        </section>

        <transition name="slide-panel">
          <aside v-if="panel === 'comments' || panel === 'attachments'" class="side-panel">
            <CommentPanel
              v-if="panel === 'comments'"
              :doc-id="doc.id"
              :editable="doc.editable"
              :pending-quote="pendingQuote"
              :focus-comment-id="focusCommentId"
              @count-change="(count) => doc.commentCount = count"
              @changed="handleCommentsChanged"
              @locate="handleLocateComment"
              @close="closePanel"
            />
            <AttachmentPanel
              v-else
              ref="attachmentPanelRef"
              :doc-id="doc.id"
              :editable="doc.editable"
              @count-change="(count) => doc.attachmentCount = count"
              @deleted="handleAttachmentDeleted"
              @insert="insertAttachment"
              @close="closePanel"
            />
          </aside>
        </transition>
        <div
          v-if="panel === 'comments' || panel === 'attachments'"
          class="panel-resizer"
          :class="{ dragging: dragSide === 'right' }"
          :style="{ right: `${rightPanelWidth - 4}px` }"
          role="separator"
          aria-orientation="vertical"
          aria-label="左右拖动调整侧栏宽度，双击恢复默认"
          title="左右拖动调整侧栏宽度，双击恢复默认"
          tabindex="0"
          @pointerdown="startResize('right', $event)"
          @dblclick="resetPanelWidth('right')"
          @keydown="handleResizeKey('right', $event)"
        ></div>
      </div>
    </template>

    <div v-else-if="!loadingDoc" class="doc-missing">
      <div class="empty-block">
        <div class="empty-icon"><el-icon><DocumentDelete /></el-icon></div>
        <h3>文档不存在或已被删除</h3>
        <p>它可能已被其他成员删除，或者你没有访问权限。</p>
        <el-button type="primary" @click="goSpaceOverview">返回空间首页</el-button>
      </div>
    </div>

    <div v-else class="doc-loading" v-loading="true"></div>

    <VersionHistoryDialog
      v-model="versionOpen"
      :doc-id="doc?.id"
      :current-title="title"
      :current-content="content"
      :current-version="version"
      @rolled-back="handleRolledBack"
    />

    <el-dialog
      v-model="conflict.visible"
      title="文档已被其他成员更新"
      width="500px"
      :close-on-click-modal="false"
      :show-close="false"
      append-to-body
    >
      <div class="conflict-body">
        <div class="conflict-icon"><el-icon><WarningFilled /></el-icon></div>
        <div>
          <p class="conflict-lead">
            <strong>{{ conflict.updatedByName || '其他成员' }}</strong> 在你编辑期间保存了新版本（v{{ conflict.currentVersion }}）。
          </p>
          <p class="conflict-desc">
            继续保存会覆盖对方刚提交的内容；也可以放弃本次未保存的修改，重新加载最新版本。
          </p>
          <p class="conflict-time" v-if="conflict.updatedAt">对方保存时间：{{ formatTime(conflict.updatedAt) }}</p>
        </div>
      </div>
      <template #footer>
        <div class="conflict-footer">
          <el-button @click="resolveConflictReload">放弃修改，加载最新版本</el-button>
          <el-button type="primary" :loading="savingAfterConflict" @click="resolveConflictOverwrite">保留我的内容并覆盖</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight, ChatDotRound, CircleCheck, CircleClose, Clock, Delete, Document, DocumentDelete, Download,
  EditPen, Expand, List as ListIcon, Loading, MoreFilled, Paperclip, View, WarningFilled,
} from '@element-plus/icons-vue'
import RichEditor from '../components/RichEditor.vue'
import DocOutline from '../components/DocOutline.vue'
import CommentPanel from '../components/CommentPanel.vue'
import AttachmentPanel from '../components/AttachmentPanel.vue'
import VersionHistoryDialog from '../components/VersionHistoryDialog.vue'
import { useWorkspaceStore } from '../stores/workspace'
import * as api from '../api'
import { extractErrorMessage, formatTime, isCancel } from '../utils/format'
import { renderMarkdown } from '../utils/markdown'
import { extractHeadings } from '../utils/outline'
import { clearCommentHighlights, highlightComments } from '../utils/commentHighlight'

const route = useRoute()
const router = useRouter()
const ws = useWorkspaceStore()

const doc = ref(null)
const title = ref('')
const content = ref('')
const version = ref(1)
const loadingDoc = ref(true)
const saveStatus = ref('saved')
const conflict = reactive({ visible: false, currentVersion: 1, updatedByName: '', updatedAt: '' })
const savingAfterConflict = ref(false)
const panel = ref(defaultPanel())
const versionOpen = ref(false)
const richEditorRef = ref()
const attachmentPanelRef = ref()
const readerScrollRef = ref()
const readerBodyRef = ref()
const comments = ref([])
const pendingQuote = ref('')
const focusCommentId = ref(null)

let savedTitle = ''
let savedContent = ''
let saveTimer = null
let savePromise = null
let saveDirtySince = 0
const SAVE_IDLE_DELAY = 5000
const SAVE_MAX_WAIT = 15000
let disposed = false
let readerFlashTimer = null
const ignoredAttachmentPromptIds = new Set()

const renderedHtml = computed(() => renderMarkdown(content.value))
const headings = computed(() => extractHeadings(content.value))
const saveState = computed(() => saveStatus.value)
const saveLabel = computed(() => {
  if (saveStatus.value === 'saving') return '保存中…'
  if (saveStatus.value === 'dirty') return '未保存'
  if (saveStatus.value === 'error') return '保存失败，点击重试'
  if (saveStatus.value === 'conflict') return '版本冲突'
  return '已保存'
})
const saveTitle = computed(() => {
  if (saveStatus.value === 'error') return '点击重新保存'
  if (saveStatus.value === 'dirty') return '点击立即保存（停止编辑 5 秒后自动保存）'
  if (saveStatus.value === 'saved' && doc.value?.updatedAt) return `最后保存于 ${formatTime(doc.value.updatedAt)}`
  return saveLabel.value
})

function defaultPanel() {
  return window.innerWidth >= 1180 ? 'outline' : null
}

function normalizedTitle() {
  return title.value.trim() || '未命名文档'
}

function isDirty() {
  return normalizedTitle() !== savedTitle || content.value !== savedContent
}

function applyDoc(data) {
  doc.value = data
  title.value = data.title
  content.value = data.content || ''
  version.value = data.version
  savedTitle = data.title
  savedContent = data.content || ''
  saveDirtySince = 0
  saveStatus.value = 'saved'
  conflict.visible = false
  ws.updateTreeNodeTitle(data.id, data.title || '未命名文档')
}

async function loadDoc(id) {
  if (!id) return
  clearTimeout(saveTimer)
  saveTimer = null
  savePromise = null
  saveDirtySince = 0
  loadingDoc.value = true
  panel.value = defaultPanel()
  conflict.visible = false
  comments.value = []
  pendingQuote.value = ''
  focusCommentId.value = null
  ignoredAttachmentPromptIds.clear()
  try {
    const res = await api.getDoc(id)
    if (disposed) return
    if (res.data?.folder) {
      router.replace(`/app/spaces/${res.data.spaceId}`)
      return
    }
    applyDoc(res.data)
    loadComments(res.data.id)
  } catch {
    if (disposed) return
    doc.value = null
    if (route.name === 'doc') {
      router.replace(`/app/spaces/${route.params.spaceId}`)
    }
  } finally {
    loadingDoc.value = false
  }
}

watch(() => route.params.docId, (id) => {
  if (id) loadDoc(Number(id))
}, { immediate: true })

watch([renderedHtml, comments, () => doc.value?.editable], async () => {
  if (!doc.value || doc.value.editable) return
  await nextTick()
  const body = readerBodyRef.value
  if (!body) return
  clearCommentHighlights(body)
  highlightComments(body, comments.value)
}, { flush: 'post' })

watch([title, content], () => {
  if (!doc.value || !doc.value.editable || loadingDoc.value) return
  ws.updateTreeNodeTitle(doc.value.id, normalizedTitle())
  if (!isDirty()) {
    clearTimeout(saveTimer)
    saveTimer = null
    saveDirtySince = 0
    saveStatus.value = 'saved'
    return
  }
  if (saveStatus.value === 'conflict') return
  if (saveStatus.value !== 'saving') saveStatus.value = 'dirty'
  scheduleSave()
})

function scheduleSave() {
  if (!saveDirtySince) saveDirtySince = Date.now()
  const elapsed = Date.now() - saveDirtySince
  const delay = Math.max(0, Math.min(SAVE_IDLE_DELAY, SAVE_MAX_WAIT - elapsed))
  clearTimeout(saveTimer)
  saveTimer = setTimeout(() => {
    flushSave()
  }, delay)
}

async function flushSave() {
  clearTimeout(saveTimer)
  saveTimer = null
  if (!doc.value || !doc.value.editable) return true
  if (!isDirty()) return true

  if (savePromise) {
    await savePromise.catch(() => {})
    if (saveStatus.value === 'conflict') return false
    if (!isDirty()) return saveStatus.value !== 'error'
  }

  const targetId = doc.value.id
  const targetVersion = version.value
  const snapshot = { title: title.value, content: content.value }
  const sentTitle = snapshot.title.trim() || '未命名文档'

  savePromise = (async () => {
    saveStatus.value = 'saving'
    try {
      const res = await api.updateDoc(
        targetId,
        { title: sentTitle, content: snapshot.content, version: targetVersion },
        { silent: true },
      )
      if (!doc.value || Number(doc.value.id) !== Number(targetId)) return true
      const data = res.data
      version.value = data.version
      savedTitle = data.title
      savedContent = snapshot.content
      doc.value.version = data.version
      doc.value.updatedAt = data.updatedAt
      doc.value.updatedBy = data.updatedBy
      doc.value.updatedByName = data.updatedByName
      doc.value.breadcrumbs = data.breadcrumbs
      ws.updateTreeNodeTitle(targetId, data.title)
      conflict.visible = false
      if (isDirty()) {
        saveDirtySince = Date.now()
        saveStatus.value = 'dirty'
        scheduleSave()
      } else {
        saveDirtySince = 0
        saveStatus.value = 'saved'
      }
      return true
    } catch (error) {
      const status = error.response?.status
      if (status === 409) {
        const detail = error.response?.data?.data || {}
        conflict.currentVersion = detail.currentVersion ?? targetVersion + 1
        conflict.updatedByName = detail.updatedByName || '其他成员'
        conflict.updatedAt = detail.updatedAt || ''
        conflict.visible = true
        saveStatus.value = 'conflict'
        return false
      }
      if (status === 404) {
        doc.value = null
        return true
      }
      saveStatus.value = 'error'
      ElMessage.error({
        message: error.response?.data?.message || '保存失败，请检查网络后重试',
        grouping: true,
      })
      return false
    } finally {
      savePromise = null
    }
  })()

  const ok = await savePromise.catch(() => false)
  if (!ok) return false
  if (isDirty() && saveStatus.value !== 'conflict') return flushSave()
  return true
}

function handleSaveStateClick() {
  if (saveStatus.value === 'error' || saveStatus.value === 'dirty') {
    flushSave()
  } else if (saveStatus.value === 'conflict') {
    conflict.visible = true
  }
}

async function resolveConflictReload() {
  if (!doc.value) return
  conflict.visible = false
  await loadDoc(doc.value.id)
  ElMessage.info('已加载最新版本')
}

async function resolveConflictOverwrite() {
  if (!doc.value || savingAfterConflict.value) return
  savingAfterConflict.value = true
  try {
    version.value = conflict.currentVersion
    conflict.visible = false
    saveStatus.value = 'dirty'
    const ok = await flushSave()
    if (ok) ElMessage.success('已使用当前内容覆盖保存')
  } finally {
    savingAfterConflict.value = false
  }
}

async function guardNavigation() {
  if (!doc.value) return true
  if (!doc.value.editable) return true
  if (saveStatus.value === 'conflict') {
    conflict.visible = true
    return false
  }
  if (!isDirty() && !savePromise) return true
  const ok = await flushSave()
  if (!ok) {
    if (saveStatus.value === 'conflict') conflict.visible = true
    return false
  }
  return true
}

onBeforeRouteLeave(guardNavigation)
onBeforeRouteUpdate(guardNavigation)

function goBreadcrumb(crumb) {
  if (!doc.value || crumb.folder || Number(crumb.id) === Number(doc.value.id)) return
  router.push(`/app/spaces/${doc.value.spaceId}/docs/${crumb.id}`)
}

async function loadComments(docId) {
  try {
    const res = await api.listComments(docId)
    if (!doc.value || Number(doc.value.id) !== Number(docId)) return
    comments.value = res.data || []
    doc.value.commentCount = comments.value.length
  } catch {
    if (doc.value && Number(doc.value.id) === Number(docId)) comments.value = []
  }
}

function handleCommentsChanged(list) {
  comments.value = Array.isArray(list) ? list : []
  if (doc.value) doc.value.commentCount = comments.value.length
}

function handleCommentSelection(quote) {
  if (!doc.value?.editable || !quote) return
  pendingQuote.value = ''
  panel.value = 'comments'
  nextTick(() => {
    pendingQuote.value = quote
  })
}

function openCommentById(id) {
  if (!doc.value || id == null) return
  pendingQuote.value = ''
  focusCommentId.value = null
  panel.value = 'comments'
  nextTick(() => {
    focusCommentId.value = id
  })
}

function handleReaderClick(event) {
  const mark = event.target?.closest?.('mark.comment-highlight')
  if (mark && readerBodyRef.value?.contains(mark)) {
    openCommentById(mark.dataset.commentId)
  }
}

function handleLocateComment(id) {
  if (!doc.value || id == null) return
  if (doc.value.editable) {
    richEditorRef.value?.scrollToComment(id)
    return
  }
  const scroller = readerScrollRef.value
  const body = readerBodyRef.value
  if (!scroller || !body) return
  const marks = Array.from(body.querySelectorAll('mark.comment-highlight'))
    .filter((mark) => mark.dataset.commentId === String(id))
  if (!marks.length) return
  const first = marks[0]
  const top = first.getBoundingClientRect().top - scroller.getBoundingClientRect().top + scroller.scrollTop - 120
  scroller.scrollTo({ top: Math.max(0, top), behavior: 'smooth' })
  marks.forEach((mark) => {
    mark.classList.remove('comment-flash')
    void mark.offsetWidth
    mark.classList.add('comment-flash')
  })
  clearTimeout(readerFlashTimer)
  readerFlashTimer = setTimeout(() => {
    marks.forEach((mark) => mark.classList.remove('comment-flash'))
  }, 1500)
}

function closePanel() {
  panel.value = null
  pendingQuote.value = ''
  focusCommentId.value = null
}

function togglePanel(name) {
  if (panel.value === name) {
    closePanel()
    return
  }
  if (name === 'comments') {
    pendingQuote.value = ''
    focusCommentId.value = null
  }
  panel.value = name
}

async function openHistory() {
  if (doc.value?.editable && (isDirty() || savePromise)) {
    const ok = await flushSave()
    if (!ok) return
  }
  versionOpen.value = true
}

function handleRolledBack(data) {
  applyDoc(data)
  ElMessage.success('文档内容已回滚')
}

function parseExportFilename(disposition, fallback) {
  const utf8Match = /filename\*=UTF-8''([^;]+)/i.exec(disposition || '')
  if (utf8Match) {
    try {
      return decodeURIComponent(utf8Match[1])
    } catch {
      // 解析失败时回退到默认文件名
    }
  }
  const plainMatch = /filename="?([^";]+)"?/i.exec(disposition || '')
  return plainMatch ? plainMatch[1] : fallback
}

async function exportMarkdown() {
  if (!doc.value) return
  if (doc.value.editable && (isDirty() || savePromise)) {
    const ok = await flushSave()
    if (!ok) return
  }
  try {
    const res = await fetch(`/api/docs/${doc.value.id}/export`, { credentials: 'same-origin' })
    if (!res.ok) {
      let message = '导出文档失败'
      try {
        const payload = await res.json()
        if (payload?.message) message = payload.message
      } catch {
        // 非 JSON 响应保持默认提示
      }
      ElMessage.error(message)
      return
    }
    const blob = await res.blob()
    const fallbackName = `${(doc.value.title || '未命名文档').trim() || '未命名文档'}.md`
    const fileName = parseExportFilename(res.headers.get('Content-Disposition'), fallbackName)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = fileName
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
    ElMessage.success(fileName.toLowerCase().endsWith('.zip') ? '已导出 Markdown 与附件压缩包' : '已导出 Markdown 文件')
  } catch {
    ElMessage.error('导出文档失败，请稍后重试')
  }
}

async function handleDocCommand(command) {
  if (command !== 'delete' || !doc.value) return
  try {
    await ElMessageBox.confirm(
      `删除《${doc.value.title || '未命名文档'}》及其全部子文档后不可恢复，确认继续吗？`,
      '删除文档',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger' },
    )
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  if (isDirty() || savePromise) {
    const ok = await flushSave()
    if (!ok) return
  }
  const spaceId = doc.value.spaceId
  const targetId = doc.value.id
  try {
    await api.deleteDoc(targetId)
    clearTimeout(saveTimer)
    saveTimer = null
    doc.value = null
    await ws.loadTree(spaceId)
    ElMessage.success('文档已删除')
    router.replace(`/app/spaces/${spaceId}`)
  } catch {
    // 拦截器已提示
  }
}

function goSpaceOverview() {
  const spaceId = route.params.spaceId
  router.replace(spaceId ? `/app/spaces/${spaceId}` : '/app')
}

/* ---------- 目录与富文本协作 ---------- */

function scrollToHeading(index) {
  if (doc.value?.editable) {
    richEditorRef.value?.scrollToHeading(index)
    return
  }
  const scroller = readerScrollRef.value
  const body = scroller?.querySelector('.markdown-body')
  const el = body?.querySelectorAll('h1,h2,h3,h4,h5,h6')[index]
  if (!scroller || !el) return
  const top = el.getBoundingClientRect().top - scroller.getBoundingClientRect().top + scroller.scrollTop - 20
  scroller.scrollTo({ top: Math.max(0, top), behavior: 'smooth' })
}

function handleAttachmentUploaded() {
  if (!doc.value) return
  doc.value.attachmentCount = (doc.value.attachmentCount || 0) + 1
  attachmentPanelRef.value?.reload()
}

function insertAttachment(attachment) {
  if (!doc.value?.editable || !attachment) return
  ignoredAttachmentPromptIds.delete(Number(attachment.id))
  richEditorRef.value?.insertAttachment(attachment)
}

function contentReferencesAttachment(text, attachmentId) {
  return new RegExp(`/api/attachments/${attachmentId}/(?:content|download)`).test(String(text || ''))
}

function handleAttachmentDeleted(attachmentId) {
  ignoredAttachmentPromptIds.delete(Number(attachmentId))
  if (!doc.value?.editable) return
  richEditorRef.value?.removeAttachmentReferences(Number(attachmentId), { silent: true })
}

async function handleAttachmentsUnlinked(ids) {
  if (!doc.value?.editable || !Array.isArray(ids) || !ids.length) return
  const targetDocId = doc.value.id
  await nextTick()
  for (const rawId of ids) {
    const attachmentId = Number(rawId)
    if (!Number.isFinite(attachmentId) || ignoredAttachmentPromptIds.has(attachmentId)) continue
    if (!doc.value || Number(doc.value.id) !== Number(targetDocId)) return
    if (contentReferencesAttachment(content.value, attachmentId)) continue
    const listRes = await api.listAttachments(targetDocId).catch(() => null)
    if (!doc.value || Number(doc.value.id) !== Number(targetDocId)) return
    const attachment = (listRes?.data || []).find((item) => Number(item.id) === attachmentId)
    if (!attachment) continue
    try {
      await ElMessageBox.confirm(
        `正文中的附件《${attachment.originalName}》已移除，是否同时从附件列表中删除？`,
        '同步删除附件',
        {
          type: 'warning',
          confirmButtonText: '同时删除',
          cancelButtonText: '保留附件',
          confirmButtonClass: 'el-button--danger',
        },
      )
    } catch (error) {
      if (isCancel(error)) ignoredAttachmentPromptIds.add(attachmentId)
      continue
    }
    if (!doc.value || Number(doc.value.id) !== Number(targetDocId)) return
    if (contentReferencesAttachment(content.value, attachmentId)) continue
    try {
      await api.deleteAttachment(attachmentId)
      doc.value.attachmentCount = Math.max(0, (doc.value.attachmentCount || 1) - 1)
      attachmentPanelRef.value?.reload()
      ElMessage.success(`已同步删除附件《${attachment.originalName}》`)
    } catch (error) {
      ElMessage.error(extractErrorMessage(error))
    }
  }
}

/* ---------- 生命周期 ---------- */

function handleDocDeleted(event) {
  const ids = event.detail || []
  if (doc.value && ids.map(Number).includes(Number(doc.value.id))) {
    clearTimeout(saveTimer)
    saveTimer = null
    savePromise = null
    doc.value = null
    saveStatus.value = 'saved'
  }
}

function handleBeforeUnload(event) {
  if (doc.value?.editable && (isDirty() || saveStatus.value === 'conflict' || saveStatus.value === 'saving')) {
    event.preventDefault()
    event.returnValue = ''
  }
}

const PANEL_DEFAULT_WIDTH = { outline: 272, right: 360 }
const PANEL_MIN_WIDTH = { outline: 200, right: 280 }
const PANEL_MAX_WIDTH = 720
const PANEL_STORAGE_KEY = { outline: 'qingjian.panel.outlineWidth', right: 'qingjian.panel.rightWidth' }

function readPanelWidth(kind) {
  try {
    const saved = Number(localStorage.getItem(PANEL_STORAGE_KEY[kind]))
    if (Number.isFinite(saved) && saved >= PANEL_MIN_WIDTH[kind] && saved <= PANEL_MAX_WIDTH) {
      return Math.round(saved)
    }
  } catch {
    // localStorage 不可用时使用默认宽度
  }
  return PANEL_DEFAULT_WIDTH[kind]
}

const outlineWidth = ref(readPanelWidth('outline'))
const rightPanelWidth = ref(readPanelWidth('right'))
const dragSide = ref(null)
let resizeSession = null

function getDocBodyWidth() {
  return document.querySelector('.doc-body')?.clientWidth || window.innerWidth
}

function clampPanelWidth(kind, value, bodyWidth = getDocBodyWidth()) {
  const min = PANEL_MIN_WIDTH[kind]
  const max = Math.max(min, Math.min(PANEL_MAX_WIDTH, bodyWidth - 340))
  return Math.round(Math.min(max, Math.max(min, value)))
}

function applyPanelWidth(kind, value) {
  if (kind === 'outline') outlineWidth.value = value
  else rightPanelWidth.value = value
}

function persistPanelWidth(kind) {
  try {
    const value = kind === 'outline' ? outlineWidth.value : rightPanelWidth.value
    localStorage.setItem(PANEL_STORAGE_KEY[kind], String(value))
  } catch {
    // 忽略本地存储失败
  }
}

function startResize(kind, event) {
  if (event.pointerType === 'mouse' && event.button !== 0) return
  const current = kind === 'outline' ? outlineWidth.value : rightPanelWidth.value
  resizeSession = { kind, startX: event.clientX, startWidth: current }
  dragSide.value = kind
  document.body.classList.add('qingjian-panel-resizing')
  window.addEventListener('pointermove', onResizeMove)
  window.addEventListener('pointerup', stopResize)
  window.addEventListener('pointercancel', stopResize)
  event.preventDefault()
}

function onResizeMove(event) {
  if (!resizeSession) return
  const { kind, startX, startWidth } = resizeSession
  const delta = event.clientX - startX
  const raw = kind === 'outline' ? startWidth + delta : startWidth - delta
  applyPanelWidth(kind, clampPanelWidth(kind, raw))
}

function stopResize() {
  if (!resizeSession) return
  const { kind } = resizeSession
  resizeSession = null
  dragSide.value = null
  document.body.classList.remove('qingjian-panel-resizing')
  window.removeEventListener('pointermove', onResizeMove)
  window.removeEventListener('pointerup', stopResize)
  window.removeEventListener('pointercancel', stopResize)
  persistPanelWidth(kind)
}

function resetPanelWidth(kind) {
  applyPanelWidth(kind, clampPanelWidth(kind, PANEL_DEFAULT_WIDTH[kind]))
  persistPanelWidth(kind)
}

function handleResizeKey(kind, event) {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault()
  const step = event.shiftKey ? 48 : 16
  const direction = event.key === 'ArrowLeft' ? -1 : 1
  const current = kind === 'outline' ? outlineWidth.value : rightPanelWidth.value
  const delta = kind === 'outline' ? direction * step : -direction * step
  applyPanelWidth(kind, clampPanelWidth(kind, current + delta))
  persistPanelWidth(kind)
}

function syncPanelWidths() {
  const bodyWidth = getDocBodyWidth()
  if (bodyWidth <= 0) return
  const nextOutline = clampPanelWidth('outline', outlineWidth.value, bodyWidth)
  if (nextOutline !== outlineWidth.value) outlineWidth.value = nextOutline
  const nextRight = clampPanelWidth('right', rightPanelWidth.value, bodyWidth)
  if (nextRight !== rightPanelWidth.value) rightPanelWidth.value = nextRight
}

onMounted(() => {
  window.addEventListener('doc-deleted', handleDocDeleted)
  window.addEventListener('beforeunload', handleBeforeUnload)
  window.addEventListener('resize', syncPanelWidths)
  syncPanelWidths()
})

onBeforeUnmount(() => {
  disposed = true
  clearTimeout(saveTimer)
  clearTimeout(readerFlashTimer)
  stopResize()
  window.removeEventListener('doc-deleted', handleDocDeleted)
  window.removeEventListener('beforeunload', handleBeforeUnload)
  window.removeEventListener('resize', syncPanelWidths)
})
</script>

<style scoped>
.doc-view {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: var(--paper);
  position: relative;
}

.doc-header {
  height: 58px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 0 16px 0 12px;
  border-bottom: 1px solid var(--line);
  background: #fffefa;
  z-index: 10;
}

.header-left {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
}

.menu-btn {
  width: 32px;
  height: 32px;
  border: none;
  background: transparent;
  color: var(--text-2);
  border-radius: 7px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  flex-shrink: 0;
}

.menu-btn:hover {
  background: var(--paper-2);
  color: var(--text);
}

.crumbs {
  display: flex;
  align-items: center;
  gap: 2px;
  min-width: 0;
  overflow: hidden;
}

.crumb-btn {
  border: none;
  background: transparent;
  padding: 4px 6px;
  border-radius: 5px;
  font-size: 13px;
  color: var(--text-3);
  max-width: 160px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex-shrink: 1;
}

.crumb-btn:hover {
  background: var(--paper-2);
  color: var(--text);
}

.crumb-btn.folder {
  cursor: default;
}

.crumb-btn.folder:hover {
  background: transparent;
}

.crumb-btn.current {
  color: var(--text);
  font-weight: 600;
  flex-shrink: 0;
  max-width: 220px;
}

.crumb-sep {
  font-size: 11px;
  color: var(--text-3);
  flex-shrink: 0;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.save-state {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  border: none;
  background: transparent;
  padding: 0 8px;
  border-radius: 7px;
  font-size: 12px;
  color: var(--text-3);
  white-space: nowrap;
  transition: background 0.14s;
}

.save-state:hover {
  background: var(--paper-2);
}

.save-state.saved { color: var(--green); }
.save-state.dirty { color: var(--amber); }
.save-state.saving { color: var(--text-2); }
.save-state.error { color: var(--danger); }
.save-state.conflict { color: var(--danger); background: var(--danger-soft); }

.header-actions {
  display: flex;
  align-items: center;
  gap: 2px;
}

.hdr-btn,
.hdr-icon {
  height: 32px;
  border: none;
  background: transparent;
  color: var(--text-2);
  border-radius: 7px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  padding: 0 8px;
  transition: background 0.14s, color 0.14s;
}

.hdr-icon {
  width: 30px;
  padding: 0;
  justify-content: center;
}

.hdr-btn:hover,
.hdr-icon:hover {
  background: var(--paper-2);
  color: var(--text);
}

.hdr-btn.active {
  background: var(--accent-soft);
  color: var(--accent-dark);
  font-weight: 600;
}

.hdr-btn em {
  font-style: normal;
  font-size: 10.5px;
  font-weight: 600;
  background: var(--paper-2);
  color: var(--text-2);
  padding: 1px 5px;
  border-radius: 999px;
  line-height: 1.5;
}

.hdr-btn.active em {
  background: rgba(197, 103, 67, 0.18);
  color: var(--accent-dark);
}

.danger-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--danger);
}

.doc-body {
  flex: 1;
  min-height: 0;
  display: flex;
  position: relative;
}

.editor-area {
  flex: 1;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: var(--paper);
}

.readonly-bar {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 18px;
  background: var(--amber-soft);
  color: var(--amber);
  font-size: 12.5px;
  border-bottom: 1px solid #eadcc2;
  flex-shrink: 0;
}

.title-input {
  flex-shrink: 0;
  width: 100%;
  border: none;
  outline: none;
  background: transparent;
  font-family: var(--font-serif);
  font-size: 30px;
  font-weight: 700;
  color: var(--text);
  line-height: 1.35;
  padding: 0 0 16px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 20px;
}

.title-input::placeholder {
  color: #b8b0a3;
}

.reader-scroll {
  flex: 1;
  min-width: 0;
  min-height: 0;
  overflow-y: auto;
  padding: 34px 44px 80px;
  background: #fffefa;
}

.reader-inner {
  max-width: 760px;
  margin: 0 auto;
}

.preview-title {
  margin: 0 0 24px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--line);
  font-family: var(--font-serif);
  font-size: 31px;
  font-weight: 700;
  line-height: 1.35;
  color: var(--text);
  word-break: break-word;
}

.preview-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 56px 20px;
  color: var(--text-3);
}

.preview-empty-icon {
  width: 54px;
  height: 54px;
  border-radius: 15px;
  background: var(--paper-2);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
  margin-bottom: 12px;
}

.preview-empty p {
  margin: 0 0 5px;
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
  color: var(--text-2);
}

.preview-empty span {
  font-size: 12.5px;
}

.side-panel {
  width: var(--right-panel-width, 360px);
  max-width: 88vw;
  flex-shrink: 0;
  height: 100%;
  background: #fffefa;
  border-left: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.side-panel.outline-side {
  width: var(--outline-width, 272px);
  max-width: 88vw;
  background: #fbf9f4;
  border-left: none;
  border-right: 1px solid var(--line);
}

.panel-resizer {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 9px;
  z-index: 40;
  cursor: col-resize;
  touch-action: none;
  outline: none;
}

.panel-resizer::after {
  content: '';
  position: absolute;
  top: 0;
  bottom: 0;
  left: 4px;
  width: 1px;
  background: transparent;
  transition: background 0.15s, width 0.15s, left 0.15s;
}

.panel-resizer:hover,
.panel-resizer.dragging {
  background: rgba(197, 103, 67, 0.06);
}

.panel-resizer:hover::after,
.panel-resizer.dragging::after,
.panel-resizer:focus-visible::after {
  left: 3px;
  width: 3px;
  background: var(--accent);
  opacity: 0.7;
}

:global(body.qingjian-panel-resizing) {
  cursor: col-resize !important;
  user-select: none !important;
  -webkit-user-select: none !important;
}

.side-panel > :deep(*) {
  flex: 1;
  min-height: 0;
}

.slide-panel-enter-active,
.slide-panel-leave-active {
  transition: width 0.2s ease, opacity 0.2s ease;
}

.slide-panel-enter-from,
.slide-panel-leave-to,
.side-panel.slide-panel-enter-from,
.side-panel.slide-panel-leave-to {
  width: 0;
  opacity: 0;
}

.doc-missing,
.doc-loading {
  flex: 1;
  min-height: 0;
}

.doc-missing {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
}

.conflict-body {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}

.conflict-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: var(--danger-soft);
  color: var(--danger);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  flex-shrink: 0;
}

.conflict-lead {
  margin: 0 0 6px;
  font-size: 14px;
  line-height: 1.7;
  color: var(--text);
}

.conflict-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.75;
  color: var(--text-2);
}

.conflict-time {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--text-3);
}

.conflict-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  flex-wrap: wrap;
}

@media (max-width: 1200px) {
  .hdr-btn span {
    display: none;
  }

  .hdr-btn {
    padding: 0 8px;
  }

  .reader-scroll {
    padding: 28px 28px 64px;
  }
}

@media (max-width: 900px) {
  .doc-header {
    padding: 0 8px;
  }

  .save-state span {
    display: none;
  }

  .crumb-btn:not(.current) {
    display: none;
  }

  .crumb-sep {
    display: none;
  }

  .title-input {
    font-size: 25px;
  }

  .side-panel {
    position: absolute;
    right: 0;
    top: 0;
    bottom: 0;
    width: min(var(--right-panel-width, 360px), 94vw);
    z-index: 30;
    box-shadow: -14px 0 36px rgba(15, 27, 31, 0.16);
  }

  .side-panel.outline-side {
    left: 0;
    right: auto;
    width: min(var(--outline-width, 280px), 88vw);
    border-right: 1px solid var(--line);
    border-left: none;
    box-shadow: 14px 0 36px rgba(15, 27, 31, 0.16);
  }

  .reader-scroll {
    padding: 22px 18px 56px;
  }
}
</style>