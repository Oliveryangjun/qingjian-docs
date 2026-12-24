import { marked } from 'marked'
import DOMPurify from 'dompurify'
import {
  findCodeCommentRanges,
  highlightCodeText,
  isCommentHighlightLanguage,
  normalizeCodeLanguage,
  resolveCodeLanguage,
} from './codeHighlight'

marked.setOptions({
  gfm: true,
  breaks: true,
})

function plainCodeText(code) {
  const clone = code.cloneNode(true)
  clone.querySelectorAll('br').forEach((br) => br.replaceWith('\n'))
  return clone.textContent || ''
}

function highlightCodeComments(html) {
  if (typeof document === 'undefined') return html
  const container = document.createElement('div')
  container.innerHTML = html
  container.querySelectorAll('pre code').forEach((code) => {
    const match = String(code.className || '').match(/language-([\w-]+)/)
    const rawLang = match?.[1] || ''
    const text = plainCodeText(code)
    const lang = resolveCodeLanguage(rawLang, text)
    if (!isCommentHighlightLanguage(lang)) return
    if (!findCodeCommentRanges(text, lang).length) return
    if (normalizeCodeLanguage(rawLang) !== lang) {
      Array.from(code.classList).forEach((cls) => {
        if (cls.startsWith('language-')) code.classList.remove(cls)
      })
      code.classList.add(`language-${lang}`)
    }
    code.innerHTML = highlightCodeText(text, lang)
  })
  return container.innerHTML
}

export function renderMarkdown(source) {
  const raw = marked.parse(source || '', { async: false })
  const sanitized = DOMPurify.sanitize(raw, {
    ADD_ATTR: ['target', 'rel', 'contenteditable'],
    ADD_TAGS: ['canvas'],
  })
  return highlightCodeComments(sanitized)
}

export function plainSnippet(source, length = 80) {
  const text = String(source || '')
    .replace(/```[\s\S]*?```/g, ' ')
    .replace(/!\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/[#>*_`~|\-]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
  return text.length > length ? `${text.slice(0, length)}…` : text
}