<template>
  <div class="panel-shell">
    <header class="panel-top">
      <div class="panel-title">
        <el-icon><ChatDotRound /></el-icon>
        <span>评论</span>
        <em v-if="comments.length">{{ comments.length }}</em>
      </div>
      <button class="panel-close" title="关闭面板" @click="emit('close')">
        <el-icon><Close /></el-icon>
      </button>
    </header>

    <div class="comment-scroll" ref="scrollRef" v-loading="loading">
      <div v-if="!loading && !comments.length" class="comment-empty">
        <div class="empty-icon"><el-icon><ChatLineRound /></el-icon></div>
        <p class="empty-title">还没有评论</p>
        <p class="empty-desc">在正文中选中一段文字，点击浮出的「评论」按钮，即可针对选中内容发表评论。</p>
      </div>

      <div
        v-for="comment in comments"
        :key="comment.id"
        class="comment-item"
        :class="{ 'comment-active': isActive(comment.id) }"
        :data-comment-id="comment.id"
      >
        <UserAvatar :name="comment.authorName" :size="30" />
        <div class="comment-main">
          <div class="comment-head">
            <span class="comment-author">{{ comment.authorName }}</span>
            <span class="comment-time" :title="relativeTime(comment.createdAt)">{{ formatTime(comment.createdAt) }}</span>
            <button v-if="comment.canDelete" class="comment-delete" title="删除评论" @click="removeComment(comment)">
              <el-icon><Delete /></el-icon>
            </button>
          </div>
          <div
            v-if="comment.quoteText"
            class="comment-quote"
            title="点击定位到正文中的选中内容"
            @click="emit('locate', comment.id)"
          >
            <el-icon class="quote-icon"><ChatLineSquare /></el-icon>
            <span class="quote-text">{{ comment.quoteText }}</span>
          </div>
          <div class="comment-content">{{ comment.content }}</div>
        </div>
      </div>
    </div>

    <footer class="comment-compose">
      <template v-if="editable">
        <div v-if="quotedText" class="compose-quote">
          <div class="compose-quote-head">
            <span class="compose-quote-label"><el-icon><ChatLineSquare /></el-icon>评论选中内容</span>
            <button type="button" class="compose-quote-clear" title="取消引用选中内容" @click="clearQuote">
              <el-icon><Close /></el-icon>
            </button>
          </div>
          <p class="compose-quote-text">{{ quotedText }}</p>
        </div>
        <el-input
          ref="inputRef"
          v-model="draft"
          type="textarea"
          :autosize="{ minRows: 2, maxRows: 6 }"
          resize="none"
          maxlength="2000"
          :placeholder="quotedText ? '针对选中内容写下评论…（Ctrl + Enter 发送）' : '写下你的评论…（Ctrl + Enter 发送）'"
          @keydown.ctrl.enter.prevent="submit"
          @keydown.meta.enter.prevent="submit"
        />
        <div class="compose-foot">
          <span class="compose-hint">{{ quotedText ? '将针对选中内容发表评论' : '在正文中选中文字可评论片段' }}</span>
          <el-button type="primary" :loading="submitting" :disabled="!draft.trim()" @click="submit">发表评论</el-button>
        </div>
      </template>
      <div v-else class="readonly-compose">
        <el-icon><View /></el-icon>
        <span>只读成员可以查看评论和选中内容，但不能发表或删除评论</span>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ChatDotRound, ChatLineRound, ChatLineSquare, Close, Delete, View } from '@element-plus/icons-vue'
import UserAvatar from './UserAvatar.vue'
import * as api from '../api'
import { extractErrorMessage, formatTime, isCancel, relativeTime } from '../utils/format'

const props = defineProps({
  docId: { type: [Number, String], required: true },
  editable: { type: Boolean, default: false },
  pendingQuote: { type: String, default: '' },
  focusCommentId: { type: [Number, String], default: null },
})
const emit = defineEmits(['count-change', 'close', 'changed', 'locate'])

const loading = ref(false)
const submitting = ref(false)
const draft = ref('')
const quotedText = ref('')
const comments = ref([])
const inputRef = ref()
const scrollRef = ref()
const activeCommentId = ref(null)
let flashTimer = null

async function load() {
  loading.value = true
  try {
    const res = await api.listComments(props.docId)
    comments.value = res.data || []
    emit('count-change', comments.value.length)
    emit('changed', comments.value)
    if (props.focusCommentId) {
      await scrollToComment(props.focusCommentId)
    } else {
      await scrollToBottom()
    }
  } catch {
    comments.value = []
    emit('count-change', 0)
    emit('changed', [])
  } finally {
    loading.value = false
  }
}

async function submit() {
  const content = draft.value.trim()
  if (!content || submitting.value) return
  const hadQuote = Boolean(quotedText.value)
  const quoteText = quotedText.value || null
  submitting.value = true
  try {
    const res = await api.createComment(props.docId, { content, quoteText })
    comments.value.push(res.data)
    draft.value = ''
    quotedText.value = ''
    emit('count-change', comments.value.length)
    emit('changed', comments.value)
    await scrollToBottom()
    ElMessage.success(hadQuote ? '已发表选中内容的评论' : '评论已发表')
  } catch {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

async function removeComment(comment) {
  try {
    await ElMessageBox.confirm('删除后无法恢复，确认删除这条评论吗？', '删除评论', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      confirmButtonClass: 'el-button--danger',
    })
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  try {
    await api.deleteComment(comment.id)
    comments.value = comments.value.filter((item) => item.id !== comment.id)
    emit('count-change', comments.value.length)
    emit('changed', comments.value)
    ElMessage.success('评论已删除')
  } catch (error) {
    ElMessage.error(extractErrorMessage(error))
  }
}

function clearQuote() {
  quotedText.value = ''
  nextTick(() => inputRef.value?.focus?.())
}

function isActive(id) {
  return activeCommentId.value != null && String(activeCommentId.value) === String(id)
}

async function scrollToComment(id) {
  if (id == null) return
  await nextTick()
  const scroller = scrollRef.value
  const target = Array.from(scroller?.querySelectorAll('[data-comment-id]') || [])
    .find((el) => el.dataset.commentId === String(id))
  if (!scroller || !target) return
  activeCommentId.value = String(id)
  target.scrollIntoView({ block: 'center', behavior: 'smooth' })
  clearTimeout(flashTimer)
  flashTimer = setTimeout(() => {
    activeCommentId.value = null
  }, 1800)
}

async function scrollToBottom() {
  if (!scrollRef.value) return
  await nextTick()
  scrollRef.value.scrollTop = scrollRef.value.scrollHeight
}

watch(() => props.docId, () => {
  draft.value = ''
  quotedText.value = ''
  activeCommentId.value = null
  load()
}, { immediate: true })

watch(() => props.pendingQuote, (value) => {
  const quote = (value || '').trim()
  if (!quote) return
  quotedText.value = quote
  nextTick(() => {
    inputRef.value?.focus?.()
    if (scrollRef.value) scrollRef.value.scrollTop = scrollRef.value.scrollHeight
  })
}, { immediate: true })

watch(() => props.focusCommentId, (id) => {
  if (id != null) scrollToComment(id)
})

onBeforeUnmount(() => {
  clearTimeout(flashTimer)
})
</script>

<style scoped>
.panel-top {
  height: 54px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px 0 18px;
  border-bottom: 1px solid var(--line);
  flex-shrink: 0;
}

.panel-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text);
}

.panel-title .el-icon {
  color: var(--accent);
  font-size: 16px;
}

.panel-title em {
  font-style: normal;
  font-size: 11px;
  font-weight: 600;
  background: var(--paper-2);
  color: var(--text-2);
  border-radius: 999px;
  padding: 1px 7px;
}

.panel-close {
  width: 28px;
  height: 28px;
  border: none;
  background: transparent;
  color: var(--text-3);
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.panel-close:hover {
  background: var(--paper-2);
  color: var(--text);
}

.comment-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 14px 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.comment-empty {
  margin: auto;
  text-align: center;
  padding: 20px;
}

.comment-empty .empty-icon {
  width: 46px;
  height: 46px;
  border-radius: 14px;
  background: var(--paper-2);
  color: var(--text-3);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 21px;
  margin-bottom: 10px;
}

.empty-title {
  margin: 0 0 4px;
  font-family: var(--font-serif);
  font-size: 15px;
  font-weight: 700;
  color: var(--text);
}

.empty-desc {
  margin: 0;
  font-size: 12.5px;
  color: var(--text-3);
  line-height: 1.7;
  max-width: 230px;
}

.comment-item {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  padding: 8px;
  margin: 0 -8px;
  border-radius: 10px;
  transition: background 0.25s;
}

.comment-item.comment-active {
  background: var(--accent-softer);
}

.comment-main {
  flex: 1;
  min-width: 0;
}

.comment-head {
  display: flex;
  align-items: center;
  gap: 7px;
  line-height: 1.4;
}

.comment-author {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
}

.comment-time {
  font-size: 11.5px;
  color: var(--text-3);
  white-space: nowrap;
}

.comment-delete {
  margin-left: auto;
  border: none;
  background: transparent;
  color: var(--text-3);
  padding: 2px;
  border-radius: 4px;
  display: inline-flex;
  opacity: 0;
  transition: opacity 0.14s, color 0.14s, background 0.14s;
}

.comment-item:hover .comment-delete {
  opacity: 1;
}

.comment-delete:hover {
  background: var(--danger-soft);
  color: var(--danger);
}

.comment-quote {
  display: flex;
  align-items: flex-start;
  gap: 5px;
  margin-top: 5px;
  padding: 6px 9px;
  border-left: 3px solid #d9a05b;
  border-radius: 0 7px 7px 0;
  background: #fbf6ee;
  color: var(--text-2);
  font-size: 12.5px;
  line-height: 1.6;
  cursor: pointer;
  transition: background 0.14s;
}

.comment-quote:hover {
  background: var(--accent-soft);
}

.quote-icon {
  flex-shrink: 0;
  margin-top: 2px;
  color: #c88a45;
  font-size: 13px;
}

.quote-text {
  min-width: 0;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  white-space: pre-wrap;
  word-break: break-word;
}

.comment-content {
  margin-top: 5px;
  padding: 9px 12px;
  border-radius: 3px 10px 10px 10px;
  background: var(--paper-2);
  color: #33454a;
  font-size: 13.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.comment-compose {
  flex-shrink: 0;
  border-top: 1px solid var(--line);
  padding: 12px 16px 14px;
  background: #fffefa;
}

.compose-quote {
  margin-bottom: 8px;
  padding: 7px 10px 8px;
  border-left: 3px solid #d9a05b;
  border-radius: 0 8px 8px 0;
  background: #fbf6ee;
}

.compose-quote-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.compose-quote-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--accent-dark);
}

.compose-quote-clear {
  width: 20px;
  height: 20px;
  border: none;
  background: transparent;
  color: var(--text-3);
  border-radius: 4px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
}

.compose-quote-clear:hover {
  background: var(--accent-soft);
  color: var(--accent-dark);
}

.compose-quote-text {
  margin: 4px 0 0;
  max-height: 62px;
  overflow-y: auto;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--text-2);
  white-space: pre-wrap;
  word-break: break-word;
}

.compose-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 8px;
}

.compose-hint {
  font-size: 11.5px;
  color: var(--text-3);
}

.readonly-compose {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
  color: var(--text-3);
  line-height: 1.6;
  padding: 2px 0;
}

:deep(.el-textarea__inner) {
  background: #fffefa;
  border-radius: 9px;
  font-size: 13.5px;
  line-height: 1.7;
  padding: 8px 10px;
}
</style>