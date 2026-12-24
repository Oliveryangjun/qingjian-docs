const BLOCK_TYPES = ['datasheet', 'kanban', 'gantt', 'board', 'mindmap', 'flowchart']
const TYPE_LABEL = {
  datasheet: '多维表格',
  kanban: '看板',
  gantt: '甘特图',
  board: '画板',
  mindmap: '思维导图',
  flowchart: '流程图',
}
const DS_TYPES = [['text', '文本'], ['date', '日期'], ['select', '单选']]
const DS_STATUS = ['未开始', '进行中', '已完成', '阻塞']
const FC_TYPES = [['start', '开始'], ['process', '流程'], ['decision', '判断'], ['end', '结束']]
export const BOARD_COLORS = ['#2f6fed', '#2f9e6f', '#d9822b', '#c56743', '#8b5cf6', '#0e7490', '#1f2937']

function esc(value) {
  return String(value ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function pad2(value) {
  return String(value).padStart(2, '0')
}

function formatDate(date) {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`
}

function todayStr(offset = 0) {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  return formatDate(date)
}

function parseDate(value) {
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value || ''))
  if (!match) return null
  const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]))
  return Number.isNaN(date.getTime()) ? null : date
}

function addDays(value, offset) {
  const date = parseDate(value) || new Date()
  date.setDate(date.getDate() + offset)
  return formatDate(date)
}

function daysBetween(start, end) {
  const a = Date.UTC(start.getFullYear(), start.getMonth(), start.getDate())
  const b = Date.UTC(end.getFullYear(), end.getMonth(), end.getDate())
  return Math.round((b - a) / 86400000)
}

function clampProgress(value) {
  const num = Number(value)
  if (Number.isNaN(num)) return 0
  return Math.max(0, Math.min(100, Math.round(num)))
}

export function defaultBlockData(type) {
  if (type === 'datasheet') {
    return {
      title: '未命名多维表格',
      columns: [
        { name: '任务', type: 'text' },
        { name: '负责人', type: 'text' },
        { name: '状态', type: 'select' },
        { name: '截止日期', type: 'date' },
      ],
      rows: [
        ['需求梳理', '张三', '进行中', todayStr(3)],
        ['原型设计', '李四', '未开始', todayStr(5)],
        ['开发联调', '王五', '未开始', todayStr(9)],
      ],
    }
  }
  if (type === 'kanban') {
    return {
      title: '未命名看板',
      columns: [
        { name: '待处理', cards: [{ text: '梳理本周需求' }, { text: '确认设计稿' }] },
        { name: '进行中', cards: [{ text: '开发文档块能力' }] },
        { name: '已完成', cards: [{ text: '搭建项目骨架' }] },
      ],
    }
  }
  if (type === 'gantt') {
    return {
      title: '未命名甘特图',
      tasks: [
        { name: '需求分析', start: todayStr(0), end: todayStr(2), progress: 100 },
        { name: '方案设计', start: todayStr(2), end: todayStr(5), progress: 65 },
        { name: '开发联调', start: todayStr(5), end: todayStr(10), progress: 20 },
        { name: '验收上线', start: todayStr(10), end: todayStr(12), progress: 0 },
      ],
    }
  }
  if (type === 'board') {
    return { title: '未命名画板', color: '#2f6fed', size: 4, strokes: [] }
  }
  if (type === 'mindmap') {
    return {
      title: '未命名思维导图',
      root: {
        text: '中心主题',
        children: [
          {
            text: '分支一',
            children: [
              { text: '要点 A', children: [] },
              { text: '要点 B', children: [] },
            ],
          },
          { text: '分支二', children: [] },
          { text: '分支三', children: [] },
        ],
      },
    }
  }
  if (type === 'flowchart') {
    return {
      title: '未命名流程图',
      nodes: [
        { type: 'start', text: '开始' },
        { type: 'process', text: '收集需求' },
        { type: 'decision', text: '评审通过？' },
        { type: 'process', text: '进入开发' },
        { type: 'end', text: '结束' },
      ],
    }
  }
  return {}
}

function normalizeMindNode(node, fallbackText) {
  const source = node && typeof node === 'object' ? node : {}
  return {
    text: String(source.text ?? fallbackText ?? ''),
    children: Array.isArray(source.children)
      ? source.children.map((child) => normalizeMindNode(child, ''))
      : [],
  }
}

function normalizeBlockData(type, raw) {
  const base = defaultBlockData(type)
  const source = raw && typeof raw === 'object' ? raw : {}
  if (type === 'datasheet') {
    let columns = Array.isArray(source.columns)
      ? source.columns.map((col, index) => ({
        name: String(col?.name ?? `字段 ${index + 1}`),
        type: DS_TYPES.some(([value]) => value === col?.type) ? col.type : 'text',
      }))
      : []
    if (!columns.length) columns = base.columns
    const rows = Array.isArray(source.rows)
      ? source.rows.map((row) => columns.map((_, index) => String(Array.isArray(row) ? row[index] ?? '' : '')))
      : []
    return { title: String(source.title ?? base.title), columns, rows }
  }
  if (type === 'kanban') {
    let columns = Array.isArray(source.columns)
      ? source.columns.map((col, index) => ({
        name: String(col?.name ?? `分组 ${index + 1}`),
        cards: Array.isArray(col?.cards)
          ? col.cards.map((card) => ({ text: String(card?.text ?? '') }))
          : [],
      }))
      : []
    if (!columns.length) columns = base.columns
    return { title: String(source.title ?? base.title), columns }
  }
  if (type === 'gantt') {
    const tasks = Array.isArray(source.tasks)
      ? source.tasks.map((task, index) => {
        const start = parseDate(task?.start) ? task.start : todayStr(index)
        const endDate = parseDate(task?.end) ? task.end : addDays(start, 2)
        return {
          name: String(task?.name ?? `任务 ${index + 1}`),
          start,
          end: daysBetween(parseDate(start), parseDate(endDate)) < 0 ? start : endDate,
          progress: clampProgress(task?.progress),
        }
      })
      : base.tasks
    return { title: String(source.title ?? base.title), tasks }
  }
  if (type === 'board') {
    const strokes = Array.isArray(source.strokes)
      ? source.strokes.map((stroke) => ({
        color: String(stroke?.color ?? '#2f6fed'),
        size: Number(stroke?.size) || 4,
        points: Array.isArray(stroke?.points)
          ? stroke.points
            .filter((point) => Array.isArray(point) && point.length >= 2)
            .map((point) => [Number(point[0]) || 0, Number(point[1]) || 0])
          : [],
      })).filter((stroke) => stroke.points.length > 0)
      : []
    const color = String(source.color ?? base.color)
    return {
      title: String(source.title ?? base.title),
      color: /^#[0-9a-fA-F]{3,8}$/.test(color) ? color : base.color,
      size: Number(source.size) || base.size,
      strokes,
    }
  }
  if (type === 'mindmap') {
    return { title: String(source.title ?? base.title), root: normalizeMindNode(source.root, base.root.text) }
  }
  if (type === 'flowchart') {
    let nodes = Array.isArray(source.nodes)
      ? source.nodes.map((node, index) => ({
        type: FC_TYPES.some(([value]) => value === node?.type) ? node.type : 'process',
        text: String(node?.text ?? `步骤 ${index + 1}`),
      }))
      : []
    if (!nodes.length) nodes = [{ type: 'process', text: '新步骤' }]
    return { title: String(source.title ?? base.title), nodes }
  }
  return base
}

function renderHead(type, data) {
  const label = TYPE_LABEL[type] || '块'
  return `<div class="db-head">
    <span class="db-badge">${label}</span>
    <input class="db-title" data-block-field="block-title" value="${esc(data.title)}" aria-label="${label}标题" spellcheck="false">
    <button type="button" class="db-icon-btn" data-block-action="remove-block" title="删除此块" aria-label="删除${label}">×</button>
  </div>`
}

function renderDsCell(column, value, rowIndex, colIndex) {
  const field = `data-block-field="ds-cell" data-row="${rowIndex}" data-col="${colIndex}"`
  if (column.type === 'date') {
    return `<input class="db-input" type="date" ${field} value="${esc(value)}" aria-label="日期">`
  }
  if (column.type === 'select') {
    const val = value || DS_STATUS[0]
    const options = Array.from(new Set([...DS_STATUS, val]))
    return `<select class="db-input" ${field} aria-label="单选">${options.map((option) => `<option value="${esc(option)}" ${option === val ? 'selected' : ''}>${esc(option)}</option>`).join('')}</select>`
  }
  return `<input class="db-input" type="text" ${field} value="${esc(value)}" placeholder="输入内容" aria-label="单元格">`
}

function renderDatasheet(data) {
  const columns = data.columns
  const rows = data.rows
  const gridStyle = `grid-template-columns:44px repeat(${columns.length}, minmax(140px, 1fr)) 68px`
  const minWidth = 44 + columns.length * 140 + 68
  const headCells = columns.map((column, colIndex) => `<div class="ds-col-head">
      <input class="ds-col-name" data-block-field="ds-col-name" data-col="${colIndex}" value="${esc(column.name)}" placeholder="字段名" aria-label="字段名">
      <select class="ds-col-type" data-block-field="ds-col-type" data-col="${colIndex}" data-block-rerender="true" aria-label="字段类型">
        ${DS_TYPES.map(([value, label]) => `<option value="${value}" ${column.type === value ? 'selected' : ''}>${label}</option>`).join('')}
      </select>
      <button type="button" class="db-mini-btn" data-block-action="ds-del-col" data-col="${colIndex}" title="删除字段" ${columns.length <= 1 ? 'disabled' : ''}>×</button>
    </div>`).join('')
  const bodyRows = rows.map((row, rowIndex) => `<div class="ds-row" style="${gridStyle}">
      <div class="ds-idx"><span>${rowIndex + 1}</span><button type="button" class="db-mini-btn" data-block-action="ds-del-row" data-row="${rowIndex}" title="删除记录">×</button></div>
      ${columns.map((column, colIndex) => `<div class="ds-cell">${renderDsCell(column, row[colIndex], rowIndex, colIndex)}</div>`).join('')}
      <div></div>
    </div>`).join('')
  return `${renderHead('datasheet', data)}
    <div class="db-body ds-body">
      <div class="ds-scroll">
        <div class="ds-table" style="min-width:${minWidth}px">
          <div class="ds-row ds-head-row" style="${gridStyle}">
            <div class="ds-idx">#</div>
            ${headCells}
            <div class="ds-add-col-cell"><button type="button" class="db-mini-btn db-add-field" data-block-action="ds-add-col" title="添加字段">+ 字段</button></div>
          </div>
          ${bodyRows || '<div class="db-empty">还没有记录，点击下方按钮添加。</div>'}
        </div>
      </div>
      <div class="ds-foot">
        <button type="button" class="db-btn" data-block-action="ds-add-row">+ 添加记录</button>
        <span>${rows.length} 条记录 · ${columns.length} 个字段</span>
      </div>
    </div>`
}

function renderKanban(data) {
  const columnsHtml = data.columns.map((column, colIndex) => {
    const cardsHtml = column.cards.map((card, cardIndex) => `<div class="kb-card">
        <textarea class="kb-card-text" data-block-field="kb-card" data-col="${colIndex}" data-card="${cardIndex}" rows="2" placeholder="输入卡片内容">${esc(card.text)}</textarea>
        <div class="kb-card-actions">
          <button type="button" class="db-mini-btn" data-block-action="kb-move-card" data-col="${colIndex}" data-card="${cardIndex}" data-dir="-1" title="移到左侧" ${colIndex === 0 ? 'disabled' : ''}>←</button>
          <button type="button" class="db-mini-btn" data-block-action="kb-move-card" data-col="${colIndex}" data-card="${cardIndex}" data-dir="1" title="移到右侧" ${colIndex === data.columns.length - 1 ? 'disabled' : ''}>→</button>
          <button type="button" class="db-mini-btn kb-del-card" data-block-action="kb-del-card" data-col="${colIndex}" data-card="${cardIndex}" title="删除卡片">×</button>
        </div>
      </div>`).join('')
    return `<div class="kb-col" data-kb-col="${colIndex}">
      <div class="kb-col-head">
        <input class="kb-col-name" data-block-field="kb-col-name" data-col="${colIndex}" value="${esc(column.name)}" placeholder="分组名称" aria-label="分组名称">
        <span class="kb-count">${column.cards.length}</span>
        <button type="button" class="db-mini-btn" data-block-action="kb-del-col" data-col="${colIndex}" title="删除分组" ${data.columns.length <= 1 ? 'disabled' : ''}>×</button>
      </div>
      <div class="kb-cards">
        ${cardsHtml || '<div class="kb-empty">暂无卡片</div>'}
      </div>
      <button type="button" class="db-btn kb-add-card" data-block-action="kb-add-card" data-col="${colIndex}">+ 添加卡片</button>
    </div>`
  }).join('')
  return `${renderHead('kanban', data)}
    <div class="db-body kb-body">
      <div class="kb-cols">
        ${columnsHtml}
        <button type="button" class="kb-add-col" data-block-action="kb-add-col">+ 添加分组</button>
      </div>
    </div>`
}

function renderGantt(data) {
  const tasks = data.tasks
  if (!tasks.length) {
    return `${renderHead('gantt', data)}
      <div class="db-body gt-body">
        <div class="gt-toolbar"><button type="button" class="db-btn" data-block-action="gt-add-task">+ 添加任务</button><span class="gt-hint">暂无任务</span></div>
        <div class="db-empty gt-empty">还没有任务，点击上方按钮添加。</div>
      </div>`
  }
  let minDate = null
  let maxDate = null
  tasks.forEach((task) => {
    const start = parseDate(task.start) || new Date()
    let end = parseDate(task.end) || start
    if (end < start) end = start
    if (!minDate || start < minDate) minDate = start
    if (!maxDate || end > maxDate) maxDate = end
  })
  const totalDays = Math.min(366, Math.max(1, daysBetween(minDate, maxDate) + 1))
  const dayWidth = totalDays > 120 ? 14 : totalDays > 60 ? 20 : totalDays > 30 ? 26 : 34
  const days = []
  for (let index = 0; index < totalDays; index += 1) {
    const date = new Date(minDate)
    date.setDate(date.getDate() + index)
    days.push(date)
  }
  const daysHtml = days.map((date) => {
    const weekend = date.getDay() === 0 || date.getDay() === 6
    const shortLabel = dayWidth < 24 ? String(date.getDate()) : `${date.getMonth() + 1}/${date.getDate()}`
    return `<div class="gt-day ${weekend ? 'weekend' : ''}" style="width:${dayWidth}px" title="${formatDate(date)}">${shortLabel}</div>`
  }).join('')
  const taskRows = tasks.map((task, index) => `<div class="gt-task-row">
      <input class="db-input gt-name" data-block-field="gt-name" data-index="${index}" data-block-rerender="true" value="${esc(task.name)}" placeholder="任务名称" aria-label="任务名称">
      <input class="db-input" type="date" data-block-field="gt-start" data-index="${index}" data-block-rerender="true" value="${esc(task.start)}" aria-label="开始日期">
      <input class="db-input" type="date" data-block-field="gt-end" data-index="${index}" data-block-rerender="true" value="${esc(task.end)}" aria-label="结束日期">
      <input class="db-input gt-progress" type="number" min="0" max="100" data-block-field="gt-progress" data-index="${index}" data-block-rerender="true" value="${clampProgress(task.progress)}" aria-label="进度">
      <button type="button" class="db-mini-btn" data-block-action="gt-del-task" data-index="${index}" title="删除任务">×</button>
    </div>`).join('')
  const barRows = tasks.map((task, index) => {
    const start = parseDate(task.start) || minDate
    const rawEnd = parseDate(task.end) || start
    const end = rawEnd < start ? start : rawEnd
    const offset = Math.max(0, daysBetween(minDate, start))
    const span = Math.max(1, Math.min(totalDays - offset, daysBetween(start, end) + 1))
    const left = offset * dayWidth + 2
    const width = Math.max(dayWidth - 4, span * dayWidth - 4)
    const progress = clampProgress(task.progress)
    const color = BOARD_COLORS[index % BOARD_COLORS.length]
    return `<div class="gt-bar-row" style="height:46px">
        <div class="gt-bar" style="left:${left}px;width:${width}px;background:${color}" title="${esc(task.name)}：${esc(task.start)} ~ ${esc(task.end)}，进度 ${progress}%">
          <span class="gt-bar-fill" style="width:${progress}%"></span>
          <span class="gt-bar-label">${esc(task.name)}</span>
        </div>
      </div>`
  }).join('')
  return `${renderHead('gantt', data)}
    <div class="db-body gt-body">
      <div class="gt-toolbar">
        <button type="button" class="db-btn" data-block-action="gt-add-task">+ 添加任务</button>
        <span class="gt-hint">${tasks.length} 个任务 · ${formatDate(minDate)} 至 ${formatDate(maxDate)}</span>
      </div>
      <div class="gt-layout">
        <div class="gt-left">
          <div class="gt-left-head"><span>任务</span><span>开始</span><span>结束</span><span>进度</span><span></span></div>
          ${taskRows}
        </div>
        <div class="gt-right">
          <div class="gt-timeline" style="width:${totalDays * dayWidth}px;--day-w:${dayWidth}px">
            <div class="gt-days">${daysHtml}</div>
            ${barRows}
          </div>
        </div>
      </div>
    </div>`
}

function renderBoard(data) {
  const sizes = [[2, '细'], [4, '中'], [7, '粗']]
  const colors = Array.from(new Set([...BOARD_COLORS, data.color]))
  return `${renderHead('board', data)}
    <div class="db-body bd-body">
      <div class="bd-toolbar">
        <div class="bd-group bd-colors" aria-label="画笔颜色">
          ${colors.map((color) => `<button type="button" class="bd-swatch ${color === data.color ? 'active' : ''}" data-block-action="bd-color" data-color="${esc(color)}" style="background:${esc(color)}" title="画笔颜色 ${esc(color)}" aria-label="画笔颜色"></button>`).join('')}
        </div>
        <div class="bd-group bd-sizes" aria-label="画笔粗细">
          ${sizes.map(([size, label]) => `<button type="button" class="bd-size ${Number(data.size) === size ? 'active' : ''}" data-block-action="bd-size" data-size="${size}">${label}</button>`).join('')}
        </div>
        <span class="bd-spacer"></span>
        <button type="button" class="db-btn" data-block-action="bd-undo">撤销</button>
        <button type="button" class="db-btn" data-block-action="bd-clear">清空</button>
      </div>
      <div class="bd-canvas-wrap">
        <canvas class="bd-canvas" width="960" height="460" aria-label="画板"></canvas>
        <div class="bd-empty" ${data.strokes.length ? 'hidden' : ''}>按住鼠标拖动即可绘制</div>
      </div>
    </div>`
}

function renderMindNode(node, path, isRoot) {
  const children = Array.isArray(node.children) ? node.children : []
  return `<div class="mm-node-wrap ${isRoot ? 'mm-root-wrap' : ''}">
    <div class="mm-node-row">
      <input class="mm-input ${isRoot ? 'mm-root-input' : ''}" data-block-field="mm-node" data-path="${path}" value="${esc(node.text)}" placeholder="节点内容" aria-label="节点内容">
      <span class="mm-node-actions">
        <button type="button" class="db-mini-btn" data-block-action="mm-add-child" data-path="${path}" title="添加子节点">+</button>
        ${isRoot ? '' : `<button type="button" class="db-mini-btn" data-block-action="mm-del-node" data-path="${path}" title="删除节点">×</button>`}
      </span>
    </div>
    ${children.length ? `<div class="mm-children">${children.map((child, index) => renderMindNode(child, `${path}-${index}`, false)).join('')}</div>` : ''}
  </div>`
}

function renderMindmap(data) {
  return `${renderHead('mindmap', data)}
    <div class="db-body mm-body">
      <div class="mm-tree">${renderMindNode(data.root, '0', true)}</div>
    </div>`
}

function renderFlowchart(data) {
  const items = data.nodes.map((node, index) => `<div class="fc-item">
      <div class="fc-node fc-${node.type}">
        <div class="fc-node-top">
          <select class="fc-type" data-block-field="fc-type" data-index="${index}" data-block-rerender="true" aria-label="节点类型">
            ${FC_TYPES.map(([value, label]) => `<option value="${value}" ${node.type === value ? 'selected' : ''}>${label}</option>`).join('')}
          </select>
          <span class="fc-node-actions">
            <button type="button" class="db-mini-btn" data-block-action="fc-move" data-index="${index}" data-dir="-1" title="前移" ${index === 0 ? 'disabled' : ''}>↑</button>
            <button type="button" class="db-mini-btn" data-block-action="fc-move" data-index="${index}" data-dir="1" title="后移" ${index === data.nodes.length - 1 ? 'disabled' : ''}>↓</button>
            <button type="button" class="db-mini-btn" data-block-action="fc-del" data-index="${index}" title="删除节点" ${data.nodes.length <= 1 ? 'disabled' : ''}>×</button>
          </span>
        </div>
        <input class="fc-text" data-block-field="fc-text" data-index="${index}" value="${esc(node.text)}" placeholder="步骤内容" aria-label="步骤内容">
      </div>
      ${index < data.nodes.length - 1 ? '<span class="fc-arrow" aria-hidden="true">→</span>' : ''}
    </div>`).join('')
  return `${renderHead('flowchart', data)}
    <div class="db-body fc-body">
      <div class="fc-flow">
        ${items}
        <button type="button" class="fc-add" data-block-action="fc-add">+ 添加节点</button>
      </div>
      <div class="fc-foot"><span>${data.nodes.length} 个节点 · 使用 ↑ ↓ 调整顺序</span></div>
    </div>`
}

function renderInner(type, data) {
  if (type === 'datasheet') return renderDatasheet(data)
  if (type === 'kanban') return renderKanban(data)
  if (type === 'gantt') return renderGantt(data)
  if (type === 'board') return renderBoard(data)
  if (type === 'mindmap') return renderMindmap(data)
  if (type === 'flowchart') return renderFlowchart(data)
  return ''
}

export function parseBlockData(block) {
  const type = block?.dataset?.docBlock
  if (!BLOCK_TYPES.includes(type)) return {}
  let raw = null
  try {
    raw = JSON.parse(block.dataset.json || '{}')
  } catch {
    raw = null
  }
  return normalizeBlockData(type, raw)
}

export function renderBlockContent(block, data) {
  const type = block.dataset.docBlock
  block.dataset.json = JSON.stringify(data)
  block.innerHTML = renderInner(type, data)
}

function findMindNode(root, path) {
  const parts = String(path || '0').split('-').map(Number)
  let node = root
  for (let index = 1; index < parts.length; index += 1) {
    if (!node || !Array.isArray(node.children)) return null
    node = node.children[parts[index]]
  }
  return node || null
}

export function syncBlockData(block) {
  const type = block?.dataset?.docBlock
  if (!BLOCK_TYPES.includes(type)) return {}
  const data = parseBlockData(block)
  const titleInput = block.querySelector('.db-title')
  if (titleInput) data.title = titleInput.value

  if (type === 'datasheet') {
    const heads = Array.from(block.querySelectorAll('.ds-col-head'))
    if (heads.length) {
      data.columns = heads.map((head) => ({
        name: head.querySelector('.ds-col-name')?.value ?? '',
        type: head.querySelector('.ds-col-type')?.value || 'text',
      }))
    }
    const rows = Array.from(block.querySelectorAll('.ds-row:not(.ds-head-row)'))
    data.rows = rows.map((row) => Array.from(row.querySelectorAll('[data-block-field="ds-cell"]')).map((el) => el.value))
  } else if (type === 'kanban') {
    data.columns = Array.from(block.querySelectorAll('.kb-col')).map((col) => ({
      name: col.querySelector('.kb-col-name')?.value ?? '',
      cards: Array.from(col.querySelectorAll('.kb-card-text')).map((el) => ({ text: el.value })),
    }))
  } else if (type === 'gantt') {
    const rows = Array.from(block.querySelectorAll('.gt-task-row'))
    if (rows.length) {
      data.tasks = rows.map((row) => {
        const start = row.querySelector('[data-block-field="gt-start"]')?.value || todayStr(0)
        let end = row.querySelector('[data-block-field="gt-end"]')?.value || start
        if (parseDate(start) && parseDate(end) && parseDate(end) < parseDate(start)) end = start
        return {
          name: row.querySelector('.gt-name')?.value ?? '',
          start,
          end,
          progress: clampProgress(row.querySelector('.gt-progress')?.value),
        }
      })
    } else {
      data.tasks = []
    }
  } else if (type === 'board') {
    // 画板笔迹由绘制事件直接写入 data-json，这里只同步标题
  } else if (type === 'mindmap') {
    Array.from(block.querySelectorAll('.mm-input')).forEach((input) => {
      const node = findMindNode(data.root, input.dataset.path)
      if (node) node.text = input.value
    })
  } else if (type === 'flowchart') {
    data.nodes = Array.from(block.querySelectorAll('.fc-node')).map((nodeEl, index) => ({
      type: nodeEl.querySelector('.fc-type')?.value || 'process',
      text: nodeEl.querySelector('.fc-text')?.value ?? `步骤 ${index + 1}`,
    }))
  }
  block.dataset.json = JSON.stringify(data)
  return data
}

export function rerenderBlock(block) {
  const type = block.dataset.docBlock
  const data = syncBlockData(block)
  renderBlockContent(block, data)
  if (type === 'board') setupBoard(block, () => {})
  return data
}

function pointFromEvent(canvas, event) {
  const rect = canvas.getBoundingClientRect()
  const scaleX = rect.width ? canvas.width / rect.width : 1
  const scaleY = rect.height ? canvas.height / rect.height : 1
  return {
    x: Math.max(0, Math.min(canvas.width, (event.clientX - rect.left) * scaleX)),
    y: Math.max(0, Math.min(canvas.height, (event.clientY - rect.top) * scaleY)),
  }
}

function drawBoardCanvas(canvas, strokes) {
  if (!canvas) return
  const ctx = canvas.getContext('2d')
  if (!ctx) return
  ctx.clearRect(0, 0, canvas.width, canvas.height)
  ctx.fillStyle = '#fffdf8'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  strokes.forEach((stroke) => {
    const points = stroke.points || []
    if (!points.length) return
    ctx.strokeStyle = stroke.color || '#2f6fed'
    ctx.fillStyle = stroke.color || '#2f6fed'
    ctx.lineWidth = Number(stroke.size) || 4
    ctx.lineCap = 'round'
    ctx.lineJoin = 'round'
    if (points.length === 1) {
      ctx.beginPath()
      ctx.arc(points[0][0], points[0][1], Math.max(1, ctx.lineWidth / 2), 0, Math.PI * 2)
      ctx.fill()
      return
    }
    ctx.beginPath()
    ctx.moveTo(points[0][0], points[0][1])
    for (let index = 1; index < points.length; index += 1) {
      ctx.lineTo(points[index][0], points[index][1])
    }
    ctx.stroke()
  })
}

function updateBoardEmpty(block, data) {
  const empty = block.querySelector('.bd-empty')
  if (empty) empty.hidden = data.strokes.length > 0
}

function setupBoard(block, onChange) {
  const canvas = block.querySelector('.bd-canvas')
  if (!canvas || canvas.dataset.boardBound === '1') return
  canvas.dataset.boardBound = '1'
  let activeData = null
  let activeStroke = null
  drawBoardCanvas(canvas, parseBlockData(block).strokes)
  updateBoardEmpty(block, parseBlockData(block))

  canvas.addEventListener('pointerdown', (event) => {
    if (event.button !== undefined && event.button !== 0) return
    event.preventDefault()
    activeData = parseBlockData(block)
    const point = pointFromEvent(canvas, event)
    activeStroke = {
      color: activeData.color || '#2f6fed',
      size: Number(activeData.size) || 4,
      points: [[point.x, point.y]],
    }
    activeData.strokes.push(activeStroke)
    block.dataset.json = JSON.stringify(activeData)
    drawBoardCanvas(canvas, activeData.strokes)
    updateBoardEmpty(block, activeData)
    try {
      canvas.setPointerCapture(event.pointerId)
    } catch {
      // 忽略不支持 pointer capture 的环境
    }
  })
  canvas.addEventListener('pointermove', (event) => {
    if (!activeStroke || !activeData) return
    event.preventDefault()
    const point = pointFromEvent(canvas, event)
    const last = activeStroke.points[activeStroke.points.length - 1]
    if (last && Math.hypot(point.x - last[0], point.y - last[1]) < 1.2) return
    activeStroke.points.push([point.x, point.y])
    block.dataset.json = JSON.stringify(activeData)
    drawBoardCanvas(canvas, activeData.strokes)
  })
  const finish = () => {
    if (!activeStroke) return
    activeStroke = null
    activeData = null
    const data = parseBlockData(block)
    drawBoardCanvas(canvas, data.strokes)
    updateBoardEmpty(block, data)
    onChange?.()
  }
  canvas.addEventListener('pointerup', finish)
  canvas.addEventListener('pointercancel', finish)
  canvas.addEventListener('pointerleave', (event) => {
    if (activeStroke && event.buttons === 0) finish()
  })
}

export function hydrateDocBlock(block, onChange) {
  const type = block?.dataset?.docBlock
  if (!BLOCK_TYPES.includes(type)) return
  block.setAttribute('contenteditable', 'false')
  const data = parseBlockData(block)
  renderBlockContent(block, data)
  if (type === 'board') setupBoard(block, onChange)
}

export function hydrateDocBlocks(editor, onChange) {
  if (!editor) return
  editor.querySelectorAll('[data-doc-block]').forEach((block) => hydrateDocBlock(block, onChange))
}

export function createDocBlockHtml(type) {
  if (!BLOCK_TYPES.includes(type)) return ''
  const data = defaultBlockData(type)
  return `<div class="doc-block doc-${type}" data-doc-block="${type}" data-json="${esc(JSON.stringify(data))}" contenteditable="false">${renderInner(type, data)}</div>`
}

export function performBlockAction(block, action, dataset = {}) {
  const type = block?.dataset?.docBlock
  if (!BLOCK_TYPES.includes(type)) return { changed: false }
  if (action === 'remove-block') return { removeBlock: true }

  if (type === 'board') {
    const data = parseBlockData(block)
    const titleInput = block.querySelector('.db-title')
    if (titleInput) data.title = titleInput.value
    const canvas = block.querySelector('.bd-canvas')
    if (action === 'bd-color') {
      data.color = dataset.color || data.color
      block.dataset.json = JSON.stringify(data)
      block.querySelectorAll('.bd-swatch').forEach((el) => el.classList.toggle('active', el.dataset.color === data.color))
      return { changed: true }
    }
    if (action === 'bd-size') {
      data.size = Number(dataset.size) || data.size
      block.dataset.json = JSON.stringify(data)
      block.querySelectorAll('.bd-size').forEach((el) => el.classList.toggle('active', Number(el.dataset.size) === Number(data.size)))
      return { changed: true }
    }
    if (action === 'bd-undo') {
      data.strokes.pop()
      block.dataset.json = JSON.stringify(data)
      drawBoardCanvas(canvas, data.strokes)
      updateBoardEmpty(block, data)
      return { changed: true }
    }
    if (action === 'bd-clear') {
      if (!data.strokes.length) return { changed: false }
      data.strokes = []
      block.dataset.json = JSON.stringify(data)
      drawBoardCanvas(canvas, data.strokes)
      updateBoardEmpty(block, data)
      return { changed: true }
    }
    return { changed: false }
  }

  const data = syncBlockData(block)
  let focusSelector = ''
  let message = ''

  if (type === 'datasheet') {
    const rowIndex = Number(dataset.row)
    const colIndex = Number(dataset.col)
    if (action === 'ds-add-row') {
      data.rows.push(data.columns.map((column) => (column.type === 'select' ? DS_STATUS[0] : '')))
      renderBlockContent(block, data)
      const newRow = data.rows.length - 1
      focusSelector = `[data-block-field="ds-cell"][data-row="${newRow}"][data-col="0"]`
      return { changed: true, focusSelector }
    }
    if (action === 'ds-del-row' && rowIndex >= 0 && rowIndex < data.rows.length) {
      data.rows.splice(rowIndex, 1)
      renderBlockContent(block, data)
      return { changed: true }
    }
    if (action === 'ds-add-col') {
      const newIndex = data.columns.length
      data.columns.push({ name: `字段 ${newIndex + 1}`, type: 'text' })
      data.rows.forEach((row) => row.push(''))
      renderBlockContent(block, data)
      return { changed: true, focusSelector: `.ds-col-name[data-col="${newIndex}"]` }
    }
    if (action === 'ds-del-col' && colIndex >= 0 && colIndex < data.columns.length) {
      if (data.columns.length <= 1) return { changed: false, message: '至少保留一个字段' }
      data.columns.splice(colIndex, 1)
      data.rows.forEach((row) => row.splice(colIndex, 1))
      renderBlockContent(block, data)
      return { changed: true }
    }
  }

  if (type === 'kanban') {
    const colIndex = Number(dataset.col)
    const cardIndex = Number(dataset.card)
    if (action === 'kb-add-card' && data.columns[colIndex]) {
      data.columns[colIndex].cards.push({ text: '' })
      renderBlockContent(block, data)
      const newCard = data.columns[colIndex].cards.length - 1
      return { changed: true, focusSelector: `.kb-card-text[data-col="${colIndex}"][data-card="${newCard}"]` }
    }
    if (action === 'kb-del-card' && data.columns[colIndex]?.cards[cardIndex]) {
      data.columns[colIndex].cards.splice(cardIndex, 1)
      renderBlockContent(block, data)
      return { changed: true }
    }
    if (action === 'kb-add-col') {
      const newIndex = data.columns.length
      data.columns.push({ name: `新分组 ${newIndex + 1}`, cards: [] })
      renderBlockContent(block, data)
      return { changed: true, focusSelector: `.kb-col-name[data-col="${newIndex}"]` }
    }
    if (action === 'kb-del-col' && data.columns[colIndex]) {
      if (data.columns.length <= 1) return { changed: false, message: '至少保留一个分组' }
      data.columns.splice(colIndex, 1)
      renderBlockContent(block, data)
      return { changed: true }
    }
    if (action === 'kb-move-card' && data.columns[colIndex]?.cards[cardIndex]) {
      const targetCol = colIndex + Number(dataset.dir)
      if (targetCol < 0 || targetCol >= data.columns.length) return { changed: false }
      const [card] = data.columns[colIndex].cards.splice(cardIndex, 1)
      data.columns[targetCol].cards.push(card)
      renderBlockContent(block, data)
      return { changed: true }
    }
  }

  if (type === 'gantt') {
    const taskIndex = Number(dataset.index)
    if (action === 'gt-add-task') {
      const last = data.tasks[data.tasks.length - 1]
      const start = last ? addDays(last.end, 1) : todayStr(0)
      data.tasks.push({ name: `新任务 ${data.tasks.length + 1}`, start, end: addDays(start, 2), progress: 0 })
      renderBlockContent(block, data)
      return { changed: true, focusSelector: `.gt-name[data-index="${data.tasks.length - 1}"]` }
    }
    if (action === 'gt-del-task' && taskIndex >= 0 && taskIndex < data.tasks.length) {
      data.tasks.splice(taskIndex, 1)
      renderBlockContent(block, data)
      return { changed: true }
    }
  }

  if (type === 'mindmap') {
    const path = String(dataset.path || '0')
    if (action === 'mm-add-child') {
      const node = findMindNode(data.root, path)
      if (!node) return { changed: false }
      node.children.push({ text: '新节点', children: [] })
      const newPath = `${path}-${node.children.length - 1}`
      renderBlockContent(block, data)
      return { changed: true, focusSelector: `.mm-input[data-path="${newPath}"]` }
    }
    if (action === 'mm-del-node' && path !== '0') {
      const parts = path.split('-').map(Number)
      const parentPath = parts.slice(0, -1).join('-')
      const parent = findMindNode(data.root, parentPath)
      if (!parent) return { changed: false }
      parent.children.splice(parts[parts.length - 1], 1)
      renderBlockContent(block, data)
      return { changed: true, focusSelector: `.mm-input[data-path="${parentPath}"]` }
    }
  }

  if (type === 'flowchart') {
    const index = Number(dataset.index)
    if (action === 'fc-add') {
      data.nodes.push({ type: 'process', text: '新步骤' })
      renderBlockContent(block, data)
      return { changed: true, focusSelector: `.fc-text[data-index="${data.nodes.length - 1}"]` }
    }
    if (action === 'fc-del' && index >= 0 && index < data.nodes.length) {
      if (data.nodes.length <= 1) return { changed: false, message: '至少保留一个节点' }
      data.nodes.splice(index, 1)
      renderBlockContent(block, data)
      return { changed: true }
    }
    if (action === 'fc-move' && index >= 0 && index < data.nodes.length) {
      const target = index + Number(dataset.dir)
      if (target < 0 || target >= data.nodes.length) return { changed: false }
      const [node] = data.nodes.splice(index, 1)
      data.nodes.splice(target, 0, node)
      renderBlockContent(block, data)
      return { changed: true }
    }
  }

  return { changed: false, message }
}