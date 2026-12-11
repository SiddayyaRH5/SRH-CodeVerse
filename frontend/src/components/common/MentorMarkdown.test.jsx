/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"
import MentorMarkdown from "./MentorMarkdown"

let container
let root

function renderMarkdown(text) {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(<MentorMarkdown text={text} />))
  return container
}

beforeEach(() => {
  Object.assign(navigator, { clipboard: { writeText: vi.fn().mockResolvedValue(undefined) } })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.clearAllMocks()
})

describe("MentorMarkdown", () => {
  it("renders headings, bullets, numbered lists, inline code, bold and italic safely", () => {
    const c = renderMarkdown("# Heading\n\n- first\n- **second**\n\n1. one\n2. `two`\n\n*emphasis* and <script>alert(1)</script>")
    expect(c.querySelector("h3").textContent).toBe("Heading")
    expect(c.querySelector("ul").querySelectorAll("li")).toHaveLength(2)
    expect(c.querySelector("ul li strong").textContent).toBe("second")
    expect(c.querySelector("ol").querySelectorAll("li")).toHaveLength(2)
    expect(c.querySelector("ol li code").textContent).toBe("two")
    expect(c.querySelector("em").textContent).toBe("emphasis")
    expect(c.textContent).toContain("<script>alert(1)</script>")
    expect(c.querySelector("script")).toBeNull()
  })

  it("renders fenced code blocks with language, preserved whitespace, horizontal scroll styling and copy button", async () => {
    const code = "public class Main {\n    public static void main(String[] args) {\n        System.out.println(\"hello\");\n    }\n}"
    const c = renderMarkdown(`Here is code:\n\n\`\`\`java\n${code}\n\`\`\``)
    const block = c.querySelector(".cv-mentor-code-block")
    const pre = c.querySelector(".cv-mentor-code-pre")
    expect(block).not.toBeNull()
    expect(c.querySelector(".cv-mentor-code-language").textContent).toBe("java")
    expect(pre.querySelector("code").textContent).toBe(code)
    expect(c.querySelector(".cv-mentor-copy-code").getAttribute("aria-label")).toBe("Copy code block")
    await act(async () => { c.querySelector(".cv-mentor-copy-code").click(); await Promise.resolve() })
    expect(navigator.clipboard.writeText).toHaveBeenCalledWith(code)
    expect(c.querySelector(".cv-mentor-copy-code").textContent).toBe("Copied")
  })

  it("handles unclosed code fences without dropping content", () => {
    const c = renderMarkdown("```js\nconst x = 1;\nstill code")
    expect(c.querySelector(".cv-mentor-code-language").textContent).toBe("js")
    expect(c.querySelector(".cv-mentor-code-pre code").textContent).toBe("const x = 1;\nstill code")
  })

  it("keeps unsupported Markdown readable instead of injecting HTML", () => {
    const c = renderMarkdown("<strong>not injected</strong>\n\n[label](https://example.com)")
    expect(c.textContent).toContain("<strong>not injected</strong>")
    expect(c.querySelector("strong")).toBeNull()
    expect(c.textContent).toContain("[label](https://example.com)")
  })
})
