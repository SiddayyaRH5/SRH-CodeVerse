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

  it("hides predefined categories and suggestions after the first user message", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    expect(c.querySelector(".cv-mentor-topics")).not.toBeNull()
    expect(c.querySelectorAll(".cv-mentor-chip").length).toBeGreaterThan(0)
    expect(c.querySelectorAll(".cv-mentor-suggestion").length).toBeGreaterThan(0)

    typeMessage(c, "My actual question")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()

    expect(c.querySelector(".cv-mentor-topics")).toBeNull()
    expect(c.querySelectorAll(".cv-mentor-chip")).toHaveLength(0)
    expect(c.querySelectorAll(".cv-mentor-suggestion")).toHaveLength(0)
  })

  it("keeps the user question immediately visible and renders a Markdown AI response beneath it", async () => {
    askHybridMentor.mockResolvedValueOnce(builtInAnswer("# Explanation\n\n- first point\n- second point\n\n1. Step one\n\n```java\npublic class Main {}\n```"))
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    typeMessage(c, "Explain with a Java example")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())

    // User's message is rendered synchronously before the AI promise resolves.
    expect(c.querySelector(".cv-mentor-bubble--user").textContent).toContain("Explain with a Java example")
    await settle()

    const mentorMessages = c.querySelectorAll(".cv-mentor-bubble--mentor")
    const response = mentorMessages[mentorMessages.length - 1]
    expect(response.querySelector("h3").textContent).toBe("Explanation")
    expect(response.querySelector("ul li").textContent).toContain("first point")
    expect(response.querySelector("ol li").textContent).toContain("Step one")
    expect(response.querySelector(".cv-mentor-code-pre code").textContent).toBe("public class Main {}")
    expect(response.querySelector(".cv-mentor-copy-code")).not.toBeNull()
  })

  it("keeps previous messages and renders pending + readable error states without losing history", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)

    typeMessage(c, "first question")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()
    expect(c.textContent).toContain("Java OOP organizes code around objects.")

    askHybridMentor.mockRejectedValueOnce({ response: { status: 429 } })
    typeMessage(c, "second question")
    await settle()
    const send = c.querySelector('[aria-label="Send message"]')
    act(() => send.click())
    await settle()

    expect(c.querySelector(".cv-mentor-pending")).toBeNull()
    expect(c.querySelector(".cv-mentor-error").textContent).toContain("Free-tier limit reached")
    expect(c.querySelector(".cv-mentor-error").querySelector("button")).not.toBeNull()
    expect(c.textContent).toContain("first question")
    expect(c.textContent).toContain("Java OOP organizes code around objects.")
    expect(c.textContent).toContain("second question")
    expect(c.querySelector(".cv-mentor-bubble--user").textContent).not.toBe("")
  })

  it("shows a loading state, blocks empty/duplicate sends, and restores previous content after resolution", async () => {
    let resolveAnswer
    askHybridMentor.mockReturnValue(new Promise((resolve) => { resolveAnswer = resolve }))
    const c = renderDrawer()
    await settle()
    openDrawer(c)

    // Empty cannot be sent even when keyboard events bypass the disabled button.
    const emptyInput = c.querySelector("#mentor-message-input")
    act(() => emptyInput.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", bubbles: true })))
    await settle()
    expect(askHybridMentor).not.toHaveBeenCalled()

    typeMessage(c, "a pending question")
    await settle()
    const send = c.querySelector('[aria-label="Send message"]')
    act(() => send.click())
    await settle()

    expect(c.querySelector(".cv-mentor-pending").textContent).toContain("Preparing an answer")
    expect(c.querySelector('[aria-label="Send message"]').disabled).toBe(true)
    expect(askHybridMentor).toHaveBeenCalledTimes(1)
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()
    expect(askHybridMentor).toHaveBeenCalledTimes(1)

    await act(async () => { resolveAnswer(builtInAnswer("answer")); await Promise.resolve() })
    await settle()
    expect(c.querySelector(".cv-mentor-pending")).toBeNull()
    expect(c.textContent).toContain("a pending question")
    expect(c.textContent).toContain("answer")
    typeMessage(c, "next question")
    await settle()
    expect(c.querySelector('[aria-label="Send message"]').disabled).toBe(false)
  })

  it.each(["faq", "groq"])("preserves explicit quick-action type + ordinary greeting intent in %s mode", async (source) => {
    const c = renderDrawer(); await settle(); openDrawer(c)
    // The response source does not affect which action the client requests.
    askHybridMentor.mockResolvedValue({ data: { answer: "answer", source, label: source === "faq" ? "Built-in answer" : "Groq · live AI", suggestions: [] } })

    const actions = [
      ["Get a hint", "hint"],
      ["Debug", "debug"],
      ["Optimize", "optimize"],
      ["Explain", "concept"],
      ["Hi", "general"],
    ]
    for (const [question] of actions) {
      typeMessage(c, question); await settle()
      act(() => c.querySelector('[aria-label="Send message"]').click())
      await settle()
    }

    const payloads = askHybridMentor.mock.calls.map(([payload]) => payload)
    expect(payloads.slice(0, actions.length).map((payload) => payload.mentorAction)).toEqual(actions.map(([, action]) => action))
    expect(payloads.slice(0, actions.length).map((payload) => payload.message)).toEqual(actions.map(([question]) => question))
  })

  it("auto-scrolls only when reading the latest content; reading older messages is not force-scrolled", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    const body = c.querySelector(".cv-mentor-drawer-body")
    Object.defineProperty(body, "scrollHeight", { value: 1000, configurable: true })
    Object.defineProperty(body, "clientHeight", { value: 200, configurable: true })
    body.scrollTop = 800
    act(() => body.dispatchEvent(new Event("scroll", { bubbles: true })))

    typeMessage(c, "question at bottom")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()
    expect(body.scrollTop).toBe(1000)

    body.scrollTop = 0
    act(() => body.dispatchEvent(new Event("scroll", { bubbles: true })))
    typeMessage(c, "question while reading history")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()
    expect(body.scrollTop).toBe(0)
  })

  it("keeps scrollable conversation, fixed composer and accessible settings structure", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    expect(c.querySelector(".cv-mentor-drawer-body").getAttribute("tabindex")).toBe("0")
    expect(c.querySelector(".cv-mentor-drawer-input")).not.toBeNull()
    expect(c.querySelector(".cv-mentor-drawer-input #mentor-message-input")).not.toBeNull()
    expect(c.querySelector('[aria-label="Send message"]')).not.toBeNull()
    expect(c.querySelector(".cv-mentor-settings")).not.toBeNull()
    expect(c.querySelector(".cv-mentor-settings-summary").textContent).toContain("Privacy")
    expect(c.querySelectorAll(".cv-mentor-check input")).toHaveLength(2)
    expect(c.querySelector('[aria-label="Clear conversation"]')).not.toBeNull()
    expect(c.querySelector('[aria-label="Close AI Code Mentor"]')).not.toBeNull()
  })

  it("clear conversation restores suggestions after Markdown conversation and preserves suggestions when empty", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    expect(c.querySelector(".cv-mentor-topics")).not.toBeNull()
    typeMessage(c, "a question")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()
    expect(c.querySelector(".cv-mentor-topics")).toBeNull()
    act(() => c.querySelector('[aria-label="Clear conversation"]').click())
    await settle()
    expect(c.querySelector(".cv-mentor-topics")).not.toBeNull()
    expect(c.querySelectorAll(".cv-mentor-chip").length).toBeGreaterThan(0)
    expect(c.querySelectorAll(".cv-mentor-suggestion").length).toBeGreaterThan(0)
    expect(c.querySelector(".cv-mentor-topics").textContent).toContain("Java")
  })

  it("Enter sends and Shift+Enter does not send; new lines are not required to erase history", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    typeMessage(c, "send with enter")
    await settle()
    const input = c.querySelector("#mentor-message-input")
    act(() => input.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", bubbles: true })))
    await settle()
    expect(askHybridMentor).toHaveBeenCalledTimes(1)

    typeMessage(c, "line one")
    await settle()
    const shiftInput = c.querySelector("#mentor-message-input")
    act(() => shiftInput.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", shiftKey: true, bubbles: true })))
    await settle()
    expect(askHybridMentor).toHaveBeenCalledTimes(1)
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
    expect(c.textContent).toContain("Hi! I'm your KodingTree AI Mentor")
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
    expect(c.textContent).toContain("Hi! I'm your KodingTree AI Mentor")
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
