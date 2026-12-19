/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, useLocation } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it } from "vitest"

import Navbar from "./Navbar"
import { AuthProvider } from "../../context/AuthContext"
import { ThemeProvider } from "../../context/ThemeContext"

let container
let root

function LocationProbe() {
  const location = useLocation()
  return <span data-testid="location">{location.pathname}</span>
}

function renderNav(path = "/") {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={[path]}>
      <ThemeProvider>
        <AuthProvider>
          <Navbar />
          <LocationProbe />
        </AuthProvider>
      </ThemeProvider>
    </MemoryRouter>
  ))
  return container
}

async function settle() {
  await act(async () => { await Promise.resolve() })
}

const inlineLinks = (c) => [...c.querySelectorAll(".cv-nav-inline-link")]
const moreButton = (c) => c.querySelector(".cv-nav-more-trigger")

beforeEach(() => {
  localStorage.setItem("srhcodeverse_token", "mock")
  localStorage.setItem("srhcodeverse_username", "demo")
  localStorage.setItem("srhcodeverse_role", "STUDENT")
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
})

describe("Compact navigation and inline More expansion", () => {
  it("shows four primary links and a collapsed More control", async () => {
    const c = renderNav()
    await settle()
    expect([...c.querySelectorAll(".cv-nav-primary > .cv-nav-link")].map((a) => a.textContent.trim()))
      .toEqual(["Home", "Courses", "Practice", "Jobs", "Live Arena"])
    expect(moreButton(c).textContent.trim()).toBe("More")
    expect(moreButton(c).getAttribute("aria-expanded")).toBe("false")
    expect(c.querySelector(".cv-nav-inline-links").className).not.toContain("is-open")
    expect(c.textContent).not.toContain("Less")
  })

  it("hides More while expanded and restores it after Escape collapses the links", async () => {
    const c = renderNav()
    await settle()
    const toggle = moreButton(c)
    expect(toggle.textContent.trim()).toBe("More")

    act(() => toggle.click())
    await settle()
    expect(c.querySelector(".cv-nav-inline-links").className).toContain("is-open")
    expect(moreButton(c)).toBeNull()
    expect(c.querySelector(".cv-nav-primary").getAttribute("aria-expanded")).toBe("true")
    expect(inlineLinks(c).map((a) => a.textContent.trim())).toEqual([
      "Interview Arena", "Learning Path", "Analytics", "Roadmap", "Certificates", "Leaderboard",
    ])
    expect(c.textContent).not.toContain("Less")

    act(() => document.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape", bubbles: true })))
    await settle()
    expect(c.querySelector(".cv-nav-inline-links").className).not.toContain("is-open")
    expect(moreButton(c).textContent.trim()).toBe("More")
    expect(c.querySelector(".cv-nav-primary").getAttribute("aria-expanded")).toBe("false")
    expect(c.textContent).not.toContain("Less")
  })

  it("collapses expanded links when the navigation area is clicked away from a link", async () => {
    const c = renderNav()
    await settle()
    act(() => moreButton(c).click())
    await settle()
    expect(c.querySelector(".cv-nav-inline-links").className).toContain("is-open")
    act(() => c.querySelector(".cv-nav-primary").click())
    await settle()
    expect(c.querySelector(".cv-nav-inline-links").className).not.toContain("is-open")
    expect(moreButton(c).textContent.trim()).toBe("More")
  })

  it("never renders a separate Less control", async () => {
    const c = renderNav()
    await settle()
    act(() => moreButton(c).click())
    await settle()
    expect([...c.querySelectorAll("button")].filter((b) => b.textContent.trim() === "Less").length).toBe(0)
  })

  it("navigates through every expanded route and collapses after selection", async () => {
    const c = renderNav()
    await settle()
    const expected = {
      "Interview Arena": "/interview-arena",
      "Learning Path": "/learning-path",
      "Analytics": "/analytics",
      "Roadmap": "/roadmap",
      "Certificates": "/certificates",
      "Leaderboard": "/leaderboard",
    }
    for (const [label, path] of Object.entries(expected)) {
      act(() => moreButton(c).click())
      const link = inlineLinks(c).find((a) => a.textContent.trim() === label)
      expect(link, "missing route " + label).toBeTruthy()
      act(() => link.click())
      await settle()
      expect(c.querySelector('[data-testid="location"]').textContent).toBe(path)
      expect(c.querySelector(".cv-nav-inline-links").className).not.toContain("is-open")
    }
  })

  it("highlights the active route and the More control on a secondary route", async () => {
    const c = renderNav("/analytics")
    await settle()
    expect(moreButton(c).className).toContain("active")
    const active = inlineLinks(c).filter((a) => a.className.includes("active"))
      .map((a) => a.textContent.trim())
    expect(active).toEqual(["Analytics"])
  })

  it("closes the expanded navigation on Escape", async () => {
    const c = renderNav()
    await settle()
    act(() => moreButton(c).click())
    expect(c.querySelector(".cv-nav-inline-links").className).toContain("is-open")
    act(() => document.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape", bubbles: true })))
    await settle()
    expect(c.querySelector(".cv-nav-inline-links").className).not.toContain("is-open")
  })

  it("preserves global search, theme switch, notifications and profile", async () => {
    const c = renderNav()
    await settle()
    expect(c.querySelector('input[aria-label="Search courses, problems, skills"]')).toBeTruthy()
    expect(c.querySelector('[aria-label="Switch to dark theme"], [aria-label="Switch to light theme"]')).toBeTruthy()
    expect(c.querySelector('[aria-label="Notifications"]')).toBeTruthy()
    expect(c.querySelector(".cv-profile-trigger")).toBeTruthy()
    act(() => c.querySelector(".cv-profile-trigger").click())
    expect(c.textContent).toContain("Workspaces")
  })

  it("shows the complete profile name without truncation and compact menu items", async () => {
    const c = renderNav()
    await settle()
    const name = c.querySelector(".cv-profile-name")
    expect(name.textContent).toBe("demo")
    expect(name.className).not.toContain("truncate")
    act(() => c.querySelector(".cv-profile-trigger").click())
    await settle()
    const items = [...c.querySelectorAll(".cv-user-menu-item")]
    expect(items.map((item) => item.textContent.trim())).toEqual([
      "Dashboard", "Career Dashboard", "Saved Jobs", "My Resumes", "Career Profile",
      "Profile", "My Submissions", "Notifications",
      "Workspaces", "Developer Analytics", "Settings", "Logout",
    ])
    for (const item of items) expect(item.querySelector("svg")).toBeTruthy()
  })

  it("uses compact Login and Sign Up buttons for anonymous visitors", async () => {
    localStorage.removeItem("srhcodeverse_token")
    localStorage.removeItem("srhcodeverse_username")
    localStorage.removeItem("srhcodeverse_role")
    const c = renderNav()
    await settle()
    const login = [...c.querySelectorAll("a")].find((a) => a.textContent.trim() === "Login")
    const signup = [...c.querySelectorAll("a")].find((a) => a.textContent.trim() === "Sign Up")
    expect(login?.getAttribute("href")).toBe("/login")
    expect(signup?.getAttribute("href")).toBe("/register")
    expect(login.className).toContain("cv-nav-auth-btn")
    expect(signup.className).toContain("cv-nav-auth-btn")
  })

  it("keeps theme and notifications reachable in the mobile drawer", async () => {
    const c = renderNav()
    await settle()
    expect(c.querySelectorAll('[aria-label^="Switch to"]').length).toBeGreaterThanOrEqual(1)
    expect(c.querySelectorAll('[aria-label="Notifications"]').length).toBeGreaterThanOrEqual(1)
  })

  it("groups navigation behind the animated mobile hamburger menu", async () => {
    const c = renderNav()
    await settle()
    const trigger = c.querySelector('[aria-label="Open menu"]')
    expect(trigger).toBeTruthy()
    act(() => trigger.click())
    await settle()
    const menu = c.querySelector(".cv-mobile-nav")
    expect(menu.className).toContain("is-open")
    const labels = [...menu.querySelectorAll("a")].map((a) => a.textContent.trim())
    expect(labels).toContain("Interview Arena")
    expect(labels).toContain("Leaderboard")
    expect(labels).toContain("My Submissions")
    expect(labels).toContain("Workspaces")
    const headings = [...menu.querySelectorAll(".cv-mobile-nav-heading")].map((h) => h.textContent.trim())
    expect(headings).toEqual(["Explore", "More"])
    expect(document.body.style.overflow).toBe("hidden")
    act(() => c.querySelector('[aria-label="Close menu"]').click())
    await settle()
    expect(c.querySelector(".cv-mobile-nav").className).not.toContain("is-open")
    expect(document.body.style.overflow).not.toBe("hidden")
  })
})
