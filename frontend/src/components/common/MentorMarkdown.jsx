import { useState } from "react"

/**
 * Small, safe Markdown renderer for mentor answers.
 *
 * It renders React nodes only (never `dangerouslySetInnerHTML`), supports
 * headings, bullet + numbered lists, fenced code blocks, inline code, bold and
 * italic. Unsupported Markdown remains readable plain text. Code blocks scroll
 * horizontally and can be copied. No external Markdown/provider dependency is
 * added.
 */

function renderInline(text, keyPrefix = "inline") {
  const source = String(text ?? "")
  const nodes = []
  const pattern = /(`[^`\n]+`|\*\*[^*\n]+\*\*|\*[^*\n]+\*)/g
  let lastIndex = 0
  let match
  let index = 0

  while ((match = pattern.exec(source)) !== null) {
    if (match.index > lastIndex) {
      nodes.push(source.slice(lastIndex, match.index))
    }
    const token = match[0]
    const key = `${keyPrefix}-${index++}`
    if (token.startsWith("`") && token.endsWith("`")) {
      nodes.push(<code key={key} className="cv-mentor-inline-code">{token.slice(1, -1)}</code>)
    } else if (token.startsWith("**") && token.endsWith("**")) {
      nodes.push(<strong key={key}>{renderInline(token.slice(2, -2), `${key}-strong`)}</strong>)
    } else if (token.startsWith("*") && token.endsWith("*")) {
      nodes.push(<em key={key}>{renderInline(token.slice(1, -1), `${key}-em`)}</em>)
    } else {
      nodes.push(token)
    }
    lastIndex = match.index + token.length
  }
  if (lastIndex < source.length) nodes.push(source.slice(lastIndex))
  return nodes
}

function renderParagraphLines(text, keyPrefix) {
  const lines = String(text ?? "").split("\n")
  const out = []
  lines.forEach((line, index) => {
    if (index > 0) out.push(<br key={`${keyPrefix}-br-${index}`} />)
    out.push(...renderInline(line, `${keyPrefix}-${index}`))
  })
  return out
}

/** Convert safe Markdown blocks. */
function parseMarkdownBlocks(markdown) {
  const lines = String(markdown ?? "").replace(/\r\n?/g, "\n").split("\n")
  const blocks = []
  let paragraph = []
  let i = 0

  const flushParagraph = () => {
    if (!paragraph.length) return
    blocks.push({ type: "paragraph", text: paragraph.join("\n") })
    paragraph = []
  }

  while (i < lines.length) {
    const line = lines[i]

    if (!line.trim()) {
      flushParagraph()
      i += 1
      continue
    }

    const fence = line.match(/^```([a-zA-Z0-9_-]*)\s*$/)
    if (fence) {
      flushParagraph()
      const language = fence[1] || ""
      const code = []
      i += 1
      while (i < lines.length && !/^```\s*$/.test(lines[i])) {
        code.push(lines[i])
        i += 1
      }
      if (i < lines.length) i += 1 // closing fence
      blocks.push({ type: "code", language, code: code.join("\n") })
      continue
    }

    const heading = line.match(/^(#{1,3})\s+(.+)$/)
    if (heading) {
      flushParagraph()
      blocks.push({ type: "heading", level: heading[1].length, text: heading[2].trim() })
      i += 1
      continue
    }

    const bullet = line.match(/^\s*[-*+]\s+(.+)$/)
    const ordered = line.match(/^\s*\d+\.\s+(.+)$/)
    if (bullet || ordered) {
      flushParagraph()
      const isOrdered = Boolean(ordered)
      const items = []
      while (i < lines.length) {
        const match = isOrdered
          ? lines[i].match(/^\s*\d+\.\s+(.+)$/)
          : lines[i].match(/^\s*[-*+]\s+(.+)$/)
        if (!match) break
        items.push(match[1].trim())
        i += 1
      }
      blocks.push({ type: "list", ordered: isOrdered, items })
      continue
    }

    paragraph.push(line)
    i += 1
  }
  flushParagraph()
  return blocks
}

function CodeBlock({ code, language }) {
  const [copied, setCopied] = useState(false)

  const copyCode = async () => {
    try {
      if (!navigator.clipboard?.writeText) throw new Error("Clipboard unavailable")
      await navigator.clipboard.writeText(code)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  return (
    <div className="cv-mentor-code-block">
      <div className="cv-mentor-code-toolbar">
        {language && <span className="cv-mentor-code-language">{language}</span>}
        <button type="button" onClick={copyCode} aria-label="Copy code block" className="cv-mentor-copy-code">
          {copied ? "Copied" : "Copy code"}
        </button>
      </div>
      <pre className="cv-mentor-code-pre"><code>{code}</code></pre>
    </div>
  )
}

export default function MentorMarkdown({ text }) {
  const blocks = parseMarkdownBlocks(text)

  return (
    <div className="cv-mentor-markdown">
      {blocks.map((block, index) => {
        const key = `block-${index}`
        if (block.type === "code") return <CodeBlock key={key} code={block.code} language={block.language} />
        if (block.type === "heading") {
          const Heading = block.level === 1 ? "h3" : block.level === 2 ? "h4" : "h5"
          return <Heading key={key}>{renderInline(block.text, key)}</Heading>
        }
        if (block.type === "list") {
          const List = block.ordered ? "ol" : "ul"
          return (
            <List key={key}>
              {block.items.map((item, itemIndex) => (
                <li key={`${key}-item-${itemIndex}`}>{renderInline(item, `${key}-item-${itemIndex}`)}</li>
              ))}
            </List>
          )
        }
        return <p key={key}>{renderParagraphLines(block.text, key)}</p>
      })}
    </div>
  )
}
