/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  loginUser: vi.fn(),
  getOAuthProviders: vi.fn(async () => ({})),
  navigate: vi.fn(),
  login: vi.fn(),
}))

vi.mock("../../api/authApi", () => ({
  OAUTH_INITIATION_URLS: {
    google: "https://example.test/google",
    github: "https://example.test/github",
  },
  getOAuthProviders: mocks.getOAuthProviders,
  loginUser: mocks.loginUser,
}))

vi.mock("../../context/AuthContext", () => ({
  useAuth: () => ({ login: mocks.login }),
}))

vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual("react-router-dom")
  return { ...actual, useNavigate: () => mocks.navigate }
})

import Login from "./Login"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter><Login /></MemoryRouter>
  ))
}

function setInput(selector, value) {
  const input = container.querySelector(selector)
  const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set
  act(() => {
    setter.call(input, value)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
}

function submit() {
  act(() => container.querySelector("form").dispatchEvent(
    new Event("submit", { bubbles: true, cancelable: true })))
}

async function settle() {
  await act(async () => {
    await Promise.resolve()
    await Promise.resolve()
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.getOAuthProviders.mockResolvedValue({})
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("Login identifier (username or email)", () => {
  it("renders the updated label and placeholder", () => {
    render()
    expect(container.textContent).toContain("Username or Email Address")
    const identifierInput = container.querySelector("#login-identifier")
    expect(identifierInput).not.toBeNull()
    expect(identifierInput.placeholder).toBe("Enter your username or email address")
    expect(container.querySelector("#login-password")).not.toBeNull()
  })

  it("submits a username through the identifier payload", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "alice", role: "STUDENT" } })
    render()
    setInput("#login-identifier", "alice")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.loginUser).toHaveBeenCalledTimes(1)
    expect(mocks.loginUser).toHaveBeenCalledWith({
      identifier: "alice",
      password: "SecretPass1",
    })
  })

  it("submits an email address through the identifier payload", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "alice", role: "STUDENT" } })
    render()
    setInput("#login-identifier", "alice@example.com")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.loginUser).toHaveBeenCalledWith({
      identifier: "alice@example.com",
      password: "SecretPass1",
    })
  })

  it("trims surrounding whitespace from the identifier", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "alice", role: "STUDENT" } })
    render()
    setInput("#login-identifier", "  alice  ")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.loginUser).toHaveBeenCalledWith({
      identifier: "alice",
      password: "SecretPass1",
    })
  })

  it("does not transform identifier casing", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "alice", role: "STUDENT" } })
    render()
    setInput("#login-identifier", "ALICE@Example.COM")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.loginUser).toHaveBeenCalledWith({
      identifier: "ALICE@Example.COM",
      password: "SecretPass1",
    })
  })

  it("blocks submit when the identifier is empty", async () => {
    render()
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.loginUser).not.toHaveBeenCalled()
    expect(container.textContent).toContain("Please enter your username or email address.")
  })

  it("blocks submit when the password is empty", async () => {
    render()
    setInput("#login-identifier", "alice")
    submit()
    await settle()
    expect(mocks.loginUser).not.toHaveBeenCalled()
    expect(container.textContent).toContain("Please enter your password.")
  })

  it("shows the backend error message for invalid credentials", async () => {
    mocks.loginUser.mockRejectedValue({
      response: { data: { message: "Invalid username or password" } },
    })
    render()
    setInput("#login-identifier", "alice")
    setInput("#login-password", "wrong")
    submit()
    await settle()
    expect(container.textContent).toContain("Invalid username or password")
  })

  it("toggles the password visibility", async () => {
    render()
    const passwordInput = container.querySelector("#login-password")
    expect(passwordInput.type).toBe("password")
    const toggle = container.querySelector('button[aria-label="Show password"]')
    expect(toggle).not.toBeNull()
    act(() => toggle.dispatchEvent(new MouseEvent("click", { bubbles: true })))
    expect(container.querySelector("#login-password").type).toBe("text")
    const hideToggle = container.querySelector('button[aria-label="Hide password"]')
    act(() => hideToggle.dispatchEvent(new MouseEvent("click", { bubbles: true })))
    expect(container.querySelector("#login-password").type).toBe("password")
  })

  it("keeps Remember me and Forgot password", () => {
    render()
    expect(container.textContent).toContain("Remember me")
    expect(container.textContent).toContain("Forgot password?")
    expect(container.querySelector('input[name="rememberMe"]')).not.toBeNull()
  })

  it("renders the Google OAuth button when available", async () => {
    mocks.getOAuthProviders.mockResolvedValue({ google: true, github: false })
    render()
    await settle()
    expect(container.textContent).toContain("Continue with Google")
  })

  it("renders the GitHub OAuth button when available", async () => {
    mocks.getOAuthProviders.mockResolvedValue({ google: false, github: true })
    render()
    await settle()
    expect(container.textContent).toContain("Continue with GitHub")
  })

  it("stores the session and navigates after a successful login", async () => {
    mocks.loginUser.mockResolvedValue({
      status: 200,
      data: { token: "jwt", username: "alice", role: "STUDENT" },
    })
    render()
    setInput("#login-identifier", "alice")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.login).toHaveBeenCalledWith({
      token: "jwt",
      username: "alice",
      role: "STUDENT",
    })
    expect(mocks.navigate).toHaveBeenCalledWith("/dashboard")
  })
})

describe("Login account type selection", () => {
  function selectAccountType(type) {
    act(() => container.querySelector(`#account-type-${type}`)
      .dispatchEvent(new MouseEvent("click", { bubbles: true })))
  }

  it("defaults to Student and exposes both account types", () => {
    render()
    expect(container.querySelector("#account-type-student").getAttribute("aria-checked")).toBe("true")
    expect(container.querySelector("#account-type-trainer").getAttribute("aria-checked")).toBe("false")
    expect(container.textContent).toContain("Student")
    expect(container.textContent).toContain("Trainer")
  })

  it("rejects a non-trainer account when Trainer is selected", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "alice", role: "STUDENT" } })
    render()
    selectAccountType("trainer")
    setInput("#login-identifier", "alice")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.login).not.toHaveBeenCalled()
    expect(mocks.navigate).not.toHaveBeenCalled()
    expect(container.textContent).toContain("not registered as a Trainer")
  })

  it("rejects a trainer account when Student is selected", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "tina", role: "TRAINER" } })
    render()
    setInput("#login-identifier", "tina")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.login).not.toHaveBeenCalled()
    expect(container.textContent).toContain("This is a Trainer account")
  })

  it("routes a trainer to the trainer dashboard when Trainer is selected", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "tina", role: "TRAINER" } })
    render()
    selectAccountType("trainer")
    setInput("#login-identifier", "tina")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.login).toHaveBeenCalled()
    expect(mocks.navigate).toHaveBeenCalledWith("/trainer/dashboard")
  })

  it("routes an ADMIN account to the admin dashboard regardless of toggle selection", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "admin", role: "ADMIN" } })
    render()
    setInput("#login-identifier", "admin")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.navigate).toHaveBeenCalledWith("/admin/dashboard")
  })

  it("never routes unknown or obsolete roles to the removed workspace selector", async () => {
    mocks.loginUser.mockResolvedValue({ status: 200, data: { token: "t", username: "legacy", role: "LEGACY_ROLE" } })
    render()
    setInput("#login-identifier", "legacy")
    setInput("#login-password", "SecretPass1")
    submit()
    await settle()
    expect(mocks.navigate).toHaveBeenCalledWith("/")
  })
})
