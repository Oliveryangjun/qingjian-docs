const SKIP_TAGS = new Set(['SCRIPT', 'STYLE', 'TEXTAREA', 'NOSCRIPT'])

function isInsideHighlight(node) {
  const el = node.nodeType === 1 ? node : node.parentElement
  return Boolean(el && el.closest && el.closest('mark.comment-highlight'))
}

function collectSegments(root) {
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
    acceptNode(node) {
      if (!node.nodeValue) return NodeFilter.FILTER_REJECT
      const parent = node.parentElement
      if (!parent || SKIP_TAGS.has(parent.tagName) || isInsideHighlight(node)) {
        return NodeFilter.FILTER_REJECT
      }
      return NodeFilter.FILTER_ACCEPT
    },
  })
  const segments = []
  let offset = 0
  let node
  while ((node = walker.nextNode())) {
    const text = node.nodeValue
    segments.push({ node, start: offset, end: offset + text.length, text })
    offset += text.length
  }
  return { segments, fullText: segments.map((item) => item.text).join('') }
}

function wrapSegment(node, localStart, localEnd, commentId) {
  let target = node
  const text = target.nodeValue || ''
  if (localEnd < text.length) target.splitText(localEnd)
  if (localStart > 0) target = target.splitText(localStart)
  const parent = target.parentNode
  if (!parent) return
  const mark = document.createElement('mark')
  mark.className = 'comment-highlight'
  mark.dataset.commentId = String(commentId)
  mark.title = '点击查看评论'
  parent.insertBefore(mark, target)
  mark.appendChild(target)
}

function applyRanges(ranges, commentId) {
  // 从后往前切分文本节点，避免前面节点位置变化影响后面的偏移
  for (let i = ranges.length - 1; i >= 0; i -= 1) {
    const { node, start, end } = ranges[i]
    if (end > start) wrapSegment(node, start, end, commentId)
  }
}

function buildCompactMapping(segments) {
  let text = ''
  const positions = []
  segments.forEach((segment) => {
    for (let i = 0; i < segment.text.length; i += 1) {
      const ch = segment.text[i]
      if (/\s/.test(ch)) continue
      text += ch
      positions.push({ node: segment.node, offset: i })
    }
  })
  return { text, positions }
}

function highlightOne(root, quote, commentId) {
  const { segments, fullText } = collectSegments(root)
  if (!fullText) return false
  const exactIndex = fullText.indexOf(quote)
  if (exactIndex >= 0) {
    const matchEnd = exactIndex + quote.length
    const ranges = []
    segments.forEach((segment) => {
      const start = Math.max(exactIndex, segment.start)
      const end = Math.min(matchEnd, segment.end)
      if (start < end) ranges.push({ node: segment.node, start: start - segment.start, end: end - segment.start })
    })
    applyRanges(ranges, commentId)
    return ranges.length > 0
  }
  const compactQuote = quote.replace(/\s+/g, '')
  if (!compactQuote) return false
  const { text, positions } = buildCompactMapping(segments)
  const compactIndex = text.indexOf(compactQuote)
  if (compactIndex < 0) return false
  const selected = positions.slice(compactIndex, compactIndex + compactQuote.length)
  const perNode = new Map()
  selected.forEach(({ node, offset }) => {
    const range = perNode.get(node)
    if (range) {
      range.start = Math.min(range.start, offset)
      range.end = Math.max(range.end, offset + 1)
    } else {
      perNode.set(node, { node, start: offset, end: offset + 1 })
    }
  })
  applyRanges(Array.from(perNode.values()), commentId)
  return true
}

export function clearCommentHighlights(root) {
  if (!root) return
  root.querySelectorAll('mark.comment-highlight').forEach((mark) => {
    const parent = mark.parentNode
    if (!parent) return
    while (mark.firstChild) parent.insertBefore(mark.firstChild, mark)
    parent.removeChild(mark)
    parent.normalize()
  })
}

export function highlightComments(root, comments = []) {
  if (!root || !Array.isArray(comments)) return 0
  let count = 0
  comments.forEach((comment) => {
    const quote = typeof comment?.quoteText === 'string' ? comment.quoteText.trim() : ''
    if (!quote || comment.id == null) return
    if (highlightOne(root, quote, comment.id)) count += 1
  })
  return count
}