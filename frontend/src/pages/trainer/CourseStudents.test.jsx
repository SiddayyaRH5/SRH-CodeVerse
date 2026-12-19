/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  listCourseStudents: vi.fn(),
  enrollCourseStudent: vi.fn(),
  removeCourseStudent: vi.fn(),
  exportCourseStudents: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/trainerCourseStudentsApi", () => ({
  listCourseStudents: mocks.listCourseStudents,
  enrollCourseStudent: mocks.enrollCourseStudent,
  removeCourseStudent: mocks.removeCourseStudent,
  exportCourseStudents: mocks.exportCourseStudents,
}))

vi.mock("../../context/ToastContext", () => ({
  useToast: () => ({ showToast: mocks.showToast }),
}))

import CourseStudents from "./CourseStudents"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function pageFixture() {
  return {
    items: [
      { id: 11, username: "alice", email: "alice@example.com", completedLessons: 2, totalLessons: 4, progressPercent: 50, status: "IN_PROGRESS", currentLessonId: 3, currentLessonTitle: "Lesson 3", lastProgressAt: "2026-12-10T10:00:00", xpEarned: 20 },
    ],
    page: 0, size: 10, total: 1, totalPages: 1,
    stats: { totalStudents: 1, started: 1, completed: 0, notStarted: 0, averageCompletionPercent: 50 },
  }
}

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/trainer/courses/java-foundations/students"]}>
      <Routes>
        <Route path="/trainer/courses/:slug/students" element={<CourseStudents />} />
      </Routes>
    </MemoryRouter>
  ))
}

async function settle() {
  await act(async () => {
    await Promise.resolve()
    await Promise.resolve()
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
}

function clickByText(text) {
  const element = [...container.querySelectorAll("button")].find((candidate) => candidate.textContent.trim() === text)
  act(() => element.dispatchEvent(new MouseEvent("click", { bubbles: true })))
}

function setInput(selector, value) {
  const input = container.querySelector(selector)
  const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set
  act(() => {
    setter.call(input, value)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.listCourseStudents.mockResolvedValue({ data: pageFixture() })
  mocks.enrollCourseStudent.mockResolvedValue({ data: {} })
  mocks.removeCourseStudent.mockResolvedValue({ data: {} })
  mocks.exportCourseStudents.mockResolvedValue({ data: "Username,Email\n" })
  URL.createObjectURL = vi.fn(() => "blob:mock")
  URL.revokeObjectURL = vi.fn()
  vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => {})
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  delete URL.createObjectURL
  delete URL.revokeObjectURL
  vi.restoreAllMocks()
})

describe("CourseStudents", () => {
  it("renders summary statistics and enrolled students", async () => {
    render()
    await settle()
    expect(mocks.listCourseStudents).toHaveBeenCalledWith("java-foundations", expect.objectContaining({ page: 0, size: 10, status: "ALL" }))
    expect(container.textContent).toContain("alice")
    expect(container.textContent).toContain("alice@example.com")
    expect(container.textContent).toContain("50%")
    expect(container.textContent).toContain("Avg completion")
    expect(container.textContent).toContain("IN_PROGRESS")
  })

  it("shows the empty state", async () => {
    mocks.listCourseStudents.mockResolvedValue({
      data: { items: [], page: 0, size: 10, total: 0, totalPages: 0, stats: { totalStudents: 0, started: 0, completed: 0, notStarted: 0, averageCompletionPercent: 0 } },
    })
    render()
    await settle()
    expect(container.textContent).toContain("No students found")
  })

  it("shows the API error", async () => {
    mocks.listCourseStudents.mockRejectedValue({ response: { data: { message: "You do not have access to this course" } } })
    render()
    await settle()
    expect(container.textContent).toContain("You do not have access to this course")
  })

  it("searches students", async () => {
    render()
    await settle()
    setInput('[aria-label="Search students"]', "ali")
    clickByText("Search")
    await settle()
    expect(mocks.listCourseStudents).toHaveBeenLastCalledWith("java-foundations", expect.objectContaining({ search: "ali", page: 0 }))
  })

  it("filters by status", async () => {
    render()
    await settle()
    clickByText("COMPLETED")
    await settle()
    expect(mocks.listCourseStudents).toHaveBeenLastCalledWith("java-foundations", expect.objectContaining({ status: "COMPLETED", page: 0 }))
  })

  it("enrolls a student", async () => {
    render()
    await settle()
    setInput("#enroll-identifier", "bob")
    act(() => container.querySelector("#enroll-identifier").closest("form")
      .dispatchEvent(new Event("submit", { bubbles: true, cancelable: true })))
    await settle()
    expect(mocks.enrollCourseStudent).toHaveBeenCalledWith("java-foundations", "bob")
  })

  it("removes an enrollment after confirmation", async () => {
    render()
    await settle()
    clickByText("Remove")
    const dialog = container.querySelector('[role="dialog"]')
    act(() => dialog.querySelectorAll("button")[1].dispatchEvent(new MouseEvent("click", { bubbles: true })))
    await settle()
    expect(mocks.removeCourseStudent).toHaveBeenCalledWith("java-foundations", 11)
  })

  it("shows the backend reason when removal is blocked", async () => {
    mocks.removeCourseStudent.mockRejectedValue({
      response: { data: { message: "This enrollment has learning, payment or certificate records and cannot be removed." } },
    })
    render()
    await settle()
    clickByText("Remove")
    const dialog = container.querySelector('[role="dialog"]')
    act(() => dialog.querySelectorAll("button")[1].dispatchEvent(new MouseEvent("click", { bubbles: true })))
    await settle()
    expect(container.textContent).toContain("cannot be removed")
  })

  it("exports the course student report", async () => {
    render()
    await settle()
    clickByText("Export CSV")
    await settle()
    expect(mocks.exportCourseStudents).toHaveBeenCalledWith("java-foundations")
    expect(URL.createObjectURL).toHaveBeenCalled()
  })
})
