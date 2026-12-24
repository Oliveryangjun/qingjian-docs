<template>
  <div class="panel-shell outline-panel">
    <header class="panel-top">
      <div class="panel-title">
        <el-icon><List /></el-icon>
        <span>目录</span>
        <em v-if="headings.length">{{ headings.length }}</em>
      </div>
      <button class="panel-close" title="收起目录" @click="emit('close')">
        <el-icon><Close /></el-icon>
      </button>
    </header>
    <div class="outline-scroll">
      <div v-if="!headings.length" class="outline-empty">
        <p>还没有目录</p>
        <span>给正文添加「标题 1 / 标题 2 / 标题 3」后，章节会自动出现在这里。</span>
      </div>
      <nav v-else class="outline-nav" aria-label="文档目录">
        <button
          v-for="item in headings"
          :key="item.index"
          class="outline-item"
          :class="`level-${item.level}`"
          :style="{ paddingLeft: `${12 + (item.level - 1) * 14}px` }"
          :title="item.text"
          @click="emit('select', item.index)"
        >
          <span class="outline-bar"></span>
          <span class="outline-text">{{ item.text }}</span>
        </button>
      </nav>
    </div>
  </div>
</template>

<script setup>
import { Close, List } from '@element-plus/icons-vue'

defineProps({
  headings: { type: Array, default: () => [] },
})
const emit = defineEmits(['select', 'close'])
</script>

<style scoped>
.outline-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: #fbf9f4;
}

.panel-top {
  height: 52px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 10px 0 16px;
  border-bottom: 1px solid var(--line);
}

.panel-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text);
}

.panel-title em {
  font-style: normal;
  font-size: 11px;
  font-weight: 500;
  color: var(--text-3);
  background: #f0eadf;
  border-radius: 999px;
  padding: 1px 7px;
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
  background: #f0eadf;
  color: var(--text);
}

.outline-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 10px 8px 20px;
}

.outline-empty {
  padding: 26px 14px;
  text-align: center;
  color: var(--text-3);
  font-size: 12px;
  line-height: 1.7;
}

.outline-empty p {
  margin: 0 0 4px;
  color: var(--text-2);
  font-weight: 600;
}

.outline-nav {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.outline-item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  border: none;
  background: transparent;
  text-align: left;
  padding: 6px 10px;
  border-radius: 6px;
  color: var(--text-2);
  font-size: 12.5px;
  line-height: 1.5;
  transition: background 0.12s, color 0.12s;
}

.outline-item:hover {
  background: #f1ebe0;
  color: var(--accent-dark);
}

.outline-bar {
  width: 2px;
  height: 12px;
  border-radius: 2px;
  background: transparent;
  flex-shrink: 0;
}

.outline-item:hover .outline-bar {
  background: var(--accent);
}

.outline-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.outline-item.level-1 {
  color: var(--text);
  font-weight: 600;
}

.outline-item.level-2 {
  font-size: 12.5px;
}

.outline-item.level-3,
.outline-item.level-4,
.outline-item.level-5,
.outline-item.level-6 {
  color: var(--text-3);
  font-size: 12px;
}
</style>