<template>
  <div class="rich-editor-wrap">
    <div class="rich-toolbar" role="toolbar" aria-label="在线编辑工具栏">
      <div class="tool-group">
        <button class="tool-btn" title="撤销（Ctrl+Z）" @mousedown.prevent @click="undoEditor">
          <el-icon><RefreshLeft /></el-icon>
        </button>
        <button class="tool-btn" title="重做（Ctrl+Y）" @mousedown.prevent @click="redoEditor">
          <el-icon><RefreshRight /></el-icon>
        </button>
      </div>
      <span class="tool-sep"></span>
      <div class="tool-group">
        <select class="block-select" :value="blockType" aria-label="段落格式" title="段落格式" @change="onBlockChange">
          <option value="p">正文</option>
          <option value="h1">标题 1</option>
          <option value="h2">标题 2</option>
          <option value="h3">标题 3</option>
          <option value="h4">标题 4</option>
        </select>
      </div>
      <span class="tool-sep"></span>
      <div class="tool-group">
        <button class="tool-btn" :class="{ active: formatState.bold }" title="加粗（Ctrl+B）" @mousedown.prevent @click="exec('bold')">
          <span class="glyph bold">B</span>
        </button>
        <button class="tool-btn" :class="{ active: formatState.italic }" title="斜体（Ctrl+I）" @mousedown.prevent @click="exec('italic')">
          <span class="glyph italic">I</span>
        </button>
        <button class="tool-btn" :class="{ active: formatState.strike }" title="删除线" @mousedown.prevent @click="exec('strikeThrough')">
          <span class="glyph strike">S</span>
        </button>
        <button class="tool-btn" title="行内代码" @mousedown.prevent @click="toggleInlineCode">
          <span class="glyph mono">&lt;/&gt;</span>
        </button>
        <button
          class="tool-btn color-tool-btn"
          :class="{ active: colorMenu.visible }"
          title="字体颜色"
          aria-label="字体颜色"
          @mousedown.prevent
          @click="toggleColorMenu"
        >
          <span class="glyph color-glyph" :style="{ color: currentTextColor }">A</span>
          <span class="color-bar" :style="{ backgroundColor: currentTextColor }"></span>
        </button>
      </div>
      <span class="tool-sep"></span>
      <div class="tool-group">
        <button class="tool-btn" :class="{ active: formatState.quote }" title="引用" @mousedown.prevent @click="toggleQuote">
          <el-icon><ChatLineSquare /></el-icon>
        </button>
        <button class="tool-btn" :class="{ active: formatState.ul }" title="无序列表" @mousedown.prevent @click="toggleList('UL')">
          <el-icon><List /></el-icon>
        </button>
        <button class="tool-btn" :class="{ active: formatState.ol }" title="有序列表" @mousedown.prevent @click="toggleList('OL')">
          <span class="glyph mono">1.</span>
        </button>
        <button class="tool-btn" title="分割线" @mousedown.prevent @click="insertHorizontalRule">
          <span class="glyph">—</span>
        </button>
      </div>
      <span class="tool-sep"></span>
      <div class="tool-group">
        <button class="tool-btn" title="插入链接" @mousedown.prevent @click="insertLink">
          <el-icon><Link /></el-icon>
        </button>
        <button class="tool-btn" title="插入表格" @mousedown.prevent @click="insertTable">
          <el-icon><Grid /></el-icon>
        </button>
        <button class="tool-btn with-text insert-block-btn" title="插入块" @mousedown.prevent @click="toggleInsertMenu">
          <el-icon><Plus /></el-icon><span>插入块</span>
        </button>
        <button class="tool-btn" :class="{ active: formatState.codeBlock }" title="代码块" @mousedown.prevent @click="toggleCodeBlock">
          <span class="glyph mono">{ }</span>
        </button>
      </div>
      <span class="tool-sep"></span>
      <div class="tool-group">
        <button class="tool-btn with-text" title="上传图片并插入正文" :disabled="uploading" @mousedown.prevent @click="pickImage">
          <el-icon><Picture /></el-icon><span>图片</span>
        </button>
        <button class="tool-btn with-text" title="上传文件并插入正文" :disabled="uploading" @mousedown.prevent @click="pickFile">
          <el-icon><Paperclip /></el-icon><span>文件</span>
        </button>
      </div>
      <span v-if="uploading" class="uploading-tip">
        <el-icon class="is-loading"><Loading /></el-icon>正在上传…
      </span>
    </div>

    <div ref="scrollRef" class="rich-scroll" @scroll="handleEditorScroll">
      <div class="rich-inner">
        <slot name="title" />
        <div
          ref="editorRef"
          class="rich-editor markdown-body"
          :class="{ 'is-empty': isEmpty }"
          contenteditable="true"
          spellcheck="false"
          role="textbox"
          aria-multiline="true"
          aria-label="文档正文"
          data-placeholder="开始写点什么… 支持标题、列表、表格、图片，内容会自动保存"
          @input="handleInput"
          @change="handleEditorChange"
          @keydown="handleKeydown"
          @keyup="handleEditorKeyup"
          @mouseup="handleEditorMouseUp"
          @mousemove="handleEditorMouseMove"
          @mouseleave="handleEditorMouseLeave"
          @focus="syncToolbar"
          @paste="handlePaste"
          @click="handleEditorClick"
          @mousedown="handleEditorMouseDown"
          @contextmenu="handleEditorContextMenu"
        ></div>
      </div>
    </div>

    <div
      v-if="colorMenu.visible"
      class="color-menu"
      :style="{ left: `${colorMenu.x}px`, top: `${colorMenu.y}px` }"
      role="menu"
      aria-label="字体颜色"
      @click.stop
    >
      <div class="color-menu-head">字体颜色</div>
      <div class="color-presets-label">常用颜色</div>
      <div class="color-presets">
        <button
          v-for="item in textColorItems"
          :key="item.value"
          type="button"
          class="color-swatch"
          :class="{ active: currentTextColor === item.value }"
          :style="{ backgroundColor: item.value }"
          :title="item.name"
          :aria-label="item.name"
          @mousedown.prevent
          @click="applyTextColor(item.value)"
        >
          <svg v-if="currentTextColor === item.value" viewBox="0 0 16 16" aria-hidden="true">
            <path d="M3.2 8.4 6.4 11.4 12.8 4.8" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </button>
      </div>
      <div class="cp-section">
        <div class="cp-section-head">
          <span>选色板</span>
          <button type="button" class="color-reset" @mousedown.prevent @click="applyTextColor(defaultTextColor)">恢复默认</button>
        </div>
        <div
          class="cp-sv"
          :style="{ backgroundColor: `hsl(${colorPicker.h}, 100%, 50%)` }"
          aria-label="饱和度与明度选色区"
          @pointerdown="startSvDrag"
        >
          <div class="cp-sv-white"></div>
          <div class="cp-sv-black"></div>
          <span
            class="cp-sv-thumb"
            :style="{ left: `${colorPicker.s * 100}%`, top: `${(1 - colorPicker.v) * 100}%`, backgroundColor: pickerColor }"
          ></span>
        </div>
        <div class="cp-hue" aria-label="色相条" @pointerdown="startHueDrag">
          <span class="cp-hue-thumb" :style="{ left: `${(colorPicker.h / 360) * 100}%`, backgroundColor: pickerColor }"></span>
        </div>
        <div class="cp-bottom">
          <span class="cp-preview" :style="{ backgroundColor: pickerColor }" :title="`当前选色：${pickerColor}`"></span>
          <input
            v-model="pickerHex"
            class="cp-hex"
            type="text"
            maxlength="7"
            spellcheck="false"
            aria-label="十六进制颜色值"
            @mousedown.stop
            @keydown.enter.prevent="applyPickerColor"
            @change="onPickerHexChange"
          />
          <button type="button" class="cp-apply" @mousedown.prevent @click="applyPickerColor">应用</button>
        </div>
      </div>
    </div>

    <div
      v-if="insertMenu.visible"
      class="insert-block-menu"
      :style="{ left: `${insertMenu.x}px`, top: `${insertMenu.y}px` }"
      role="menu"
      aria-label="插入块"
      @mousedown.prevent
      @click.stop
    >
      <div class="ibm-head">插入块</div>
      <button
        v-for="item in insertBlockItems"
        :key="item.type"
        type="button"
        class="ibm-item"
        role="menuitem"
        :data-block-type="item.type"
        @click="insertDocBlock(item.type)"
      >
        <span class="ibm-icon"><el-icon><component :is="item.icon" /></el-icon></span>
        <span class="ibm-text"><strong>{{ item.label }}</strong><small>{{ item.desc }}</small></span>
      </button>
    </div>

    <button
      v-if="tableBlockHandle.visible"
      type="button"
      class="table-block-handle"
      :style="{ left: `${tableBlockHandle.left}px`, top: `${tableBlockHandle.top}px` }"
      title="表格操作"
      aria-label="表格操作"
      @mousedown.prevent
      @click.stop="openTableMenuFromHandle"
      @mouseenter="cancelTableBlockHide"
      @mouseleave="scheduleTableBlockHide"
    >
      <el-icon><Grid /></el-icon>
    </button>

    <div
      v-if="tableMenu.visible"
      class="table-context-menu"
      :style="{ left: `${tableMenu.x}px`, top: `${tableMenu.y}px` }"
      role="menu"
      aria-label="表格操作菜单"
      @mousedown.prevent
      @click.stop
    >
      <div class="tcm-head">表格</div>
      <button type="button" class="tcm-item" role="menuitem" @click="menuInsertRow('above')">在上方插入行</button>
      <button type="button" class="tcm-item" role="menuitem" @click="menuInsertRow('below')">在下方插入行</button>
      <button type="button" class="tcm-item danger" role="menuitem" :disabled="!tableMenu.canDeleteRow" @click="menuDeleteRow">删除当前行</button>
      <div class="tcm-sep"></div>
      <button type="button" class="tcm-item" role="menuitem" @click="menuInsertColumn('left')">在左侧插入列</button>
      <button type="button" class="tcm-item" role="menuitem" @click="menuInsertColumn('right')">在右侧插入列</button>
      <button type="button" class="tcm-item danger" role="menuitem" :disabled="!tableMenu.canDeleteCol" @click="menuDeleteColumn">删除当前列</button>
      <div class="tcm-sep"></div>
      <button type="button" class="tcm-item tcm-switch" role="menuitem" @click="menuToggleHeaderRow">
        <span>标题行</span>
        <span class="tcm-toggle" :class="{ on: tableMenu.headerRow }"><i></i></span>
      </button>
      <button type="button" class="tcm-item tcm-switch" role="menuitem" @click="menuToggleHeaderCol">
        <span>标题列</span>
        <span class="tcm-toggle" :class="{ on: tableMenu.headerCol }"><i></i></span>
      </button>
      <button type="button" class="tcm-item" role="menuitem" @click="menuEqualizeColumns">均分列宽</button>
      <div class="tcm-sep"></div>
      <button type="button" class="tcm-item tcm-add-below" role="menuitem" @click="openInsertMenuBelowTable">
        <span>在下方添加</span>
        <span class="tcm-plus">+</span>
      </button>
      <div class="tcm-sep"></div>
      <button type="button" class="tcm-item danger" role="menuitem" @click="menuDeleteTable">删除表格</button>
    </div>

    <div
      v-if="tableResizeHandle.visible"
      class="table-resize-handle"
      :class="[`axis-${tableResizeHandle.axis}`, { dragging: tableResizeHandle.dragging }]"
      :style="tableResizeHandle.axis === 'col'
        ? { left: `${tableResizeHandle.left}px`, top: `${tableResizeHandle.top}px`, height: `${tableResizeHandle.height}px` }
        : { left: `${tableResizeHandle.left}px`, top: `${tableResizeHandle.top}px`, width: `${tableResizeHandle.width}px` }"
      role="separator"
      :aria-orientation="tableResizeHandle.axis === 'col' ? 'vertical' : 'horizontal'"
      :aria-label="tableResizeHandle.axis === 'col' ? '左右拖动调整表格列宽' : '上下拖动调整表格行高'"
      :title="tableResizeHandle.axis === 'col' ? '左右拖动调整列宽' : '上下拖动调整行高'"
      @pointerdown.prevent="startTableResize"
      @mouseenter="cancelHideTableResize"
      @mouseleave="scheduleHideTableResize"
    ></div>

    <div
      v-if="selectionBubble.visible"
      class="selection-bubble"
      :style="{ left: selectionBubble.left + 'px', top: selectionBubble.top + 'px' }"
      @mousedown.prevent
    >
      <el-icon><ChatDotRound /></el-icon>
      <button type="button" @click="commentSelection">评论</button>
    </div>

    <input ref="imageInputRef" type="file" accept="image/png,image/jpeg,image/gif,image/webp" hidden @change="onImagePicked" />
    <input ref="fileInputRef" type="file" hidden @change="onFilePicked" />
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Calendar, ChatDotRound, ChatLineSquare, Connection, Document, Grid, Link, List, Loading, Paperclip, Picture, Plus, RefreshLeft, RefreshRight, Share, Tickets,
} from '@element-plus/icons-vue'
import DOMPurify from 'dompurify'
import TurndownService from 'turndown'
import { gfm } from 'turndown-plugin-gfm'
import * as api from '../api'
import { renderMarkdown } from '../utils/markdown'
import { clearCommentHighlights, highlightComments } from '../utils/commentHighlight'
import {
  findCodeCommentRanges, highlightCodeText, isCommentHighlightLanguage, normalizeCodeLanguage, resolveCodeLanguage,
} from '../utils/codeHighlight'
import {
  createDocBlockHtml, hydrateDocBlock, hydrateDocBlocks, performBlockAction, rerenderBlock, syncBlockData,
} from '../utils/docBlocks'

const props = defineProps({
  modelValue: { type: String, default: '' },
  docId: { type: [Number, String], required: true },
  comments: { type: Array, default: () => [] },
})
const emit = defineEmits(['update:modelValue', 'uploaded', 'save-request', 'comment-selection', 'comment-click', 'attachment-unlinked'])

const turndown = new TurndownService({
  headingStyle: 'atx',
  hr: '---',
  bulletListMarker: '-',
  codeBlockStyle: 'fenced',
  fence: '```',
  emDelimiter: '*',
  strongDelimiter: '**',
  linkStyle: 'inlined',
})
turndown.use(gfm)
turndown.addRule('strikeDelimiter', {
  filter: ['del', 's', 'strike'],
  replacement: (content) => `~~${content}~~`,
})
turndown.addRule('codeBlockFence', {
  filter: (node) => node.nodeName === 'PRE',
  replacement: (_content, node) => {
    const code = node.querySelector('code')
    const text = extractPreText(node)
    const match = code && code.className ? String(code.className).match(/language-([\w-]+)/) : null
    const lang = match ? match[1] : ''
    return '\n\n```' + lang + '\n' + text + '\n```\n\n'
  },
})
turndown.addRule('codeBlockBar', {
  filter: (node) => node.nodeType === 1 && node.classList && node.classList.contains('code-block-bar'),
  replacement: () => '',
})
turndown.addRule('resizableTable', {
  filter: (node) => node.nodeName === 'TABLE' && (node.classList.contains('table-edited')
    || Boolean(node.querySelector('colgroup col'))
    || Array.from(node.querySelectorAll('tr')).some((tr) => /\bheight\s*:/.test(tr.getAttribute('style') || ''))),
  replacement: (_content, node) => `\n\n${serializeResizedTable(node)}\n\n`,
})
turndown.addRule('docBlock', {
  filter: (node) => node.nodeType === 1 && node.hasAttribute && node.hasAttribute('data-doc-block'),
  replacement: (_content, node) => `\n\n${node.outerHTML}\n\n`,
})
function nodeTextColor(node) {
  if (!node || node.nodeType !== 1) return ''
  if (node.nodeName === 'FONT') return node.getAttribute('color') || ''
  if (node.nodeName === 'SPAN' && /(?:^|;)\s*color\s*:/i.test(node.getAttribute('style') || '')) {
    return node.style?.color || ''
  }
  return ''
}
turndown.addRule('coloredText', {
  filter: (node) => Boolean(nodeTextColor(node)),
  replacement: (content, node) => `<span style="color: ${escapeAttribute(nodeTextColor(node))}">${content}</span>`,
})

const editorRef = ref()
const scrollRef = ref()
const imageInputRef = ref()
const fileInputRef = ref()
const uploading = ref(false)
const isEmpty = ref(false)
const blockType = ref('p')
const formatState = reactive({
  bold: false,
  italic: false,
  strike: false,
  quote: false,
  ul: false,
  ol: false,
  codeBlock: false,
})
const selectionBubble = reactive({
  visible: false,
  quote: '',
  left: 0,
  top: 0,
})
const tableResizeHandle = reactive({
  visible: false,
  dragging: false,
  axis: 'col',
  left: 0,
  top: 0,
  width: 0,
  height: 0,
})
const tableBlockHandle = reactive({
  visible: false,
  left: 0,
  top: 0,
})
const tableMenu = reactive({
  visible: false,
  x: 0,
  y: 0,
  headerRow: true,
  headerCol: false,
  canDeleteRow: true,
  canDeleteCol: true,
})
const insertMenu = reactive({
  visible: false,
  x: 0,
  y: 0,
})
const colorMenu = reactive({
  visible: false,
  x: 0,
  y: 0,
})
const defaultTextColor = '#223035'
const currentTextColor = ref(defaultTextColor)
const colorPicker = reactive({ h: 18, s: 0.72, v: 0.86 })
const pickerHex = ref('#d97706')
const pickerColor = computed(() => hsvToHex(colorPicker.h, colorPicker.s, colorPicker.v))
const textColorItems = [
  { name: '默认', value: '#223035' },
  { name: '红色', value: '#c14b40' },
  { name: '橙色', value: '#d97706' },
  { name: '琥珀', value: '#a97728' },
  { name: '绿色', value: '#3f7d64' },
  { name: '青色', value: '#0e7490' },
  { name: '蓝色', value: '#2f6fed' },
  { name: '紫色', value: '#7c3aed' },
  { name: '赭石', value: '#c56743' },
  { name: '灰色', value: '#7d8a8b' },
]
const insertBlockItems = [
  { type: 'table', label: '表格', desc: '二维表格，可拖拽调整行高列宽', icon: Grid },
  { type: 'datasheet', label: '多维表格', desc: '可增删字段与记录的表格视图', icon: Tickets },
  { type: 'kanban', label: '看板', desc: '分组卡片，快速管理任务进度', icon: Share },
  { type: 'gantt', label: '甘特图', desc: '任务排期、进度与时间轴', icon: Calendar },
  { type: 'board', label: '画板', desc: '自由绘制草图与示意图', icon: Picture },
  { type: 'mindmap', label: '思维导图', desc: '树形节点整理思路', icon: Connection },
  { type: 'flowchart', label: '流程图', desc: '按顺序编排步骤与判断', icon: Document },
]

let lastMarkdown = ''
let lastAttachmentRefs = new Set()
let savedRange = null
let flashTimer = null
let commentFlashTimer = null
let tableHideTimer = null
let tableBlockHideTimer = null
let tableHoverContext = null
let tableResizeContext = null
let lastTableCell = null
let hoverTableCell = null
let menuTableCell = null
let pendingInsertAfterBlock = null
const TABLE_COL_MIN_WIDTH = 56

function normalizeMarkdown(value) {
  return String(value || '').replace(/\u00a0/g, ' ').trim()
}

function isInEditor(node) {
  const editor = editorRef.value
  if (!editor || !node) return false
  return node === editor || editor.contains(node)
}

function closestTag(node, tagName) {
  let current = node
  while (current && current !== editorRef.value?.parentElement) {
    if (current.nodeType === 1 && current.tagName === tagName) return current
    current = current.parentNode
  }
  return null
}

function captureSelection() {
  const sel = window.getSelection()
  if (!sel || !sel.rangeCount) return
  const range = sel.getRangeAt(0)
  if (isInEditor(range.commonAncestorContainer)) {
    savedRange = range.cloneRange()
  }
}

function restoreSelection() {
  const editor = editorRef.value
  if (!editor) return
  editor.focus()
  const sel = window.getSelection()
  if (!sel) return
  if (savedRange && isInEditor(savedRange.commonAncestorContainer)) {
    sel.removeAllRanges()
    sel.addRange(savedRange)
    return
  }
  const range = document.createRange()
  range.selectNodeContents(editor)
  range.collapse(false)
  sel.removeAllRanges()
  sel.addRange(range)
}

function hideSelectionBubble() {
  if (selectionBubble.visible) selectionBubble.visible = false
}

function updateSelectionBubble(selArg) {
  const sel = selArg || window.getSelection()
  if (!sel || !sel.rangeCount || sel.isCollapsed) {
    hideSelectionBubble()
    return
  }
  const range = sel.getRangeAt(0)
  if (!isInEditor(range.commonAncestorContainer)) {
    hideSelectionBubble()
    return
  }
  const raw = sel.toString().replace(/\u00a0/g, ' ').trim()
  if (!raw) {
    hideSelectionBubble()
    return
  }
  let rect = null
  try {
    rect = range.getBoundingClientRect()
  } catch {
    rect = null
  }
  if (!rect || (rect.width === 0 && rect.height === 0)) {
    hideSelectionBubble()
    return
  }
  selectionBubble.quote = raw.length > 500 ? raw.slice(0, 500) : raw
  selectionBubble.left = Math.min(Math.max(rect.left + rect.width / 2, 64), Math.max(64, window.innerWidth - 64))
  selectionBubble.top = Math.max(60, rect.top - 8)
  selectionBubble.visible = true
}

function commentSelection() {
  const quote = selectionBubble.quote
  hideSelectionBubble()
  if (quote) emit('comment-selection', quote)
}

function handleEditorMouseUp() {
  syncToolbar()
  updateSelectionBubble()
}

function handleEditorKeyup() {
  syncToolbar()
  updateSelectionBubble()
}

function handleEditorClick(event) {
  const editor = editorRef.value
  if (!editor) return
  const mark = event.target?.closest?.('mark.comment-highlight')
  if (mark && editor.contains(mark)) {
    emit('comment-click', mark.dataset.commentId)
  }
  const actionButton = event.target?.closest?.('[data-block-action]')
  if (!actionButton || !editor.contains(actionButton)) return
  const block = actionButton.closest('[data-doc-block]')
  if (!block) return
  const result = performBlockAction(block, actionButton.dataset.blockAction, actionButton.dataset)
  if (result.removeBlock) {
    removeDocBlock(block)
    return
  }
  if (result.message) ElMessage.warning(result.message)
  if (!result.changed) return
  afterChange()
  if (result.focusSelector) {
    nextTick(() => {
      const target = block.querySelector(result.focusSelector)
      if (target) {
        target.focus()
        target.select?.()
      }
    })
  }
}

function removeDocBlock(block) {
  if (!block || !block.parentNode) return
  const paragraph = document.createElement('p')
  paragraph.innerHTML = '<br>'
  block.replaceWith(paragraph)
  hideTableResize()
  closeTableMenu()
  closeInsertMenu()
  tableBlockHandle.visible = false
  focusParagraphAfterTable(paragraph)
  afterChange()
}

function handleEditorChange(event) {
  const editor = editorRef.value
  const target = event?.target
  if (target?.matches?.('select[data-code-lang]')) {
    handleCodeLanguageChange(target)
    return
  }
  const block = target?.closest?.('[data-doc-block]')
  if (!editor || !block || !editor.contains(block)) return
  if (target?.closest?.('[data-block-action]')) return
  syncBlockData(block)
  if (target?.dataset?.blockRerender === 'true') {
    rerenderBlock(block)
  }
  afterChange()
}

function handleSelectionChange() {
  const sel = window.getSelection()
  if (!sel || !sel.rangeCount) {
    hideSelectionBubble()
    return
  }
  const range = sel.getRangeAt(0)
  if (!isInEditor(range.commonAncestorContainer)) {
    hideSelectionBubble()
    return
  }
  captureSelection()
  syncToolbar()
  updateSelectionBubble(sel)
}

function applyCommentHighlights() {
  const editor = editorRef.value
  if (!editor) return
  clearCommentHighlights(editor)
  if (props.comments && props.comments.length) {
    highlightComments(editor, props.comments)
  }
}

function setEditorHtml(markdown) {
  const editor = editorRef.value
  if (!editor) return
  savedRange = null
  hideSelectionBubble()
  hideTableResize()
  editor.innerHTML = markdown ? renderMarkdown(markdown) : '<p><br></p>'
  isEmpty.value = !markdown
  lastAttachmentRefs = extractAttachmentIds(markdown)
  hydrateDocBlocks(editor, () => afterChange())
  applyCommentHighlights()
  decorateCodeBlocks(editor)
  if (!historyApplying) resetEditorHistory(normalizeMarkdown(turndown.turndown(editor.innerHTML || '')))
}

function closestEditableBlock(node) {
  let current = node
  const editor = editorRef.value
  while (current && current !== editor) {
    if (current.nodeType === 1) {
      const tag = current.tagName
      if (['LI', 'PRE', 'TD', 'TH', 'BLOCKQUOTE'].includes(tag)) return null
      if (['P', 'H1', 'H2', 'H3', 'H4', 'H5', 'H6', 'DIV'].includes(tag)) return current
    }
    current = current.parentNode
  }
  return null
}

function hasMeaningfulContent(fragment) {
  if ((fragment.textContent || '').trim()) return true
  return Boolean(fragment.querySelector && fragment.querySelector('img, hr, table, input, [data-doc-block]'))
}

function cleanTrailingEmptyInline(block) {
  let child = block.lastChild
  while (child) {
    if (child.nodeType === 1 && ['A', 'B', 'STRONG', 'I', 'EM', 'CODE', 'SPAN', 'U', 'S', 'STRIKE', 'MARK'].includes(child.tagName)
      && !(child.textContent || '').trim() && !child.querySelector?.('img')) {
      const prev = child.previousSibling
      block.removeChild(child)
      child = prev
    } else {
      break
    }
  }
}

function handleBlockEnter(event) {
  const editor = editorRef.value
  const sel = window.getSelection()
  if (!editor || !sel || !sel.rangeCount || !isInEditor(sel.anchorNode)) return false
  const pre = closestTag(sel.anchorNode, 'PRE')
  if (pre) return handlePreEnter(event, sel)
  const listItem = closestTag(sel.anchorNode, 'LI')
  if (listItem) return handleListEnter(event, listItem, sel)
  const block = closestEditableBlock(sel.anchorNode)
  if (!block) return false
  event.preventDefault()

  let range = sel.getRangeAt(0)
  if (!range.collapsed) {
    range.deleteContents()
    sel.collapse(range.startContainer, range.startOffset)
    range = sel.getRangeAt(0)
  }
  const afterRange = document.createRange()
  afterRange.setStart(range.startContainer, range.startOffset)
  afterRange.setEnd(block, block.childNodes.length)
  const tail = afterRange.extractContents()
  cleanTrailingEmptyInline(block)
  if (!(block.textContent || '').trim() && !block.querySelector('img, hr, br')) {
    block.innerHTML = '<br>'
  }

  const nextBlock = document.createElement('p')
  if (hasMeaningfulContent(tail)) {
    nextBlock.appendChild(tail)
  } else {
    nextBlock.innerHTML = '<br>'
  }
  block.parentNode.insertBefore(nextBlock, block.nextSibling)

  const nextRange = document.createRange()
  nextRange.selectNodeContents(nextBlock)
  nextRange.collapse(true)
  sel.removeAllRanges()
  sel.addRange(nextRange)
  try {
    if (document.queryCommandState('bold')) document.execCommand('bold', false, null)
    if (document.queryCommandState('italic')) document.execCommand('italic', false, null)
    if (document.queryCommandState('strikeThrough')) document.execCommand('strikeThrough', false, null)
  } catch {
    // ignore
  }
  captureSelection()
  handleInput()
  syncToolbar()
  return true
}

function queryState(command) {
  try {
    return document.queryCommandState(command)
  } catch {
    return false
  }
}

function syncToolbar() {
  const editor = editorRef.value
  if (!editor) return
  const sel = window.getSelection()
  if (!sel || !sel.rangeCount || !isInEditor(sel.getRangeAt(0).commonAncestorContainer)) return
  const anchor = sel.anchorNode
  formatState.bold = queryState('bold')
  formatState.italic = queryState('italic')
  formatState.strike = queryState('strikeThrough')
  formatState.ul = Boolean(closestTag(anchor, 'UL'))
  formatState.ol = Boolean(closestTag(anchor, 'OL'))
  formatState.quote = Boolean(closestTag(anchor, 'BLOCKQUOTE'))
  formatState.codeBlock = Boolean(closestTag(anchor, 'PRE'))
  let currentBlock = ''
  try {
    currentBlock = String(document.queryCommandValue('formatBlock') || '').toLowerCase().replace(/[<>]/g, '')
  } catch {
    currentBlock = ''
  }
  blockType.value = ['h1', 'h2', 'h3', 'h4'].includes(currentBlock) ? currentBlock : 'p'
}

function pruneEmptyAttachmentAnchors(editor) {
  const sel = window.getSelection()
  editor.querySelectorAll('a[href]').forEach((anchor) => {
    const href = anchor.getAttribute('href') || ''
    if (!href.includes('/api/attachments/')) return
    if ((anchor.textContent || '').trim() || anchor.querySelector('img')) return
    const parent = anchor.parentNode
    if (!parent) return
    if (sel && sel.rangeCount && (anchor === sel.anchorNode || anchor.contains(sel.anchorNode))) {
      const range = document.createRange()
      const index = Array.from(parent.childNodes).indexOf(anchor)
      range.setStart(parent, Math.max(0, index))
      range.collapse(true)
      sel.removeAllRanges()
      sel.addRange(range)
    }
    anchor.remove()
  })
}

function handleInput(event) {
  const editor = editorRef.value
  if (!editor) return
  hideSelectionBubble()
  pruneEmptyAttachmentAnchors(editor)
  const block = event?.target?.closest?.('[data-doc-block]')
  if (block && editor.contains(block)) syncBlockData(block)
  const markdown = normalizeMarkdown(turndown.turndown(editor.innerHTML || ''))
  isEmpty.value = markdown === ''
  captureSelection()
  const currentRefs = extractAttachmentIds(markdown)
  const removedRefs = Array.from(lastAttachmentRefs).filter((id) => !currentRefs.has(id))
  lastAttachmentRefs = currentRefs
  if (markdown !== lastMarkdown) {
    lastMarkdown = markdown
    emit('update:modelValue', markdown)
  }
  if (removedRefs.length) {
    emit('attachment-unlinked', removedRefs)
  }
  if (!historyApplying) {
    scheduleHistoryCommit()
    if (event?.type === 'input' && !event.isComposing) {
      const sel = window.getSelection()
      const pre = sel?.rangeCount ? closestTag(sel.getRangeAt(0).startContainer, 'PRE') : null
      if (pre && editor.contains(pre)) scheduleCodeHighlight(pre)
    }
  }
}

const HISTORY_LIMIT = 60
let editorHistory = []
let editorHistoryIndex = -1
let historyCommitTimer = null
let historyApplying = false

function currentMarkdownSnapshot() {
  const editor = editorRef.value
  if (!editor) return ''
  return normalizeMarkdown(turndown.turndown(editor.innerHTML || ''))
}

function resetEditorHistory(markdown) {
  clearTimeout(historyCommitTimer)
  historyCommitTimer = null
  editorHistory = [typeof markdown === 'string' ? markdown : '']
  editorHistoryIndex = 0
}

function commitHistorySnapshot() {
  clearTimeout(historyCommitTimer)
  historyCommitTimer = null
  if (historyApplying) return
  const snapshot = currentMarkdownSnapshot()
  if (!editorHistory.length) {
    editorHistory = [snapshot]
    editorHistoryIndex = 0
    return
  }
  if (snapshot === editorHistory[editorHistoryIndex]) return
  if (editorHistoryIndex < editorHistory.length - 1) {
    editorHistory = editorHistory.slice(0, editorHistoryIndex + 1)
  }
  editorHistory.push(snapshot)
  if (editorHistory.length > HISTORY_LIMIT) editorHistory.shift()
  editorHistoryIndex = editorHistory.length - 1
}

function scheduleHistoryCommit() {
  if (historyApplying) return
  clearTimeout(historyCommitTimer)
  historyCommitTimer = setTimeout(() => commitHistorySnapshot(), 500)
}

function restoreHistorySnapshot(markdown) {
  const editor = editorRef.value
  if (!editor) return
  historyApplying = true
  clearTimeout(historyCommitTimer)
  historyCommitTimer = null
  try {
    closeInsertMenu()
    closeTableMenu()
    closeColorMenu()
    savedRange = null
    setEditorHtml(markdown)
    lastMarkdown = markdown
    isEmpty.value = markdown === ''
    emit('update:modelValue', markdown)
  } finally {
    historyApplying = false
  }
  nextTick(() => syncToolbar())
}

function undoEditor() {
  if (!editorRef.value) return
  commitHistorySnapshot()
  if (editorHistoryIndex <= 0) {
    ElMessage.info('没有可撤销的操作')
    return
  }
  editorHistoryIndex -= 1
  restoreHistorySnapshot(editorHistory[editorHistoryIndex])
}

function redoEditor() {
  if (!editorRef.value) return
  commitHistorySnapshot()
  if (editorHistoryIndex >= editorHistory.length - 1) {
    ElMessage.info('没有可重做的操作')
    return
  }
  editorHistoryIndex += 1
  restoreHistorySnapshot(editorHistory[editorHistoryIndex])
}

function afterChange() {
  handleInput()
  syncToolbar()
}

function exec(command, value = null) {
  restoreSelection()
  try {
    document.execCommand(command, false, value)
  } catch {
    // 浏览器不支持该命令时忽略
  }
  afterChange()
}

function applyBlock(tag) {
  restoreSelection()
  try {
    document.execCommand('formatBlock', false, tag === 'p' ? '<p>' : `<${tag}>`)
  } catch {
    // ignore
  }
  afterChange()
}

function onBlockChange(event) {
  applyBlock(event.target.value)
}

function toggleQuote() {
  const sel = window.getSelection()
  const inQuote = Boolean(sel && closestTag(sel.anchorNode, 'BLOCKQUOTE'))
  applyBlock(inQuote ? 'p' : 'blockquote')
}

function blockPlainText(block) {
  const clone = block.cloneNode(true)
  clone.querySelectorAll('br').forEach((br) => br.replaceWith('\n'))
  return (clone.textContent || '').replace(/\n$/, '')
}

const CODE_LANG_OPTIONS = [
  { value: '', label: '纯文本' },
  { value: 'java', label: 'Java' },
  { value: 'sql', label: 'SQL' },
  { value: 'yml', label: 'YML' },
  { value: 'bash', label: 'Bash' },
]

function readCodeLanguage(pre, code) {
  const match = String(code?.className || '').match(/language-([\w-]+)/)
    || String(pre?.className || '').match(/language-([\w-]+)/)
  return normalizeCodeLanguage(match?.[1] || pre?.dataset?.lang || '')
}

function isExplicitPlainCode(pre, code) {
  return code?.classList?.contains('language-text')
    || pre?.classList?.contains('language-text')
    || pre?.dataset?.lang === 'text'
}

function applyCodeLanguage(pre, code, lang, explicitPlain = false) {
  const normalized = normalizeCodeLanguage(lang)
  for (const el of [pre, code]) {
    if (!el) continue
    Array.from(el.classList).forEach((cls) => {
      if (cls.startsWith('language-')) el.classList.remove(cls)
    })
  }
  if (normalized) code.classList.add(`language-${normalized}`)
  else if (explicitPlain) code.classList.add('language-text')
  pre.dataset.lang = normalized || (explicitPlain ? 'text' : '')
  pre.classList.toggle('has-code-lang', Boolean(normalized))
  return normalized
}

function codePlainText(code) {
  const clone = code.cloneNode(true)
  const breakNodes = Array.from(clone.querySelectorAll('br'))
  const redundant = new Set()
  breakNodes.forEach((br) => {
    const prev = br.previousSibling
    const next = br.nextSibling
    const prevNewline = prev && prev.nodeType === 3 && /\n$/.test(prev.data || '')
    const nextNewline = next && next.nodeType === 3 && /^\n/.test(next.data || '')
    if (prevNewline || nextNewline) redundant.add(br)
  })
  breakNodes.forEach((br) => {
    if (redundant.has(br)) br.remove()
    else br.replaceWith('\n')
  })
  return clone.textContent || ''
}

function codeDisplayHtml(text) {
  return String(text || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/\n/g, '<br>')
}

function renderCodeHighlight(pre) {
  const code = pre?.querySelector?.('code')
  if (!code) return false
  const lang = readCodeLanguage(pre, code)
  const text = codePlainText(code)
  if (!isCommentHighlightLanguage(lang) || !findCodeCommentRanges(text, lang).length) {
    const plainHtml = codeDisplayHtml(text)
    if (code.innerHTML === plainHtml) return false
    code.innerHTML = plainHtml
    return true
  }
  const html = highlightCodeText(text, lang).replace(/\n/g, '<br>')
  if (code.innerHTML === html) return false
  code.innerHTML = html
  return true
}

let codeHighlightTimer = null
let codeHighlightTarget = null

function fragmentTextLength(root) {
  let length = 0
  const visit = (node) => {
    node.childNodes.forEach((child) => {
      if (child.nodeType === 3) length += child.data.length
      else if (child.nodeName === 'BR') length += 1
      else if (child.nodeType === 1) visit(child)
    })
  }
  visit(root)
  return length
}

function codeCaretOffset(code) {
  const sel = window.getSelection()
  if (!sel || !sel.rangeCount || !sel.isCollapsed) return null
  const range = sel.getRangeAt(0)
  if (!code.contains(range.startContainer)) return null
  const before = document.createRange()
  before.selectNodeContents(code)
  try {
    before.setEnd(range.startContainer, range.startOffset)
  } catch {
    return null
  }
  return fragmentTextLength(before.cloneContents())
}

function locateCaretInCode(code, targetOffset) {
  let remaining = Math.max(0, targetOffset)
  let result = null
  const visit = (node) => {
    if (result) return
    if (node.nodeType === 3) {
      if (remaining <= node.data.length) {
        result = { node, offset: remaining }
        return
      }
      remaining -= node.data.length
      return
    }
    if (node.nodeName === 'BR') {
      const parent = node.parentNode
      const index = Array.prototype.indexOf.call(parent.childNodes, node)
      if (remaining === 0) {
        result = { node: parent, offset: index }
        return
      }
      remaining -= 1
      if (remaining <= 0) {
        result = { node: parent, offset: index + 1 }
        return
      }
      return
    }
    node.childNodes.forEach((child) => {
      visit(child)
    })
  }
  visit(code)
  return result || { node: code, offset: code.childNodes.length }
}

function rehighlightCodeBlock(pre) {
  if (!pre || !pre.isConnected) return false
  const code = pre.querySelector('code')
  if (!code) return false
  const sel = window.getSelection()
  const activeInCode = document.activeElement === editorRef.value && sel?.rangeCount
    && code.contains(sel.getRangeAt(0).startContainer)
  const offset = activeInCode ? codeCaretOffset(code) : null
  const changed = renderCodeHighlight(pre)
  if (changed && offset !== null && code.isConnected && sel) {
    const pos = locateCaretInCode(code, offset)
    const range = document.createRange()
    try {
      range.setStart(pos.node, pos.offset)
      range.collapse(true)
      sel.removeAllRanges()
      sel.addRange(range)
      savedRange = range.cloneRange()
    } catch {
      // ignore caret restore failure
    }
  }
  return changed
}

function scheduleCodeHighlight(pre) {
  if (!pre) return
  clearTimeout(codeHighlightTimer)
  codeHighlightTarget = pre
  codeHighlightTimer = setTimeout(() => {
    const target = codeHighlightTarget
    codeHighlightTarget = null
    if (target?.isConnected) rehighlightCodeBlock(target)
  }, 300)
}

function decorateCodeBlock(pre) {
  if (!pre) return null
  const existing = pre.closest('.code-block')
  if (existing) return existing
  let code = pre.querySelector('code')
  if (!code) {
    code = document.createElement('code')
    while (pre.firstChild) code.appendChild(pre.firstChild)
    pre.appendChild(code)
  }
  const wrapper = document.createElement('div')
  wrapper.className = 'code-block'
  wrapper.setAttribute('data-code-block', '1')

  const bar = document.createElement('div')
  bar.className = 'code-block-bar'
  bar.setAttribute('contenteditable', 'false')

  const label = document.createElement('span')
  label.className = 'code-block-label'
  label.textContent = '代码格式'

  const select = document.createElement('select')
  select.className = 'code-lang-select'
  select.setAttribute('data-code-lang', '1')
  select.setAttribute('aria-label', '代码格式')
  const explicitPlain = isExplicitPlainCode(pre, code)
  const codeText = codePlainText(code)
  const initialLang = explicitPlain ? '' : resolveCodeLanguage(readCodeLanguage(pre, code), codeText)
  const currentLang = applyCodeLanguage(pre, code, initialLang, explicitPlain && !initialLang)
  renderCodeHighlight(pre)
  const options = [...CODE_LANG_OPTIONS]
  if (currentLang && !options.some((opt) => opt.value === currentLang)) {
    options.push({ value: currentLang, label: currentLang.toUpperCase() })
  }
  options.forEach((item) => {
    const option = document.createElement('option')
    option.value = item.value
    option.textContent = item.label
    select.appendChild(option)
  })
  select.value = currentLang

  bar.appendChild(label)
  bar.appendChild(select)
  pre.parentNode.insertBefore(wrapper, pre)
  wrapper.appendChild(bar)
  wrapper.appendChild(pre)
  return wrapper
}

function decorateCodeBlocks(editor) {
  if (!editor) return
  editor.querySelectorAll('pre').forEach((pre) => decorateCodeBlock(pre))
}

function handleCodeLanguageChange(select) {
  const wrapper = select?.closest?.('.code-block')
  const pre = wrapper?.querySelector('pre')
  if (!pre) return
  const code = pre.querySelector('code') || pre
  const lang = applyCodeLanguage(pre, code, select.value, select.value === '')
  rehighlightCodeBlock(pre)
  select.value = lang
  afterChange()
}

function toggleCodeBlock() {
  const editor = editorRef.value
  if (!editor) return
  restoreSelection()
  const sel = window.getSelection()
  if (!sel || !sel.rangeCount || !isInEditor(sel.anchorNode)) return
  const pre = closestTag(sel.anchorNode, 'PRE')
  if (pre) {
    const paragraph = document.createElement('p')
    const text = extractPreText(pre)
    if (text) {
      paragraph.innerHTML = text.split('\n').map((line) => escapeHtml(line)).join('<br>')
    } else {
      paragraph.innerHTML = '<br>'
    }
    const container = pre.closest('.code-block') || pre
    container.parentNode.replaceChild(paragraph, container)
    const range = setCaretInElement(paragraph, Boolean(text))
    savedRange = range.cloneRange()
    afterChange()
    return
  }
  const block = closestEditableBlock(sel.anchorNode)
  if (!block) return
  const text = blockPlainText(block)
  const newPre = document.createElement('pre')
  const code = document.createElement('code')
  if (text) {
    code.innerHTML = text.split('\n').map((line) => escapeHtml(line)).join('<br>')
  } else {
    code.innerHTML = '<br>'
  }
  newPre.appendChild(code)
  block.parentNode.replaceChild(newPre, block)
  decorateCodeBlock(newPre)
  const range = setCaretInElement(code, Boolean(text))
  savedRange = range.cloneRange()
  afterChange()
}

function handlePreEnter(event, sel) {
  event.preventDefault()
  let range = sel.getRangeAt(0)
  if (!range.collapsed) {
    range.deleteContents()
    sel.collapse(range.startContainer, range.startOffset)
    range = sel.getRangeAt(0)
  }
  const lineBreak = document.createElement('br')
  range.insertNode(lineBreak)
  const parentBlock = lineBreak.parentNode
  let sibling = lineBreak.nextSibling
  let hasMeaningfulAfter = false
  while (sibling) {
    const next = sibling.nextSibling
    if (sibling.nodeType === 3 && sibling.textContent.length === 0) {
      sibling.remove()
      sibling = next
      continue
    }
    if (sibling.nodeType === 1 && sibling.tagName === 'BR' && !next) break
    hasMeaningfulAfter = true
    break
  }
  if (!hasMeaningfulAfter) {
    const existingPlaceholder = lineBreak.nextSibling
    if (!existingPlaceholder || existingPlaceholder.nodeType !== 1 || existingPlaceholder.tagName !== 'BR') {
      const placeholder = document.createElement('br')
      parentBlock.appendChild(placeholder)
    }
  }
  const nextRange = document.createRange()
  nextRange.setStartAfter(lineBreak)
  nextRange.collapse(true)
  sel.removeAllRanges()
  sel.addRange(nextRange)
  savedRange = nextRange.cloneRange()
  handleInput()
  syncToolbar()
  return true
}

function extractPreText(pre) {
  return codePlainText(pre).replace(/\n$/, '')
}

function setCaretInElement(element, atEnd) {
  const sel = window.getSelection()
  const range = document.createRange()
  range.selectNodeContents(element)
  range.collapse(!atEnd)
  sel.removeAllRanges()
  sel.addRange(range)
  return range
}

function handleListEnter(event, listItem, sel) {
  event.preventDefault()
  let range = sel.getRangeAt(0)
  if (!range.collapsed) {
    range.deleteContents()
    sel.collapse(range.startContainer, range.startOffset)
    range = sel.getRangeAt(0)
  }
  const isEmpty = !(listItem.textContent || '').trim() && !listItem.querySelector('img, hr, table')
  if (isEmpty) {
    const list = listItem.parentElement
    const paragraph = document.createElement('p')
    paragraph.innerHTML = '<br>'
    list.parentNode.insertBefore(paragraph, list.nextSibling)
    listItem.remove()
    if (!list.querySelector('li')) list.remove()
    const nextRange = setCaretInElement(paragraph, false)
    savedRange = nextRange.cloneRange()
    handleInput()
    syncToolbar()
    return true
  }
  const tailRange = document.createRange()
  tailRange.setStart(range.startContainer, range.startOffset)
  tailRange.setEnd(listItem, listItem.childNodes.length)
  const tail = tailRange.extractContents()
  cleanTrailingEmptyInline(listItem)
  if (!(listItem.textContent || '').trim() && !listItem.querySelector('img, hr, br')) {
    listItem.innerHTML = '<br>'
  }
  const nextItem = document.createElement('li')
  if (hasMeaningfulContent(tail)) {
    nextItem.appendChild(tail)
  } else {
    nextItem.innerHTML = '<br>'
  }
  listItem.parentNode.insertBefore(nextItem, listItem.nextSibling)
  const nextRange = setCaretInElement(nextItem, false)
  savedRange = nextRange.cloneRange()
  handleInput()
  syncToolbar()
  return true
}

function toggleList(tagName) {
  const editor = editorRef.value
  if (!editor) return
  restoreSelection()
  const sel = window.getSelection()
  if (!sel || !sel.rangeCount || !isInEditor(sel.anchorNode)) return
  const listItem = closestTag(sel.anchorNode, 'LI')
  if (listItem && listItem.parentElement) {
    const list = listItem.parentElement
    const items = Array.from(list.children).filter((el) => el.tagName === 'LI')
    const currentIndex = items.indexOf(listItem)
    if (list.tagName === tagName) {
      const paragraph = document.createElement('p')
      if (hasMeaningfulContent(listItem)) {
        paragraph.innerHTML = listItem.innerHTML
      } else {
        paragraph.innerHTML = '<br>'
      }
      list.parentNode.insertBefore(paragraph, list.nextSibling)
      listItem.remove()
      if (!list.querySelector('li')) list.remove()
      const range = setCaretInElement(paragraph, Boolean((paragraph.textContent || '').trim()))
      savedRange = range.cloneRange()
    } else {
      const newList = document.createElement(tagName)
      list.parentNode.replaceChild(newList, list)
      for (const item of items) newList.appendChild(item)
      const target = items[currentIndex] || newList.querySelector('li')
      if (target) {
        const range = setCaretInElement(target, Boolean((target.textContent || '').trim()))
        savedRange = range.cloneRange()
      }
    }
    afterChange()
    return
  }
  const block = closestEditableBlock(sel.anchorNode)
  if (!block) return
  const list = document.createElement(tagName)
  const newItem = document.createElement('li')
  if (hasMeaningfulContent(block)) {
    newItem.innerHTML = block.innerHTML
  } else {
    newItem.innerHTML = '<br>'
  }
  list.appendChild(newItem)
  const prev = block.previousElementSibling
  const next = block.nextElementSibling
  if (prev && prev.tagName === tagName && prev.parentElement === block.parentElement) {
    prev.appendChild(newItem)
    block.remove()
  } else if (next && next.tagName === tagName && next.parentElement === block.parentElement) {
    next.insertBefore(newItem, next.firstChild)
    block.remove()
  } else {
    block.parentNode.replaceChild(list, block)
  }
  const range = setCaretInElement(newItem, Boolean((newItem.textContent || '').trim()))
  savedRange = range.cloneRange()
  afterChange()
}

function toggleInlineCode() {
  restoreSelection()
  const sel = window.getSelection()
  if (!sel || sel.isCollapsed) return
  const existing = closestTag(sel.anchorNode, 'CODE')
  if (existing && existing.parentElement) {
    const textNode = document.createTextNode(existing.textContent || '')
    existing.parentElement.replaceChild(textNode, existing)
    const range = document.createRange()
    range.selectNodeContents(textNode)
    sel.removeAllRanges()
    sel.addRange(range)
  } else {
    const text = sel.toString()
    document.execCommand('insertHTML', false, `<code>${escapeHtml(text)}</code>`)
  }
  afterChange()
}

function insertHorizontalRule() {
  restoreSelection()
  try {
    document.execCommand('insertHorizontalRule')
  } catch {
    // ignore
  }
  afterChange()
}

function insertTable() {
  restoreSelection()
  const html = '<table><thead><tr><th>列 1</th><th>列 2</th><th>列 3</th></tr></thead>'
    + '<tbody><tr><td>内容</td><td>内容</td><td>内容</td></tr>'
    + '<tr><td>内容</td><td>内容</td><td>内容</td></tr></tbody></table><p><br></p>'
  try {
    document.execCommand('insertHTML', false, html)
  } catch {
    // ignore
  }
  afterChange()
}

function clampUnit(value) {
  return Math.min(1, Math.max(0, Number(value) || 0))
}

function hsvToHex(h, s, v) {
  const hue = ((Number(h) || 0) % 360 + 360) % 360
  const sat = clampUnit(s)
  const val = clampUnit(v)
  const c = val * sat
  const x = c * (1 - Math.abs(((hue / 60) % 2) - 1))
  const m = val - c
  const rgb = [[c, x, 0], [x, c, 0], [0, c, x], [0, x, c], [x, 0, c], [c, 0, x]][Math.floor(hue / 60) % 6]
  return `#${rgb.map((n) => Math.round((n + m) * 255).toString(16).padStart(2, '0')).join('')}`
}

function normalizeHexColor(input) {
  const raw = String(input || '').trim().replace(/^#/, '')
  if (/^[0-9a-fA-F]{3}$/.test(raw)) {
    return `#${raw.split('').map((ch) => ch + ch).join('').toLowerCase()}`
  }
  if (/^[0-9a-fA-F]{6}$/.test(raw)) return `#${raw.toLowerCase()}`
  return null
}

function hexToHsv(input) {
  const hex = normalizeHexColor(input)
  if (!hex) return null
  const r = parseInt(hex.slice(1, 3), 16) / 255
  const g = parseInt(hex.slice(3, 5), 16) / 255
  const b = parseInt(hex.slice(5, 7), 16) / 255
  const max = Math.max(r, g, b)
  const min = Math.min(r, g, b)
  const delta = max - min
  let h = 0
  if (delta) {
    if (max === r) h = 60 * (((g - b) / delta) % 6)
    else if (max === g) h = 60 * ((b - r) / delta + 2)
    else h = 60 * ((r - g) / delta + 4)
  }
  if (h < 0) h += 360
  return { h, s: max ? delta / max : 0, v: max }
}

function setPickerFromHex(input) {
  const hex = normalizeHexColor(input)
  if (!hex) return false
  const hsv = hexToHsv(hex)
  colorPicker.h = hsv.h
  colorPicker.s = hsv.s
  colorPicker.v = hsv.v
  pickerHex.value = hex
  return true
}

function syncPickerHex() {
  pickerHex.value = pickerColor.value
}

function updateSvFromPointer(event, el) {
  const rect = el.getBoundingClientRect()
  if (!rect.width || !rect.height) return
  colorPicker.s = clampUnit((event.clientX - rect.left) / rect.width)
  colorPicker.v = 1 - clampUnit((event.clientY - rect.top) / rect.height)
  syncPickerHex()
}

function startSvDrag(event) {
  event.preventDefault()
  const el = event.currentTarget
  updateSvFromPointer(event, el)
  const move = (moveEvent) => updateSvFromPointer(moveEvent, el)
  const stop = () => {
    window.removeEventListener('pointermove', move)
    window.removeEventListener('pointerup', stop)
    window.removeEventListener('pointercancel', stop)
  }
  window.addEventListener('pointermove', move)
  window.addEventListener('pointerup', stop)
  window.addEventListener('pointercancel', stop)
}

function updateHueFromPointer(event, el) {
  const rect = el.getBoundingClientRect()
  if (!rect.width) return
  colorPicker.h = Math.min(359.9, clampUnit((event.clientX - rect.left) / rect.width) * 360)
  syncPickerHex()
}

function startHueDrag(event) {
  event.preventDefault()
  const el = event.currentTarget
  updateHueFromPointer(event, el)
  const move = (moveEvent) => updateHueFromPointer(moveEvent, el)
  const stop = () => {
    window.removeEventListener('pointermove', move)
    window.removeEventListener('pointerup', stop)
    window.removeEventListener('pointercancel', stop)
  }
  window.addEventListener('pointermove', move)
  window.addEventListener('pointerup', stop)
  window.addEventListener('pointercancel', stop)
}

function onPickerHexChange() {
  if (!setPickerFromHex(pickerHex.value)) pickerHex.value = pickerColor.value
}

function applyPickerColor() {
  const hex = normalizeHexColor(pickerHex.value)
  if (hex) setPickerFromHex(hex)
  applyTextColor(pickerColor.value)
}

function closeColorMenu() {
  if (colorMenu.visible) colorMenu.visible = false
}

function toggleColorMenu(event) {
  if (colorMenu.visible) {
    colorMenu.visible = false
    return
  }
  const rect = event?.currentTarget?.getBoundingClientRect?.()
  if (!rect) return
  captureSelection()
  closeInsertMenu()
  closeTableMenu()
  setPickerFromHex(currentTextColor.value)
  colorMenu.x = Math.min(Math.max(8, rect.left), Math.max(8, window.innerWidth - 266))
  let y = rect.bottom + 6
  const menuHeight = Math.min(420, window.innerHeight - 16)
  if (y + menuHeight > window.innerHeight - 8) y = Math.max(8, window.innerHeight - menuHeight - 8)
  colorMenu.y = y
  colorMenu.visible = true
}

function getSavedTextSelection() {
  const editor = editorRef.value
  if (!editor) return null
  editor.focus()
  const sel = window.getSelection()
  if (!sel) return null
  if (savedRange && savedRange.startContainer && savedRange.endContainer
    && isInEditor(savedRange.startContainer) && isInEditor(savedRange.endContainer)) {
    sel.removeAllRanges()
    sel.addRange(savedRange.cloneRange())
  }
  if (!sel.rangeCount || sel.isCollapsed || !isInEditor(sel.anchorNode)) return null
  return sel
}

function applyTextColor(inputColor) {
  const editor = editorRef.value
  if (!editor) return
  colorMenu.visible = false
  if (document.activeElement?.closest?.('[data-doc-block]')) {
    ElMessage.info('请先在正文中选中文字')
    return
  }
  const targetColor = String(inputColor || '').trim() || defaultTextColor
  const sel = getSavedTextSelection()
  if (!sel) {
    ElMessage.info('请先选中要设置颜色的文字')
    return
  }
  let applied = false
  try {
    document.execCommand('styleWithCSS', false, true)
    applied = document.execCommand('foreColor', false, targetColor)
  } catch {
    applied = false
  } finally {
    try {
      document.execCommand('styleWithCSS', false, false)
    } catch {
      // 忽略不支持 styleWithCSS 的环境
    }
  }
  if (!applied) {
    const range = sel.getRangeAt(0)
    const span = document.createElement('span')
    span.style.color = targetColor
    span.appendChild(range.extractContents())
    range.insertNode(span)
  }
  currentTextColor.value = targetColor
  setPickerFromHex(targetColor)
  savedRange = sel.rangeCount ? sel.getRangeAt(0).cloneRange() : null
  afterChange()
}

function closeInsertMenu() {
  pendingInsertAfterBlock = null
  if (insertMenu.visible) insertMenu.visible = false
}

function openInsertMenuBelowTable() {
  const table = activeTableContext()?.table
  if (!table) return
  closeTableMenu()
  closeColorMenu()
  closeInsertMenu()
  pendingInsertAfterBlock = table
  const rect = table.getBoundingClientRect()
  const menuWidth = 286
  const menuHeight = Math.min(430, window.innerHeight - 16)
  insertMenu.x = Math.min(Math.max(8, rect.left), Math.max(8, window.innerWidth - menuWidth))
  let y = rect.bottom + 6
  if (y + menuHeight > window.innerHeight - 8) y = Math.max(8, window.innerHeight - menuHeight - 8)
  insertMenu.y = y
  insertMenu.visible = true
}

function toggleInsertMenu(event) {
  if (insertMenu.visible) {
    closeInsertMenu()
    return
  }
  const rect = event?.currentTarget?.getBoundingClientRect?.()
  if (!rect) return
  closeTableMenu()
  closeColorMenu()
  insertMenu.x = Math.min(Math.max(8, rect.left), Math.max(8, window.innerWidth - 286))
  insertMenu.y = rect.bottom + 6
  insertMenu.visible = true
}

function insertTableAfterBlock(reference) {
  const editor = editorRef.value
  if (!editor || !reference || reference.parentNode !== editor) {
    insertTable()
    return
  }
  const holder = document.createElement('div')
  holder.innerHTML = '<table><thead><tr><th>列 1</th><th>列 2</th><th>列 3</th></tr></thead>'
    + '<tbody><tr><td>内容</td><td>内容</td><td>内容</td></tr>'
    + '<tr><td>内容</td><td>内容</td><td>内容</td></tr></tbody></table><p><br></p>'
  const nodes = Array.from(holder.children)
  let ref = reference
  nodes.forEach((node) => {
    editor.insertBefore(node, ref.nextSibling)
    ref = node
  })
  if (ref.tagName === 'P') focusParagraphAfterTable(ref)
  afterChange()
}

function insertDocBlock(type) {
  const editor = editorRef.value
  const afterBlock = pendingInsertAfterBlock && editor?.contains(pendingInsertAfterBlock)
    ? pendingInsertAfterBlock
    : null
  closeInsertMenu()
  if (type === 'table') {
    if (afterBlock) {
      insertTableAfterBlock(afterBlock)
      return
    }
    insertTable()
    return
  }
  if (!editor) return
  const blockHtml = createDocBlockHtml(type)
  if (!blockHtml) return
  const holder = document.createElement('div')
  holder.innerHTML = `${blockHtml}<p data-insert-tail="1"><br></p>`
  const nodes = Array.from(holder.childNodes).filter((node) => node.nodeType === 1)
  const insertedBlock = nodes[0]
  if (!insertedBlock) return

  const activeBlock = document.activeElement?.closest?.('[data-doc-block]')
  let reference = afterBlock
  if (!reference) {
    if (activeBlock && editor.contains(activeBlock)) {
      reference = activeBlock
    } else {
      const sel = window.getSelection()
      const anchor = sel?.rangeCount ? sel.getRangeAt(0).startContainer : savedRange?.startContainer
      if (anchor === editor) {
        reference = editor.lastElementChild
      } else if (anchor && editor.contains(anchor)) {
        let top = anchor.nodeType === 1 ? anchor : anchor.parentNode
        while (top && top.parentNode !== editor) top = top.parentNode
        if (top && top.parentNode === editor) reference = top
      } else {
        reference = editor.lastElementChild
      }
    }
  }
  let ref = reference && reference.parentNode === editor ? reference : editor.lastElementChild
  if (ref && ref.parentNode === editor) {
    nodes.forEach((node) => {
      editor.insertBefore(node, ref.nextSibling)
      ref = node
    })
  } else {
    nodes.forEach((node) => editor.appendChild(node))
  }
  hydrateDocBlock(insertedBlock, () => afterChange())
  const tail = editor.querySelector('[data-insert-tail="1"]')
  if (tail) {
    tail.removeAttribute('data-insert-tail')
    focusParagraphAfterTable(tail)
  }
  afterChange()
}

async function insertLink() {
  captureSelection()
  const sel = window.getSelection()
  const selectedText = sel && !sel.isCollapsed && isInEditor(sel.anchorNode) ? sel.toString() : ''
  let url = ''
  try {
    const result = await ElMessageBox.prompt(
      selectedText ? `为「${selectedText.slice(0, 24)}」设置链接地址` : '请输入链接地址',
      '插入链接',
      {
        confirmButtonText: '插入',
        cancelButtonText: '取消',
        inputValue: 'https://',
        inputPlaceholder: 'https://example.com',
        inputValidator: (value) => {
          const text = String(value || '').trim()
          if (!text) return '请输入链接地址'
          if (!/^(https?:\/\/|\/)\S+$/i.test(text)) return '请输入 http(s):// 开头的地址或站内路径'
          return true
        },
      },
    )
    url = String(result.value || '').trim()
  } catch {
    return
  }
  restoreSelection()
  const label = selectedText || url
  document.execCommand('insertHTML', false,
    `<a href="${escapeAttribute(url)}" target="_blank" rel="noopener">${escapeHtml(label)}</a>`)
  afterChange()
}

function pickImage() {
  if (uploading.value) return
  captureSelection()
  imageInputRef.value?.click()
}

function pickFile() {
  if (uploading.value) return
  captureSelection()
  fileInputRef.value?.click()
}

async function onImagePicked(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (file) await uploadAndInsert(file, 'image')
}

async function onFilePicked(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (file) await uploadAndInsert(file, 'file')
}

function attachmentHtml(attachment) {
  const label = escapeHtml(attachment.originalName || '文件')
  if (attachment.image) {
    return `<img src="${escapeAttribute(attachment.url)}" alt="${escapeAttribute(attachment.originalName || '图片')}"><p><br></p>`
  }
  return `<a href="${escapeAttribute(attachment.url)}" target="_blank" rel="noopener">${label}</a><p><br></p>`
}

function insertHtml(html) {
  const editor = editorRef.value
  if (!editor) return
  restoreSelection()
  try {
    document.execCommand('insertHTML', false, html)
  } catch {
    editor.insertAdjacentHTML('beforeend', html)
  }
  afterChange()
}

async function uploadAndInsert(file, kind) {
  if (uploading.value) return
  uploading.value = true
  try {
    const res = await api.uploadAttachment(props.docId, file)
    const attachment = res.data
    emit('uploaded', attachment)
    const html = kind === 'file' && attachment.image
      ? `<a href="${escapeAttribute(attachment.url)}" target="_blank" rel="noopener">${escapeHtml(attachment.originalName)}</a><p><br></p>`
      : attachmentHtml(attachment)
    insertHtml(html)
    ElMessage.success('已上传并插入正文')
  } catch {
    // 请求拦截器已提示
  } finally {
    uploading.value = false
  }
}

function insertAttachment(attachment) {
  if (!attachment) return
  insertHtml(attachmentHtml(attachment))
}

function handlePaste(event) {
  if (event.target?.closest?.('[data-doc-block]')) return
  const html = event.clipboardData?.getData('text/html')
  const text = event.clipboardData?.getData('text/plain')
  if (html) {
    event.preventDefault()
    const clean = DOMPurify.sanitize(html, {
      FORBID_TAGS: ['style', 'script', 'iframe', 'object', 'embed', 'form', 'input'],
      FORBID_ATTR: ['style', 'class', 'id'],
      ADD_ATTR: ['target', 'rel'],
    })
    document.execCommand('insertHTML', false, clean)
    afterChange()
  } else if (text) {
    event.preventDefault()
    document.execCommand('insertText', false, text)
    afterChange()
  }
}

function handleKeydown(event) {
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's') {
    event.preventDefault()
    emit('save-request')
    return
  }
  const shortcutKey = String(event.key || '').toLowerCase()
  if ((event.ctrlKey || event.metaKey) && !event.altKey && (shortcutKey === 'z' || shortcutKey === 'y')
    && !event.target?.closest?.('[data-doc-block]')) {
    event.preventDefault()
    if (shortcutKey === 'y' || event.shiftKey) redoEditor()
    else undoEditor()
    return
  }
  if (event.target?.matches?.('select[data-code-lang]')) return
  if (event.target?.closest?.('[data-doc-block]')) return
  if (event.key === 'Escape') {
    closeInsertMenu()
    closeTableMenu()
    closeColorMenu()
    hideTableResize()
    return
  }
  if (event.key === 'Enter' && !event.shiftKey && !event.ctrlKey && !event.metaKey && !event.altKey) {
    handleBlockEnter(event)
    return
  }
  if (event.key === 'Tab' && !event.ctrlKey && !event.metaKey && !event.altKey) {
    const sel = window.getSelection()
    if (sel && closestTag(sel.anchorNode, 'PRE')) {
      event.preventDefault()
      document.execCommand('insertText', false, '  ')
      afterChange()
    }
  }
}

function flashElement(el) {
  el.classList.remove('outline-flash')
  void el.offsetWidth
  el.classList.add('outline-flash')
  clearTimeout(flashTimer)
  flashTimer = setTimeout(() => el.classList.remove('outline-flash'), 1200)
}

function scrollToHeading(index) {
  const scroller = scrollRef.value
  const editor = editorRef.value
  if (!scroller || !editor) return
  const el = editor.querySelectorAll('h1,h2,h3,h4,h5,h6')[index]
  if (!el) return
  const top = el.getBoundingClientRect().top - scroller.getBoundingClientRect().top + scroller.scrollTop - 20
  scroller.scrollTo({ top: Math.max(0, top), behavior: 'smooth' })
  flashElement(el)
}

function scrollToComment(commentId) {
  const scroller = scrollRef.value
  const editor = editorRef.value
  if (!scroller || !editor || commentId == null) return
  const marks = Array.from(editor.querySelectorAll('mark.comment-highlight'))
    .filter((mark) => mark.dataset.commentId === String(commentId))
  if (!marks.length) return
  const first = marks[0]
  const top = first.getBoundingClientRect().top - scroller.getBoundingClientRect().top + scroller.scrollTop - 140
  scroller.scrollTo({ top: Math.max(0, top), behavior: 'smooth' })
  marks.forEach((mark) => {
    mark.classList.remove('comment-flash')
    void mark.offsetWidth
    mark.classList.add('comment-flash')
  })
  clearTimeout(commentFlashTimer)
  commentFlashTimer = setTimeout(() => {
    marks.forEach((mark) => mark.classList.remove('comment-flash'))
  }, 1500)
}

function focus() {
  editorRef.value?.focus()
}

function extractAttachmentIds(markdown) {
  const ids = new Set()
  const re = /\/api\/attachments\/(\d+)\/(?:content|download)/g
  let match
  while ((match = re.exec(String(markdown || '')))) {
    ids.add(Number(match[1]))
  }
  return ids
}

function serializeResizedTable(table) {
  const clone = table.cloneNode(true)
  clone.querySelectorAll('mark.comment-highlight').forEach((mark) => {
    mark.replaceWith(...Array.from(mark.childNodes))
  })
  clone.querySelectorAll('.comment-flash').forEach((el) => el.classList.remove('comment-flash'))
  clone.querySelectorAll('[contenteditable]').forEach((el) => el.removeAttribute('contenteditable'))
  clone.querySelectorAll('[spellcheck]').forEach((el) => el.removeAttribute('spellcheck'))
  const hasColWidths = Boolean(clone.querySelector('colgroup col'))
  const hasRowHeights = Array.from(clone.querySelectorAll('tr'))
    .some((tr) => /\bheight\s*:/.test(tr.getAttribute('style') || ''))
  if (hasColWidths) {
    clone.classList.add('table-resized')
    clone.style.tableLayout = 'fixed'
    if (!clone.style.width || clone.style.width === 'auto') clone.style.width = '100%'
  }
  if (hasRowHeights) clone.classList.add('table-row-resized')
  return clone.outerHTML.replace(/\s*\n\s*/g, ' ')
}

function removeAttachmentReferences(attachmentId, options = {}) {
  const editor = editorRef.value
  const id = Number(attachmentId)
  if (!editor || !Number.isFinite(id)) return false
  const marker = `/api/attachments/${id}/`
  const targets = Array.from(editor.querySelectorAll('a[href], img[src]')).filter((el) => {
    const url = el.getAttribute('href') || el.getAttribute('src') || ''
    return url.includes(marker)
  })
  if (!targets.length) return false
  targets.forEach((el) => el.remove())
  if (options.silent) lastAttachmentRefs.delete(id)
  afterChange()
  return true
}

function cancelHideTableResize() {
  clearTimeout(tableHideTimer)
  tableHideTimer = null
}

function hideTableResize() {
  cancelHideTableResize()
  if (tableResizeHandle.dragging) return
  tableResizeHandle.visible = false
  tableHoverContext = null
}

function scheduleHideTableResize() {
  if (tableResizeHandle.dragging) return
  cancelHideTableResize()
  tableHideTimer = setTimeout(() => {
    if (!tableResizeHandle.dragging) tableResizeHandle.visible = false
  }, 160)
}

function handleEditorScroll() {
  hideSelectionBubble()
  closeTableMenu()
  closeInsertMenu()
  closeColorMenu()
  if (!tableResizeHandle.dragging) {
    tableResizeHandle.visible = false
    tableHoverContext = null
    tableBlockHandle.visible = false
  }
}

function handleEditorMouseLeave() {
  scheduleHideTableResize()
  scheduleTableBlockHide()
}

function handleWindowResize() {
  hideSelectionBubble()
  closeTableMenu()
  closeInsertMenu()
  closeColorMenu()
  if (!tableResizeHandle.dragging) {
    tableResizeHandle.visible = false
    tableHoverContext = null
    tableBlockHandle.visible = false
  }
}

function visibleScrollBounds() {
  const sRect = scrollRef.value?.getBoundingClientRect?.()
  if (!sRect) return { left: 0, top: 0, right: window.innerWidth, bottom: window.innerHeight }
  return {
    left: Math.max(0, sRect.left),
    top: Math.max(0, sRect.top),
    right: Math.min(window.innerWidth, sRect.right),
    bottom: Math.min(window.innerHeight, sRect.bottom),
  }
}

function updateTableColHandleRect(table, boundaryX) {
  const rect = table.getBoundingClientRect()
  const bounds = visibleScrollBounds()
  const top = Math.max(bounds.top, rect.top)
  const bottom = Math.min(bounds.bottom, rect.bottom)
  tableResizeHandle.axis = 'col'
  tableResizeHandle.left = boundaryX
  tableResizeHandle.top = top
  tableResizeHandle.height = Math.max(24, bottom - top)
}

function updateTableRowHandleRect(table, boundaryY) {
  const rect = table.getBoundingClientRect()
  const bounds = visibleScrollBounds()
  const left = Math.max(bounds.left, rect.left)
  const right = Math.min(bounds.right, rect.right)
  tableResizeHandle.axis = 'row'
  tableResizeHandle.left = left
  tableResizeHandle.top = boundaryY
  tableResizeHandle.width = Math.max(80, right - left)
}

function handleEditorMouseMove(event) {
  if (tableResizeHandle.dragging) return
  const editor = editorRef.value
  const target = event.target
  if (!editor || !target || !isInEditor(target)) {
    scheduleHideTableResize()
    scheduleTableBlockHide()
    return
  }
  const cell = target.closest?.('th, td')
  const table = cell?.closest?.('table')
  if (!cell || !table || !editor.contains(table)) {
    scheduleHideTableResize()
    scheduleTableBlockHide()
    return
  }
  updateTableBlockHandle(table)
  hoverTableCell = cell
  const rect = cell.getBoundingClientRect()
  const row = cell.parentElement
  const rows = Array.from(table.rows || [])
  const rowIndex = row ? rows.indexOf(row) : -1
  const next = cell.nextElementSibling
  const colCount = rows[0]?.cells?.length || 0
  const colIndex = cell.cellIndex
  const nearRight = Math.abs(event.clientX - rect.right) <= 6
  const nearLeft = Math.abs(event.clientX - rect.left) <= 6
  const withinVertical = event.clientY >= rect.top - 4 && event.clientY <= rect.bottom + 4
  if (withinVertical && cell.colSpan <= 1) {
    if (nearRight && colIndex >= 0) {
      if (next && colIndex < colCount - 1 && next.colSpan <= 1) {
        cancelHideTableResize()
        tableHoverContext = { table, axis: 'col', mode: 'inner', colIndex }
        updateTableColHandleRect(table, rect.right)
        tableResizeHandle.visible = true
        return
      }
      if (colIndex === colCount - 1) {
        cancelHideTableResize()
        tableHoverContext = { table, axis: 'col', mode: 'right', colIndex }
        updateTableColHandleRect(table, rect.right)
        tableResizeHandle.visible = true
        return
      }
    }
    if (nearLeft) {
      if (colIndex > 0) {
        cancelHideTableResize()
        tableHoverContext = { table, axis: 'col', mode: 'inner', colIndex: colIndex - 1 }
        updateTableColHandleRect(table, rect.left)
        tableResizeHandle.visible = true
        return
      }
      if (colIndex === 0) {
        cancelHideTableResize()
        tableHoverContext = { table, axis: 'col', mode: 'left', colIndex: 0 }
        updateTableColHandleRect(table, rect.left)
        tableResizeHandle.visible = true
        return
      }
    }
  }
  const withinHorizontal = event.clientX >= rect.left - 4 && event.clientX <= rect.right + 4
  if (withinHorizontal && rowIndex >= 0 && cell.rowSpan <= 1) {
    if (Math.abs(event.clientY - rect.bottom) <= 6) {
      cancelHideTableResize()
      tableHoverContext = { table, axis: 'row', mode: 'normal', rowIndex }
      updateTableRowHandleRect(table, rect.bottom)
      tableResizeHandle.visible = true
      return
    }
    if (Math.abs(event.clientY - rect.top) <= 6) {
      cancelHideTableResize()
      tableHoverContext = rowIndex > 0
        ? { table, axis: 'row', mode: 'normal', rowIndex: rowIndex - 1 }
        : { table, axis: 'row', mode: 'top', rowIndex: 0 }
      updateTableRowHandleRect(table, rect.top)
      tableResizeHandle.visible = true
      return
    }
  }
  scheduleHideTableResize()
}

function ensureTableColgroup(table, count) {
  let colgroup = Array.from(table.children).find((el) => el.tagName === 'COLGROUP')
  if (!colgroup) {
    colgroup = document.createElement('colgroup')
    table.insertBefore(colgroup, table.firstChild)
  }
  while (colgroup.children.length < count) colgroup.appendChild(document.createElement('col'))
  while (colgroup.children.length > count) colgroup.removeChild(colgroup.lastElementChild)
  return colgroup
}

function applyTableColumnWidths(colgroup, widths) {
  const total = widths.reduce((sum, width) => sum + width, 0)
  if (!total) return
  Array.from(colgroup.children).forEach((col, index) => {
    col.style.width = `${((widths[index] / total) * 100).toFixed(3)}%`
  })
}

function bindTableResizeListeners(axis) {
  cancelHideTableResize()
  document.body.classList.add('qingjian-table-resizing')
  document.body.classList.toggle('axis-row', axis === 'row')
  window.addEventListener('pointermove', handleTableResizeMove)
  window.addEventListener('pointerup', stopTableResize)
  window.addEventListener('pointercancel', stopTableResize)
}

function startTableResize(event) {
  const hover = tableHoverContext
  if (!hover?.table) return
  const table = hover.table
  if (hover.axis === 'row') {
    const rows = Array.from(table.rows || [])
    const row = rows[hover.rowIndex]
    if (!row) return
    const height = row.getBoundingClientRect().height
    row.style.height = `${height}px`
    table.classList.add('table-row-resized')
    if (hover.mode === 'top') {
      const tableRect = table.getBoundingClientRect()
      const scroller = scrollRef.value
      const editor = editorRef.value
      const scrollerTop = scroller ? scroller.getBoundingClientRect().top : tableRect.top
      const editorTop = editor ? editor.getBoundingClientRect().top : tableRect.top
      const prev = table.previousElementSibling
      const prevBottom = prev ? prev.getBoundingClientRect().bottom : editorTop
      const minTop = Math.max(scrollerTop + 8, prevBottom + 8)
      const room = Math.max(0, tableRect.top - minTop)
      tableResizeContext = {
        axis: 'row',
        mode: 'top',
        table,
        row,
        startY: event.clientY,
        startHeight: height,
        startMarginTop: parseFloat(window.getComputedStyle(table).marginTop) || 0,
        maxUpExpansion: Math.min(120, room),
      }
    } else {
      tableResizeContext = {
        axis: 'row',
        mode: 'normal',
        table,
        row,
        startY: event.clientY,
        startHeight: height,
      }
    }
    tableResizeHandle.dragging = true
    bindTableResizeListeners('row')
    return
  }
  const mode = hover.mode || 'inner'
  const firstRow = table.rows?.[0]
  if (!firstRow || !firstRow.cells.length) return
  const widths = Array.from(firstRow.cells).map((cell) => cell.getBoundingClientRect().width)
  const colgroup = ensureTableColgroup(table, widths.length)
  table.style.tableLayout = 'fixed'
  table.classList.add('table-resized')
  applyTableColumnWidths(colgroup, widths)
  const total = widths.reduce((sum, width) => sum + width, 0)
  if (mode === 'right') {
    table.style.width = `${total}px`
    tableResizeContext = {
      axis: 'col',
      mode: 'right',
      table,
      colgroup,
      colIndex: widths.length - 1,
      startX: event.clientX,
      startWidths: widths,
    }
  } else if (mode === 'left') {
    const tableRect = table.getBoundingClientRect()
    const scroller = scrollRef.value
    const scrollerLeft = scroller ? scroller.getBoundingClientRect().left : tableRect.left
    const room = Math.max(0, tableRect.left - (scrollerLeft + 8))
    table.style.width = `${total}px`
    tableResizeContext = {
      axis: 'col',
      mode: 'left',
      table,
      colgroup,
      colIndex: 0,
      startX: event.clientX,
      startWidths: widths,
      startMarginLeft: parseFloat(window.getComputedStyle(table).marginLeft) || 0,
      maxLeftExpansion: Math.min(120, room),
    }
  } else {
    const colIndex = hover.colIndex
    if (colIndex == null || colIndex < 0 || colIndex >= widths.length - 1) return
    if (widths[colIndex] + widths[colIndex + 1] < TABLE_COL_MIN_WIDTH * 2) return
    if (!/^[\d.]+px$/.test(table.style.width || '')) table.style.width = '100%'
    tableResizeContext = {
      axis: 'col',
      mode: 'inner',
      table,
      colgroup,
      colIndex,
      startX: event.clientX,
      startWidths: widths,
    }
  }
  tableResizeHandle.dragging = true
  bindTableResizeListeners('col')
}

function handleTableResizeMove(event) {
  const ctx = tableResizeContext
  if (!ctx) return
  event.preventDefault()
  if (ctx.axis === 'row') {
    if (ctx.mode === 'top') {
      let delta = event.clientY - ctx.startY
      delta = Math.min(delta, Math.max(0, ctx.startHeight - 32))
      delta = Math.max(delta, -ctx.maxUpExpansion)
      const nextHeight = Math.max(32, ctx.startHeight - delta)
      ctx.row.style.height = `${nextHeight}px`
      ctx.table.style.marginTop = `${ctx.startMarginTop + delta}px`
      updateTableRowHandleRect(ctx.table, ctx.row.getBoundingClientRect().top)
      return
    }
    const delta = event.clientY - ctx.startY
    const nextHeight = Math.max(32, ctx.startHeight + delta)
    ctx.row.style.height = `${nextHeight}px`
    updateTableRowHandleRect(ctx.table, ctx.row.getBoundingClientRect().bottom)
    return
  }
  if (ctx.mode === 'left') {
    let delta = event.clientX - ctx.startX
    delta = Math.min(delta, ctx.startWidths[0] - TABLE_COL_MIN_WIDTH)
    delta = Math.max(delta, -ctx.maxLeftExpansion)
    const widths = ctx.startWidths.slice()
    widths[0] = ctx.startWidths[0] - delta
    const total = widths.reduce((sum, width) => sum + width, 0)
    applyTableColumnWidths(ctx.colgroup, widths)
    ctx.table.style.width = `${total}px`
    ctx.table.style.marginLeft = `${ctx.startMarginLeft + delta}px`
    updateTableColHandleRect(ctx.table, ctx.table.getBoundingClientRect().left)
    return
  }
  if (ctx.mode === 'right') {
    let delta = event.clientX - ctx.startX
    const lastIndex = ctx.colIndex
    delta = Math.max(delta, TABLE_COL_MIN_WIDTH - ctx.startWidths[lastIndex])
    const widths = ctx.startWidths.slice()
    widths[lastIndex] = ctx.startWidths[lastIndex] + delta
    const total = widths.reduce((sum, width) => sum + width, 0)
    applyTableColumnWidths(ctx.colgroup, widths)
    ctx.table.style.width = `${total}px`
    const cell = ctx.table.rows?.[0]?.cells?.[lastIndex]
    if (cell) updateTableColHandleRect(ctx.table, cell.getBoundingClientRect().right)
    return
  }
  const leftIndex = ctx.colIndex
  const rightIndex = leftIndex + 1
  const widths = ctx.startWidths.slice()
  let delta = event.clientX - ctx.startX
  if (widths[leftIndex] + delta < TABLE_COL_MIN_WIDTH) delta = TABLE_COL_MIN_WIDTH - widths[leftIndex]
  if (widths[rightIndex] - delta < TABLE_COL_MIN_WIDTH) delta = widths[rightIndex] - TABLE_COL_MIN_WIDTH
  widths[leftIndex] += delta
  widths[rightIndex] -= delta
  applyTableColumnWidths(ctx.colgroup, widths)
  const cell = ctx.table.rows?.[0]?.cells?.[leftIndex]
  if (cell) updateTableColHandleRect(ctx.table, cell.getBoundingClientRect().right)
}

function stopTableResize() {
  if (!tableResizeContext) return
  tableResizeContext = null
  tableResizeHandle.dragging = false
  document.body.classList.remove('qingjian-table-resizing')
  document.body.classList.remove('axis-row')
  window.removeEventListener('pointermove', handleTableResizeMove)
  window.removeEventListener('pointerup', stopTableResize)
  window.removeEventListener('pointercancel', stopTableResize)
  afterChange()
}

/* ---------- 表格操作菜单：加行删行、加列删列、标题行/列、均分列宽 ---------- */

function cancelTableBlockHide() {
  clearTimeout(tableBlockHideTimer)
  tableBlockHideTimer = null
}

function scheduleTableBlockHide() {
  if (tableMenu.visible) return
  cancelTableBlockHide()
  tableBlockHideTimer = setTimeout(() => {
    if (!tableMenu.visible) tableBlockHandle.visible = false
  }, 180)
}

function updateTableBlockHandle(table) {
  if (!table) return
  cancelTableBlockHide()
  const rect = table.getBoundingClientRect()
  const scroller = scrollRef.value
  const sRect = scroller ? scroller.getBoundingClientRect() : null
  let left = rect.left - 34
  let top = rect.top - 4
  if (sRect) {
    if (top < sRect.top + 4) top = sRect.top + 4
    if (top > sRect.bottom - 32) {
      tableBlockHandle.visible = false
      return
    }
    if (left < sRect.left + 4) left = rect.left + 4
    left = Math.min(Math.max(sRect.left + 4, left), sRect.right - 30)
  }
  tableBlockHandle.left = left
  tableBlockHandle.top = top
  tableBlockHandle.visible = true
}

function closeTableMenu() {
  tableMenu.visible = false
  menuTableCell = null
}

function handleDocumentMouseDown(event) {
  const target = event.target
  if (colorMenu.visible && !target?.closest?.('.color-menu') && !target?.closest?.('.color-tool-btn')) {
    closeColorMenu()
  }
  if (insertMenu.visible && !target?.closest?.('.insert-block-menu') && !target?.closest?.('.insert-block-btn')) {
    closeInsertMenu()
  }
  if (tableMenu.visible && !target?.closest?.('.table-context-menu') && !target?.closest?.('.table-block-handle')) {
    closeTableMenu()
  }
  if (!target?.closest?.('.rich-editor') && !target?.closest?.('.table-block-handle') && !target?.closest?.('.table-context-menu')) {
    tableBlockHandle.visible = false
  }
}

function findCellFromNode(node) {
  const editor = editorRef.value
  let current = node
  while (current && current !== editor) {
    if (current.nodeType === 1 && (current.tagName === 'TD' || current.tagName === 'TH')) {
      return editor.contains(current) ? current : null
    }
    current = current.parentNode
  }
  return null
}

function getSelectionTableCell() {
  const sel = window.getSelection()
  if (!sel || !sel.rangeCount) return null
  return findCellFromNode(sel.anchorNode)
}

function resolveActiveTableCell() {
  const editor = editorRef.value
  if (!editor) return null
  if (menuTableCell && menuTableCell.isConnected && editor.contains(menuTableCell)) return menuTableCell
  if (lastTableCell && lastTableCell.isConnected && editor.contains(lastTableCell)) return lastTableCell
  const cell = getSelectionTableCell()
  if (cell) lastTableCell = cell
  return cell
}

function activeTableContext() {
  const cell = resolveActiveTableCell()
  const table = cell?.closest?.('table')
  if (!cell || !table || !editorRef.value?.contains(table)) return null
  const rows = Array.from(table.rows || [])
  const row = cell.parentElement
  const rowIndex = rows.indexOf(row)
  if (rowIndex < 0) return null
  return {
    cell,
    table,
    rows,
    row,
    rowIndex,
    colIndex: cell.cellIndex,
    colCount: rows[0]?.cells?.length || 0,
  }
}

function isTitleColumnOn(table) {
  if (table.dataset.titleCol === '1') return true
  if (table.dataset.titleCol === '0') return false
  const bodyRows = Array.from(table.tBodies || []).flatMap((body) => Array.from(body.rows || []))
  return bodyRows.length > 0 && bodyRows[0].cells[0]?.tagName === 'TH'
}

function refreshTableMenuState(table) {
  const rows = Array.from(table.rows || [])
  const colCount = rows[0]?.cells?.length || 0
  tableMenu.headerRow = Boolean(table.tHead && table.tHead.rows.length)
  tableMenu.headerCol = isTitleColumnOn(table)
  tableMenu.canDeleteRow = rows.length > 1
  tableMenu.canDeleteCol = colCount > 1
}

function openTableMenu(x, y) {
  const ctx = activeTableContext()
  if (!ctx) return
  menuTableCell = ctx.cell
  lastTableCell = ctx.cell
  refreshTableMenuState(ctx.table)
  const menuWidth = 224
  const menuHeight = 408
  tableMenu.x = Math.min(Math.max(8, x), Math.max(8, window.innerWidth - menuWidth - 8))
  tableMenu.y = Math.min(Math.max(8, y), Math.max(8, window.innerHeight - menuHeight - 8))
  tableMenu.visible = true
  updateTableBlockHandle(ctx.table)
}

function openTableMenuFromHandle() {
  if (tableMenu.visible) {
    closeTableMenu()
    return
  }
  const selected = getSelectionTableCell()
  const candidates = [selected, lastTableCell, hoverTableCell]
  const cell = candidates.find(
    (item) => item && item.isConnected && editorRef.value?.contains(item)
  )
  if (!cell) return
  menuTableCell = cell
  lastTableCell = cell
  openTableMenu(tableBlockHandle.left, tableBlockHandle.top + 28)
}

function insertParagraphInTableGap(event) {
  const editor = editorRef.value
  if (!editor || event.button !== 0 || event.target !== editor) return false
  const children = Array.from(editor.children)
  if (!children.length) return false
  const y = event.clientY
  let prev = null
  let next = null
  for (const child of children) {
    const rect = child.getBoundingClientRect()
    if (rect.bottom <= y + 1) {
      prev = child
    } else if (rect.top >= y - 1) {
      next = child
      break
    } else {
      return false
    }
  }
  if (!prev || prev.tagName !== 'TABLE') return false
  event.preventDefault()
  const paragraph = document.createElement('p')
  paragraph.innerHTML = '<br>'
  editor.insertBefore(paragraph, next)
  editor.focus({ preventScroll: true })
  focusParagraphAfterTable(paragraph)
  return true
}

function handleEditorMouseDown(event) {
  if (insertParagraphInTableGap(event)) return
  const editor = editorRef.value
  const cell = event.target?.closest?.('th,td')
  const table = cell?.closest?.('table')
  if (cell && table && editor?.contains(table)) {
    lastTableCell = cell
    updateTableBlockHandle(table)
  } else {
    tableBlockHandle.visible = false
    closeTableMenu()
  }
}

function handleEditorContextMenu(event) {
  const editor = editorRef.value
  const cell = event.target?.closest?.('th,td')
  const table = cell?.closest?.('table')
  if (!editor || !cell || !table || !editor.contains(table)) return
  event.preventDefault()
  lastTableCell = cell
  openTableMenu(event.clientX, event.clientY)
}

function markTableEdited(table) {
  if (table) table.classList.add('table-edited')
}

function replaceCellTag(cell, tagName) {
  if (!cell) return null
  if (cell.tagName === tagName) return cell
  const next = document.createElement(tagName)
  for (const attr of Array.from(cell.attributes)) {
    next.setAttribute(attr.name, attr.value)
  }
  next.innerHTML = cell.innerHTML
  return next
}

function focusCell(cell) {
  if (!cell) return
  lastTableCell = cell
  hoverTableCell = cell
  const sel = window.getSelection()
  if (!sel) return
  const range = document.createRange()
  range.selectNodeContents(cell)
  range.collapse(true)
  sel.removeAllRanges()
  sel.addRange(range)
  savedRange = range.cloneRange()
}

function focusParagraphAfterTable(paragraph) {
  if (!paragraph) return
  const sel = window.getSelection()
  if (!sel) return
  const range = document.createRange()
  range.selectNodeContents(paragraph)
  range.collapse(true)
  sel.removeAllRanges()
  sel.addRange(range)
  savedRange = range.cloneRange()
}

function menuInsertRow(where) {
  const ctx = activeTableContext()
  if (!ctx) return
  const { table, row, colCount } = ctx
  const rowInHeader = row.parentElement?.tagName === 'THEAD'
  const titleCol = isTitleColumnOn(table)
  const newRow = document.createElement('tr')
  for (let i = 0; i < colCount; i += 1) {
    const shouldHeaderCell = rowInHeader || (titleCol && i === 0)
    const cell = document.createElement(shouldHeaderCell ? 'TH' : 'TD')
    cell.innerHTML = '<br>'
    newRow.appendChild(cell)
  }
  if (rowInHeader) {
    if (where === 'above') {
      row.parentElement.insertBefore(newRow, row)
    } else {
      let tbody = table.tBodies[0]
      if (!tbody) {
        tbody = document.createElement('tbody')
        table.appendChild(tbody)
      }
      for (const cell of Array.from(newRow.cells)) {
        const nextCell = replaceCellTag(cell, cell.tagName === 'TH' ? 'TD' : cell.tagName)
        if (nextCell !== cell) newRow.replaceChild(nextCell, cell)
      }
      if (titleCol && newRow.cells[0]) {
        const first = newRow.cells[0]
        const nextFirst = replaceCellTag(first, 'TH')
        if (nextFirst !== first) newRow.replaceChild(nextFirst, first)
      }
      tbody.insertBefore(newRow, tbody.firstChild)
    }
  } else {
    row.parentElement.insertBefore(newRow, where === 'above' ? row : row.nextSibling)
  }
  markTableEdited(table)
  lastTableCell = newRow.cells[0] || newRow.cells[colCount - 1] || null
  menuTableCell = lastTableCell
  focusCell(lastTableCell)
  afterChange()
  closeTableMenu()
}

function menuDeleteRow() {
  const ctx = activeTableContext()
  if (!ctx) return
  const { table, rows, row, rowIndex, colIndex } = ctx
  if (rows.length <= 1) return
  row.remove()
  markTableEdited(table)
  const remaining = Array.from(table.rows || [])
  const targetRow = remaining[Math.min(rowIndex, remaining.length - 1)]
  const targetCell = targetRow?.cells?.[Math.min(colIndex, (targetRow.cells.length || 1) - 1)]
  lastTableCell = targetCell || null
  menuTableCell = null
  if (targetCell) focusCell(targetCell)
  afterChange()
  closeTableMenu()
}

function menuInsertColumn(where) {
  const ctx = activeTableContext()
  if (!ctx) return
  const { table, rowIndex, colIndex, colCount } = ctx
  const hasColgroup = Boolean(table.querySelector('colgroup col'))
  let widths = []
  if (hasColgroup) {
    widths = Array.from(table.rows[0].cells).map((cell) => cell.getBoundingClientRect().width)
  }
  const insertAt = where === 'left' ? colIndex : colIndex + 1
  const titleCol = isTitleColumnOn(table)
  for (const tr of Array.from(table.rows || [])) {
    const inHeader = tr.parentElement?.tagName === 'THEAD'
    const shouldHeaderCell = inHeader || (titleCol && insertAt === 0)
    const newCell = document.createElement(shouldHeaderCell ? 'TH' : 'TD')
    newCell.innerHTML = '<br>'
    tr.insertBefore(newCell, tr.cells[insertAt] || null)
  }
  if (hasColgroup) {
    const average = widths.length ? widths.reduce((sum, width) => sum + width, 0) / widths.length : 100
    widths.splice(insertAt, 0, average)
    const colgroup = ensureTableColgroup(table, widths.length)
    applyTableColumnWidths(colgroup, widths)
    table.style.tableLayout = 'fixed'
    table.classList.add('table-resized')
    if (/^[\d.]+px$/.test(table.style.width || '')) {
      table.style.width = `${widths.reduce((sum, width) => sum + width, 0)}px`
    }
  }
  markTableEdited(table)
  const targetRow = table.rows[Math.min(rowIndex, table.rows.length - 1)]
  const targetCell = targetRow?.cells?.[Math.min(insertAt, (targetRow.cells.length || 1) - 1)]
  lastTableCell = targetCell || null
  menuTableCell = null
  if (targetCell) focusCell(targetCell)
  afterChange()
  closeTableMenu()
}

function menuDeleteColumn() {
  const ctx = activeTableContext()
  if (!ctx) return
  const { table, rows, rowIndex, colIndex, colCount } = ctx
  if (colCount <= 1) return
  const hasColgroup = Boolean(table.querySelector('colgroup col'))
  let widths = []
  if (hasColgroup) {
    widths = Array.from(table.rows[0].cells).map((cell) => cell.getBoundingClientRect().width)
  }
  for (const tr of Array.from(table.rows || [])) {
    if (tr.cells[colIndex]) tr.cells[colIndex].remove()
  }
  if (hasColgroup) {
    widths.splice(colIndex, 1)
    const colgroup = ensureTableColgroup(table, widths.length)
    applyTableColumnWidths(colgroup, widths)
    table.style.tableLayout = 'fixed'
    table.classList.add('table-resized')
    if (/^[\d.]+px$/.test(table.style.width || '')) {
      table.style.width = `${widths.reduce((sum, width) => sum + width, 0)}px`
    }
  }
  markTableEdited(table)
  const targetRow = table.rows[Math.min(rowIndex, table.rows.length - 1)]
  const targetCell = targetRow?.cells?.[Math.min(colIndex, (targetRow.cells.length || 1) - 1)]
  lastTableCell = targetCell || null
  menuTableCell = null
  if (targetCell) focusCell(targetCell)
  afterChange()
  closeTableMenu()
}

function normalizeTitleColumn(table, titleCol) {
  const titleRowOn = Boolean(table.tHead && table.tHead.rows.length)
  for (const tr of Array.from(table.rows || [])) {
    const first = tr.cells[0]
    if (!first) continue
    const inHeader = tr.parentElement?.tagName === 'THEAD'
    const shouldHeaderCell = inHeader || (titleRowOn && tr === table.rows[0]) || titleCol
    const next = replaceCellTag(first, shouldHeaderCell ? 'TH' : 'TD')
    if (next !== first) tr.replaceChild(next, first)
  }
}

function menuToggleHeaderRow() {
  const ctx = activeTableContext()
  if (!ctx) return
  const { table } = ctx
  const titleCol = isTitleColumnOn(table)
  const headerOn = Boolean(table.tHead && table.tHead.rows.length)
  if (headerOn) {
    const headerRows = Array.from(table.tHead.rows)
    let tbody = table.tBodies[0]
    if (!tbody) {
      tbody = document.createElement('tbody')
      table.appendChild(tbody)
    }
    for (const tr of headerRows.reverse()) {
      for (const cell of Array.from(tr.cells)) {
        const next = replaceCellTag(cell, 'TD')
        if (next !== cell) tr.replaceChild(next, cell)
      }
      tbody.insertBefore(tr, tbody.firstChild)
    }
    table.tHead.remove()
  } else {
    const firstRow = table.rows[0]
    if (firstRow) {
      const thead = document.createElement('thead')
      table.insertBefore(thead, table.tBodies[0] || null)
      thead.appendChild(firstRow)
      for (const cell of Array.from(firstRow.cells)) {
        const next = replaceCellTag(cell, 'TH')
        if (next !== cell) firstRow.replaceChild(next, cell)
      }
    }
  }
  table.dataset.titleCol = titleCol ? '1' : '0'
  normalizeTitleColumn(table, titleCol)
  markTableEdited(table)
  const targetRow = table.rows[Math.min(ctx.rowIndex, table.rows.length - 1)] || table.rows[0]
  const targetCell = targetRow?.cells?.[Math.min(ctx.colIndex, (targetRow.cells.length || 1) - 1)]
  menuTableCell = targetCell || null
  lastTableCell = targetCell || null
  refreshTableMenuState(table)
  afterChange()
  updateTableBlockHandle(table)
}

function menuToggleHeaderCol() {
  const ctx = activeTableContext()
  if (!ctx) return
  const { table } = ctx
  const titleCol = isTitleColumnOn(table)
  table.dataset.titleCol = titleCol ? '0' : '1'
  normalizeTitleColumn(table, !titleCol)
  markTableEdited(table)
  const targetRow = table.rows[Math.min(ctx.rowIndex, table.rows.length - 1)] || table.rows[0]
  const targetCell = targetRow?.cells?.[Math.min(ctx.colIndex, (targetRow.cells.length || 1) - 1)]
  menuTableCell = targetCell || null
  lastTableCell = targetCell || null
  refreshTableMenuState(table)
  afterChange()
  updateTableBlockHandle(table)
}

function menuEqualizeColumns() {
  const ctx = activeTableContext()
  if (!ctx) return
  const { table, colCount } = ctx
  if (colCount < 1) return
  const colgroup = ensureTableColgroup(table, colCount)
  applyTableColumnWidths(colgroup, Array.from({ length: colCount }, () => 1))
  table.style.tableLayout = 'fixed'
  table.classList.add('table-resized')
  if (!/^[\d.]+px$/.test(table.style.width || '')) table.style.width = '100%'
  markTableEdited(table)
  refreshTableMenuState(table)
  afterChange()
  updateTableBlockHandle(table)
}

function menuDeleteTable() {
  const ctx = activeTableContext()
  if (!ctx) return
  const { table } = ctx
  const paragraph = document.createElement('p')
  paragraph.innerHTML = '<br>'
  table.replaceWith(paragraph)
  lastTableCell = null
  menuTableCell = null
  tableBlockHandle.visible = false
  closeTableMenu()
  focusParagraphAfterTable(paragraph)
  afterChange()
}

function escapeHtml(text) {
  return String(text || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function escapeAttribute(text) {
  return escapeHtml(text).replace(/'/g, '&#39;')
}

watch(() => props.modelValue, (value) => {
  const normalized = normalizeMarkdown(value)
  if (normalized === lastMarkdown) return
  lastMarkdown = normalized
  nextTick(() => setEditorHtml(normalized))
})

watch(() => props.docId, () => {
  savedRange = null
  hideSelectionBubble()
  closeInsertMenu()
  closeTableMenu()
  closeColorMenu()
  scrollRef.value?.scrollTo({ top: 0 })
})

watch(() => props.comments, () => {
  applyCommentHighlights()
}, { deep: true })

onMounted(() => {
  try {
    document.execCommand('defaultParagraphSeparator', false, 'p')
  } catch {
    // ignore
  }
  lastMarkdown = normalizeMarkdown(props.modelValue)
  setEditorHtml(lastMarkdown)
  document.addEventListener('selectionchange', handleSelectionChange)
  document.addEventListener('mousedown', handleDocumentMouseDown)
  window.addEventListener('resize', hideSelectionBubble)
  window.addEventListener('resize', hideTableResize)
  window.addEventListener('resize', handleWindowResize)
})

onBeforeUnmount(() => {
  clearTimeout(flashTimer)
  clearTimeout(commentFlashTimer)
  clearTimeout(tableHideTimer)
  clearTimeout(tableBlockHideTimer)
  clearTimeout(historyCommitTimer)
  clearTimeout(codeHighlightTimer)
  if (tableResizeContext) stopTableResize()
  document.body.classList.remove('qingjian-table-resizing')
  document.body.classList.remove('axis-row')
  document.removeEventListener('selectionchange', handleSelectionChange)
  document.removeEventListener('mousedown', handleDocumentMouseDown)
  window.removeEventListener('resize', hideSelectionBubble)
  window.removeEventListener('resize', hideTableResize)
  window.removeEventListener('resize', handleWindowResize)
})

defineExpose({ scrollToHeading, scrollToComment, insertAttachment, focus, removeAttachmentReferences })
</script>

<style scoped>
.rich-editor-wrap {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: var(--paper);
}

.rich-toolbar {
  height: 42px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 0 14px;
  border-bottom: 1px solid var(--line);
  background: #f8f5ee;
  overflow-x: auto;
  overflow-y: hidden;
}

.tool-group {
  display: flex;
  align-items: center;
  gap: 1px;
  flex-shrink: 0;
}

.block-select {
  height: 28px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #fffefa;
  color: var(--text-2);
  font-size: 12.5px;
  padding: 0 6px;
  outline: none;
  cursor: pointer;
}

.block-select:hover {
  border-color: var(--line-strong);
  color: var(--text);
}

.tool-btn {
  height: 28px;
  min-width: 28px;
  padding: 0 6px;
  border: none;
  background: transparent;
  color: var(--text-2);
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  transition: background 0.12s, color 0.12s;
}

.tool-btn:hover:not(:disabled) {
  background: #fffefa;
  color: var(--accent-dark);
  box-shadow: var(--shadow-sm);
}

.tool-btn.active {
  background: var(--accent-soft);
  color: var(--accent-dark);
}

.tool-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.tool-btn.with-text {
  gap: 4px;
  padding: 0 8px;
  font-size: 12px;
}

.glyph {
  font-size: 13px;
  line-height: 1;
  font-weight: 600;
}

.glyph.bold { font-weight: 800; }
.glyph.italic { font-style: italic; font-family: Georgia, serif; font-size: 15px; }
.glyph.strike { text-decoration: line-through; }
.glyph.mono { font-family: var(--font-mono); font-size: 10.5px; }

.tool-sep {
  width: 1px;
  height: 16px;
  background: var(--line-strong);
  margin: 0 5px;
  flex-shrink: 0;
}

.uploading-tip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  color: var(--accent-dark);
  white-space: nowrap;
  margin-left: 4px;
}

.rich-scroll {
  flex: 1;
  min-width: 0;
  min-height: 0;
  overflow-y: auto;
  padding: 28px 44px 40px;
}

.rich-inner {
  max-width: 820px;
  margin: 0 auto;
}

.rich-editor {
  position: relative;
  min-height: calc(100vh - 330px);
  outline: none;
  padding-bottom: 80px;
  caret-color: var(--accent-dark);
}

.rich-editor.is-empty::before {
  content: attr(data-placeholder);
  position: absolute;
  top: 0;
  left: 0;
  color: #b8b0a3;
  pointer-events: none;
}

.rich-editor img {
  cursor: default;
}


.rich-editor .outline-flash {
  animation: outlineFlash 1.2s ease;
}

@keyframes outlineFlash {
  0% { background: rgba(197, 103, 67, 0.2); }
  100% { background: transparent; }
}

.table-block-handle {
  position: fixed;
  z-index: 78;
  width: 26px;
  height: 26px;
  padding: 0;
  border: 1px solid var(--line);
  border-radius: 7px;
  background: #fffefa;
  color: var(--text-2);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  box-shadow: var(--shadow-sm);
  cursor: pointer;
  transition: color 0.12s, border-color 0.12s, background 0.12s;
}

.table-block-handle:hover {
  color: var(--accent-dark);
  border-color: var(--accent);
  background: var(--accent-softer);
}

.table-block-handle .el-icon {
  font-size: 15px;
}

.table-context-menu {
  position: fixed;
  z-index: 95;
  width: 224px;
  padding: 8px 6px;
  background: #fffefa;
  border: 1px solid var(--line);
  border-radius: 10px;
  box-shadow: 0 10px 30px rgba(24, 40, 44, 0.18);
  max-height: calc(100vh - 16px);
  overflow-y: auto;
}

.tcm-head {
  padding: 4px 10px 6px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--text-3);
}

.tcm-item {
  width: 100%;
  border: none;
  background: transparent;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 7px 10px;
  border-radius: 6px;
  font-size: 13px;
  line-height: 1.4;
  color: var(--text);
  text-align: left;
  cursor: pointer;
}

.tcm-item:hover:not(:disabled) {
  background: var(--paper-2);
}

.tcm-add-below {
  color: #a55636;
  font-weight: 600;
}

.tcm-plus {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border: 1px solid rgba(165, 86, 54, 0.35);
  border-radius: 4px;
  font-size: 13px;
  line-height: 1;
}

.tcm-item:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.tcm-item.danger {
  color: #b0503f;
}

.tcm-sep {
  height: 1px;
  margin: 6px 4px;
  background: var(--line);
}

.tcm-toggle {
  position: relative;
  width: 34px;
  height: 18px;
  border-radius: 999px;
  background: #d9d3c7;
  flex-shrink: 0;
  transition: background 0.15s;
}

.tcm-toggle i {
  position: absolute;
  top: 2px;
  left: 2px;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.18);
  transition: transform 0.15s;
}

.tcm-toggle.on {
  background: var(--accent, #c56743);
}

.tcm-toggle.on i {
  transform: translateX(16px);
}

.color-tool-btn {
  width: 30px;
  padding: 0;
  flex-direction: column;
  gap: 1px;
}

.color-glyph {
  font-family: Georgia, serif;
  font-size: 13px;
  font-weight: 700;
  line-height: 1;
}

.color-bar {
  display: block;
  width: 14px;
  height: 3px;
  border-radius: 2px;
}

.color-menu {
  position: fixed;
  z-index: 96;
  width: 252px;
  padding: 12px;
  background: #fffefa;
  border: 1px solid var(--line);
  border-radius: 12px;
  box-shadow: 0 12px 34px rgba(24, 40, 44, 0.2);
  max-height: calc(100vh - 16px);
  overflow-y: auto;
}

.color-menu-head {
  padding: 0 2px 6px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--text-3);
}

.color-presets-label {
  padding: 0 2px 6px;
  font-size: 11px;
  color: var(--text-3);
}

.color-presets {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 6px;
}

.color-swatch {
  position: relative;
  height: 28px;
  padding: 0;
  border: 1px solid rgba(24, 40, 44, 0.12);
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  cursor: pointer;
  transition: transform 0.12s, box-shadow 0.12s;
}

.color-swatch:hover {
  transform: translateY(-1px);
  box-shadow: 0 3px 8px rgba(24, 40, 44, 0.18);
}

.color-swatch.active {
  box-shadow: 0 0 0 1px #fff, 0 0 0 3px var(--accent);
}

.color-swatch svg {
  width: 14px;
  height: 14px;
  filter: drop-shadow(0 1px 2px rgba(0, 0, 0, 0.45));
}

.cp-section {
  margin-top: 11px;
  padding-top: 10px;
  border-top: 1px solid var(--line);
}

.cp-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  padding: 0 2px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--text-3);
}

.color-reset {
  height: 22px;
  padding: 0 6px;
  border: none;
  border-radius: 5px;
  background: transparent;
  color: var(--text-3);
  font-size: 11px;
  white-space: nowrap;
  cursor: pointer;
}

.color-reset:hover {
  background: var(--paper-2);
  color: var(--text);
}

.cp-sv {
  position: relative;
  height: 118px;
  border-radius: 8px;
  overflow: hidden;
  cursor: crosshair;
  touch-action: none;
  user-select: none;
}

.cp-sv-white,
.cp-sv-black {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.cp-sv-white {
  background: linear-gradient(to right, #fff, rgba(255, 255, 255, 0));
}

.cp-sv-black {
  background: linear-gradient(to top, #000, rgba(0, 0, 0, 0));
}

.cp-sv-thumb {
  position: absolute;
  width: 14px;
  height: 14px;
  border: 2px solid #fff;
  border-radius: 50%;
  box-shadow: 0 0 0 1px rgba(0, 0, 0, 0.3), 0 2px 5px rgba(0, 0, 0, 0.3);
  transform: translate(-50%, -50%);
  pointer-events: none;
}

.cp-hue {
  position: relative;
  height: 12px;
  margin-top: 10px;
  border-radius: 999px;
  background: linear-gradient(to right, #ff0000 0%, #ffff00 16.66%, #00ff00 33.33%, #00ffff 50%, #0000ff 66.66%, #ff00ff 83.33%, #ff0000 100%);
  cursor: pointer;
  touch-action: none;
  user-select: none;
}

.cp-hue-thumb {
  position: absolute;
  top: 50%;
  width: 16px;
  height: 16px;
  border: 2px solid #fff;
  border-radius: 50%;
  box-shadow: 0 0 0 1px rgba(0, 0, 0, 0.28), 0 2px 4px rgba(0, 0, 0, 0.25);
  transform: translate(-50%, -50%);
  pointer-events: none;
}

.cp-bottom {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 11px;
}

.cp-preview {
  width: 26px;
  height: 26px;
  flex: none;
  border: 1px solid var(--line);
  border-radius: 6px;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.45);
}

.cp-hex {
  flex: 1;
  min-width: 0;
  height: 26px;
  padding: 0 7px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: #fff;
  color: var(--text);
  font-size: 12px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  text-transform: lowercase;
  outline: none;
}

.cp-hex:focus {
  border-color: var(--accent);
}

.cp-apply {
  flex: none;
  height: 26px;
  padding: 0 10px;
  border: none;
  border-radius: 6px;
  background: #a55636;
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.cp-apply:hover {
  background: #8f472b;
}

.insert-block-menu {
  position: fixed;
  z-index: 96;
  width: 278px;
  padding: 8px 6px;
  background: #fffefa;
  border: 1px solid var(--line);
  border-radius: 12px;
  box-shadow: 0 12px 34px rgba(24, 40, 44, 0.2);
  max-height: min(460px, calc(100vh - 80px));
  overflow-y: auto;
}

.ibm-head {
  padding: 4px 10px 6px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--text-3);
}

.ibm-item {
  width: 100%;
  border: none;
  background: transparent;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 9px;
  border-radius: 8px;
  text-align: left;
  color: var(--text);
}

.ibm-item:hover {
  background: var(--paper-2);
}

.ibm-icon {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: var(--accent-softer);
  color: var(--accent-dark);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 16px;
}

.ibm-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  gap: 1px;
}

.ibm-text strong {
  font-size: 13px;
  font-weight: 600;
  line-height: 1.4;
}

.ibm-text small {
  font-size: 11px;
  color: var(--text-3);
  line-height: 1.35;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.table-resize-handle {
  position: fixed;
  z-index: 75;
  touch-action: none;
}

.table-resize-handle.axis-col {
  width: 11px;
  transform: translateX(-50%);
  cursor: col-resize;
}

.table-resize-handle.axis-col::after {
  content: '';
  position: absolute;
  left: 50%;
  top: 0;
  bottom: 0;
  width: 2px;
  transform: translateX(-50%);
  border-radius: 2px;
  background: var(--accent, #c56743);
  opacity: 0.55;
  transition: width 0.12s, opacity 0.12s;
}

.table-resize-handle.axis-row {
  height: 11px;
  transform: translateY(-50%);
  cursor: row-resize;
}

.table-resize-handle.axis-row::after {
  content: '';
  position: absolute;
  top: 50%;
  left: 0;
  right: 0;
  height: 2px;
  transform: translateY(-50%);
  border-radius: 2px;
  background: var(--accent, #c56743);
  opacity: 0.55;
  transition: height 0.12s, opacity 0.12s;
}

.table-resize-handle.axis-col:hover::after,
.table-resize-handle.axis-col.dragging::after {
  width: 3px;
  opacity: 0.95;
}

.table-resize-handle.axis-row:hover::after,
.table-resize-handle.axis-row.dragging::after {
  height: 3px;
  opacity: 0.95;
}

:global(body.qingjian-table-resizing) {
  cursor: col-resize;
  user-select: none;
  -webkit-user-select: none;
}

:global(body.qingjian-table-resizing *) {
  cursor: col-resize !important;
  user-select: none !important;
  -webkit-user-select: none !important;
}

:global(body.qingjian-table-resizing.axis-row) {
  cursor: row-resize;
}

:global(body.qingjian-table-resizing.axis-row *) {
  cursor: row-resize !important;
}

.selection-bubble {
  position: fixed;
  z-index: 80;
  transform: translate(-50%, -100%);
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  border-radius: 8px;
  background: #26373b;
  color: #fff;
  font-size: 12px;
  line-height: 1.4;
  white-space: nowrap;
  box-shadow: 0 6px 18px rgba(24, 40, 44, 0.22);
  user-select: none;
}

.selection-bubble::after {
  content: '';
  position: absolute;
  left: 50%;
  bottom: -4px;
  width: 8px;
  height: 8px;
  background: #26373b;
  transform: translateX(-50%) rotate(45deg);
}

.selection-bubble .el-icon {
  font-size: 13px;
}

.selection-bubble button {
  border: none;
  background: transparent;
  color: inherit;
  padding: 0;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  line-height: 1.4;
}

.selection-bubble button:hover {
  color: #f6cba5;
}

@media (max-width: 1200px) {
  .rich-scroll {
    padding: 24px 26px 36px;
  }
}

@media (max-width: 900px) {
  .rich-toolbar {
    padding: 0 8px;
  }

  .rich-scroll {
    padding: 20px 16px 36px;
  }
}
</style>