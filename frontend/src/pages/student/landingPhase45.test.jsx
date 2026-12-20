/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

import Landing from "./Landing"
import { AuthProvider } from "../../context/AuthContext"
import { ThemeProvider } from "../../context/ThemeContext"
import * as courseApi from "../../api/courseApi"
import * as problemApi from "../../api/problemApi"

vi.mock("../../api/courseApi", () => ({ getCourses: vi.fn() }))
vi.mock("../../api/problemApi", () => ({ getProblems: vi.fn() }))

let container
let root

beforeEach(() => {
  localStorage.setItem("srhcodeverse_token", "mock")
  localStorage.setItem("srhcodeverse_username", "demo")
  localStorage.setItem("srhcodeverse_role", "STUDENT")
  courseApi.getCourses.mockResolvedValue({ data: [] })
  problemApi.getProblems.mockResolvedValue({ data: [] })
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter>
      <ThemeProvider>
        <AuthProvider>
          <Landing />
        </AuthProvider>
      </ThemeProvider>
    </MemoryRouter>
  ))
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.clearAllMocks()
})

describe("Mobile homepage Popular Courses", () => {
  it("uses a padded section container with a balanced heading and View All link", () => {
    const section = container.querySelector(".cv-home-courses")
    expect(section).toBeTruthy()
    expect(section.className).toContain("max-w-[1280px]")
    const heading = [...section.querySelectorAll("h2")].find((h) => h.textContent.includes("Popular Courses"))
    expect(heading).toBeTruthy()
    expect(heading.textContent).toBe("Popular Courses")
    const viewAll = [...section.querySelectorAll("a")].find((a) => a.textContent.includes("View All Courses"))
    expect(viewAll?.getAttribute("href")).toBe("/courses")
  })

  it("renders eight compact course cards in exact order with grouped content and aligned actions", () => {
    const cards = [...container.querySelectorAll(".cv-home-course-card")]
    expect(cards.length).toBe(8)
    expect(cards.map((c) => c.querySelector("h3").textContent)).toEqual([
      "Java",
      "Python",
      "JavaScript",
      "React",
      "Manual Testing with AI",
      "Selenium Automation Testing",
      "Spring Boot",
      "Web Development",
    ])
    expect(cards[4].getAttribute("href")).toBe("/courses/manual-testing-with-ai")
    expect(cards[4].textContent).toContain("Testing track")
    expect(cards[5].getAttribute("href")).toBe("/courses/selenium-automation-testing")
    expect(cards[5].textContent).toContain("Automation track")
    for (const card of cards) {
      expect(card.className).toContain("flex")
      expect(card.className).toContain("flex-col")
      expect(card.className).toContain("p-4")
      expect(card.querySelector("h3")).toBeTruthy()
      expect(card.textContent).toMatch(/track/)
      expect(card.querySelector("a[aria-label], svg")).toBeTruthy()
    }
  })
})
