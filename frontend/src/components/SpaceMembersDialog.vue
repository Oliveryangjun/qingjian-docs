<template>
  <el-dialog
    :model-value="modelValue"
    :title="`成员管理 · ${space?.name || ''}`"
    width="660px"
    append-to-body
    @update:model-value="(val) => emit('update:modelValue', val)"
    @open="loadMembers"
  >
    <div class="add-bar">
      <el-input
        v-model="addForm.username"
        placeholder="输入成员的用户名"
        size="large"
        clearable
        @keyup.enter="add"
      >
        <template #prefix><el-icon><User /></el-icon></template>
      </el-input>
      <el-select v-model="addForm.role" size="large" style="width: 132px">
        <el-option label="编辑者" value="EDITOR" />
        <el-option label="只读成员" value="VIEWER" />
      </el-select>
      <el-button type="primary" size="large" :loading="adding" @click="add">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>添加
      </el-button>
    </div>
    <p class="add-hint">成员需先在「用户管理」中创建子账号；系统管理员或空间所有者都可以分配空间权限，所有者仅能有一位。</p>

    <div class="member-list" v-loading="loading">
      <div v-for="member in members" :key="member.id" class="member-row">
        <UserAvatar :name="member.displayName" :size="38" />
        <div class="member-info">
          <div class="member-name-line">
            <span class="member-name">{{ member.displayName }}</span>
            <span v-if="member.userId === auth.user?.id" class="self-tag">我</span>
          </div>
          <span class="member-username">@{{ member.username }}</span>
        </div>

        <div class="member-role">
          <span v-if="member.role === 'OWNER'" class="role-badge owner">所有者</span>
          <el-select
            v-else
            :model-value="member.role"
            size="small"
            style="width: 108px"
            :loading="updatingId === member.id"
            @change="(role) => changeRole(member, role)"
          >
            <el-option label="编辑者" value="EDITOR" />
            <el-option label="只读成员" value="VIEWER" />
          </el-select>
        </div>

        <button
          v-if="member.role !== 'OWNER'"
          class="remove-btn"
          title="移除成员"
          :disabled="updatingId === member.id"
          @click="remove(member)"
        >
          <el-icon><Delete /></el-icon>
        </button>
        <span v-else class="remove-placeholder"></span>
      </div>

      <div v-if="!loading && !members.length" class="member-empty">还没有成员</div>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <span class="member-count">共 {{ members.length }} 位成员</span>
        <el-button @click="emit('update:modelValue', false)">完成</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, User } from '@element-plus/icons-vue'
import UserAvatar from './UserAvatar.vue'
import { useAuthStore } from '../stores/auth'
import * as api from '../api'
import { extractErrorMessage, isCancel } from '../utils/format'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  space: { type: Object, default: null },
})
const emit = defineEmits(['update:modelValue', 'changed'])

const auth = useAuthStore()
const loading = ref(false)
const adding = ref(false)
const updatingId = ref(null)
const members = ref([])
const addForm = reactive({ username: '', role: 'EDITOR' })

const roleOrder = { OWNER: 0, EDITOR: 1, VIEWER: 2 }

async function loadMembers() {
  if (!props.space?.id) return
  loading.value = true
  addForm.username = ''
  addForm.role = 'EDITOR'
  try {
    const res = await api.listMembers(props.space.id)
    members.value = res.data || []
  } catch {
    members.value = []
  } finally {
    loading.value = false
  }
}

function sortMembers() {
  members.value.sort((a, b) => (roleOrder[a.role] ?? 9) - (roleOrder[b.role] ?? 9) || a.id - b.id)
}

async function add() {
  const username = addForm.username.trim()
  if (!username) {
    ElMessage.warning('请输入要添加的用户名')
    return
  }
  if (adding.value) return
  adding.value = true
  try {
    const res = await api.addMember(props.space.id, { username, role: addForm.role })
    members.value.push(res.data)
    sortMembers()
    addForm.username = ''
    emit('changed')
    ElMessage.success('成员已添加')
  } catch {
    // 拦截器已提示
  } finally {
    adding.value = false
  }
}

async function changeRole(member, role) {
  if (role === member.role) return
  updatingId.value = member.id
  try {
    await api.updateMemberRole(props.space.id, member.id, { role })
    member.role = role
    sortMembers()
    emit('changed')
    ElMessage.success('成员角色已更新')
  } catch {
    // 失败时保留原值
  } finally {
    updatingId.value = null
  }
}

async function remove(member) {
  try {
    await ElMessageBox.confirm(
      `将「${member.displayName}」移出空间后，对方将无法再访问该空间内的文档，确认移除吗？`,
      '移除成员',
      { type: 'warning', confirmButtonText: '移除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger' },
    )
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  updatingId.value = member.id
  try {
    await api.removeMember(props.space.id, member.id)
    members.value = members.value.filter((item) => item.id !== member.id)
    emit('changed')
    ElMessage.success('成员已移除')
  } catch (error) {
    ElMessage.error(extractErrorMessage(error))
  } finally {
    updatingId.value = null
  }
}
</script>

<style scoped>
.add-bar {
  display: flex;
  gap: 8px;
  align-items: center;
}

.add-hint {
  margin: 8px 0 16px;
  font-size: 12.5px;
  color: var(--text-3);
}

.member-list {
  min-height: 170px;
  max-height: 380px;
  overflow-y: auto;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: #fdfcf9;
  padding: 6px;
}

.member-row {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 9px 10px;
  border-radius: 8px;
  transition: background 0.14s;
}

.member-row:hover {
  background: var(--paper-2);
}

.member-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}

.member-name-line {
  display: flex;
  align-items: center;
  gap: 6px;
}

.member-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.self-tag {
  font-size: 10px;
  background: var(--accent-soft);
  color: var(--accent-dark);
  border-radius: 4px;
  padding: 0 5px;
  font-weight: 600;
}

.member-username {
  font-size: 12px;
  color: var(--text-3);
}

.member-role {
  width: 112px;
  display: flex;
  justify-content: flex-end;
}

.remove-btn {
  width: 28px;
  height: 28px;
  border: none;
  background: transparent;
  color: var(--text-3);
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.remove-btn:hover {
  background: var(--danger-soft);
  color: var(--danger);
}

.remove-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.remove-placeholder {
  width: 28px;
  flex-shrink: 0;
}

.member-empty {
  text-align: center;
  padding: 40px 0;
  color: var(--text-3);
  font-size: 13px;
}

.dialog-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.member-count {
  font-size: 12.5px;
  color: var(--text-3);
}
</style>