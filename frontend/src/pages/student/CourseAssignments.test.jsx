/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  listStudentAssignments: vi.fn(),
  getStudentAssignment: vi.fn(),
  submitStudentAssignment: vi.fn(),
  getMyAssignmentSubmissions: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/assignmentApi", () => ({
  listStudentAssignments: mocks.listStudentAssignments,
  getStudentAssignment: mocks.getStudentAssignment,
  submitStudentAssignment: mocks.submitStudentAssignment,
  getMyAssignmentSubmissions: mocks.getMyAssignmentSubmissions,
}))
vi.mock("../../context/ToastContext", () => ({ useToast: () => ({ showToast: mocks.showToast }) }))

import CourseAssignments from "./CourseAssignments"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

const SUMMARY = {
  id: 1, title: "Essay", description: "Write an essay", maxMarks: 10, passingMarks: 5,
  deadlineState: "OPEN", attemptsUsed: 0, maxAttempts: 1, allowedSubmissionTypes: "TEXT",
  latestSubmission: null,
}

function detail(overrides = {}) {
  return {
    ...SUMMARY, instructions: "Read carefully", canSubmit: true, resourceReferences: null,
    ...overrides,
  }
}

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/courses/java-foundations/assignments"]}>
      <Routes>
        <Route path="/courses/:slug/assignments" element={<CourseAssignments />} />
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

function clickAssignmentCard(title) {
  const button = [...container.querySelectorAll("button")].find((candidate) => candidate.textContent.includes(title))
  act(() => button.dispatchEvent(new MouseEvent("click", { bubbles: true })))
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
  mocks.listStudentAssignments.mockResolvedValue({ data: [SUMMARY] })
  mocks.getStudentAssignment.mockResolvedValue({ data: detail() })
  mocks.getMyAssignmentSubmissions.mockResolvedValue({ data: [] })
  mocks.submitStudentAssignment.mockResolvedValue({ data: {} })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("CourseAssignments (student)", () => {
  it("lists published assignments", async () => {
    render()
    await settle()
    expect(mocks.listStudentAssignments).toHaveBeenCalledWith("java-foundations")
    expect(container.textContent).toContain("Essay")
    expect(container.textContent).toContain("OPEN")
  })

  it("shows the empty state", async () => {
    mocks.listStudentAssignments.mockResolvedValue({ data: [] })
    render()
    await settle()
    expect(container.textContent).toContain("No assignments yet")
  })

  it("submits work for an assignment", async () => {
    render()
    await settle()
    clickAssignmentCard("Essay")
    await settle()
    setInput("#submission-content", "My answer")
    submitForm()
    await settle()
    expect(mocks.submitStudentAssignment).toHaveBeenCalledWith("java-foundations", 1, {
      submissionType: "TEXT", content: "My answer", codeContent: "", externalUrl: "",
    })
  })

  it("displays marks and trainer feedback", async () => {
    mocks.getStudentAssignment.mockResolvedValue({
      data: detail({
        canSubmit: false,
        latestSubmission: {
          id: 5, attemptNumber: 1, submissionType: "TEXT", submittedAt: "2026-12-10T10:00:00",
          late: false, status: "GRADED", marksAwarded: 8, maxMarks: 10, feedback: "Excellent analysis",
        },
      }),
    })
    render()
    await settle()
    clickAssignmentCard("Essay")
    await settle()
    expect(container.textContent).toContain("Trainer feedback")
    expect(container.textContent).toContain("Excellent analysis")
    expect(container.textContent).toContain("8/10")
    expect(container.textContent).toContain("Passed")
  })

  it("shows the API error", async () => {
    mocks.listStudentAssignments.mockRejectedValue({ response: { data: { message: "You are not enrolled in this course" } } })
    render()
    await settle()
    expect(container.textContent).toContain("You are not enrolled in this course")
  })
})
