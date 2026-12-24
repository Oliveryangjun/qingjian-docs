<template>
  <div class="admin-page">
    <header class="admin-head">
      <div class="head-left">
        <button class="back-btn" @click="router.push('/app')">
          <el-icon><ArrowLeft /></el-icon>返回工作台
        </button>
        <div class="title-row">
          <h1>用户管理</h1>
          <span class="title-badge">仅系统管理员可见</span>
        </div>
        <p class="subtitle">
          青简不开放自助注册。在这里为团队成员添加子账号、分配可访问的空间与角色、停用离职成员或重置初始密码。
        </p>
      </div>
      <el-button type="primary" size="large" :icon="Plus" @click="openCreate">添加子账号</el-button>
    </header>

    <section class="summary-row">
      <div class="summary-chip">
        <span class="chip-icon clay"><el-icon><User /></el-icon></span>
        <div><strong>{{ users.length }}</strong><span>全部账号</span></div>
      </div>
      <div class="summary-chip">
        <span class="chip-icon green"><el-icon><CircleCheck /></el-icon></span>
        <div><strong>{{ enabledCount }}</strong><span>启用中</span></div>
      </div>
      <div class="summary-chip">
        <span class="chip-icon blue"><el-icon><Key /></el-icon></span>
        <div><strong>{{ adminCount }}</strong><span>系统管理员</span></div>
      </div>
      <div class="filter-box">
        <el-input v-model="keyword" placeholder="按姓名或用户名筛选" clearable :prefix-icon="Search" />
      </div>
    </section>

    <section class="table-card" v-loading="loading">
      <div class="table-scroll">
        <table class="user-table">
          <thead>
            <tr>
              <th>用户</th>
              <th>系统角色</th>
              <th>空间权限</th>
              <th>状态</th>
              <th class="col-time">创建时间</th>
              <th class="col-actions">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="user in filteredUsers" :key="user.id">
              <td>
                <div class="user-cell">
                  <UserAvatar :name="user.displayName" :size="36" />
                  <div class="user-text">
                    <div class="name-line">
                      <span class="display-name">{{ user.displayName }}</span>
                      <span v-if="user.id === auth.user?.id" class="self-tag">当前账号</span>
                    </div>
                    <span class="username">@{{ user.username }}</span>
                  </div>
                </div>
              </td>
              <td>
                <span class="role-badge" :class="user.systemRole === 'ADMIN' ? 'admin' : 'user'">
                  {{ user.systemRole === 'ADMIN' ? '系统管理员' : '普通成员' }}
                </span>
              </td>
              <td>
                <div v-if="user.systemRole === 'ADMIN'" class="perm-all">全部空间权限</div>
                <div v-else-if="user.permissions && user.permissions.length" class="perm-list">
                  <span
                    v-for="perm in shownPermissions(user)"
                    :key="perm.spaceId"
                    class="perm-pill"
                    :class="perm.role.toLowerCase()"
                  >
                    <span class="perm-space">{{ perm.spaceName }}</span>
                    <span class="perm-role">{{ roleLabel(perm.role) }}</span>
                  </span>
                  <span
                    v-if="extraPermissions(user)"
                    class="perm-more"
                    :title="permissionTitle(user)"
                  >+{{ extraPermissions(user) }}</span>
                </div>
                <span v-else class="perm-empty">未分配空间</span>
              </td>
              <td>
                <span class="status-pill" :class="{ disabled: !user.enabled }">
                  <i></i>{{ user.enabled ? '启用中' : '已停用' }}
                </span>
              </td>
              <td class="col-time">{{ formatTime(user.createdAt) }}</td>
              <td class="col-actions">
                <div class="row-actions">
                  <button class="row-action" @click="openPermissions(user)">分配权限</button>
                  <span class="action-divider"></span>
                  <button class="row-action" @click="openReset(user)">重置密码</button>
                  <span class="action-divider"></span>
                  <el-tooltip
                    :disabled="!(user.id === auth.user?.id && user.enabled)"
                    content="不能停用当前登录账号"
                    placement="top"
                  >
                    <span>
                      <button
                        class="row-action"
                        :class="{ danger: user.enabled }"
                        :disabled="user.id === auth.user?.id && user.enabled"
                        @click="toggleStatus(user)"
                      >{{ user.enabled ? '停用' : '启用' }}</button>
                    </span>
                  </el-tooltip>
                </div>
              </td>
            </tr>
          </tbody>
        </table>

        <div v-if="!loading && !filteredUsers.length" class="table-empty">
          <div class="empty-icon"><el-icon><User /></el-icon></div>
          <p>{{ users.length ? '没有匹配的用户' : '还没有子账号' }}</p>
          <span>{{ users.length ? '换个关键词试试' : '点击右上角「添加子账号」创建第一个账号' }}</span>
        </div>
      </div>
    </section>

    <el-dialog
      v-model="createOpen"
      title="添加子账号"
      width="540px"
      append-to-body
      :close-on-click-modal="false"
      @closed="resetCreateForm"
    >
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-position="top" @submit.prevent="submitCreate">
        <el-form-item label="用户名" prop="username">
          <el-input
            v-model="createForm.username"
            size="large"
            placeholder="3-32 位字母、数字或下划线，用于登录和添加成员"
            maxlength="32"
          />
        </el-form-item>
        <el-form-item label="姓名 / 昵称" prop="displayName">
          <el-input v-model="createForm.displayName" size="large" placeholder="显示在文档、评论和成员列表中" maxlength="50" />
        </el-form-item>
        <el-form-item label="初始密码" prop="password">
          <el-input
            v-model="createForm.password"
            size="large"
            type="password"
            show-password
            placeholder="至少 6 位，建议包含字母和数字"
            maxlength="64"
          />
        </el-form-item>
        <el-form-item label="系统角色" prop="systemRole">
          <div class="role-options">
            <label class="role-option" :class="{ active: createForm.systemRole === 'USER' }">
              <input v-model="createForm.systemRole" type="radio" value="USER" />
              <div>
                <strong>普通成员</strong>
                <span>使用被授权的空间，管理自己创建的空间</span>
              </div>
            </label>
            <label class="role-option" :class="{ active: createForm.systemRole === 'ADMIN' }">
              <input v-model="createForm.systemRole" type="radio" value="ADMIN" />
              <div>
                <strong>系统管理员</strong>
                <span>可管理全部用户，并可访问所有空间</span>
              </div>
            </label>
          </div>
        </el-form-item>
        <el-form-item v-if="createForm.systemRole === 'USER'" label="空间权限">
          <div class="perm-picker">
            <div v-if="!spaces.length" class="perm-picker-empty">
              还没有可分配的空间；子账号创建后可自行创建空间，或稍后再分配权限。
            </div>
            <div
              v-for="space in spaces"
              :key="space.id"
              class="perm-option"
              :class="{ active: Boolean(createGrants[space.id]) }"
            >
              <label class="perm-option-main">
                <input
                  type="checkbox"
                  :checked="Boolean(createGrants[space.id])"
                  @change="toggleGrant(createGrants, space, $event.target.checked)"
                />
                <span class="perm-option-text">
                  <strong>{{ space.name }}</strong>
                  <small>{{ space.docCount ?? 0 }} 篇文档</small>
                </span>
              </label>
              <el-select
                v-if="createGrants[space.id]"
                v-model="createGrants[space.id]"
                size="small"
                style="width: 108px"
              >
                <el-option label="编辑者" value="EDITOR" />
                <el-option label="只读成员" value="VIEWER" />
              </el-select>
            </div>
            <p class="perm-picker-hint">勾选后子账号可直接登录使用对应空间；未勾选的空间不会显示在对方侧栏中，稍后也可以随时调整。</p>
          </div>
        </el-form-item>
        <div v-else class="perm-admin-card">
          <el-icon><Key /></el-icon>
          <span>系统管理员默认可管理全部用户，并访问所有空间，无需单独分配空间权限。</span>
        </div>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="createOpen = false">取消</el-button>
          <el-button type="primary" :loading="creating" @click="submitCreate">创建子账号</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog
      v-model="permOpen"
      :title="`分配权限 · ${permUser?.displayName || ''}`"
      width="560px"
      append-to-body
      :close-on-click-modal="false"
    >
      <div v-if="permUser" class="perm-dialog-body">
        <div class="perm-user-line">
          <UserAvatar :name="permUser.displayName" :size="34" />
          <div class="perm-user-text">
            <strong>{{ permUser.displayName }}</strong>
            <span>@{{ permUser.username }} · {{ permUser.enabled ? '启用中' : '已停用' }}</span>
          </div>
        </div>

        <div class="perm-section">
          <div class="perm-section-title">系统角色</div>
          <div class="role-options">
            <label class="role-option" :class="{ active: permForm.systemRole === 'USER', disabled: permRoleLocked }">
              <input v-model="permForm.systemRole" type="radio" value="USER" :disabled="permRoleLocked" />
              <div>
                <strong>普通成员</strong>
                <span>只访问被分配的空间，并管理自己创建的空间</span>
              </div>
            </label>
            <label class="role-option" :class="{ active: permForm.systemRole === 'ADMIN', disabled: permRoleLocked }">
              <input v-model="permForm.systemRole" type="radio" value="ADMIN" :disabled="permRoleLocked" />
              <div>
                <strong>系统管理员</strong>
                <span>可管理全部用户，并拥有全部空间权限</span>
              </div>
            </label>
          </div>
          <p v-if="permRoleLocked" class="perm-picker-hint">不能修改当前登录账号的系统角色。</p>
        </div>

        <div v-if="permForm.systemRole === 'USER'" class="perm-section">
          <div class="perm-section-title">
            <span>空间权限</span>
            <span>{{ spaces.length }} 个空间</span>
          </div>
          <div v-if="!spaces.length" class="perm-picker-empty">还没有可分配的空间。</div>
          <div v-else class="perm-picker">
            <div
              v-for="space in spaces"
              :key="space.id"
              class="perm-option"
              :class="{ active: Boolean(permForm.grants[space.id]), locked: isOwnedSpace(space) }"
            >
              <label class="perm-option-main">
                <input v-if="!isOwnedSpace(space)" type="checkbox" :checked="Boolean(permForm.grants[space.id])" @change="toggleGrant(permForm.grants, space, $event.target.checked)" />
                <input v-else type="checkbox" checked disabled />
                <span class="perm-option-text">
                  <strong>{{ space.name }}</strong>
                  <small>{{ isOwnedSpace(space) ? '该用户是空间所有者，权限固定' : `${space.docCount ?? 0} 篇文档` }}</small>
                </span>
              </label>
              <el-select
                v-if="!isOwnedSpace(space) && permForm.grants[space.id]"
                v-model="permForm.grants[space.id]"
                size="small"
                style="width: 108px"
              >
                <el-option label="编辑者" value="EDITOR" />
                <el-option label="只读成员" value="VIEWER" />
              </el-select>
              <span v-else-if="isOwnedSpace(space)" class="role-badge owner">所有者</span>
            </div>
          </div>
          <p class="perm-picker-hint">未勾选的空间不会出现在该用户的侧栏中；勾选后按所选角色生效。</p>
        </div>

        <div v-else class="perm-admin-card">
          <el-icon><Key /></el-icon>
          <span>系统管理员默认拥有全部空间权限，无需逐个分配；如需限制访问范围，请选择「普通成员」。</span>
        </div>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="permOpen = false">取消</el-button>
          <el-button type="primary" :loading="permSaving" @click="submitPermissions">保存权限</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, CircleCheck, Key, Plus, Search, User } from '@element-plus/icons-vue'
import UserAvatar from '../components/UserAvatar.vue'
import { useAuthStore } from '../stores/auth'
import * as api from '../api'
import { extractErrorMessage, formatTime, isCancel } from '../utils/format'

const router = useRouter()
const auth = useAuthStore()

const loading = ref(false)
const users = ref([])
const spaces = ref([])
const keyword = ref('')
const createOpen = ref(false)
const creating = ref(false)
const createFormRef = ref()
const permOpen = ref(false)
const permSaving = ref(false)
const permUser = ref(null)

const createForm = reactive({
  username: '',
  displayName: '',
  password: '',
  systemRole: 'USER',
})
const createGrants = reactive({})
const permForm = reactive({
  systemRole: 'USER',
  grants: {},
})

const ROLE_LABELS = {
  OWNER: '所有者',
  EDITOR: '编辑者',
  VIEWER: '只读成员',
}

function roleLabel(role) {
  return ROLE_LABELS[role] || role
}

const createRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{3,32}$/, message: '用户名需为 3-32 位字母、数字或下划线', trigger: 'blur' },
  ],
  displayName: [
    { required: true, message: '请输入姓名或昵称', trigger: 'blur' },
    { max: 50, message: '姓名不能超过 50 个字符', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度需为 6-64 位', trigger: 'blur' },
  ],
  systemRole: [{ required: true, message: '请选择系统角色', trigger: 'change' }],
}

const enabledCount = computed(() => users.value.filter((user) => user.enabled).length)
const adminCount = computed(() => users.value.filter((user) => user.systemRole === 'ADMIN').length)
const permRoleLocked = computed(() =>
  Boolean(permUser.value && Number(permUser.value.id) === Number(auth.user?.id)))
const filteredUsers = computed(() => {
  const text = keyword.value.trim().toLowerCase()
  if (!text) return users.value
  return users.value.filter((user) =>
    user.username.toLowerCase().includes(text) || user.displayName.toLowerCase().includes(text))
})

async function loadUsers() {
  loading.value = true
  try {
    const [userRes, spaceRes] = await Promise.all([api.listUsers(), api.listSpaces()])
    users.value = userRes.data || []
    spaces.value = spaceRes.data || []
  } catch {
    users.value = []
  } finally {
    loading.value = false
  }
}

function clearGrants(map) {
  Object.keys(map).forEach((key) => delete map[key])
}

function toggleGrant(map, space, checked) {
  if (checked) {
    map[space.id] = 'EDITOR'
  } else {
    delete map[space.id]
  }
}

function collectGrants(map) {
  return Object.entries(map)
    .filter(([, role]) => role === 'EDITOR' || role === 'VIEWER')
    .map(([spaceId, role]) => ({ spaceId: Number(spaceId), role }))
}

function shownPermissions(user) {
  return (user.permissions || []).slice(0, 4)
}

function extraPermissions(user) {
  return Math.max(0, (user.permissions || []).length - 4)
}

function permissionTitle(user) {
  return (user.permissions || []).map((perm) => `${perm.spaceName}：${roleLabel(perm.role)}`).join('\n')
}

function openCreate() {
  createForm.username = ''
  createForm.displayName = ''
  createForm.password = ''
  createForm.systemRole = 'USER'
  clearGrants(createGrants)
  createOpen.value = true
}

function resetCreateForm() {
  createFormRef.value?.clearValidate()
}

async function submitCreate() {
  if (creating.value) return
  const valid = await createFormRef.value?.validate().catch(() => false)
  if (!valid) return
  creating.value = true
  try {
    const payload = {
      username: createForm.username.trim(),
      displayName: createForm.displayName.trim(),
      password: createForm.password,
      systemRole: createForm.systemRole,
    }
    if (createForm.systemRole === 'USER') {
      payload.permissions = collectGrants(createGrants)
    }
    const res = await api.createUser(payload)
    users.value.push(res.data)
    users.value.sort((a, b) => a.id - b.id)
    createOpen.value = false
    ElMessage.success(`子账号 @${res.data.username} 已创建`)
  } catch {
    // 拦截器已提示
  } finally {
    creating.value = false
  }
}

function isOwnedSpace(space) {
  return Boolean(permUser.value && Number(space.ownerId) === Number(permUser.value.id))
}

function openPermissions(user) {
  permUser.value = user
  permForm.systemRole = user.systemRole || 'USER'
  clearGrants(permForm.grants)
  for (const perm of user.permissions || []) {
    if (perm.role === 'EDITOR' || perm.role === 'VIEWER') {
      permForm.grants[perm.spaceId] = perm.role
    }
  }
  permOpen.value = true
}

async function submitPermissions() {
  if (permSaving.value || !permUser.value) return
  permSaving.value = true
  try {
    const payload = {
      systemRole: permForm.systemRole,
      permissions: permForm.systemRole === 'USER' ? collectGrants(permForm.grants) : null,
    }
    await api.updateUserPermissions(permUser.value.id, payload)
    permOpen.value = false
    ElMessage.success('权限已更新')
    await loadUsers()
  } catch {
    // 拦截器已提示
  } finally {
    permSaving.value = false
  }
}

async function openReset(user) {
  let password
  try {
    const result = await ElMessageBox.prompt(
      `为「${user.displayName}」设置一个新密码。重置后，对方需要重新登录。`,
      '重置密码',
      {
        confirmButtonText: '确认重置',
        cancelButtonText: '取消',
        inputType: 'password',
        inputPlaceholder: '输入 6-64 位新密码',
        inputValidator: (value) => {
          if (!value) return '请输入新密码'
          if (value.length < 6 || value.length > 64) return '密码长度需为 6-64 位'
          return true
        },
      },
    )
    password = result.value
  } catch (error) {
    if (isCancel(error)) return
    return
  }
  try {
    await api.resetUserPassword(user.id, password)
    ElMessage.success('密码已重置')
  } catch (error) {
    ElMessage.error(extractErrorMessage(error))
  }
}

async function toggleStatus(user) {
  const nextEnabled = !user.enabled
  if (!nextEnabled) {
    try {
      await ElMessageBox.confirm(
        `停用后，「${user.displayName}」将无法登录，且已登录的会话会立即失效。确认停用吗？`,
        '停用账号',
        { type: 'warning', confirmButtonText: '停用', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger' },
      )
    } catch (error) {
      if (isCancel(error)) return
      return
    }
  }
  try {
    await api.updateUserStatus(user.id, nextEnabled)
    const target = users.value.find((item) => item.id === user.id)
    if (target) target.enabled = nextEnabled
    ElMessage.success(nextEnabled ? '账号已启用' : '账号已停用')
  } catch {
    // 拦截器已提示
  }
}

onMounted(loadUsers)
</script>

<style scoped>
.admin-page {
  height: 100%;
  overflow-y: auto;
  padding: 32px 40px 48px;
  background:
    radial-gradient(circle at 90% 0%, rgba(73, 107, 138, 0.08), transparent 34%),
    var(--paper);
}

.admin-head,
.summary-row,
.table-card {
  max-width: 1180px;
  margin-left: auto;
  margin-right: auto;
}

.admin-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
}

.back-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: none;
  background: transparent;
  color: var(--text-3);
  font-size: 12.5px;
  padding: 3px 4px 3px 0;
  border-radius: 5px;
  margin-bottom: 8px;
}

.back-btn:hover {
  color: var(--accent-dark);
}

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.title-row h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 29px;
  font-weight: 700;
  color: var(--text);
  letter-spacing: 0.02em;
}

.title-badge {
  font-size: 11px;
  color: var(--blue);
  background: var(--blue-soft);
  border-radius: 999px;
  padding: 2px 9px;
  font-weight: 600;
}

.subtitle {
  margin: 8px 0 0;
  max-width: 680px;
  font-size: 13.5px;
  line-height: 1.75;
  color: var(--text-2);
}

.summary-row {
  margin-top: 24px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.summary-chip {
  display: flex;
  align-items: center;
  gap: 10px;
  background: #fffefa;
  border: 1px solid var(--line);
  border-radius: 11px;
  padding: 9px 14px;
  min-width: 148px;
}

.chip-icon {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  flex-shrink: 0;
}

.chip-icon.clay { background: var(--accent-soft); color: var(--accent-dark); }
.chip-icon.green { background: var(--green-soft); color: var(--green); }
.chip-icon.blue { background: var(--blue-soft); color: var(--blue); }

.summary-chip div {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.summary-chip strong {
  font-family: var(--font-serif);
  font-size: 19px;
  color: var(--text);
}

.summary-chip span {
  font-size: 11.5px;
  color: var(--text-3);
}

.filter-box {
  margin-left: auto;
  width: 260px;
}

.table-card {
  margin-top: 16px;
  background: #fffefa;
  border: 1px solid var(--line);
  border-radius: 14px;
  box-shadow: var(--shadow-sm);
  overflow: hidden;
}

.table-scroll {
  overflow-x: auto;
}

.user-table {
  width: 100%;
  border-collapse: collapse;
  min-width: 1040px;
}

.user-table th {
  text-align: left;
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--text-3);
  background: #f8f5ee;
  padding: 11px 18px;
  border-bottom: 1px solid var(--line);
  white-space: nowrap;
}

.user-table td {
  padding: 13px 18px;
  border-bottom: 1px solid #f0ebe1;
  vertical-align: middle;
}

.user-table tbody tr:last-child td {
  border-bottom: none;
}

.user-table tbody tr {
  transition: background 0.12s;
}

.user-table tbody tr:hover {
  background: #fcfaf5;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-text {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}

.name-line {
  display: flex;
  align-items: center;
  gap: 6px;
}

.display-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--text);
}

.self-tag {
  font-size: 10px;
  font-weight: 600;
  background: var(--accent-soft);
  color: var(--accent-dark);
  border-radius: 4px;
  padding: 0 5px;
}

.username {
  font-size: 12px;
  color: var(--text-3);
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--green);
  font-weight: 500;
  white-space: nowrap;
}

.status-pill i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--green);
  box-shadow: 0 0 0 3px var(--green-soft);
}

.status-pill.disabled {
  color: var(--text-3);
}

.status-pill.disabled i {
  background: #a5afae;
  box-shadow: 0 0 0 3px #eceeed;
}

.col-time {
  font-size: 12.5px;
  color: var(--text-3);
  white-space: nowrap;
}

.col-actions {
  text-align: right;
  white-space: nowrap;
}

.row-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.row-action {
  border: none;
  background: transparent;
  color: var(--text-2);
  font-size: 12.5px;
  font-weight: 500;
  padding: 4px 6px;
  border-radius: 5px;
  transition: background 0.12s, color 0.12s;
}

.row-action:hover:not(:disabled) {
  background: var(--paper-2);
  color: var(--accent-dark);
}

.row-action.danger:hover:not(:disabled) {
  background: var(--danger-soft);
  color: var(--danger);
}

.row-action:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.action-divider {
  width: 1px;
  height: 12px;
  background: var(--line);
}

.table-empty {
  padding: 46px 20px;
  text-align: center;
  color: var(--text-3);
  font-size: 13px;
}

.table-empty .empty-icon {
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

.table-empty p {
  margin: 0 0 3px;
  font-family: var(--font-serif);
  font-size: 15px;
  font-weight: 700;
  color: var(--text-2);
}

.table-empty span {
  font-size: 12.5px;
}

.role-options {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}

.role-option {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: 9px;
  cursor: pointer;
  transition: border-color 0.14s, background 0.14s;
}

.role-option:hover {
  border-color: var(--line-strong);
}

.role-option.active {
  border-color: var(--accent);
  background: var(--accent-softer);
}

.role-option input {
  margin-top: 4px;
  accent-color: var(--accent);
}

.role-option div {
  display: flex;
  flex-direction: column;
  line-height: 1.5;
}

.role-option strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text);
}

.role-option span {
  font-size: 12px;
  color: var(--text-3);
}

.role-option.disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.perm-all {
  display: inline-flex;
  align-items: center;
  font-size: 12px;
  font-weight: 600;
  color: var(--blue);
  background: var(--blue-soft);
  border-radius: 999px;
  padding: 3px 10px;
  white-space: nowrap;
}

.perm-list {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  max-width: 310px;
}

.perm-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  padding: 2px 7px;
  border-radius: 6px;
  background: var(--paper-2);
  color: var(--text-2);
  white-space: nowrap;
}

.perm-pill .perm-role {
  font-size: 10.5px;
  font-weight: 600;
}

.perm-pill.owner {
  background: var(--accent-soft);
  color: var(--accent-dark);
}

.perm-pill.editor {
  background: var(--green-soft);
  color: var(--green);
}

.perm-pill.viewer {
  background: var(--blue-soft);
  color: var(--blue);
}

.perm-empty {
  font-size: 12px;
  color: var(--text-3);
}

.perm-more {
  font-size: 11.5px;
  color: var(--text-3);
  align-self: center;
  cursor: help;
}

.perm-picker {
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
  max-height: 230px;
  overflow-y: auto;
  padding-right: 2px;
}

.perm-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 10px;
  border: 1px solid var(--line);
  border-radius: 9px;
  transition: border-color 0.14s, background 0.14s;
}

.perm-option.active {
  border-color: var(--accent);
  background: var(--accent-softer);
}

.perm-option.locked {
  background: var(--paper-2);
}

.perm-option-main {
  display: flex;
  align-items: center;
  gap: 9px;
  flex: 1;
  min-width: 0;
  cursor: pointer;
}

.perm-option-main input {
  accent-color: var(--accent);
  flex-shrink: 0;
}

.perm-option-text {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
  min-width: 0;
}

.perm-option-text strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.perm-option-text small {
  font-size: 11.5px;
  color: var(--text-3);
}

.perm-picker-hint {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-3);
}

.perm-picker-empty {
  font-size: 12.5px;
  color: var(--text-3);
  padding: 10px 12px;
  border: 1px dashed var(--line);
  border-radius: 9px;
  line-height: 1.6;
}

.perm-admin-card {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 9px;
  background: var(--blue-soft);
  color: var(--blue);
  font-size: 12.5px;
  line-height: 1.65;
  margin-bottom: 4px;
}

.perm-admin-card .el-icon {
  margin-top: 2px;
  flex-shrink: 0;
}

.perm-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.perm-user-line {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  background: var(--paper-2);
  border-radius: 10px;
}

.perm-user-text {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
}

.perm-user-text strong {
  font-size: 14px;
  color: var(--text);
}

.perm-user-text span {
  font-size: 12px;
  color: var(--text-3);
}

.perm-section-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 8px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--text-2);
}

.perm-section-title span:last-child {
  font-weight: 400;
  color: var(--text-3);
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

@media (max-width: 1000px) {
  .admin-page {
    padding: 24px 18px 40px;
  }

  .admin-head {
    flex-direction: column;
  }

  .filter-box {
    width: 100%;
    margin-left: 0;
  }

  .col-time {
    display: none;
  }
}
</style>