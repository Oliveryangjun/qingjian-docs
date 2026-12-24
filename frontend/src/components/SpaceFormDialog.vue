<template>
  <el-dialog
    :model-value="visible"
    :title="isEdit ? '编辑空间' : '新建空间'"
    width="480px"
    append-to-body
    :close-on-click-modal="false"
    @update:model-value="handleVisibleChange"
    @closed="handleClosed"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
      <el-form-item label="空间名称" prop="name">
        <el-input
          v-model="form.name"
          size="large"
          maxlength="60"
          show-word-limit
          placeholder="例如：产品手册、研发知识库"
          @keyup.enter="submit"
        />
      </el-form-item>
      <el-form-item label="空间简介" prop="description">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="3"
          maxlength="300"
          show-word-limit
          resize="none"
          placeholder="简单说明这个空间用来沉淀什么内容（选填）"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <div class="dialog-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">
          {{ isEdit ? '保存修改' : '创建空间' }}
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useWorkspaceStore } from '../stores/workspace'
import * as api from '../api'

const router = useRouter()
const ws = useWorkspaceStore()

const formRef = ref()
const saving = ref(false)
const form = reactive({ name: '', description: '' })
const rules = {
  name: [
    { required: true, message: '请输入空间名称', trigger: 'blur' },
    { max: 60, message: '空间名称不能超过 60 个字符', trigger: 'blur' },
  ],
  description: [{ max: 300, message: '空间简介不能超过 300 个字符', trigger: 'blur' }],
}

const visible = computed({
  get: () => ws.spaceForm.visible,
  set: (value) => { if (!value) ws.closeSpaceForm() },
})
const isEdit = computed(() => Boolean(ws.spaceForm.space?.id))

watch(visible, (open) => {
  if (!open) return
  form.name = ws.spaceForm.space?.name || ''
  form.description = ws.spaceForm.space?.description || ''
  formRef.value?.clearValidate()
})

function handleVisibleChange(value) {
  if (!value) ws.closeSpaceForm()
}

function handleClosed() {
  formRef.value?.clearValidate()
}

async function submit() {
  if (saving.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = { name: form.name.trim(), description: form.description.trim() }
    const editing = ws.spaceForm.space
    const res = editing?.id ? await api.updateSpace(editing.id, payload) : await api.createSpace(payload)
    ws.upsertSpace(res.data)
    ws.closeSpaceForm()
    ElMessage.success(editing?.id ? '空间信息已更新' : '空间创建成功')
    if (!editing?.id) {
      router.push(`/app/spaces/${res.data.id}`)
    }
  } catch {
    // 统一错误提示由拦截器处理
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>