/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  getIngestionStatus: vi.fn(),
  getIngestionRuns: vi.fn(),
  runIngestion: vi.fn(),
  retryIngestion: vi.fn(),
  expireStaleJobs: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../../api/adminJobIngestionApi", () => ({
  getIngestionStatus: mocks.getIngestionStatus,
  getIngestionRuns: mocks.getIngestionRuns,
  runIngestion: mocks.runIngestion,
  retryIngestion: mocks.retryIngestion,
  expireStaleJobs: mocks.expireStaleJobs,
}))
vi.mock("../../../context/ToastContext", () => ({ useToast: () => ({ showToast: mocks.showToast }) }))

import AdminJobIngestion from "./AdminJobIngestion"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

const STATUS = {
  totalActiveJobs: 12,
  jobsDiscoveredToday: 3,
  jobsPublishedToday: 2,
  expiredJobs: 4,
  rejectedDuringValidation: 1,
  duplicateJobsSkipped: 5,
  sourceWise: { "json-feed": 12 },
  lastSchedulerError: null,
}
const RUNS = [{ runId: "run-1", triggerType: "SCHEDULED", status: "SUCCESS", discovered: 3, published: 2, duplicates: 5, rejected: 1, startedAt: "2026-12-13T06:00:00" }]

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(<MemoryRouter><AdminJobIngestion /></MemoryRouter>))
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

beforeEach(() => {
  vi.clearAllMocks()
  mocks.getIngestionStatus.mockResolvedValue({ data: STATUS })
  mocks.getIngestionRuns.mockResolvedValue({ data: RUNS })
  mocks.runIngestion.mockResolvedValue({ data: {} })
  mocks.expireStaleJobs.mockResolvedValue({ data: { expired: 2 } })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("AdminJobIngestion", () => {
  it("renders ingestion statistics and run history", async () => {
    render()
    await settle()
    expect(container.textContent).toContain("Active jobs")
    expect(container.textContent).toContain("12")
    expect(container.textContent).toContain("json-feed")
    expect(container.textContent).toContain("SCHEDULED")
    expect(container.textContent).toContain("SUCCESS")
  })

  it("triggers a manual discovery run", async () => {
    render()
    await settle()
    clickByText("Run discovery now")
    await settle()
    expect(mocks.runIngestion).toHaveBeenCalledTimes(1)
    expect(mocks.showToast).toHaveBeenCalledWith("Discovery run completed.", "success")
  })

  it("shows an API error", async () => {
    mocks.getIngestionStatus.mockRejectedValue({ response: { data: { message: "Access denied" } } })
    render()
    await settle()
    expect(container.textContent).toContain("Access denied")
  })
})
