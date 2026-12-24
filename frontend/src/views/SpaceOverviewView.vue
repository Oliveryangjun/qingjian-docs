<template>
  <div class="space-page" v-loading="loading">
    <template v-if="space">
      <header class="space-head">
        <div class="head-main">
          <span class="big-avatar" :style="{ background: spaceColor(space.id) }">{{ space.name.slice(0, 1) }}</span>
          <div class="head-text">
            <div class="title-line">
              <h1>{{ space.name }}</h1>
              <span class="role-badge" :class="roleClass">{{ roleLabel(space.role) }}</span>
            </div>
            <p class="desc">{{ space.description || '这个空间还没有简介，点击右上角菜单可以补充。' }}</p>
          </div>
        </div>

        <div class="head-actions">
          <el-button v-if="canEdit" :icon="FolderAdd" @click="newFolder">新建文件夹</el-button>
          <el-button v-if="canEdit" :icon="Upload" :loading="importing" @click="triggerImport">导入文档</el-button>
          <el-button v-if="canEdit" type="primary" :icon="Plus" @click="newDoc">新建文档</el-button>
          <el-button v-if="isOwner" @click="membersOpen = true">
            <el-icon style="margin-right: 5px"><User /></el-icon>成员管理
          </el-button>
          <el-dropdown v-if="isOwner" trigger="click" @command="handleOwnerCommand">
            <el-button class="more-btn" title="空间设置">
              <el-icon><MoreFilled /></el-icon>
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="edit">
                  <el-icon><EditPen /></el-icon>编辑空间
                </el-dropdown-item>
                <el-dropdown-item command="delete" divided>
                  <span class="danger-text"><el-icon><Delete /></el-icon>删除空间</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <div class="stat-grid">
        <div class="stat-card">
          <span class="stat-icon clay"><el-icon><Document /></el-icon></span>
          <div class="stat-text">
            <span class="stat-value">{{ space.docCount ?? allDocs.length }}</span>
            <span class="stat-label">篇文档</span>
          </div>
        </div>
        <div class="stat-card">
          <span class="stat-icon green"><el-icon><User /></el-icon></span>
          <div class="stat-text">
            <span class="stat-value">{{ members.length || space.memberCount }}</span>
            <span class="stat-label">位成员</span>
          </div>
        </div>
        <div class="stat-card">
          <span class="stat-icon blue"><el-icon><Key /></el-icon></span>
          <div class="stat-text">
            <span class="stat-value small">{{ roleLabel(space.role) }}</span>
            <span class="stat-label">{{ roleHint }}</span>
          </div>
        </div>
      </div>

      <div class="content-grid">
        <section class="panel recent-panel">
          <div class="panel-head">
            <div>
              <h2>最近更新</h2>
              <p>按最后编辑时间排序</p>
            </div>
            <span class="count-pill">{{ allDocs.length }} 篇</span>
          </div>

          <div v-if="recentDocs.length" class="recent-list">
            <button v-for="doc in recentDocs" :key="doc.id" class="recent-row" @click="openDoc(doc.id)">
              <span class="recent-icon"><el-icon><Document /></el-icon></span>
              <span class="recent-main">
                <span class="recent-title">{{ doc.title || '未命名文档' }}</span>
                <span class="recent-path" v-if="doc.path">{{ doc.path }}</span>
              </span>
              <span class="recent-time">{{ relativeTime(doc.updatedAt) }}</span>
              <el-icon class="recent-arrow"><ArrowRight /></el-icon>
            </button>
          </div>

          <div v-else class="empty-block">
            <div class="empty-icon"><el-icon><DocumentAdd /></el-icon></div>
            <h3>空间里还没有文档</h3>
            <p>新建文件夹归类内容，或者直接写下第一篇文档。</p>
            <div v-if="canEdit" class="empty-actions">
              <el-button :icon="FolderAdd" @click="newFolder">新建文件夹</el-button>
              <el-button :icon="Upload" :loading="importing" @click="triggerImport">导入文档</el-button>
              <el-button type="primary" :icon="Plus" @click="newDoc">新建第一篇文档</el-button>
            </div>
          </div>
        </section>

        <aside class="side-col">
          <section class="panel">
            <div class="panel-head compact">
              <div>
                <h2>空间成员</h2>
                <p>{{ members.length }} 人</p>
              </div>
              <button v-if="isOwner" class="text-link" @click="membersOpen = true">管理</button>
            </div>
            <div class="member-preview" v-if="members.length">
              <div v-for="member in members.slice(0, 5)" :key="member.id" class="member-preview-row">
                <UserAvatar :name="member.displayName" :size="30" />
                <div class="member-preview-info">
                  <span class="member-preview-name">{{ member.displayName }}</span>
                  <span class="member-preview-username">@{{ member.username }}</span>
                </div>
                <span class="role-badge" :class="member.role.toLowerCase()">{{ roleLabel(member.role) }}</span>
              </div>
              <div v-if="members.length > 5" class="more-members">还有 {{ members.length - 5 }} 位成员</div>
            </div>
            <p v-else class="members-empty">还没有成员</p>
          </section>

          <section class="panel">
            <div class="panel-head compact">
              <div>
                <h2>空间信息</h2>
                <p>协作范围与权限</p>
              </div>
            </div>
            <dl class="info-list">
              <div>
                <dt>所有者</dt>
                <dd><UserAvatar :name="space.ownerName" :size="20" /><span>{{ space.ownerName }}</span></dd>
              </div>
              <div>
                <dt>创建时间</dt>
                <dd>{{ formatTime(space.createdAt) }}</dd>
              </div>
              <div>
                <dt>我的权限</dt>
                <dd>{{ roleHint }}</dd>
              </div>
            </dl>
          </section>
        </aside>
      </div>
    </template>

    <div v-else-if="!loading" class="empty-block">
      <div class="empty-icon"><el-icon><FolderOpened /></el-icon></div>
      <h3>空间不存在或无权访问</h3>
      <p>它可能已被删除，或者你不在该空间的成员列表中。</p>
      <el-button type="primary" @click="goFallback">返回工作台</el-button>
    </div>

    <SpaceMembersDialog v-model="membersOpen" :space="space" @changed="handleMembersChanged" />
    <input
      ref="importInput"
      type="file"
      accept=".md,.markdown,.doc,.docx,.xls,.xlsx"
      hidden
      @change="handleImportFile"
    />
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowRight, Delete, Document, DocumentAdd, EditPen, FolderAdd, FolderOpened, Key, MoreFilled, Plus, Upload, User,
} from '@element-plus/icons-vue'
import SpaceMembersDialog from '../components/SpaceMembersDialog.vue'
import UserAvatar from '../components/UserAvatar.vue'
import { useWorkspaceStore } from '../stores/workspace'
import * as api from '../api'
import { formatTime, isCancel, roleLabel, relativeTime } from '../utils/format'

const route = useRoute()
const router = useRouter()
const ws = useWorkspaceStore()

const loading = ref(false)
const members = ref([])
const membersOpen = ref(false)
const importInput = ref(null)
const importing = ref(false)
const importExtensions = /\.(md|markdown|docx?|xlsx?)$/i

const spaceId = computed(() => Number(route.params.spaceId))
const space = computed(() => ws.findSpace(spaceId.value))
const isOwner = computed(() => space.value?.role === 'OWNER')
const canEdit = computed(() => ['OWNER', 'EDITOR'].includes(space.value?.role))
const roleClass = computed(() => (space.value?.role || 'viewer').toLowerCase())
const roleHint = computed(() => {
  if (space.value?.role === 'OWNER') return '可编辑文档并管理成员与空间'
  if (space.value?.role === 'EDITOR') return '可创建、编辑文档并参与评论'
  return '仅可浏览文档与下载附件'
})

const spaceColors = ['#3f7d64', '#c56743', '#496b8a', '#a97728', '#7a5f92', '#b0576a', '#2f7f86']
function spaceColor(id) {
  return spaceColors[Number(id) % spaceColors.length]
}

function flattenDocs(nodes, ancestors = [], result = []) {
  for (const node of nodes || []) {
    if (node.folder) {
      flattenDocs(node.children, [...ancestors, node.title || '未命名文件夹'], result)
      continue
    }
    const path = ancestors.length ? ancestors.join(' / ') : '根文档'
    result.push({ ...node, path })
    if (node.children?.length) {
      flattenDocs(node.children, [...ancestors, node.title || '未命名文档'], result)
    }
  }
  return result
}

const allDocs = computed(() => flattenDocs(ws.tree))
const recentDocs = computed(() => [...allDocs.value]
  .sort((a, b) => new Date(b.updatedAt || 0) - new Date(a.updatedAt || 0))
  .slice(0, 8))

async function load() {
  if (!spaceId.value) return
  loading.value = true
  try {
    if (!ws.spacesLoaded) await ws.loadSpaces()
    if (!ws.findSpace(spaceId.value)) {
      const res = await api.getSpace(spaceId.value)
      ws.upsertSpace(res.data)
    }
    if (ws.treeSpaceId !== spaceId.value) {
      await ws.loadTree(spaceId.value)
    }
    const memberRes = await api.listMembers(spaceId.value)
    members.value = memberRes.data || []
  } catch {
    goFallback()
  } finally {
    loading.value = false
  }
}

function goFallback() {
  if (ws.spaces.length) {
    router.replace(`/app/spaces/${ws.spaces[0].id}`)
  } else if (route.path !== '/app') {
    router.replace('/app')
  }
}

async function newDoc() {
  if (!space.value || !canEdit.value) return
  try {
    const res = await api.createDoc(spaceId.value, { parentId: null })
    await ws.loadTree(spaceId.value)
    const currentSpace = ws.findSpace(spaceId.value)
    if (currentSpace) currentSpace.docCount = (currentSpace.docCount || 0) + 1
    router.push(`/app/spaces/${spaceId.value}/docs/${res.data.id}`)
  } catch {
    // 拦截器已提示
  }
}

function triggerImport() {
  if (!space.value || !canEdit.value || importing.value) return
  const input = importInput.value
  if (!input) return
  input.value = ''
  input.click()
}

async function handleImportFile(event) {
  const input = event.target
  const file = input.files?.[0]
  input.value = ''
  if (!file || !space.value || !canEdit.value) return
  if (!importExtensions.test(file.name || '')) {
    ElMessage.warning('仅支持导入 Markdown（.md）、Word（.doc/.docx）和 Excel（.xls/.xlsx）文件')
    return
  }
  if (file.size > 20 * 1024 * 1024) {
    ElMessage.warning('文件不能超过 20MB')
    return
  }
  importing.value = true
  try {
    const res = await api.importDoc(spaceId.value, null, file)
    await ws.loadTree(spaceId.value)
    const currentSpace = ws.findSpace(spaceId.value)
    if (currentSpace) currentSpace.docCount = (currentSpace.docCount || 0) + 1
    ElMessage.success(`已导入《${res.data.title || file.name}》`)
    router.push(`/app/spaces/${spaceId.value}/docs/${res.data.id}`)
  } catch {
    // 拦截器已提示
  } finally {
    importing.value = false
  }
}

async function newFolder() {
  if (!space.value || !canEdit.value) return
  let title = ''
  try {
    const result = await ElMessageBox.prompt('名称会显示在左侧目录树中，方便团队归类文档。', '新建文件夹', {
      confirmButtonText: '创建',
      cancelButtonText: '取消',
      inputValue: '新建文件夹',
      inputPlaceholder: '请输入文件夹名称',
      inputValidator: (value) => {
        const text = String(value || '').trim()
        if (!text) return '请输入文件夹名称'
        if (text.length > 120) return '文件夹名称不能超过 120 个字符'
        return true
      },
    })
    title = String(result.value || '').trim()
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  if (!title) return
  try {
    await api.createDoc(spaceId.value, { parentId: null, folder: true, title })
    await ws.loadTree(spaceId.value)
    ElMessage.success('文件夹已创建')
  } catch {
    // 拦截器已提示
  }
}

function openDoc(id) {
  router.push(`/app/spaces/${spaceId.value}/docs/${id}`)
}

async function handleMembersChanged() {
  try {
    const res = await api.getSpace(spaceId.value)
    ws.upsertSpace(res.data)
    const memberRes = await api.listMembers(spaceId.value)
    members.value = memberRes.data || []
  } catch {
    // 忽略刷新失败
  }
}

function handleOwnerCommand(command) {
  if (command === 'edit') {
    ws.openSpaceForm(space.value)
  } else if (command === 'delete') {
    confirmDeleteSpace()
  }
}

async function confirmDeleteSpace() {
  if (!space.value) return
  try {
    await ElMessageBox.prompt(
      `删除后，空间内的全部文档、评论、版本与附件都会一并清除且不可恢复。请输入空间名称「${space.value.name}」确认：`,
      '删除空间',
      {
        type: 'warning',
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        confirmButtonClass: 'el-button--danger',
        inputValidator: (value) => value === space.value.name || '输入的空间名称不一致',
      },
    )
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  try {
    const deletedId = space.value.id
    await api.deleteSpace(deletedId)
    ws.removeSpace(deletedId)
    ElMessage.success('空间已删除')
    if (ws.spaces.length) {
      router.replace(`/app/spaces/${ws.spaces[0].id}`)
    } else {
      router.replace('/app')
    }
  } catch {
    // 拦截器已提示
  }
}

watch(spaceId, load, { immediate: true })
</script>

<style scoped>
.space-page {
  height: 100%;
  overflow-y: auto;
  padding: 34px 40px 48px;
  background:
    radial-gradient(circle at 92% 0%, rgba(197, 103, 67, 0.07), transparent 34%),
    var(--paper);
}

.space-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  max-width: 1180px;
  margin: 0 auto;
}

.head-main {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  min-width: 0;
}

.big-avatar {
  width: 58px;
  height: 58px;
  border-radius: 16px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-family: var(--font-serif);
  font-size: 27px;
  font-weight: 700;
  flex-shrink: 0;
  box-shadow: 0 10px 22px rgba(27, 42, 47, 0.16);
}

.head-text {
  min-width: 0;
}

.title-line {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.title-line h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 29px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--text);
  line-height: 1.3;
}

.desc {
  margin: 7px 0 0;
  color: var(--text-2);
  font-size: 14px;
  line-height: 1.7;
  max-width: 640px;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
  padding-top: 4px;
}

.empty-actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  flex-wrap: wrap;
}

.more-btn {
  padding: 8px 10px;
}

.danger-text {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--danger);
}

.stat-grid {
  max-width: 1180px;
  margin: 26px auto 0;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  background: #fffefa;
  border: 1px solid var(--line);
  border-radius: 13px;
  box-shadow: var(--shadow-sm);
}

.stat-icon {
  width: 42px;
  height: 42px;
  border-radius: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  flex-shrink: 0;
}

.stat-icon.clay { background: var(--accent-soft); color: var(--accent-dark); }
.stat-icon.green { background: var(--green-soft); color: var(--green); }
.stat-icon.blue { background: var(--blue-soft); color: var(--blue); }

.stat-text {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
  min-width: 0;
}

.stat-value {
  font-family: var(--font-serif);
  font-size: 24px;
  font-weight: 700;
  color: var(--text);
}

.stat-value.small {
  font-size: 19px;
  line-height: 1.9;
}

.stat-label {
  font-size: 12.5px;
  color: var(--text-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.content-grid {
  max-width: 1180px;
  margin: 18px auto 0;
  display: grid;
  grid-template-columns: minmax(0, 1.75fr) minmax(250px, 1fr);
  gap: 16px;
  align-items: start;
}

.panel {
  background: #fffefa;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 20px 22px;
  box-shadow: var(--shadow-sm);
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 14px;
}

.panel-head.compact {
  margin-bottom: 10px;
}

.panel-head h2 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
  color: var(--text);
}

.panel-head p {
  margin: 3px 0 0;
  font-size: 12.5px;
  color: var(--text-3);
}

.count-pill {
  font-size: 12px;
  color: var(--text-2);
  background: var(--paper-2);
  border-radius: 999px;
  padding: 3px 10px;
}

.recent-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.recent-row {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  border: none;
  background: transparent;
  padding: 11px 10px;
  border-radius: 9px;
  text-align: left;
  transition: background 0.14s;
}

.recent-row:hover {
  background: var(--paper-2);
}

.recent-icon {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: var(--paper-2);
  color: var(--text-2);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  flex-shrink: 0;
}

.recent-row:hover .recent-icon {
  background: var(--accent-soft);
  color: var(--accent-dark);
}

.recent-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  line-height: 1.45;
}

.recent-title {
  font-size: 14.5px;
  font-weight: 600;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-path {
  font-size: 12px;
  color: var(--text-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-time {
  font-size: 12px;
  color: var(--text-3);
  white-space: nowrap;
  flex-shrink: 0;
}

.recent-arrow {
  color: var(--text-3);
  opacity: 0;
  transition: opacity 0.14s, transform 0.14s;
  flex-shrink: 0;
}

.recent-row:hover .recent-arrow {
  opacity: 1;
  color: var(--accent);
  transform: translateX(2px);
}

.side-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.member-preview {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.member-preview-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 2px;
}

.member-preview-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  line-height: 1.32;
}

.member-preview-name {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.member-preview-username {
  font-size: 11.5px;
  color: var(--text-3);
}

.more-members {
  padding: 7px 2px 0;
  font-size: 12px;
  color: var(--text-3);
}

.members-empty {
  margin: 0;
  padding: 12px 0;
  font-size: 13px;
  color: var(--text-3);
}

.text-link {
  border: none;
  background: transparent;
  color: var(--accent-dark);
  font-size: 12.5px;
  font-weight: 600;
  padding: 2px 4px;
  border-radius: 4px;
}

.text-link:hover {
  background: var(--accent-soft);
}

.info-list {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.info-list > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
}

.info-list dt {
  color: var(--text-3);
  flex-shrink: 0;
}

.info-list dd {
  margin: 0;
  color: var(--text);
  display: inline-flex;
  align-items: center;
  gap: 7px;
  text-align: right;
}

@media (max-width: 1000px) {
  .space-page {
    padding: 24px 20px 40px;
  }

  .space-head {
    flex-direction: column;
  }

  .content-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 700px) {
  .stat-grid {
    grid-template-columns: 1fr;
  }
}
</style>