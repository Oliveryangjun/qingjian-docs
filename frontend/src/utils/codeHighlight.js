export function normalizeCodeLanguage(value) {
  const lang = String(value || '').trim().toLowerCase()
  if (!lang) return ''
  if (lang === 'yaml' || lang === 'yml') return 'yml'
  if (lang === 'shell' || lang === 'sh' || lang === 'zsh') return 'bash'
  if (lang === 'text' || lang === 'txt' || lang === 'plain' || lang === 'plaintext') return ''
  return lang
}

export function isExplicitPlainLanguage(value) {
  return normalizeCodeLanguage(value) === ''
    && /^(?:text|txt|plain|plaintext)$/i.test(String(value || '').trim())
}

export function resolveCodeLanguage(value, text) {
  const raw = String(value || '').trim()
  if (isExplicitPlainLanguage(raw)) return ''
  const normalized = normalizeCodeLanguage(raw)
  const detected = detectCodeLanguage(text)
  if (!detected) return normalized
  if (!normalized) return detected
  const source = String(text || '')
  const hasJavaSyntax = /\b(?:class|interface|enum|record|public|private|protected|package|import)\b/.test(source)
    || /;\s*$/m.test(source)
  if (normalized === 'java' && detected === 'bash' && !hasJavaSyntax) return 'bash'
  return normalized
}

export function detectCodeLanguage(text) {
  const source = String(text || '').replace(/\r\n?/g, '\n')
  if (!source.trim()) return ''
  const lines = source.split('\n')
  const bashSignal = /^#!.*\b(?:ba|z)?sh\b/m.test(source)
    || lines.some((line) => /^\s*(?:curl|wget|export|echo|cd|mkdir|rm|cp|mv|docker|git|mvn|npm|node|java|kubectl)\s/.test(line))
    || lines.some((line) => /^\s*[A-Z_][A-Z0-9_]*=/.test(line))
  const hasHashComment = lines.some((line) => /^\s*#/.test(line) || /\s+#\s/.test(line))
  if (bashSignal && hasHashComment) return 'bash'
  const sqlPattern = /\b(?:create\s+table|alter\s+table|insert\s+into|delete\s+from|update\s+[\w."]+\s+set|select\s+[\s\S]{1,400}?\s+from\s+[\w."])/i
  if (sqlPattern.test(source)) return 'sql'
  const javaDoc = /\/\*\*[\s\S]*?\*\//.test(source)
  const javaDecl = /\b(?:public|protected|private)\s+(?:static\s+|final\s+|abstract\s+)*(?:class|interface|enum|record|void|boolean|int|long|String|[\w<>\[\],]+)\b/.test(source)
  const javaAnnotation = /@(?:Override|Transactional|Service|Component|RestController|RequestMapping|GetMapping|PostMapping|Autowired)\b/.test(source)
  if ((javaDoc && (javaDecl || javaAnnotation)) || (javaAnnotation && javaDecl)) return 'java'
  const ymlKeyLines = lines.filter((line) => /^\s*[A-Za-z0-9_.-]+:\s*(?:\S.*)?$/.test(line) && !/^\s*#/.test(line))
  if (hasHashComment && ymlKeyLines.length >= 2) return 'yml'
  return ''
}

export function isCommentHighlightLanguage(lang) {
  const normalized = normalizeCodeLanguage(lang)
  return normalized === 'java' || normalized === 'sql' || normalized === 'yml' || normalized === 'bash'
}

function escapeCodeHtml(text) {
  return String(text || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

function scanYmlComments(text) {
  const ranges = []
  let lineStart = 0
  while (lineStart <= text.length) {
    let lineEnd = text.indexOf('\n', lineStart)
    if (lineEnd === -1) lineEnd = text.length
    let quote = ''
    let commentStart = -1
    for (let i = lineStart; i < lineEnd; i += 1) {
      const ch = text[i]
      if (quote) {
        if (quote === '"' && ch === '\\') {
          i += 1
          continue
        }
        if (ch === quote) quote = ''
        continue
      }
      if (ch === '"' || ch === "'") {
        quote = ch
        continue
      }
      if (ch === '#' && (i === lineStart || /\s/.test(text[i - 1]))) {
        commentStart = i
        break
      }
    }
    if (commentStart >= 0) ranges.push({ start: commentStart, end: lineEnd })
    if (lineEnd >= text.length) break
    lineStart = lineEnd + 1
  }
  return ranges
}

function scanBashComments(text) {
  const ranges = []
  let lineStart = 0
  while (lineStart <= text.length) {
    let lineEnd = text.indexOf('\n', lineStart)
    if (lineEnd === -1) lineEnd = text.length
    let quote = ''
    for (let i = lineStart; i < lineEnd; i += 1) {
      const ch = text[i]
      if (quote) {
        if (ch === '\\' && quote === '"') {
          i += 1
          continue
        }
        if (ch === quote) quote = ''
        continue
      }
      if (ch === '\\') {
        i += 1
        continue
      }
      if (ch === '"' || ch === "'") {
        quote = ch
        continue
      }
      if (ch === '#' && (i === lineStart || /[\s;|&()]/.test(text[i - 1]))) {
        ranges.push({ start: i, end: lineEnd })
        break
      }
    }
    if (lineEnd >= text.length) break
    lineStart = lineEnd + 1
  }
  return ranges
}

function scanJavaSqlComments(text, lang) {
  const ranges = []
  const lineMarker = lang === 'java' ? '//' : '--'
  let quote = ''
  let i = 0
  while (i < text.length) {
    const ch = text[i]
    const next = text[i + 1]
    if (quote) {
      if (lang === 'java' && ch === '\\') {
        i += 2
        continue
      }
      if (lang === 'sql' && ch === "'" && next === "'") {
        i += 2
        continue
      }
      if (ch === quote) quote = ''
      i += 1
      continue
    }
    if (ch === '"' || (lang === 'sql' && ch === "'")) {
      quote = ch
      i += 1
      continue
    }
    if (lang === 'java' && ch === "'") {
      let end = i + 1
      if (text[end] === '\\') end += 2
      else end += 1
      if (text[end] === "'") {
        i = end + 1
        continue
      }
      i += 1
      continue
    }
    if (text.startsWith(lineMarker, i)) {
      const lineEnd = text.indexOf('\n', i)
      const end = lineEnd === -1 ? text.length : lineEnd
      ranges.push({ start: i, end })
      i = end
      continue
    }
    if (ch === '/' && next === '*') {
      const close = text.indexOf('*/', i + 2)
      const end = close === -1 ? text.length : close + 2
      ranges.push({ start: i, end })
      i = end
      continue
    }
    i += 1
  }
  return ranges
}

export function findCodeCommentRanges(text, lang) {
  const normalized = normalizeCodeLanguage(lang)
  if (normalized === 'yml') return scanYmlComments(text)
  if (normalized === 'bash') return scanBashComments(text)
  if (normalized === 'java' || normalized === 'sql') return scanJavaSqlComments(text, normalized)
  return []
}

export function highlightCodeText(text, lang) {
  const source = String(text || '')
  const ranges = findCodeCommentRanges(source, lang)
  if (!ranges.length) return escapeCodeHtml(source)
  let html = ''
  let cursor = 0
  ranges.forEach((range) => {
    html += escapeCodeHtml(source.slice(cursor, range.start))
    html += `<span class="code-comment">${escapeCodeHtml(source.slice(range.start, range.end))}</span>`
    cursor = range.end
  })
  html += escapeCodeHtml(source.slice(cursor))
  return html
}