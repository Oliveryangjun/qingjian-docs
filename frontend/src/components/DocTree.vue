<template>
  <div class="doc-tree-wrap">
    <el-tree
      ref="treeRef"
      :data="nodes"
      node-key="id"
      :props="{ label: 'title', children: 'children' }"
      :expand-on-click-node="false"
      :current-node-key="activeKey"
      :default-expanded-keys="allKeys"
      :indent="14"
      :draggable="editable"
      :allow-drop="allowDrop"
      highlight-current
      class="doc-tree"
      @node-click="handleNodeClick"
      @node-drop="handleNodeDrop"
    >
      <template #default="{ data }">
        <div class="tree-node" :class="{ editable, folder: isFolder(data) }">
          <el-icon class="doc-icon" :class="{ 'is-folder': isFolder(data) }">
            <FolderOpened v-if="isFolder(data)" />
            <Document v-else />
          </el-icon>
          <span class="node-title" :title="data.title">{{ data.title || (isFolder(data) ? '未命名文件夹' : '未命名文档') }}</span>
          <span class="node-actions" @click.stop>
            <button
              v-if="editable && isFolder(data)"
              class="node-action"
              title="新建子文件夹"
              @click="emit('create-child-folder', data)"
            >
              <el-icon><FolderAdd /></el-icon>
            </button>
            <button
              v-if="editable"
              class="node-action"
              :title="isFolder(data) ? '新建文档' : '新建子文档'"
              @click="emit('create-child', data)"
            >
              <el-icon><Plus /></el-icon>
            </button>
            <el-dropdown v-if="editable" trigger="click" placement="bottom-end" @command="(cmd) => handleCommand(cmd, data)">
              <button class="node-action" title="更多操作">
                <el-icon><MoreFilled /></el-icon>
              </button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="editable" command="child">
                    <el-icon><DocumentAdd /></el-icon>{{ isFolder(data) ? '新建文档' : '新建子文档' }}
                  </el-dropdown-item>
                  <el-dropdown-item v-if="editable && isFolder(data)" command="child-folder">
                    <el-icon><FolderAdd /></el-icon>新建子文件夹
                  </el-dropdown-item>
                  <el-dropdown-item v-if="editable && isFolder(data)" command="import-into">
                    <el-icon><Upload /></el-icon>导入文档到此文件夹
                  </el-dropdown-item>
                  <el-dropdown-item v-if="editable && isFolder(data)" command="rename">
                    <el-icon><EditPen /></el-icon>重命名
                  </el-dropdown-item>
                  <el-dropdown-item v-if="editable" command="delete" divided>
                    <span class="danger-item">
                      <el-icon><Delete /></el-icon>{{ isFolder(data) ? '删除文件夹' : '删除文档' }}
                    </span>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </span>
        </div>
      </template>
    </el-tree>
  </div>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Document, Plus, MoreFilled, DocumentAdd, FolderAdd, FolderOpened, EditPen, Delete, Upload,
} from '@element-plus/icons-vue'
import * as api from '../api'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  activeId: { type: [Number, String], default: null },
  editable: { type: Boolean, default: false },
})

const emit = defineEmits(['create-child', 'create-child-folder', 'rename', 'delete', 'moved', 'import-into'])
const route = useRoute()
const router = useRouter()
const treeRef = ref()
const activeKey = computed(() => (props.activeId == null ? null : Number(props.activeId)))

function isFolder(data) {
  return Boolean(data?.folder) || Number(data?.isFolder) === 1
}

function collectKeys(list, result = []) {
  for (const node of list || []) {
    result.push(node.id)
    if (node.children?.length) collectKeys(node.children, result)
  }
  return result
}

const allKeys = computed(() => collectKeys(props.nodes))

function contains(node, id) {
  if (!node) return false
  if (Number(node.id) === Number(id)) return true
  return (node.children || []).some((child) => contains(child, id))
}

function handleNodeClick(data, node) {
  if (isFolder(data)) {
    if (node && typeof node.expanded === 'boolean') node.expanded = !node.expanded
    return
  }
  const spaceId = route.params.spaceId
  if (Number(route.params.docId) === Number(data.id)) return
  router.push(`/app/spaces/${spaceId}/docs/${data.id}`)
}

function allowDrop(draggingNode, dropNode) {
  if (!props.editable) return false
  return !contains(draggingNode.data, dropNode.data.id)
}

async function handleNodeDrop(draggingNode, dropNode, dropType) {
  if (!props.editable) return
  const payload = dropType === 'inner'
    ? { parentId: dropNode.data.id, beforeId: null, afterId: null }
    : {
        parentId: dropNode.data.parentId ?? null,
        beforeId: dropType === 'before' ? dropNode.data.id : null,
        afterId: dropType === 'after' ? dropNode.data.id : null,
      }
  try {
    const res = await api.moveDoc(draggingNode.data.id, payload)
    emit('moved', res.data)
  } catch {
    emit('moved', null)
  }
}

function handleCommand(command, data) {
  if (command === 'child') emit('create-child', data)
  if (command === 'child-folder') emit('create-child-folder', data)
  if (command === 'rename') emit('rename', data)
  if (command === 'import-into') emit('import-into', data)
  if (command === 'delete') emit('delete', data)
}

watch(() => [props.activeKey, props.nodes], async () => {
  await nextTick()
  treeRef.value?.setCurrentKey(activeKey.value)
}, { deep: false })
</script>

<style scoped>
.doc-tree-wrap {
  padding: 2px 8px 12px;
}

.doc-tree {
  background: transparent;
  color: rgba(232, 238, 235, 0.78);
  --el-tree-node-hover-bg-color: rgba(255, 255, 255, 0.07);
  --el-tree-text-color: rgba(232, 238, 235, 0.8);
}

.doc-tree :deep(.el-tree-node__content) {
  height: 34px;
  border-radius: 7px;
  margin: 1px 0;
  padding-right: 6px;
  transition: background 0.15s;
}

.doc-tree :deep(.el-tree-node__expand-icon) {
  color: rgba(232, 238, 235, 0.42);
  padding: 4px;
}

.doc-tree :deep(.el-tree-node__expand-icon.is-leaf) {
  color: transparent;
}

.doc-tree :deep(.el-tree-node.is-current > .el-tree-node__content) {
  background: rgba(197, 103, 67, 0.24);
  color: #fff;
}

.doc-tree :deep(.el-tree-node.is-current > .el-tree-node__content .doc-icon) {
  color: #f0b093;
}

.tree-node {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13.5px;
  padding-right: 2px;
}

.doc-icon {
  font-size: 14px;
  color: rgba(232, 238, 235, 0.45);
  flex-shrink: 0;
}

.doc-icon.is-folder {
  color: #e0b877;
}

.tree-node.folder .node-title {
  font-weight: 500;
}

.node-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.node-actions {
  display: flex;
  align-items: center;
  gap: 1px;
  opacity: 0;
  transition: opacity 0.15s;
}

.tree-node:hover .node-actions,
.tree-node:focus-within .node-actions {
  opacity: 1;
}

.node-action {
  width: 22px;
  height: 22px;
  border: none;
  background: transparent;
  color: rgba(232, 238, 235, 0.66);
  border-radius: 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  padding: 0;
}

.node-action:hover {
  background: rgba(255, 255, 255, 0.14);
  color: #fff;
}

.danger-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--danger);
}

@media (max-width: 900px) {
  .node-actions {
    opacity: 1;
  }
}
</style>

<style>
.el-dropdown-menu__item .danger-item {
  color: var(--danger);
}
</style>