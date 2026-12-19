/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  listTrainerAssignments: vi.fn(),
  createTrainerAssignment: vi.fn(),
  updateTrainerAssignment: vi.fn(),
  publishTrainerAssignment: vi.fn(),
  archiveTrainerAssignment: vi.fn(),
  getCurriculum: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/assignmentApi", () => ({
  listTrainerAssignments: mocks.listTrainerAssignments,
  createTrainerAssignment: mocks.createTrainerAssignment,
  updateTrainerAssignment: mocks.updateTrainerAssignment,
  publishTrainerAssignment: mocks.publishTrainerAssignment,
  archiveTrainerAssignment: mocks.archiveTrainerAssignment,
}))
vi.mock("../../api/curriculumApi", () => ({ getCurriculum: mocks.getCurriculum }))
vi.mock("../../context/ToastContext", () => ({ useToast: () => ({ showToast: mocks.showToast }) }))

import TrainerAssignments from "./TrainerAssignments"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

const ASSIGNMENT = {
  id: 1, title: "Essay", description: "Write an essay", instructions: "Be clear",
  maxMarks: 10, passingMarks: 5, allowedSubmissionTypes: "TEXT", status: "DRAFT",
  maxAttempts: 1, submissionCount: 0, gradedCount: 0, pendingCount: 0,
}

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/trainer/courses/java-foundations/assignments"]}>
      <Routes>
        <Route path="/trainer/courses/:slug/assignments" element={<TrainerAssignments />} />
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
  const prototype = input.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype
  const setter = Object.getOwnPropertyDescriptor(prototype, "value").set
  act(() => {
    setter.call(input, value)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
}

function submitForm() {
  act(() => container.querySelector("form").dispatchEvent(new Event("submit", { bubbles: true, cancelable: true })))
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.listTrainerAssignments.mockResolvedValue({ data: [ASSIGNMENT] })
  mocks.createTrainerAssignment.mockResolvedValue({ data: {} })
  mocks.publishTrainerAssignment.mockResolvedValue({ data: {} })
  mocks.getCurriculum.mockResolvedValue({ data: { modules: [] } })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("TrainerAssignments", () => {
  it("renders the trainer's assignments", async () => {
    render()
    await settle()
    expect(mocks.listTrainerAssignments).toHaveBeenCalledWith("java-foundations")
    expect(container.textContent).toContain("Essay")
    expect(container.textContent).toContain("DRAFT")
  })

  it("shows the empty state", async () => {
    mocks.listTrainerAssignments.mockResolvedValue({ data: [] })
    render()
    await settle()
    expect(container.textContent).toContain("No assignments yet")
  })

  it("shows the API error", async () => {
    mocks.listTrainerAssignments.mockRejectedValue({ response: { data: { message: "You do not have access to this course" } } })
    render()
    await settle()
    expect(container.textContent).toContain("You do not have access to this course")
  })

  it("creates an assignment", async () => {
    render()
    await settle()
    clickByText("+ Create assignment")
    setInput("#assignment-title", "New assignment")
    setInput("#assignment-description", "Description")
    submitForm()
    await settle()
    expect(mocks.createTrainerAssignment).toHaveBeenCalledTimes(1)
    expect(mocks.createTrainerAssignment.mock.calls[0][0]).toBe("java-foundations")
    expect(mocks.createTrainerAssignment.mock.calls[0][1]).toMatchObject({
      title: "New assignment", description: "Description", maxMarks: 10, passingMarks: 5,
      allowedSubmissionTypes: "TEXT,CODE,LINK",
    })
  })

  it("publishes a draft assignment after confirmation", async () => {
    render()
    await settle()
    clickByText("Publish")
    const dialog = container.querySelector('[role="dialog"]')
    expect(dialog).not.toBeNull()
    act(() => dialog.querySelectorAll("button")[1].dispatchEvent(new MouseEvent("click", { bubbles: true })))
    await settle()
    expect(mocks.publishTrainerAssignment).toHaveBeenCalledWith("java-foundations", 1, true)
  })

  it("shows a save error from the backend", async () => {
    mocks.createTrainerAssignment.mockRejectedValue({ response: { data: { message: "Passing marks cannot exceed the maximum marks" } } })
    render()
    await settle()
    clickByText("+ Create assignment")
    setInput("#assignment-title", "Bad")
    setInput("#assignment-description", "Bad")
    submitForm()
    await settle()
    expect(container.textContent).toContain("Passing marks cannot exceed the maximum marks")
  })
})
