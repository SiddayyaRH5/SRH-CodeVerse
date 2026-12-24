/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { afterEach, describe, expect, it, vi } from "vitest"

let mockUser = null

vi.mock("../../context/AuthContext", () => ({
  useAuth: () => ({ user: mockUser }),
}))

import AIMentorLazy from "./AIMentorLazy"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(<AIMentorLazy />))
}

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  mockUser = null
})

describe("AIMentorLazy role gating", () => {
  it("hides the mentor launcher when signed out", () => {
    mockUser = null
    render()
    expect(container.querySelector('[aria-label="Open AI Code Mentor"]')).toBeNull()
  })

  it("hides the mentor launcher for ADMIN users to match backend policy", () => {
    mockUser = { username: "admin", role: "ADMIN", token: "t" }
    render()
    expect(container.querySelector('[aria-label="Open AI Code Mentor"]')).toBeNull()
  })

  it("shows the mentor launcher for STUDENT users", () => {
    mockUser = { username: "student", role: "STUDENT", token: "t" }
    render()
    expect(container.querySelector('[aria-label="Open AI Code Mentor"]')).not.toBeNull()
  })

  it("shows the mentor launcher for TRAINER users", () => {
    mockUser = { username: "trainer", role: "TRAINER", token: "t" }
    render()
    expect(container.querySelector('[aria-label="Open AI Code Mentor"]')).not.toBeNull()
  })
})
