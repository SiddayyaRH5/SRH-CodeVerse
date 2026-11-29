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

beforeEach(() => {
  localStorage.setItem("srhcodeverse_token", "mock")
  localStorage.setItem("srhcodeverse_username", "demo")
  localStorage.setItem("srhcodeverse_role", "STUDENT")
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
})

describe("Compact navigation", () => {
  it("shows four primary links and a More dropdown trigger", async () => {
    const c = renderNav()
    await settle()
    expect([...c.querySelectorAll(".cv-nav-link")].map((a) => a.textContent.trim()))
      .toEqual(["Home", "Courses", "Practice", "Live Arena"])
    expect(c.querySelector(".cv-nav-more-trigger").textContent).toContain("More")
    expect(c.querySelectorAll(".cv-nav-more-menu a").length).toBe(0)
  })

  it("moves all six secondary routes into the More dropdown", async () => {
    const c = renderNav()
    await settle()
    act(() => c.querySelector(".cv-nav-more-trigger").click())
    const labels = [...c.querySelectorAll(".cv-nav-more-menu a")].map((a) => a.textContent.trim())
    expect(labels).toEqual([
      "Interview Arena", "Learning Path", "Analytics", "Roadmap", "Certificates", "Leaderboard",
    ])
  })

  it("navigates through More links without losing any route", async () => {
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
      act(() => c.querySelector(".cv-nav-more-trigger").click())
      const link = [...c.querySelectorAll(".cv-nav-more-menu a")]
        .find((a) => a.textContent.trim() === label)
      expect(link, "missing route " + label).toBeTruthy()
      act(() => link.click())
      await settle()
      expect(c.querySelector('[data-testid="location"]').textContent).toBe(path)
    }
  })

  it("highlights the active route and the More trigger when a secondary route is active", async () => {
    const c = renderNav("/analytics")
    await settle()
    expect(c.querySelector(".cv-nav-more-trigger").className).toContain("active")
    act(() => c.querySelector(".cv-nav-more-trigger").click())
    const active = [...c.querySelectorAll(".cv-nav-more-menu a.active")]
      .map((a) => a.textContent.trim())
    expect(active).toEqual(["Analytics"])
  })

  it("closes the More dropdown on Escape", async () => {
    const c = renderNav()
    await settle()
    act(() => c.querySelector(".cv-nav-more-trigger").click())
    expect(c.querySelector(".cv-nav-more-menu")).toBeTruthy()
    act(() => document.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape", bubbles: true })))
    await settle()
    expect(c.querySelector(".cv-nav-more-menu")).toBeNull()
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

  it("groups navigation behind the mobile hamburger menu", async () => {
    const c = renderNav()
    await settle()
    const trigger = c.querySelector('[aria-label="Open menu"]')
    expect(trigger).toBeTruthy()
    act(() => trigger.click())
    await settle()
    const menu = c.querySelector(".cv-mobile-nav")
    expect(menu).toBeTruthy()
    const labels = [...menu.querySelectorAll("a")].map((a) => a.textContent.trim())
    expect(labels).toContain("Interview Arena")
    expect(labels).toContain("Leaderboard")
    expect(labels).toContain("Workspaces")
    act(() => c.querySelector('[aria-label="Close menu"]').click())
    await settle()
    expect(c.querySelector(".cv-mobile-nav")).toBeNull()
  })
})
