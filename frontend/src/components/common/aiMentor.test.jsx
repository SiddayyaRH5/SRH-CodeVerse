/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

import AIMentorDrawer from "./AIMentorDrawer"
import { AuthProvider } from "../../context/AuthContext"
import { MentorProvider } from "../../context/MentorContext"
import { askHybridMentor, getMentorStatus, getMentorTopics } from "../../api/mentorApi"

vi.mock("../../api/mentorApi", () => ({
  askHybridMentor: vi.fn(),
  getMentorStatus: vi.fn(),
  getMentorTopics: vi.fn(),
}))

let container
let root

function renderDrawer() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter>
      <AuthProvider>
        <MentorProvider>
          <AIMentorDrawer />
        </MentorProvider>
      </AuthProvider>
    </MemoryRouter>
  ))
  return container
}

async function settle() {
  await act(async () => {
    await Promise.resolve()
    await Promise.resolve()
    await Promise.resolve()
  })
}

function openDrawer(c) {
  act(() => c.querySelector('[aria-label="Open AI Code Mentor"]').click())
}

function typeMessage(c, text) {
  const input = c.querySelector("#mentor-message-input")
  const setter = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, "value").set
  act(() => {
    setter.call(input, text)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
}

function builtInAnswer(answer = "Java OOP organizes code around objects.") {
  return {
    data: {
      answer,
      source: "faq",
      label: "Built-in answer",
      category: "Java",
      suggestions: ["Explain inheritance in Java?"],
      notice: "",
    },
  }
}

function counts(c) {
  return {
    user: c.querySelectorAll(".cv-mentor-bubble--user").length,
    mentor: c.querySelectorAll(".cv-mentor-bubble--mentor").length,
  }
}

beforeEach(() => {
  localStorage.setItem("srhcodeverse_token", "mock")
  localStorage.setItem("srhcodeverse_username", "demo")
  localStorage.setItem("srhcodeverse_role", "STUDENT")
  getMentorStatus.mockResolvedValue({ data: { configured: false, groqConfigured: false, geminiConfigured: false } })
  getMentorTopics.mockResolvedValue({ data: { categories: ["Java", "DSA", "SQL"], suggestions: ["Explain Java OOP with examples."] } })
  askHybridMentor.mockResolvedValue(builtInAnswer())
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.clearAllMocks()
})

describe("AI Code Mentor message flow", () => {
  it("sending once produces exactly one user message and one mentor response", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    expect(counts(c)).toEqual({ user: 0, mentor: 1 }) // welcome only

    typeMessage(c, "Explain Java OOP with examples.")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()

    expect(counts(c)).toEqual({ user: 1, mentor: 2 })
    expect(c.textContent).toContain("Explain Java OOP with examples.")
    expect(askHybridMentor).toHaveBeenCalledTimes(1)
  })

  it("a suggested question clicked once produces exactly one response", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    act(() => {
      const button = [...c.querySelectorAll(".cv-mentor-suggestion")]
        .find((b) => b.textContent.includes("Explain Java OOP"))
      button.click()
    })
    await settle()
    expect(counts(c)).toEqual({ user: 1, mentor: 2 })
    expect(askHybridMentor).toHaveBeenCalledTimes(1)
  })

  it("intentional repeated messages are preserved and have distinct bubble texts", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)

    typeMessage(c, "first question")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()

    typeMessage(c, "second question")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()

    expect(counts(c)).toEqual({ user: 2, mentor: 3 })
    expect(c.textContent).toContain("first question")
    expect(c.textContent).toContain("second question")
  })

  it("blocks a second in-flight request while one is pending", async () => {
    let resolveAnswer
    askHybridMentor.mockReturnValue(new Promise((resolve) => { resolveAnswer = resolve }))
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    typeMessage(c, "one question")
    await settle()
    const send = c.querySelector('[aria-label="Send message"]')
    act(() => send.click())
    act(() => send.click())
    await settle()
    expect(askHybridMentor).toHaveBeenCalledTimes(1)
    await act(async () => { resolveAnswer(builtInAnswer("done")); await Promise.resolve() })
    expect(counts(c)).toEqual({ user: 1, mentor: 2 })
  })

  it("closing and reopening preserves history without duplication", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    typeMessage(c, "keep this")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()

    act(() => c.querySelector('[aria-label="Close AI Code Mentor"]').click())
    expect(c.querySelector(".cv-mentor-drawer")).toBeNull()
    openDrawer(c)
    await settle()

    expect(counts(c)).toEqual({ user: 1, mentor: 2 })
    expect(c.textContent).toContain("keep this")
  })

  it("Shift+Enter inserts a newline without sending", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    typeMessage(c, "line one")
    const input = c.querySelector("#mentor-message-input")
    act(() => input.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", shiftKey: true, bubbles: true })))
    await settle()
    expect(counts(c)).toEqual({ user: 0, mentor: 1 })
    expect(input.value).toBe("line one")
    expect(askHybridMentor).not.toHaveBeenCalled()
  })

  it("clear conversation restores the welcome message", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    typeMessage(c, "a question")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()
    act(() => c.querySelector('[aria-label="Clear conversation"]').click())
    await settle()
    expect(counts(c)).toEqual({ user: 0, mentor: 1 })
    expect(c.textContent).toContain("Hi! I'm your SRH AI Mentor")
  })
})

describe("AI Code Mentor accessibility and honesty", () => {
  it("exposes a labelled floating button with a tooltip", async () => {
    const c = renderDrawer()
    await settle()
    const fab = c.querySelector(".cv-mentor-fab")
    expect(fab.getAttribute("aria-label")).toBe("Open AI Code Mentor")
    expect(fab.getAttribute("title")).toBe("AI Code Mentor")
    expect(fab.getAttribute("aria-expanded")).toBe("false")
  })

  it("closes on Escape and restores focus to the floating button", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    act(() => document.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape", bubbles: true })))
    await settle()
    expect(c.querySelector(".cv-mentor-drawer")).toBeNull()
    expect(document.activeElement?.getAttribute("aria-label")).toBe("Open AI Code Mentor")
  })

  it("shows the welcome message, category chips and suggested questions", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    expect(c.textContent).toContain("Hi! I'm your SRH AI Mentor")
    expect(c.querySelector(".cv-mentor-chip").textContent).toContain("Java")
    expect(c.querySelector(".cv-mentor-suggestion").textContent).toContain("Explain Java OOP")
  })

  it("labels FAQ answers as built-in and never as a live provider", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    typeMessage(c, "Explain SQL joins.")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()
    expect(c.textContent).toContain("Built-in answer")
    expect(c.textContent).not.toMatch(/Gemini · live AI|Groq · live AI/)
  })

  it("never renders API keys or secrets in the drawer", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    typeMessage(c, "Explain Java OOP")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()
    expect(c.textContent).not.toMatch(/AIza[A-Za-z0-9_-]{20,}|sk-[A-Za-z0-9]{16,}|rzp_live_/)
  })
})
