/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  listTrainerCourses: vi.fn(),
  publishTrainerCourse: vi.fn(),
  archiveTrainerCourse: vi.fn(),
  deleteTrainerCourse: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/trainerCourseApi", () => ({
  listTrainerCourses: mocks.listTrainerCourses,
  publishTrainerCourse: mocks.publishTrainerCourse,
  archiveTrainerCourse: mocks.archiveTrainerCourse,
  deleteTrainerCourse: mocks.deleteTrainerCourse,
}))

vi.mock("../../context/ToastContext", () => ({
  useToast: () => ({ showToast: mocks.showToast }),
}))

import TrainerCourses from "./TrainerCourses"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

const COURSES = [
  { id: 1, slug: "java-foundations", title: "Java Foundations", shortDescription: "Learn Java", category: "Java", status: "PUBLISHED", courseType: "FREE", lessonCount: 12, enrolledStudents: 4, problemCount: 3 },
  { id: 2, slug: "spring-basics", title: "Spring Basics", shortDescription: "Learn Spring", category: "Spring", status: "DRAFT", courseType: "PAID", price: 399, currency: "INR", lessonCount: 5, enrolledStudents: 0, problemCount: 1 },
]

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter><TrainerCourses /></MemoryRouter>
  ))
}

async function settle() {
  await act(async () => {
    await Promise.resolve()
    await Promise.resolve()
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
}

function clickButton(label) {
  const button = [...container.querySelectorAll("button")]
    .find((candidate) => candidate.textContent.trim() === label)
  act(() => button.dispatchEvent(new MouseEvent("click", { bubbles: true })))
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.listTrainerCourses.mockResolvedValue({ data: { items: COURSES, total: 2 } })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("TrainerCourses", () => {
  it("renders the trainer's courses with status badges", async () => {
    render()
    await settle()
    expect(container.textContent).toContain("Java Foundations")
    expect(container.textContent).toContain("Spring Basics")
    expect(container.textContent).toContain("PUBLISHED")
    expect(container.textContent).toContain("DRAFT")
    expect(container.textContent).toContain("4 students")
  })

  it("shows the empty state when the trainer has no courses", async () => {
    mocks.listTrainerCourses.mockResolvedValue({ data: { items: [], total: 0 } })
    render()
    await settle()
    expect(container.textContent).toContain("No courses yet")
  })

  it("shows the API error message", async () => {
    mocks.listTrainerCourses.mockRejectedValue({ response: { data: { message: "Access denied" } } })
    render()
    await settle()
    expect(container.textContent).toContain("Access denied")
  })

  it("requests the selected status filter", async () => {
    render()
    await settle()
    clickButton("DRAFT")
    await settle()
    expect(mocks.listTrainerCourses).toHaveBeenLastCalledWith({ status: "DRAFT" })
  })

  it("publishes a draft course after confirmation", async () => {
    mocks.publishTrainerCourse.mockResolvedValue({ data: {} })
    render()
    await settle()
    clickButton("Publish")
    const dialog = container.querySelector('[role="dialog"]')
    expect(dialog).not.toBeNull()
    act(() => dialog.querySelectorAll("button")[1]
      .dispatchEvent(new MouseEvent("click", { bubbles: true })))
    await settle()
    expect(mocks.publishTrainerCourse).toHaveBeenCalledWith("spring-basics", true)
  })
})
