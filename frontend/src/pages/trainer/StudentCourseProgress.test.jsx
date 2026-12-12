/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({ getStudentCourseProgress: vi.fn() }))

vi.mock("../../api/trainerCourseStudentsApi", () => ({
  getStudentCourseProgress: mocks.getStudentCourseProgress,
}))

import StudentCourseProgress from "./StudentCourseProgress"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function progressFixture() {
  return {
    student: { id: 11, username: "alice", email: "alice@example.com", joinedAt: "2026-01-01T00:00:00" },
    enrollment: { enrolled: true, enrolledAt: null, xpEarned: 20, currentLessonId: 102, lastProgressAt: "2026-12-10T10:00:00" },
    progress: { totalLessons: 4, completedLessons: 2, remainingLessons: 2, progressPercent: 50, status: "IN_PROGRESS" },
    modules: [
      { moduleId: 1, moduleName: "Module One", moduleOrder: 0, lessons: [
        { lessonId: 101, title: "Intro", lessonOrder: 0, completed: true, current: false, estimatedMinutes: 10 },
        { lessonId: 102, title: "Variables", lessonOrder: 1, completed: false, current: true, estimatedMinutes: 15 },
      ] },
      { moduleId: 2, moduleName: "Module Two", moduleOrder: 1, lessons: [
        { lessonId: 103, title: "Loops", lessonOrder: 0, completed: true, current: false, estimatedMinutes: 20 },
        { lessonId: 104, title: "Functions", lessonOrder: 1, completed: false, current: false, estimatedMinutes: 25 },
      ] },
    ],
  }
}

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/trainer/courses/java-foundations/students/11"]}>
      <Routes>
        <Route path="/trainer/courses/:slug/students/:studentId" element={<StudentCourseProgress />} />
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

beforeEach(() => {
  vi.clearAllMocks()
  mocks.getStudentCourseProgress.mockResolvedValue({ data: progressFixture() })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("StudentCourseProgress", () => {
  it("renders the overview and module-wise progress", async () => {
    render()
    await settle()
    expect(mocks.getStudentCourseProgress).toHaveBeenCalledWith("java-foundations", "11")
    expect(container.textContent).toContain("alice")
    expect(container.textContent).toContain("50%")
    expect(container.textContent).toContain("Module One")
    expect(container.textContent).toContain("Module Two")
    expect(container.textContent).toContain("Variables")
    expect(container.textContent).toContain("Current")
    expect(container.textContent).toContain("Completed")
    expect(container.textContent).toContain("Not started")
  })

  it("does not fabricate an enrollment date", async () => {
    render()
    await settle()
    expect(container.textContent).toContain("Enrollment date")
    expect(container.textContent).toContain("Not recorded")
  })

  it("shows the API error for unauthorized access", async () => {
    mocks.getStudentCourseProgress.mockRejectedValue({
      response: { data: { message: "You do not have access to this course" } },
    })
    render()
    await settle()
    expect(container.textContent).toContain("You do not have access to this course")
  })
})
