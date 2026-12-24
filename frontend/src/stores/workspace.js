import { defineStore } from 'pinia'
import { reactive, ref } from 'vue'
import * as api from '../api'

export const useWorkspaceStore = defineStore('workspace', () => {
  const spaces = ref([])
  const spacesLoaded = ref(false)
  const tree = ref([])
  const treeSpaceId = ref(null)
  const treeLoading = ref(false)
  const searchOpen = ref(false)
  const sidebarOpen = ref(window.innerWidth > 900)
  const spaceForm = reactive({ visible: false, space: null })

  async function loadSpaces() {
    const res = await api.listSpaces()
    spaces.value = res.data || []
    spacesLoaded.value = true
    return spaces.value
  }

  async function loadTree(spaceId) {
    const id = Number(spaceId)
    if (!id) {
      tree.value = []
      treeSpaceId.value = null
      return []
    }
    treeLoading.value = true
    try {
      const res = await api.listDocs(id)
      tree.value = res.data || []
      treeSpaceId.value = id
      return tree.value
    } finally {
      treeLoading.value = false
    }
  }

  function setTree(nodes) {
    tree.value = nodes || []
  }

  function findSpace(id) {
    return spaces.value.find((item) => Number(item.id) === Number(id)) || null
  }

  function upsertSpace(space) {
    const index = spaces.value.findIndex((item) => item.id === space.id)
    if (index >= 0) {
      spaces.value.splice(index, 1, space)
    } else {
      spaces.value.unshift(space)
    }
  }

  function removeSpace(id) {
    spaces.value = spaces.value.filter((item) => item.id !== Number(id))
    if (treeSpaceId.value === Number(id)) {
      tree.value = []
      treeSpaceId.value = null
    }
  }

  function updateTreeNodeTitle(docId, title) {
    const targetId = Number(docId)
    const walk = (nodes) => {
      for (const node of nodes) {
        if (Number(node.id) === targetId) {
          node.title = title
          return true
        }
        if (node.children?.length && walk(node.children)) return true
      }
      return false
    }
    walk(tree.value)
  }

  function openSearch() {
    searchOpen.value = true
  }

  function openSpaceForm(space = null) {
    spaceForm.space = space
    spaceForm.visible = true
  }

  function closeSpaceForm() {
    spaceForm.visible = false
    spaceForm.space = null
  }

  function toggleSidebar() {
    sidebarOpen.value = !sidebarOpen.value
  }

  function reset() {
    spaces.value = []
    spacesLoaded.value = false
    tree.value = []
    treeSpaceId.value = null
    treeLoading.value = false
    searchOpen.value = false
    spaceForm.visible = false
    spaceForm.space = null
  }

  return {
    spaces,
    spacesLoaded,
    tree,
    treeSpaceId,
    treeLoading,
    searchOpen,
    sidebarOpen,
    spaceForm,
    loadSpaces,
    loadTree,
    setTree,
    findSpace,
    upsertSpace,
    removeSpace,
    updateTreeNodeTitle,
    openSearch,
    openSpaceForm,
    closeSpaceForm,
    toggleSidebar,
    reset,
  }
})