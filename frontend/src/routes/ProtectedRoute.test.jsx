/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({ useAuth: vi.fn() }))

vi.mock("../context/AuthContext", () => ({ useAuth: mocks.useAuth }))

import ProtectedRoute from "./ProtectedRoute"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/trainer/courses"]}>
      <Routes>
        <Route
          path="/trainer/courses"
          element={
            <ProtectedRoute allowedRoles={["TRAINER"]}>
              <div>Trainer area</div>
            </ProtectedRoute>
          }
        />
        <Route path="/" element={<div>Home page</div>} />
        <Route path="/login" element={<div>Login page</div>} />
      </Routes>
    </MemoryRouter>
  ))
}

beforeEach(() => {
  mocks.useAuth.mockReturnValue({ user: null, loading: false })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("ProtectedRoute role protection", () => {
  it("renders the route for an allowed role", () => {
    mocks.useAuth.mockReturnValue({ user: { username: "t", role: "TRAINER" }, loading: false })
    render()
    expect(container.textContent).toContain("Trainer area")
  })

  it("redirects a student away from a trainer-only route", () => {
    mocks.useAuth.mockReturnValue({ user: { username: "s", role: "STUDENT" }, loading: false })
    render()
    expect(container.textContent).not.toContain("Trainer area")
    expect(container.textContent).toContain("Home page")
  })

  it("redirects an unauthenticated visitor to login", () => {
    render()
    expect(container.textContent).not.toContain("Trainer area")
    expect(container.textContent).toContain("Login page")
  })
})
