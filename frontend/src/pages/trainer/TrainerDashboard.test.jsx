/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  getTrainerDashboardOverview: vi.fn(),
  getTrainerDashboard: vi.fn(),
  getRecentSubmissions: vi.fn(),
  getProblemPerformance: vi.fn(),
  getTrainerProblems: vi.fn(),
}))

vi.mock("../../api/trainerCourseApi", () => ({
  getTrainerDashboardOverview: mocks.getTrainerDashboardOverview,
}))

vi.mock("../../api/trainerApi", () => ({
  getTrainerDashboard: mocks.getTrainerDashboard,
  getRecentSubmissions: mocks.getRecentSubmissions,
  getProblemPerformance: mocks.getProblemPerformance,
}))

vi.mock("../../api/problemApi", () => ({
  getTrainerProblems: mocks.getTrainerProblems,
}))

vi.mock("../../api/dailyChallengeApi", () => ({
  setTodaysChallenge: vi.fn(),
}))

vi.mock("../../components/management/ManagementShell", () => ({
  default: ({ title, children }) => (
    <div>
      <h1>{title}</h1>
      {children}
    </div>
  ),
}))

import TrainerDashboard from "./TrainerDashboard"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => {
    root.render(
      <MemoryRouter>
        <TrainerDashboard />
      </MemoryRouter>
    )
  })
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
  mocks.getTrainerProblems.mockResolvedValue({ data: [] })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("TrainerDashboard", () => {
  it("maps backend overview keys accurately onto stat cards", async () => {
    mocks.getTrainerDashboardOverview.mockResolvedValue({
      data: {
        assignedCourses: 4,
        publishedCourses: 3,
        enrolledStudents: 28,
        cohorts: 5,
        pendingAssignmentsToGrade: 6,
        pendingQuizAttemptsToGrade: 2,
        permissions: { canCreateCourses: true, canPublishDirectly: false, canManageJobs: false },
        courses: [
          { slug: "java-mastery", title: "Java Mastery", enrolledStudents: 18, lessonCount: 12, status: "PUBLISHED" },
        ],
      },
    })
    mocks.getTrainerDashboard.mockResolvedValue({
      data: { totalProblems: 9, successRate: 74.5 },
    })
    mocks.getRecentSubmissions.mockResolvedValue({ data: [] })
    mocks.getProblemPerformance.mockResolvedValue({ data: [] })

    render()
    await settle()

    expect(container.textContent).toContain("Java Mastery")
    expect(container.textContent).toContain("3 published")
    expect(container.textContent).toContain("28")
    expect(container.textContent).toContain("5 cohorts")
    expect(container.textContent).toContain("6 assignments · 2 quizzes")
    expect(container.textContent).toContain("9")
    expect(container.textContent).toContain("74.5% success rate")
  })

  it("shows an error banner when both dashboard endpoints fail", async () => {
    mocks.getTrainerDashboardOverview.mockRejectedValue({
      response: { data: { message: "Forbidden access" } },
    })
    mocks.getTrainerDashboard.mockRejectedValue({
      response: { data: { message: "Forbidden access" } },
    })
    mocks.getRecentSubmissions.mockRejectedValue(new Error("fail"))
    mocks.getProblemPerformance.mockRejectedValue(new Error("fail"))

    render()
    await settle()

    expect(container.textContent).toContain("Forbidden access")
  })
})
