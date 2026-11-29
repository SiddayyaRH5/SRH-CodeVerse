/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it } from "vitest"

import AIMentorDrawer from "./AIMentorDrawer"
import { AuthProvider } from "../../context/AuthContext"
import { MentorProvider } from "../../context/MentorContext"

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
  await act(async () => { await Promise.resolve() })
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
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
})

describe("AI Code Mentor message flow", () => {
  it("sending once produces exactly one user message and one mentor response", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    expect(counts(c)).toEqual({ user: 0, mentor: 1 }) // greeting only

    typeMessage(c, "How do I start?")
    await settle()
    act(() => c.querySelector('[aria-label="Send message"]').click())
    await settle()

    expect(counts(c)).toEqual({ user: 1, mentor: 2 })
    expect(c.textContent).toContain("How do I start?")
  })

  it("a quick action clicked once produces exactly one response", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    act(() => {
      const button = [...c.querySelectorAll(".cv-mentor-mode")].find((b) => b.textContent.includes("Give me a hint"))
      button.click()
    })
    await settle()
    expect(counts(c)).toEqual({ user: 1, mentor: 2 })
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
  })
})

describe("AI Code Mentor accessibility", () => {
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

  it("keeps the local-guidance disclosure visible", async () => {
    const c = renderDrawer()
    await settle()
    openDrawer(c)
    expect(c.textContent).toContain("No AI service is connected in this deployment. Local guidance only.")
    expect(c.textContent).toContain("Your code is never executed or submitted by the mentor.")
  })
})
