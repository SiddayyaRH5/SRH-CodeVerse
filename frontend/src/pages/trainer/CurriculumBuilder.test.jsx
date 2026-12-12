/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  getCurriculum: vi.fn(),
  createModule: vi.fn(),
  updateModule: vi.fn(),
  deleteModule: vi.fn(),
  createLesson: vi.fn(),
  updateLesson: vi.fn(),
  deleteLesson: vi.fn(),
  reorderCurriculum: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/curriculumApi", () => ({
  getCurriculum: mocks.getCurriculum,
  createModule: mocks.createModule,
  updateModule: mocks.updateModule,
  deleteModule: mocks.deleteModule,
  createLesson: mocks.createLesson,
  updateLesson: mocks.updateLesson,
  deleteLesson: mocks.deleteLesson,
  reorderCurriculum: mocks.reorderCurriculum,
}))

vi.mock("../../context/ToastContext", () => ({
  useToast: () => ({ showToast: mocks.showToast }),
}))

import CurriculumBuilder from "./CurriculumBuilder"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function curriculumFixture() {
  return {
    courseSlug: "java-foundations",
    courseTitle: "Java Foundations",
    courseStatus: "DRAFT",
    totalLessons: 2,
    modules: [
      {
        id: 1, title: "Module A", description: "Intro", order: 0, lessonCount: 2,
        lessons: [
          { id: 11, moduleId: 1, title: "Lesson A1", description: "d", type: "TEXT", order: 0, estimatedMinutes: 10 },
          { id: 12, moduleId: 1, title: "Lesson A2", description: "d", type: "VIDEO", order: 1 },
        ],
      },
      { id: 2, title: "Module B", description: "", order: 1, lessonCount: 0, lessons: [] },
    ],
  }
}

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/trainer/courses/java-foundations/curriculum"]}>
      <Routes>
        <Route path="/trainer/courses/:slug/curriculum" element={<CurriculumBuilder />} />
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

function click(element) {
  act(() => element.dispatchEvent(new MouseEvent("click", { bubbles: true })))
}

function clickByText(text, selector = "button") {
  const element = [...container.querySelectorAll(selector)]
    .find((candidate) => candidate.textContent.trim() === text)
  click(element)
}

function clickByLabel(label) {
  const element = container.querySelector(`[aria-label="${label}"]`)
  click(element)
  return element
}

function setInput(selector, value) {
  const input = container.querySelector(selector)
  const prototype = input.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype
  const setter = Object.getOwnPropertyDescriptor(prototype, "value").set
  act(() => {
    setter.call(input, value)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
}

function setSelect(selector, value) {
  const select = container.querySelector(selector)
  const setter = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, "value").set
  act(() => {
    setter.call(select, value)
    select.dispatchEvent(new Event("change", { bubbles: true }))
  })
}

function submitFirstForm() {
  act(() => container.querySelector("form").dispatchEvent(
    new Event("submit", { bubbles: true, cancelable: true })))
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.getCurriculum.mockResolvedValue({ data: curriculumFixture() })
  mocks.createModule.mockResolvedValue({ data: {} })
  mocks.createLesson.mockResolvedValue({ data: {} })
  mocks.deleteLesson.mockResolvedValue({ data: {} })
  mocks.reorderCurriculum.mockResolvedValue({ data: {} })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("CurriculumBuilder", () => {
  it("loads and renders the curriculum", async () => {
    render()
    await settle()
    expect(mocks.getCurriculum).toHaveBeenCalledWith("java-foundations")
    expect(container.textContent).toContain("Java Foundations")
    expect(container.textContent).toContain("Module A")
    expect(container.textContent).toContain("Lesson A1")
    expect(container.textContent).toContain("2 lessons")
  })

  it("shows the empty state when there are no modules", async () => {
    mocks.getCurriculum.mockResolvedValue({
      data: { courseSlug: "java-foundations", courseTitle: "Java Foundations", courseStatus: "DRAFT", totalLessons: 0, modules: [] },
    })
    render()
    await settle()
    expect(container.textContent).toContain("No modules yet")
  })

  it("shows the API error message", async () => {
    mocks.getCurriculum.mockRejectedValue({ response: { data: { message: "You do not have access to this course" } } })
    render()
    await settle()
    expect(container.textContent).toContain("You do not have access to this course")
  })

  it("creates a module", async () => {
    render()
    await settle()
    clickByText("+ Add module")
    setInput("#module-title", "New module")
    submitFirstForm()
    await settle()
    expect(mocks.createModule).toHaveBeenCalledWith("java-foundations", { title: "New module", description: "" })
  })

  it("creates a lesson in the selected module", async () => {
    render()
    await settle()
    clickByText("+ Add lesson")
    setInput("#lesson-title", "New lesson")
    setInput("#lesson-description", "Lesson description")
    submitFirstForm()
    await settle()
    expect(mocks.createLesson).toHaveBeenCalledTimes(1)
    expect(mocks.createLesson.mock.calls[0][0]).toBe("java-foundations")
    expect(mocks.createLesson.mock.calls[0][1]).toMatchObject({ moduleId: 1, title: "New lesson", description: "Lesson description" })
  })

  it("deletes a lesson after confirmation", async () => {
    render()
    await settle()
    clickByLabel("Delete lesson Lesson A1")
    const dialog = container.querySelector('[role="dialog"]')
    expect(dialog).not.toBeNull()
    click(dialog.querySelectorAll("button")[1])
    await settle()
    expect(mocks.deleteLesson).toHaveBeenCalledWith("java-foundations", 11)
  })

  it("keeps the lesson and shows the error when deletion is blocked", async () => {
    mocks.deleteLesson.mockRejectedValue({
      response: { data: { message: "This lesson cannot be deleted because it has student progress records." } },
    })
    render()
    await settle()
    clickByLabel("Delete lesson Lesson A1")
    click(container.querySelector('[role="dialog"]').querySelectorAll("button")[1])
    await settle()
    expect(container.textContent).toContain("student progress records")
    expect(container.textContent).toContain("Lesson A1")
  })

  it("reorders modules through the reorder API", async () => {
    render()
    await settle()
    clickByLabel("Move module Module B up")
    await settle()
    expect(mocks.reorderCurriculum).toHaveBeenCalledWith("java-foundations", {
      moduleIds: [2, 1],
      lessons: [
        { moduleId: 2, lessonIds: [] },
        { moduleId: 1, lessonIds: [11, 12] },
      ],
    })
  })

  it("moves a lesson to another module through the reorder API", async () => {
    render()
    await settle()
    setSelect('[aria-label="Move lesson Lesson A1 to another module"]', "2")
    await settle()
    const payload = mocks.reorderCurriculum.mock.calls[0][1]
    expect(payload.lessons).toEqual([
      { moduleId: 1, lessonIds: [12] },
      { moduleId: 2, lessonIds: [11] },
    ])
  })
})
