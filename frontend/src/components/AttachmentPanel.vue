<template>
  <div class="panel-shell">
    <header class="panel-top">
      <div class="panel-title">
        <el-icon><Paperclip /></el-icon>
        <span>附件</span>
        <em v-if="attachments.length">{{ attachments.length }}</em>
      </div>
      <div class="top-actions">
        <button v-if="editable" class="upload-btn" :disabled="uploading" title="上传附件" @click="pickFiles">
          <el-icon v-if="!uploading"><Upload /></el-icon>
          <el-icon v-else class="is-loading"><Loading /></el-icon>
          <span>{{ uploading ? '上传中' : '上传' }}</span>
        </button>
        <button class="panel-close" title="关闭面板" @click="emit('close')">
          <el-icon><Close /></el-icon>
        </button>
      </div>
      <input ref="fileInput" type="file" multiple hidden @change="onFilesPicked" />
    </header>

    <div class="attachment-scroll" v-loading="loading">
      <div v-if="!loading && !attachments.length" class="attachment-empty">
        <div class="empty-icon"><el-icon><Paperclip /></el-icon></div>
        <p class="empty-title">还没有附件</p>
        <p class="empty-desc">上传图片、PDF、Office 文档或压缩包，在正文中引用或直接分享给成员。</p>
        <el-button v-if="editable" type="primary" plain :icon="Upload" @click="pickFiles">上传第一个附件</el-button>
      </div>

      <div v-for="item in attachments" :key="item.id" class="attachment-item">
        <div class="file-thumb" :class="{ image: item.image }">
          <img v-if="item.image" :src="item.url" :alt="item.originalName" loading="lazy" />
          <el-icon v-else><Document /></el-icon>
        </div>
        <div class="file-main">
          <span class="file-name" :title="item.originalName">{{ item.originalName }}</span>
          <span class="file-meta">{{ formatSize(item.size) }} · {{ item.uploadedByName }} · {{ relativeTime(item.createdAt) }}</span>
          <div class="file-actions">
            <button v-if="editable" class="mini-action" @click="emit('insert', item)">
              <el-icon><Position /></el-icon>插入正文
            </button>
            <a class="mini-action" :href="item.downloadUrl" title="下载附件">
              <el-icon><Download /></el-icon>下载
            </a>
            <button v-if="editable" class="mini-action danger" @click="removeAttachment(item)">
              <el-icon><Delete /></el-icon>删除
            </button>
          </div>
        </div>
      </div>
    </div>

    <div class="panel-foot" v-if="editable">
      <span>支持图片、PDF、Office、文本、SQL、YML 与压缩包，单个不超过 10 MB</span>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Close, Delete, Document, Download, Loading, Paperclip, Position, Upload } from '@element-plus/icons-vue'
import * as api from '../api'
import { extractErrorMessage, formatSize, isCancel, relativeTime } from '../utils/format'

const props = defineProps({
  docId: { type: [Number, String], required: true },
  editable: { type: Boolean, default: false },
})
const emit = defineEmits(['count-change', 'insert', 'close', 'deleted'])

const loading = ref(false)
const uploading = ref(false)
const attachments = ref([])
const fileInput = ref()

async function load() {
  loading.value = true
  try {
    const res = await api.listAttachments(props.docId)
    attachments.value = res.data || []
    emit('count-change', attachments.value.length)
  } catch {
    attachments.value = []
  } finally {
    loading.value = false
  }
}

function pickFiles() {
  if (!props.editable || uploading.value) return
  fileInput.value?.click()
}

async function onFilesPicked(event) {
  const files = Array.from(event.target.files || [])
  event.target.value = ''
  if (!files.length) return
  await uploadFiles(files)
}

async function uploadFiles(files) {
  uploading.value = true
  let successCount = 0
  try {
    for (const file of files) {
      try {
        const res = await api.uploadAttachment(props.docId, file)
        attachments.value.unshift(res.data)
        successCount += 1
      } catch {
        // 单个文件失败时继续处理下一个
      }
    }
    if (successCount) {
      emit('count-change', attachments.value.length)
      ElMessage.success(successCount === 1 ? '附件已上传' : `已上传 ${successCount} 个附件`)
    }
  } finally {
    uploading.value = false
  }
}

async function removeAttachment(item) {
  try {
    await ElMessageBox.confirm(
      `删除附件《${item.originalName}》后，正文中已插入的引用也会一并移除，确认删除吗？`,
      '删除附件',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger' },
    )
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  try {
    await api.deleteAttachment(item.id)
    attachments.value = attachments.value.filter((att) => att.id !== item.id)
    emit('count-change', attachments.value.length)
    emit('deleted', item.id)
    ElMessage.success('附件已删除')
  } catch (error) {
    ElMessage.error(extractErrorMessage(error))
  }
}

defineExpose({ reload: load, uploadFiles })

watch(() => props.docId, load, { immediate: true })
</script>

<style scoped>
.panel-top {
  height: 54px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 12px 0 18px;
  border-bottom: 1px solid var(--line);
  flex-shrink: 0;
  gap: 8px;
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

.top-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.upload-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: 1px solid var(--line);
  background: #fffefa;
  color: var(--text-2);
  font-size: 12px;
  padding: 4px 9px;
  border-radius: 7px;
  transition: all 0.14s;
}

.upload-btn:hover:not(:disabled) {
  border-color: var(--accent);
  color: var(--accent-dark);
  background: var(--accent-softer);
}

.upload-btn:disabled {
  opacity: 0.6;
  cursor: wait;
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

.attachment-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.attachment-empty {
  margin: auto;
  text-align: center;
  padding: 24px 22px;
}

.empty-icon {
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
  margin: 0 0 14px;
  font-size: 12.5px;
  color: var(--text-3);
  line-height: 1.7;
  max-width: 230px;
}

.attachment-item {
  display: flex;
  gap: 10px;
  padding: 10px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #fffefa;
  transition: border-color 0.14s, box-shadow 0.14s;
}

.attachment-item:hover {
  border-color: var(--line-strong);
  box-shadow: var(--shadow-sm);
}

.file-thumb {
  width: 42px;
  height: 42px;
  border-radius: 9px;
  background: var(--paper-2);
  color: var(--text-2);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  flex-shrink: 0;
  overflow: hidden;
}

.file-thumb.image {
  background: #e9e3d8;
}

.file-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.file-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.file-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-meta {
  font-size: 11.5px;
  color: var(--text-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: 5px;
}

.mini-action {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  border: none;
  background: transparent;
  color: var(--text-2);
  font-size: 11.5px;
  padding: 3px 6px;
  border-radius: 5px;
  text-decoration: none;
  transition: background 0.12s, color 0.12s;
}

.mini-action:hover {
  background: var(--paper-2);
  color: var(--accent-dark);
}

.mini-action.danger:hover {
  background: var(--danger-soft);
  color: var(--danger);
}

.panel-foot {
  flex-shrink: 0;
  border-top: 1px solid var(--line);
  padding: 9px 16px;
  font-size: 11.5px;
  color: var(--text-3);
  line-height: 1.5;
  background: #fffefa;
}
</style>