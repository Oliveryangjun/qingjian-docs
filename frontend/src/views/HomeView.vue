<template>
  <div class="home-view">
    <div v-if="!ws.spacesLoaded" class="home-loading">
      <el-icon class="is-loading" :size="26"><Loading /></el-icon>
      <span>正在加载空间…</span>
    </div>

    <div v-else-if="!ws.spaces.length" class="home-empty">
      <div class="empty-art" aria-hidden="true">
        <div class="sheet sheet-1"></div>
        <div class="sheet sheet-2"></div>
        <div class="sheet sheet-3">
          <span class="sheet-mark">青</span>
          <i class="ln w-70"></i>
          <i class="ln w-50"></i>
          <i class="ln w-60"></i>
        </div>
      </div>
      <p class="eyebrow">开始搭建团队知识库</p>
      <h1>还没有可访问的空间</h1>
      <p class="desc">
        空间是文档、成员和权限的容器。新建一个空间，把文档收进来，再邀请团队成员一起协作。
      </p>
      <el-button type="primary" size="large" :icon="Plus" @click="ws.openSpaceForm()">新建空间</el-button>
      <p class="hint" v-if="auth.isAdmin">你可以在左下角头像菜单进入「用户管理」，为团队成员添加子账号并分配空间权限。</p>
    </div>

    <div v-else class="home-loading">
      <el-icon class="is-loading" :size="26"><Loading /></el-icon>
      <span>正在进入空间…</span>
    </div>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Plus } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'
import { useWorkspaceStore } from '../stores/workspace'

const router = useRouter()
const auth = useAuthStore()
const ws = useWorkspaceStore()

onMounted(async () => {
  if (!ws.spacesLoaded) {
    try {
      await ws.loadSpaces()
    } catch {
      return
    }
  }
  if (ws.spaces.length) {
    router.replace(`/app/spaces/${ws.spaces[0].id}`)
  }
})
</script>

<style scoped>
.home-view {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background:
    radial-gradient(circle at 50% 18%, rgba(197, 103, 67, 0.07), transparent 42%),
    var(--paper);
  padding: 40px;
}

.home-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  color: var(--text-3);
  font-size: 14px;
}

.home-empty {
  max-width: 520px;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.empty-art {
  position: relative;
  width: 190px;
  height: 170px;
  margin-bottom: 20px;
}

.sheet {
  position: absolute;
  width: 118px;
  height: 148px;
  border-radius: 12px;
  left: 50%;
  top: 8px;
  transform-origin: bottom center;
}

.sheet-1 {
  background: var(--paper-3);
  transform: translateX(-50%) rotate(-12deg);
  box-shadow: 0 10px 24px rgba(27, 42, 47, 0.08);
}

.sheet-2 {
  background: #f7e9e1;
  transform: translateX(-50%) rotate(6deg);
  box-shadow: 0 10px 24px rgba(27, 42, 47, 0.08);
}

.sheet-3 {
  background: #fbfaf6;
  border: 1px solid var(--line);
  transform: translateX(-50%) rotate(-2deg);
  box-shadow: 0 16px 32px rgba(27, 42, 47, 0.13);
  padding: 16px 16px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
}

.sheet-mark {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: var(--ink);
  color: #fbfaf6;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-serif);
  font-weight: 800;
  font-size: 18px;
  margin-bottom: 6px;
}

.ln {
  display: block;
  height: 6px;
  border-radius: 3px;
  background: rgba(27, 42, 47, 0.12);
}

.ln.w-70 { width: 70%; }
.ln.w-50 { width: 50%; }
.ln.w-60 { width: 60%; }

.eyebrow {
  margin: 0 0 8px;
  font-size: 12px;
  letter-spacing: 0.2em;
  color: var(--accent);
  font-weight: 600;
}

.home-empty h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 30px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.desc {
  margin: 14px 0 24px;
  color: var(--text-2);
  line-height: 1.85;
  font-size: 14.5px;
}

.hint {
  margin: 18px 0 0;
  font-size: 12.5px;
  color: var(--text-3);
}
</style>