/** 从 Markdown 正文提取目录项（忽略代码块中的 # 行）。 */
export function extractHeadings(source) {
  const lines = String(source || '').split('\n')
  const headings = []
  let inFence = false
  for (const rawLine of lines) {
    const line = rawLine.trim()
    if (/^(```|~~~)/.test(line)) {
      inFence = !inFence
      continue
    }
    if (inFence) continue
    const match = line.match(/^(#{1,6})\s+(.+?)\s*#*\s*$/)
    if (!match) continue
    const text = cleanHeadingText(match[2])
    if (text) {
      headings.push({ level: match[1].length, text, index: headings.length })
    }
  }
  return headings
}

const ESCAPABLE_MARKDOWN = /\\([!"#$%&'()*+,\-./:;<=>?@[\\\]^_`{|}~])/g

function cleanHeadingText(text) {
  // 先保护 Markdown 反斜杠转义（例如 "1\\. 标题"），避免后续清理格式字符时把转义后的标点误删
  const escapedChars = []
  const guarded = String(text || '').replace(ESCAPABLE_MARKDOWN, (_, char) => {
    const token = `\uE000${escapedChars.length}\uE001`
    escapedChars.push(char)
    return token
  })
  return guarded
    .replace(/!\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/\[([^\]]+)\]\([^)]*\)/g, '$1')
    .replace(/<[^>]+>/g, '')
    .replace(/[*_`~]/g, '')
    .replace(/\uE000(\d+)\uE001/g, (_, index) => escapedChars[Number(index)] ?? '')
    .trim()
}