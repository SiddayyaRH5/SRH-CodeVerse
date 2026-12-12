/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  getTrainerAssignment: vi.fn(),
  listAssignmentSubmissions: vi.fn(),
  getAssignmentSubmission: vi.fn(),
  gradeAssignmentSubmission: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/assignmentApi", () => ({
  getTrainerAssignment: mocks.getTrainerAssignment,
  listAssignmentSubmissions: mocks.listAssignmentSubmissions,
  getAssignmentSubmission: mocks.getAssignmentSubmission,
  gradeAssignmentSubmission: mocks.gradeAssignmentSubmission,
}))
vi.mock("../../context/ToastContext", () => ({ useToast: () => ({ showToast: mocks.showToast }) }))

import AssignmentSubmissions from "./AssignmentSubmissions"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

const ROW = {
  id: 101, studentUsername: "alice", attemptNumber: 1, submissionType: "TEXT",
  submittedAt: "2026-12-10T10:00:00", late: false, status: "SUBMITTED", marksAwarded: null, maxMarks: 10,
}
const DETAIL = { ...ROW, content: "My answer", gradeHistory: [] }

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/trainer/courses/java-foundations/assignments/1/submissions"]}>
      <Routes>
        <Route path="/trainer/courses/:slug/assignments/:assignmentId/submissions" element={<AssignmentSubmissions />} />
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

function setSelect(selector, value) {
  const select = container.querySelector(selector)
  const setter = Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, "value").set
  act(() => {
    setter.call(select, value)
    select.dispatchEvent(new Event("change", { bubbles: true }))
  })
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
  mocks.getTrainerAssignment.mockResolvedValue({ data: { id: 1, title: "Essay", maxMarks: 10, passingMarks: 5, status: "PUBLISHED" } })
  mocks.listAssignmentSubmissions.mockResolvedValue({ data: [ROW] })
  mocks.getAssignmentSubmission.mockResolvedValue({ data: DETAIL })
  mocks.gradeAssignmentSubmission.mockResolvedValue({ data: { ...DETAIL, status: "GRADED", marksAwarded: 8 } })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("AssignmentSubmissions", () => {
  it("renders the submission directory", async () => {
    render()
    await settle()
    expect(mocks.listAssignmentSubmissions).toHaveBeenCalledWith("java-foundations", "1", expect.objectContaining({ sort: "submitted_desc" }))
    expect(container.textContent).toContain("alice")
    expect(container.textContent).toContain("SUBMITTED")
  })

  it("shows the empty state", async () => {
    mocks.listAssignmentSubmissions.mockResolvedValue({ data: [] })
    render()
    await settle()
    expect(container.textContent).toContain("No submissions yet")
  })

  it("reviews and grades a submission", async () => {
    render()
    await settle()
    clickByText("Review")
    await settle()
    expect(container.textContent).toContain("My answer")
    setInput("#grade-marks", "8")
    setInput("#grade-feedback", "Good work")
    submitForm()
    await settle()
    expect(mocks.gradeAssignmentSubmission).toHaveBeenCalledWith("java-foundations", "1", 101, {
      marksAwarded: 8, feedback: "Good work", requestResubmission: false,
    })
  })

  it("filters submissions by status", async () => {
    render()
    await settle()
    setSelect("#submission-status", "GRADED")
    await settle()
    expect(mocks.listAssignmentSubmissions).toHaveBeenLastCalledWith("java-foundations", "1",
      expect.objectContaining({ status: "GRADED" }))
  })

  it("shows the backend error when grading fails", async () => {
    mocks.gradeAssignmentSubmission.mockRejectedValue({ response: { data: { message: "Marks cannot exceed the maximum marks (10)" } } })
    render()
    await settle()
    clickByText("Review")
    await settle()
    setInput("#grade-marks", "99")
    submitForm()
    await settle()
    expect(container.textContent).toContain("Marks cannot exceed the maximum marks (10)")
  })
})
