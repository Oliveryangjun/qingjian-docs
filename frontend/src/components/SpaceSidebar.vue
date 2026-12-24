<template>
  <aside class="sidebar">
    <div class="brand" @click="goHome">
      <span class="brand-mark">青</span>
      <div class="brand-text">
        <span class="brand-name">青简</span>
        <span class="brand-sub">TEAM DOCS</span>
      </div>
    </div>

    <div class="side-scroll">
      <section class="side-section">
        <div class="section-head">
          <span class="section-title">空间</span>
          <button class="icon-btn" title="新建空间" @click="ws.openSpaceForm()">
            <el-icon><Plus /></el-icon>
          </button>
        </div>

        <div v-if="ws.spaces.length" class="space-list">
          <button
            v-for="space in ws.spaces"
            :key="space.id"
            class="space-item"
            :class="{ active: activeSpaceId === Number(space.id) }"
            @click="goSpace(space)"
          >
            <span class="space-avatar" :style="{ background: spaceColor(space.id) }">{{ space.name.slice(0, 1) }}</span>
            <span class="space-name">{{ space.name }}</span>
            <span v-if="space.role === 'OWNER'" class="space-role" title="空间所有者">OWNER</span>
          </button>
        </div>
        <div v-else class="side-empty">还没有空间，点击右上角 + 新建</div>
      </section>

      <div class="side-divider"></div>

      <section v-if="activeSpace" class="side-section docs-section">
        <div class="section-head">
          <span class="section-title">文档</span>
          <div class="head-actions">
            <button class="icon-btn" title="搜索（Ctrl + K）" @click="ws.openSearch()">
              <el-icon><Search /></el-icon>
            </button>
            <button v-if="canEdit" class="icon-btn" title="导入文档（MD / Word / Excel）" :disabled="importing" @click="triggerImport(null)">
              <el-icon><Upload /></el-icon>
            </button>
            <button v-if="canEdit" class="icon-btn" title="新建文件夹" @click="createRootFolder">
              <el-icon><FolderAdd /></el-icon>
            </button>
            <button v-if="canEdit" class="icon-btn" title="新建根文档" @click="createRootDoc">
              <el-icon><Plus /></el-icon>
            </button>
          </div>
        </div>

        <div v-if="activeSpace.role === 'VIEWER'" class="readonly-note">
          <el-icon><View /></el-icon>
          <span>只读成员，可浏览与下载附件</span>
        </div>

        <div v-if="ws.treeLoading && !ws.tree.length" class="tree-loading">加载文档中…</div>
        <DocTree
          v-else-if="ws.tree.length"
          :nodes="ws.tree"
          :active-id="currentDocId"
          :editable="canEdit"
          @create-child="createChildDoc"
          @create-child-folder="createChildFolder"
          @rename="renameFolder"
          @delete="confirmDeleteDoc"
          @moved="handleMoved"
          @import-into="triggerImport($event.id)"
        />
        <div v-else class="tree-empty">
          <p>这个空间还没有内容</p>
          <div v-if="canEdit" class="empty-actions">
            <button class="create-first" @click="createRootDoc">+ 新建文档</button>
            <button class="create-first" @click="createRootFolder">+ 新建文件夹</button>
            <button class="create-first" :disabled="importing" @click="triggerImport(null)">+ 导入文档</button>
          </div>
        </div>
      </section>

      <section v-else-if="!ws.spaces.length" class="side-tip">
        <p>创建空间后，就可以在左侧整理文档树，邀请成员一起协作。</p>
      </section>
    </div>

    <input
      ref="importInput"
      type="file"
      accept=".md,.markdown,.doc,.docx,.xls,.xlsx"
      hidden
      @change="handleImportFile"
    />

    <div class="side-footer">
      <el-dropdown trigger="click" placement="top-start" @command="handleUserCommand">
        <button class="user-card">
          <UserAvatar :name="auth.user?.displayName" :size="32" />
          <span class="user-meta">
            <span class="user-name">{{ auth.user?.displayName }}</span>
            <span class="user-role">{{ auth.isAdmin ? '系统管理员' : '团队成员' }}</span>
          </span>
          <el-icon class="more-icon"><MoreFilled /></el-icon>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item v-if="auth.isAdmin" command="users">
              <el-icon><User /></el-icon>用户管理
            </el-dropdown-item>
            <el-dropdown-item :divided="auth.isAdmin" command="logout">
              <el-icon><SwitchButton /></el-icon>退出登录
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </aside>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { FolderAdd, Plus, Search, MoreFilled, SwitchButton, Upload, User, View } from '@element-plus/icons-vue'
import DocTree from './DocTree.vue'
import UserAvatar from './UserAvatar.vue'
import { useAuthStore } from '../stores/auth'
import { useWorkspaceStore } from '../stores/workspace'
import * as api from '../api'
import { isCancel } from '../utils/format'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const ws = useWorkspaceStore()

const activeSpaceId = computed(() => {
  const id = Number(route.params.spaceId)
  return id || null
})
const activeSpace = computed(() => (activeSpaceId.value ? ws.findSpace(activeSpaceId.value) : null))
const canEdit = computed(() => ['OWNER', 'EDITOR'].includes(activeSpace.value?.role))
const currentDocId = computed(() => (route.name === 'doc' ? Number(route.params.docId) : null))
const importInput = ref(null)
const importParentId = ref(null)
const importing = ref(false)
const importExtensions = /\.(md|markdown|docx?|xlsx?)$/i

const spaceColors = ['#3f7d64', '#c56743', '#496b8a', '#a97728', '#7a5f92', '#b0576a', '#2f7f86']

function spaceColor(id) {
  return spaceColors[Number(id) % spaceColors.length]
}

function goHome() {
  router.push('/app')
}

function goSpace(space) {
  router.push(`/app/spaces/${space.id}`)
}

async function createRootDoc() {
  if (!activeSpace.value || !canEdit.value) return
  await createDocInSpace(activeSpace.value.id, null)
}

async function createChildDoc(parent) {
  if (!activeSpace.value || !canEdit.value) return
  await createDocInSpace(activeSpace.value.id, parent.id)
}

async function createRootFolder() {
  if (!activeSpace.value || !canEdit.value) return
  await createFolderInSpace(activeSpace.value.id, null)
}

async function createChildFolder(parent) {
  if (!activeSpace.value || !canEdit.value || !parent) return
  await createFolderInSpace(activeSpace.value.id, parent.id)
}

async function askFolderName(dialogTitle, initialValue, confirmText = '创建') {
  try {
    const result = await ElMessageBox.prompt('名称会显示在左侧目录树中，方便团队归类文档。', dialogTitle, {
      confirmButtonText: confirmText,
      cancelButtonText: '取消',
      inputValue: initialValue,
      inputPlaceholder: '请输入文件夹名称',
      inputValidator: (value) => {
        const text = String(value || '').trim()
        if (!text) return '请输入文件夹名称'
        if (text.length > 120) return '文件夹名称不能超过 120 个字符'
        return true
      },
    })
    return String(result.value || '').trim()
  } catch (error) {
    if (isCancel(error)) return null
    return null
  }
}

async function createFolderInSpace(spaceId, parentId) {
  const title = await askFolderName(parentId ? '新建子文件夹' : '新建文件夹', '新建文件夹')
  if (!title) return
  try {
    await api.createDoc(spaceId, { parentId, folder: true, title })
    await ws.loadTree(spaceId)
    ElMessage.success('文件夹已创建')
  } catch {
    // 统一错误提示由请求拦截器处理
  }
}

async function renameFolder(node) {
  if (!activeSpace.value || !canEdit.value || !node) return
  const title = await askFolderName('重命名文件夹', node.title || '未命名文件夹', '保存')
  if (!title || title === node.title) return
  try {
    await api.updateDoc(node.id, { title, content: '', version: node.version })
    await ws.loadTree(activeSpace.value.id)
    ElMessage.success('文件夹已重命名')
  } catch {
    // 统一错误提示由请求拦截器处理
  }
}

function triggerImport(parentId) {
  if (!activeSpace.value || !canEdit.value || importing.value) return
  importParentId.value = parentId ?? null
  const input = importInput.value
  if (!input) return
  input.value = ''
  input.click()
}

async function handleImportFile(event) {
  const input = event.target
  const file = input.files?.[0]
  input.value = ''
  if (!file || !activeSpace.value || !canEdit.value) return
  if (!importExtensions.test(file.name || '')) {
    ElMessage.warning('仅支持导入 Markdown（.md）、Word（.doc/.docx）和 Excel（.xls/.xlsx）文件')
    return
  }
  if (file.size > 20 * 1024 * 1024) {
    ElMessage.warning('文件不能超过 20MB')
    return
  }
  const spaceId = activeSpace.value.id
  importing.value = true
  try {
    const res = await api.importDoc(spaceId, importParentId.value, file)
    await ws.loadTree(spaceId)
    const space = ws.findSpace(spaceId)
    if (space) space.docCount = (space.docCount || 0) + 1
    ElMessage.success(`已导入《${res.data.title || file.name}》`)
    router.push(`/app/spaces/${spaceId}/docs/${res.data.id}`)
  } catch {
    // 统一错误提示由请求拦截器处理
  } finally {
    importing.value = false
  }
}

function countDocs(node) {
  if (!node) return 0
  let total = node.folder ? 0 : 1
  for (const child of node.children || []) total += countDocs(child)
  return total
}

async function createDocInSpace(spaceId, parentId) {
  try {
    const res = await api.createDoc(spaceId, { parentId })
    await ws.loadTree(spaceId)
    const space = ws.findSpace(spaceId)
    if (space) space.docCount = (space.docCount || 0) + 1
    router.push(`/app/spaces/${spaceId}/docs/${res.data.id}`)
  } catch {
    // 统一错误提示由请求拦截器处理
  }
}

function collectIds(node, result = []) {
  if (!node) return result
  result.push(Number(node.id))
  for (const child of node.children || []) collectIds(child, result)
  return result
}

async function confirmDeleteDoc(doc) {
  if (!activeSpace.value) return
  const isFolder = Boolean(doc.folder)
  const name = doc.title || (isFolder ? '未命名文件夹' : '未命名文档')
  const confirmMessage = isFolder
    ? `删除文件夹《${name}》及其中全部文档、子文件夹后不可恢复，确认继续吗？`
    : `删除《${name}》及其全部子文档后不可恢复，确认继续吗？`
  try {
    await ElMessageBox.confirm(
      confirmMessage,
      isFolder ? '删除文件夹' : '删除文档',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger' },
    )
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  try {
    const deletedIds = collectIds(doc)
    const deletedDocCount = countDocs(doc)
    await api.deleteDoc(doc.id)
    window.dispatchEvent(new CustomEvent('doc-deleted', { detail: deletedIds }))
    if (currentDocId.value && deletedIds.includes(currentDocId.value)) {
      router.replace(`/app/spaces/${activeSpace.value.id}`)
    }
    await ws.loadTree(activeSpace.value.id)
    if (activeSpace.value && ws.spacesLoaded) {
      const space = ws.findSpace(activeSpace.value.id)
      if (space) space.docCount = Math.max(0, (space.docCount || 0) - deletedDocCount)
    }
    ElMessage.success(isFolder ? '文件夹已删除' : '文档已删除')
  } catch {
    // 拦截器已提示
  }
}

async function handleMoved(nodes) {
  if (!activeSpace.value) return
  if (Array.isArray(nodes)) {
    ws.setTree(nodes)
  } else {
    try {
      await ws.loadTree(activeSpace.value.id)
    } catch {
      // ignore
    }
  }
}

async function handleUserCommand(command) {
  if (command === 'users') {
    router.push('/app/admin/users')
    return
  }
  if (command === 'logout') {
    try {
      await ElMessageBox.confirm('确定退出当前账号吗？', '退出登录', {
        confirmButtonText: '退出',
        cancelButtonText: '取消',
        type: 'info',
      })
    } catch (error) {
      if (isCancel(error)) return
      return
    }
    await auth.logout()
    ws.reset()
    router.replace('/login')
  }
}
</script>

<style scoped>
.sidebar {
  width: var(--sidebar-w);
  height: 100%;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #1d2c31 0%, #1a282d 100%);
  color: #e8eeeb;
  border-right: 1px solid rgba(255, 255, 255, 0.04);
  z-index: 50;
  transition: margin-left 0.22s ease;
}

.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 20px 20px 16px;
  cursor: pointer;
  user-select: none;
}

.brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: #f8f4ea;
  color: #1b2a2f;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-serif);
  font-weight: 800;
  font-size: 19px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-name {
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.16em;
  color: #fbfaf6;
}

.brand-sub {
  font-size: 9px;
  letter-spacing: 0.24em;
  color: rgba(232, 238, 235, 0.42);
  margin-top: 3px;
}

.side-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 4px 0 8px;
}

.side-scroll::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.14);
}

.side-section {
  padding: 0 10px;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px 6px;
}

.section-title {
  font-size: 11px;
  letter-spacing: 0.18em;
  font-weight: 600;
  color: rgba(232, 238, 235, 0.42);
}

.head-actions {
  display: flex;
  gap: 2px;
}

.icon-btn {
  color: rgba(232, 238, 235, 0.66);
  font-size: 15px;
}

.space-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.space-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: rgba(232, 238, 235, 0.78);
  text-align: left;
  font-size: 13.5px;
  transition: background 0.15s, color 0.15s;
}

.space-item:hover {
  background: rgba(255, 255, 255, 0.06);
  color: #fff;
}

.space-item.active {
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}

.space-avatar {
  width: 25px;
  height: 25px;
  border-radius: 7px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-serif);
  font-size: 13px;
  font-weight: 700;
  color: #fff;
  flex-shrink: 0;
}

.space-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.space-role {
  font-size: 8.5px;
  letter-spacing: 0.08em;
  color: rgba(232, 238, 235, 0.38);
  border: 1px solid rgba(232, 238, 235, 0.16);
  border-radius: 4px;
  padding: 1px 4px;
}

.side-empty {
  padding: 8px 10px 12px;
  font-size: 12.5px;
  color: rgba(232, 238, 235, 0.42);
  line-height: 1.7;
}

.side-divider {
  height: 1px;
  background: rgba(255, 255, 255, 0.08);
  margin: 10px 18px 6px;
}

.docs-section {
  padding-bottom: 10px;
}

.readonly-note {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 2px 10px 8px;
  padding: 6px 9px;
  border-radius: 7px;
  background: rgba(255, 255, 255, 0.05);
  color: rgba(232, 238, 235, 0.55);
  font-size: 12px;
}

.tree-loading,
.tree-empty {
  padding: 16px 12px;
  text-align: center;
  font-size: 12.5px;
  color: rgba(232, 238, 235, 0.45);
}

.tree-empty p {
  margin: 0 0 10px;
}

.empty-actions {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.create-first {
  border: 1px dashed rgba(232, 238, 235, 0.25);
  background: transparent;
  color: #f0b093;
  border-radius: 7px;
  padding: 6px 12px;
  font-size: 12.5px;
}

.create-first:hover {
  background: rgba(197, 103, 67, 0.16);
}

.side-tip {
  margin: 12px 16px;
  padding: 12px 14px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.05);
  color: rgba(232, 238, 235, 0.5);
  font-size: 12.5px;
  line-height: 1.75;
}

.side-tip p {
  margin: 0;
}

.side-footer {
  padding: 12px 12px 14px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

.user-card {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: #e8eeeb;
  padding: 6px 8px;
  text-align: left;
  transition: background 0.15s;
}

.user-card:hover {
  background: rgba(255, 255, 255, 0.07);
}

.user-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.user-name {
  font-size: 13.5px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-role {
  font-size: 11px;
  color: rgba(232, 238, 235, 0.45);
}

.more-icon {
  color: rgba(232, 238, 235, 0.4);
  font-size: 14px;
}

@media (max-width: 900px) {
  .sidebar {
    position: fixed;
    left: 0;
    top: 0;
    bottom: 0;
    box-shadow: 16px 0 48px rgba(8, 18, 21, 0.35);
  }
}
</style>