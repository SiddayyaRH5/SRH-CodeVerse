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
import { askMentor, getMentorStatus } from "../../api/mentorApi"

vi.mock("../../api/mentorApi", () => ({
  askMentor: vi.fn(),
  getMentorStatus: vi.fn(),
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
  await act(async () => { await Promise.resolve(); await Promise.resolve() })
}

function open(c) {
  act(() => c.querySelector('[aria-label="Open AI Code Mentor"]').click())
}

function selectGemini(c) {
  act(() => {
    const button = [...c.querySelectorAll(".cv-mentor-mode-row button")]
      .find((b) => b.textContent.includes("Gemini"))
    button.click()
  })
}

function checkConsent(c, value = true) {
  const checkbox = c.querySelector(".cv-mentor-check input")
  act(() => {
    if (checkbox.checked !== value) checkbox.click()
  })
}

function typeMessage(c, text) {
  const input = c.querySelector("#mentor-message-input")
  const setter = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, "value").set
  act(() => {
    setter.call(input, text)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
}

function send(c) {
  act(() => c.querySelector('[aria-label="Send message"]').click())
}

function bubbles(c) {
  return c.querySelectorAll(".cv-mentor-bubble").length
}

beforeEach(() => {
  localStorage.setItem("srhcodeverse_token", "mock")
  localStorage.setItem("srhcodeverse_username", "demo")
  localStorage.setItem("srhcodeverse_role", "STUDENT")
  askMentor.mockReset()
  getMentorStatus.mockReset()
  getMentorStatus.mockResolvedValue({ data: { configured: true, enabled: true, keyPresent: true, freeTierOnly: true, model: "gemini-3.8-flash", reason: "configured" } })
  askMentor.mockResolvedValue({ data: { reply: "Real Gemini answer", status: "connected", source: "gemini", model: "gemini-3.8-flash" } })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
})

describe("Gemini consent", () => {
  it("shows the free-tier privacy notice only after selecting Gemini", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    expect(c.textContent).not.toContain("Google may use free-tier submitted content")
    selectGemini(c)
    expect(c.textContent).toContain("Google may use free-tier submitted content")
    expect(c.textContent).toContain("Do not share passwords, API keys, tokens, personal information or confidential code.")
  })

  it("does not call the API without explicit consent", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    selectGemini(c)
    typeMessage(c, "explain java streams")
    await settle()
    send(c)
    await settle()
    expect(askMentor).not.toHaveBeenCalled()
    expect(c.textContent).toContain("Local guidance")
  })

  it("calls the real API after consent and shows the Gemini answer", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    selectGemini(c)
    checkConsent(c)
    typeMessage(c, "explain java streams")
    await settle()
    send(c)
    await settle()
    expect(askMentor).toHaveBeenCalledTimes(1)
    expect(askMentor.mock.calls[0][0]).toMatchObject({
      message: "explain java streams",
      consentAccepted: true,
    })
    expect(c.textContent).toContain("Real Gemini answer")
    expect(c.textContent).toContain("Connected · Gemini")
  })

  it("withdrawing consent returns to local guidance", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    selectGemini(c)
    checkConsent(c)
    checkConsent(c, false)
    typeMessage(c, "hello")
    await settle()
    send(c)
    await settle()
    expect(askMentor).not.toHaveBeenCalled()
    expect(c.textContent).toContain("Local guidance")
  })

  it("sends context only when the user explicitly enables it", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    selectGemini(c)
    checkConsent(c)
    typeMessage(c, "debug my code")
    await settle()
    send(c)
    await settle()
    expect(askMentor.mock.calls[0][0].shareContext).toBe(false)
  })
})

describe("Backend configuration status", () => {
  it("shows configuration unavailable instead of claiming Gemini is active", async () => {
    getMentorStatus.mockResolvedValue({ data: { configured: false, reason: "gemini_disabled" } })
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    selectGemini(c)
    checkConsent(c)
    typeMessage(c, "hello")
    await settle()
    send(c)
    await settle()
    expect(c.textContent).toContain("Gemini is not configured on this server. Local coding guidance is available.")
    expect(c.textContent).not.toContain("Gemini free tier is active")
    expect(askMentor).not.toHaveBeenCalled()
  })

  it("shows active-only footer after a connected response", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    selectGemini(c)
    checkConsent(c)
    typeMessage(c, "hello")
    await settle()
    send(c)
    await settle()
    expect(c.textContent).toContain("Gemini free tier is active")
    expect(c.textContent).toContain("Connected · Gemini")
  })

  it("keeps local mode accurate when status fetch fails", async () => {
    getMentorStatus.mockRejectedValue(new Error("offline"))
    const c = renderDrawer()
    await settle()
    open(c)
    await settle()
    expect(c.textContent).toContain("Local guidance")
    expect(c.textContent).not.toContain("Gemini free tier is active")
  })
})

describe("Gemini response states", () => {
  it("maps quota exhaustion and offers local retry", async () => {
    askMentor.mockRejectedValue({ response: { status: 429 } })
    const c = renderDrawer()
    await settle()
    open(c)
    selectGemini(c)
    checkConsent(c)
    typeMessage(c, "hello")
    await settle()
    send(c)
    await settle()
    expect(c.textContent).toContain("Free-tier limit reached")
    expect(c.textContent).toContain("Retry with local guidance")
  })

  it("maps configuration unavailable", async () => {
    askMentor.mockRejectedValue({ response: { status: 503 } })
    const c = renderDrawer()
    await settle()
    open(c)
    selectGemini(c)
    checkConsent(c)
    typeMessage(c, "hello")
    await settle()
    send(c)
    await settle()
    expect(c.textContent).toContain("Configuration unavailable")
  })

  it("prevents duplicate provider requests from a repeated send", async () => {
    const c = renderDrawer()
    await settle()
    open(c)
    selectGemini(c)
    checkConsent(c)
    typeMessage(c, "hello")
    await settle()
    const button = c.querySelector('[aria-label="Send message"]')
    act(() => { button.click(); button.click() })
    await settle()
    expect(askMentor).toHaveBeenCalledTimes(1)
    expect(bubbles(c)).toBe(3) // greeting + one user message + one reply
  })
})
