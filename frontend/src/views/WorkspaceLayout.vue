<template>
  <div class="workspace-layout" :class="{ 'sidebar-hidden': !ws.sidebarOpen }">
    <SpaceSidebar />
    <div class="sidebar-backdrop" v-if="ws.sidebarOpen" @click="ws.toggleSidebar()"></div>
    <main class="workspace-main">
      <router-view />
    </main>
    <SearchDialog />
    <SpaceFormDialog />
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SpaceSidebar from '../components/SpaceSidebar.vue'
import SearchDialog from '../components/SearchDialog.vue'
import SpaceFormDialog from '../components/SpaceFormDialog.vue'
import { useWorkspaceStore } from '../stores/workspace'

const route = useRoute()
const router = useRouter()
const ws = useWorkspaceStore()

async function bootstrap() {
  try {
    await ws.loadSpaces()
  } catch {
    return
  }
  redirectHomeIfNeeded()
}

function redirectHomeIfNeeded() {
  if (route.name === 'home' && ws.spaces.length) {
    router.replace(`/app/spaces/${ws.spaces[0].id}`)
  }
}

watch(() => route.params.spaceId, async (spaceId) => {
  const id = Number(spaceId)
  if (!id) return
  if (ws.treeSpaceId !== id) {
    try {
      await ws.loadTree(id)
    } catch {
      // 权限或空间不存在由页面本身处理
    }
  }
}, { immediate: true })

watch(() => route.name, (name) => {
  if (name === 'home') {
    redirectHomeIfNeeded()
  }
})

watch(() => route.fullPath, () => {
  if (window.innerWidth <= 900 && ws.sidebarOpen) {
    ws.sidebarOpen = false
  }
})

function handleGlobalKeydown(event) {
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    ws.openSearch()
  }
}

onMounted(() => {
  if (window.innerWidth <= 900) {
    ws.sidebarOpen = false
  }
  window.addEventListener('keydown', handleGlobalKeydown)
  bootstrap()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleGlobalKeydown)
})
</script>

<style scoped>
.workspace-layout {
  height: 100%;
  display: flex;
  background: var(--paper);
  overflow: hidden;
}

.workspace-main {
  flex: 1;
  min-width: 0;
  height: 100%;
  overflow: hidden;
  position: relative;
}

.workspace-layout.sidebar-hidden :deep(.sidebar) {
  margin-left: calc(var(--sidebar-w) * -1);
}

.sidebar-backdrop {
  display: none;
}

@media (max-width: 900px) {
  .sidebar-backdrop {
    display: block;
    position: fixed;
    inset: 0;
    background: rgba(15, 25, 28, 0.42);
    z-index: 40;
    backdrop-filter: blur(2px);
  }
}
</style>