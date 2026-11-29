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

function open(c) {
  act(() => c.querySelector('[aria-label="Open AI Code Mentor"]').click())
}

function checkConsent(c, index = 0, value = true) {
  const checkbox = c.querySelectorAll(".cv-mentor-check input")[index]
  act(() => { if (checkbox.checked !== value) checkbox.click() })
}

function send(c, text = "Explain Java OOP with examples.") {
  const input = c.querySelector("#mentor-message-input")
  const setter = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, "value").set
  act(() => {
    setter.call(input, text)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
  act(() => c.querySelector('[aria-label="Send message"]').click())
}

function answer(overrides = {}) {
  return {
    data: {
      answer: "A curated built-in answer.",
      source: "faq",
      label: "Built-in answer",
      category: "Java",
      suggestions: [],
      notice: "",
      ...overrides,
    },
  }
}

beforeEach(() => {
  localStorage.setItem("srhcodeverse_token", "mock")
  localStorage.setItem("srhcodeverse_username", "demo")
  localStorage.setItem("srhcodeverse_role", "STUDENT")
  getMentorStatus.mockResolvedValue({ data: { configured: false, groqConfigured: false, geminiConfigured: false } })
  getMentorTopics.mockResolvedValue({ data: { categories: ["Java"], suggestions: ["Explain Java OOP with examples."] } })
  askHybridMentor.mockResolvedValue(answer())
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.clearAllMocks()
})

describe("Consent and provider honesty", () => {
  it("does not request live AI without explicit consent", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    send(c)
    await settle()
    const payload = askHybridMentor.mock.calls[0][0]
    expect(payload.consentAccepted).toBe(false)
    expect(payload.shareContext).toBe(false)
    expect(payload.context).toBeUndefined()
  })

  it("requests a live answer only after consent is accepted", async () => {
    askHybridMentor.mockResolvedValueOnce(answer({
      answer: "Groq generated this explanation.",
      source: "groq",
      label: "Groq · live AI",
      category: "General",
      model: "openai/gpt-oss-20b",
    }))
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    checkConsent(c)
    send(c)
    await settle()
    const payload = askHybridMentor.mock.calls[0][0]
    expect(payload.consentAccepted).toBe(true)
    expect(c.textContent).toContain("Groq · live AI")
    expect(c.textContent).toContain("Groq generated this explanation.")
  })

  it("shares context only when both consent and context sharing are enabled", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    checkConsent(c, 1)
    send(c)
    await settle()
    expect(askHybridMentor.mock.calls[0][0].shareContext).toBe(false)

    checkConsent(c)
    checkConsent(c, 1)
    send(c)
    await settle()
    expect(askHybridMentor.mock.calls[1][0].shareContext).toBe(true)
    expect(askHybridMentor.mock.calls[1][0].context).toBeTruthy()
  })

  it("shows a built-in notice when live AI is configured but unavailable", async () => {
    askHybridMentor.mockResolvedValueOnce(answer({
      notice: "Live AI is unavailable: Free-tier AI limit reached. Showing a built-in answer instead.",
    }))
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    send(c)
    await settle()
    expect(c.textContent).toContain("Live AI is unavailable")
    expect(c.textContent).toContain("Built-in answer")
  })

  it("maps 429 to a quota message and 503 to a configuration message", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    askHybridMentor.mockRejectedValueOnce({ response: { status: 429 } })
    send(c, "quota question")
    await settle()
    expect(c.textContent).toContain("Free-tier limit reached")

    askHybridMentor.mockRejectedValueOnce({ response: { status: 503 } })
    send(c, "config question")
    await settle()
    expect(c.textContent).toContain("Live AI is not configured")
  })

  it("prevents duplicate provider requests from a repeated send", async () => {
    let resolveAnswer
    askHybridMentor.mockReturnValue(new Promise((resolve) => { resolveAnswer = resolve }))
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    send(c, "one question")
    send(c, "one question")
    await settle()
    expect(askHybridMentor).toHaveBeenCalledTimes(1)
    await act(async () => { resolveAnswer(answer()); await Promise.resolve() })
  })
})

describe("Backend configuration status", () => {
  it("shows Built-in FAQ when no provider is configured", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    expect(c.querySelector(".cv-mentor-status").textContent).toContain("Built-in FAQ")
    expect(c.textContent).not.toMatch(/Gemini free tier is active/)
  })

  it("shows Live AI when a provider is configured", async () => {
    getMentorStatus.mockResolvedValue({ data: { configured: false, groqConfigured: true, geminiConfigured: false } })
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    expect(c.querySelector(".cv-mentor-status").textContent).toContain("Live AI")
  })

  it("keeps Built-in FAQ accurate when the status fetch fails", async () => {
    getMentorStatus.mockRejectedValueOnce(new Error("offline"))
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    expect(c.querySelector(".cv-mentor-status").textContent).toContain("Built-in FAQ")
  })

  it("loads categories and suggestions from the backend topic endpoint", async () => {
    getMentorTopics.mockResolvedValue({
      data: { categories: ["React", "Career"], suggestions: ["Explain React hooks."] },
    })
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    const chips = [...c.querySelectorAll(".cv-mentor-chip")].map((b) => b.textContent)
    expect(chips).toContain("React")
    expect(chips).toContain("Career")
    expect(c.textContent).toContain("Explain React hooks.")
  })
})
