/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

import Landing from "./Landing"
import Courses from "./Courses"
import { AuthProvider } from "../../context/AuthContext"
import { ThemeProvider } from "../../context/ThemeContext"
import * as courseApi from "../../api/courseApi"
import * as problemApi from "../../api/problemApi"

vi.mock("../../api/courseApi", () => ({ getCourses: vi.fn() }))
vi.mock("../../api/problemApi", () => ({ getProblems: vi.fn() }))

const IMPORTED = [
  ["java-full-stack-development-with-gen-ai", "Java Full Stack Development with Gen AI", 19],
  ["python-full-stack-development-with-gen-ai", "Python Full Stack Development with Gen AI", 10],
  ["manual-testing-with-ai", "Manual Testing with AI", 11],
  ["selenium-automation-testing", "Selenium Automation Testing", 27],
  ["playwright-with-ai", "Playwright with AI", 14],
  ["advanced-selenium-rest-assured-with-devops-tools", "Advanced selenium/Rest assured with devops tools", 46],
].map(([slug, title, lessonCount]) => ({
  slug,
  title,
  shortDescription: `${title} course description.`,
  lessonCount,
  problemCount: 0,
  estimatedDurationMinutes: 129600,
  courseType: "FREE",
  price: 0,
  currency: "INR",
  paid: false,
  level: "Intermediate",
  category: "Full Stack",
}))

const EXISTING = [
  ["java-programming", "Java Programming", 41],
  ["python-programming", "Python Programming", 40],
  ["javascript", "JavaScript", 41],
  ["html-css", "HTML & CSS", 40],
  ["react-js", "React JS", 40],
  ["spring-boot", "Spring Boot", 40],
].map(([slug, title, lessonCount]) => ({
  slug,
  title,
  shortDescription: `Existing ${title} course.`,
  lessonCount,
  problemCount: 50,
  estimatedDurationMinutes: 1905,
  courseType: "FREE",
  price: 0,
  currency: "INR",
  paid: false,
  level: "Beginner",
  category: "Programming",
}))

let container
let root

async function render(ui) {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  await act(async () => {
    root.render(
      <MemoryRouter>
        <ThemeProvider>
          <AuthProvider>{ui}</AuthProvider>
        </ThemeProvider>
      </MemoryRouter>
    )
  })
  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
}

beforeEach(() => {
  localStorage.setItem("srhcodeverse_token", "mock")
  localStorage.setItem("srhcodeverse_username", "demo")
  localStorage.setItem("srhcodeverse_role", "STUDENT")
  courseApi.getCourses.mockResolvedValue({ data: [...IMPORTED, ...EXISTING] })
  problemApi.getProblems.mockResolvedValue({ data: [] })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.clearAllMocks()
})

describe("Imported training programs integration", () => {
  it("renders imported and existing courses in the existing Homepage Popular Courses section with internal links", async () => {
    await render(<Landing />)

    const section = container.querySelector(".cv-home-courses")
    expect(section).toBeTruthy()
    const cards = [...section.querySelectorAll(".cv-home-course-card")]
    expect(cards.length).toBe(12)

    const hrefs = cards.map((card) => card.getAttribute("href"))
    const expectedCoreOrder = [
      ["java-programming", "Java"],
      ["python-programming", "Python"],
      ["javascript", "JavaScript"],
      ["react-js", "React"],
      ["manual-testing-with-ai", "Manual Testing with AI"],
      ["selenium-automation-testing", "Selenium Automation Testing"],
      ["spring-boot", "Spring Boot"],
      ["html-css", "Web Development"],
    ]
    expectedCoreOrder.forEach(([slug, title], index) => {
      expect(cards[index].querySelector("h3").textContent).toBe(title)
      expect(hrefs[index]).toBe(`/courses/${slug}`)
    })
    for (const course of IMPORTED) {
      expect(hrefs).toContain(`/courses/${course.slug}`)
    }
    expect(new Set(hrefs).size).toBe(hrefs.length)
    for (const card of cards) {
      expect(card.getAttribute("href")).toMatch(/^\/courses\//)
      expect(card.className).toContain("cv-course-card")
      expect(card.className).toContain("flex")
      expect(card.className).toContain("flex-col")
    }
    expect(section.innerHTML.toLowerCase()).not.toContain("kodingtree.com")
    expect(section.querySelectorAll('a[target="_blank"]').length).toBe(0)
  })

  it("renders all six imported courses on the existing Courses page with the shared card layout", async () => {
    await render(<Courses />)

    for (const course of IMPORTED) {
      const links = [...container.querySelectorAll(`a[href="/courses/${course.slug}"]`)]
      expect(links.length).toBe(1)
      expect(links[0].className).toContain("group")
      expect(links[0].className).toContain("rounded-3xl")
      expect(links[0].textContent).toContain(course.title)
    }
    for (const course of EXISTING) {
      expect(container.querySelectorAll(`a[href="/courses/${course.slug}"]`).length).toBe(1)
    }
    expect(container.querySelectorAll('a[target="_blank"]').length).toBe(0)
    expect(container.innerHTML.toLowerCase()).not.toContain("kodingtree.com")
  })
})
