import { useCallback, useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import {
  exportApplications,
  getAdminJob,
  getApplication,
  listApplications,
  scheduleInterview,
  updateApplicationNotes,
  updateApplicationStatus,
  updateInterview,
} from "../../../api/adminJobApi"
import { downloadResume } from "../../../api/resumeApi"
import StatusBadge from "../../../components/jobs/StatusBadge"

const NEXT_STATUSES = {
  APPLIED: ["UNDER_REVIEW", "REJECTED"],
  UNDER_REVIEW: ["SHORTLISTED", "REJECTED"],
  SHORTLISTED: ["ASSESSMENT", "INTERVIEW_SCHEDULED", "REJECTED"],
  ASSESSMENT: ["INTERVIEW_SCHEDULED", "REJECTED"],
  INTERVIEW_SCHEDULED: ["SELECTED", "REJECTED"],
}

const STATUS_FILTERS = ["", "APPLIED", "UNDER_REVIEW", "SHORTLISTED", "ASSESSMENT", "INTERVIEW_SCHEDULED", "SELECTED", "REJECTED", "WITHDRAWN"]

function downloadBlob(data, filename) {
  const url = URL.createObjectURL(data)
  const anchor = document.createElement("a")
  anchor.href = url
  anchor.download = filename
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  setTimeout(() => URL.revokeObjectURL(url), 10000)
}

function AdminApplications() {
  const { jobId } = useParams()
  const [job, setJob] = useState(null)
  const [apps, setApps] = useState({ content: [], totalPages: 0, totalElements: 0 })
  const [statusFilter, setStatusFilter] = useState("")
  const [query, setQuery] = useState("")
  const [page, setPage] = useState(0)
  const [selectedId, setSelectedId] = useState(null)
  const [detail, setDetail] = useState(null)
  const [error, setError] = useState("")
  const [message, setMessage] = useState("")

  const [statusForm, setStatusForm] = useState({ status: "", publicNote: "" })
  const [notes, setNotes] = useState("")
  const [interviewForm, setInterviewForm] = useState({
    interviewType: "TECHNICAL", scheduledAt: "", timeZone: "Asia/Kolkata", durationMinutes: 45,
    meetingUrl: "", location: "", instructions: "",
  })
  const [interviewFeedback, setInterviewFeedback] = useState("")

  useEffect(() => {
    getAdminJob(jobId).then((response) => setJob(response.data)).catch(() => {})
  }, [jobId])

  const loadApps = useCallback(() => {
    listApplications(jobId, { ...(statusFilter ? { status: statusFilter } : {}), ...(query ? { q: query } : {}), page, size: 10 })
      .then((response) => setApps(response.data))
      .catch((err) => setError(err.response?.data?.message || "Could not load applications"))
  }, [jobId, statusFilter, query, page])

  useEffect(() => {
    loadApps()
  }, [loadApps])

  useEffect(() => {
    if (!selectedId) return
    getApplication(jobId, selectedId)
      .then((response) => {
        setDetail(response.data)
        setNotes(response.data.recruiterNotes || "")
        setInterviewFeedback(response.data.interviewFeedback || "")
        setStatusForm({ status: "", publicNote: "" })
        const interview = response.data.interview
        if (interview) {
          setInterviewForm({
            interviewType: interview.interviewType || "TECHNICAL",
            scheduledAt: interview.scheduledAt ? String(interview.scheduledAt).slice(0, 16) : "",
            timeZone: interview.timeZone || "Asia/Kolkata",
            durationMinutes: interview.durationMinutes || 45,
            meetingUrl: interview.meetingUrl || "",
            location: interview.location || "",
            instructions: interview.instructions || "",
          })
        }
      })
      .catch((err) => setError(err.response?.data?.message || "Could not load application"))
  }, [jobId, selectedId])

  const refreshDetail = async () => {
    const response = await getApplication(jobId, selectedId)
    setDetail(response.data)
    setNotes(response.data.recruiterNotes || "")
    setInterviewFeedback(response.data.interviewFeedback || "")
    loadApps()
  }

  const handleStatus = async (event) => {
    event.preventDefault()
    if (!statusForm.status) return
    setError("")
    try {
      await updateApplicationStatus(jobId, selectedId, statusForm)
      setMessage("Application status updated")
      await refreshDetail()
    } catch (err) {
      setError(err.response?.data?.message || "Could not update status")
    }
  }

  const handleNotes = async () => {
    try {
      await updateApplicationNotes(jobId, selectedId, notes)
      setMessage("Private notes saved")
      await refreshDetail()
    } catch (err) {
      setError(err.response?.data?.message || "Could not save notes")
    }
  }

  const handleInterview = async (event) => {
    event.preventDefault()
    try {
      await scheduleInterview(jobId, selectedId, {
        ...interviewForm,
        durationMinutes: Number(interviewForm.durationMinutes) || null,
      })
      setMessage("Interview scheduled")
      await refreshDetail()
    } catch (err) {
      setError(err.response?.data?.message || "Could not schedule interview")
    }
  }

  const handleInterviewUpdate = async () => {
    if (!detail?.interview) return
    try {
      await updateInterview(jobId, selectedId, detail.interview.id, { feedback: interviewFeedback })
      setMessage("Interview feedback saved")
      await refreshDetail()
    } catch (err) {
      setError(err.response?.data?.message || "Could not update interview")
    }
  }

  const handleExport = async () => {
    try {
      const response = await exportApplications(jobId, statusFilter || undefined)
      downloadBlob(response.data, `applications-job-${jobId}.csv`)
    } catch (err) {
      setError(err.response?.data?.message || "Could not export applications")
    }
  }

  const handleResume = async () => {
    if (!detail?.resumeId) return
    try {
      const response = await downloadResume(detail.resumeId)
      downloadBlob(response.data, detail.resumeLabel || "resume")
    } catch (err) {
      setError(err.response?.data?.message || "Could not download resume")
    }
  }

  const nextStatuses = detail ? NEXT_STATUSES[detail.status] || [] : []

  return (
    <div className="mx-auto max-w-6xl px-4 py-8">
      <Link to="/admin/jobs" className="text-xs font-semibold text-[var(--cv-muted)] hover:text-emerald-700 dark:text-emerald-400">← Back to jobs</Link>
      <header className="mt-3 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-black tracking-tight">{job ? job.title : "Applications"}</h1>
          <p className="text-sm text-[var(--cv-muted)]">{job?.companyName} · {apps.totalElements} application(s)</p>
        </div>
        <button type="button" onClick={handleExport} className="cv-secondary-btn text-xs">Export CSV</button>
      </header>

      {error && <p role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-sm text-red-400">{error}</p>}
      {message && <p className="mt-4 rounded-xl border border-emerald-500/20 bg-emerald-500/10 p-3 text-sm text-emerald-700 dark:text-emerald-400">{message}</p>}

      <div className="mt-5 flex flex-wrap gap-2">
        <input className="cv-input max-w-xs text-sm" placeholder="Search candidate…" value={query} onChange={(event) => { setQuery(event.target.value); setPage(0) }} />
        <select className="cv-input max-w-xs text-sm" value={statusFilter} onChange={(event) => { setStatusFilter(event.target.value); setPage(0) }}>
          {STATUS_FILTERS.map((value) => <option key={value || "all"} value={value}>{value ? value.replaceAll("_", " ") : "All statuses"}</option>)}
        </select>
      </div>

      <div className="mt-5 grid gap-5 lg:grid-cols-[320px_1fr]">
        <div className="space-y-2">
          {apps.content.map((application) => (
            <button
              key={application.id}
              type="button"
              onClick={() => setSelectedId(application.id)}
              className={`w-full rounded-xl border p-3 text-left transition ${selectedId === application.id ? "border-emerald-400/60 bg-emerald-500/10" : "border-[var(--cv-border)] bg-[var(--cv-surface)] hover:border-emerald-400/40"}`}
            >
              <p className="text-sm font-bold">{application.jobTitle ? `#${application.id}` : `#${application.id}`}</p>
              <div className="mt-1 flex items-center justify-between gap-2">
                <StatusBadge status={application.status} />
                <span className="text-[11px] text-[var(--cv-muted)]">{new Date(application.appliedAt).toLocaleDateString()}</span>
              </div>
            </button>
          ))}
          {apps.content.length === 0 && <p className="text-sm text-[var(--cv-muted)]">No applications match.</p>}
          {apps.totalPages > 1 && (
            <div className="flex items-center justify-between pt-2 text-xs">
              <button type="button" disabled={page === 0} onClick={() => setPage((v) => v - 1)} className="cv-secondary-btn text-xs">Prev</button>
              <span className="text-[var(--cv-muted)]">{page + 1}/{apps.totalPages}</span>
              <button type="button" disabled={page + 1 >= apps.totalPages} onClick={() => setPage((v) => v + 1)} className="cv-secondary-btn text-xs">Next</button>
            </div>
          )}
        </div>

        <div>
          {!detail && <p className="rounded-2xl border border-dashed border-[var(--cv-border)] p-10 text-center text-sm text-[var(--cv-muted)]">Select an application to review.</p>}
          {detail && (
            <div className="space-y-4">
              <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h2 className="text-lg font-bold">{detail.studentUsername}</h2>
                    <p className="text-xs text-[var(--cv-muted)]">{detail.studentEmail}</p>
                  </div>
                  <StatusBadge status={detail.status} />
                </div>
                <dl className="mt-3 grid grid-cols-2 gap-2 text-xs text-[var(--cv-muted)]">
                  <div><dt>Applied</dt><dd className="font-medium text-[var(--cv-fg,inherit)]">{new Date(detail.appliedAt).toLocaleString()}</dd></div>
                  <div><dt>Last updated</dt><dd className="font-medium">{detail.updatedAt ? new Date(detail.updatedAt).toLocaleString() : "—"}</dd></div>
                  <div className="col-span-2">
                    <dt>Resume</dt>
                    <dd>
                      {detail.resumeId ? (
                        <button type="button" onClick={handleResume} className="font-semibold text-emerald-700 dark:text-emerald-400 hover:underline">{detail.resumeLabel || "Download resume"}</button>
                      ) : <span>{detail.resumeLabel || "Not provided"}</span>}
                    </dd>
                  </div>
                </dl>
                {detail.coverLetter && (
                  <div className="mt-3">
                    <h3 className="text-xs font-bold uppercase tracking-wide text-[var(--cv-muted)]">Cover letter</h3>
                    <p className="mt-1 whitespace-pre-line text-sm">{detail.coverLetter}</p>
                  </div>
                )}
                {detail.answers && Object.keys(detail.answers).length > 0 && (
                  <div className="mt-3 space-y-2">
                    <h3 className="text-xs font-bold uppercase tracking-wide text-[var(--cv-muted)]">Application answers</h3>
                    {Object.entries(detail.answers).map(([question, answer]) => (
                      <div key={question} className="text-sm">
                        <p className="font-medium">{question}</p>
                        <p className="text-[var(--cv-muted)]">{answer}</p>
                      </div>
                    ))}
                  </div>
                )}
              </section>

              <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
                <h2 className="text-sm font-bold">Update status</h2>
                {nextStatuses.length === 0 ? (
                  <p className="mt-2 text-sm text-[var(--cv-muted)]">No further status transitions are available.</p>
                ) : (
                  <form onSubmit={handleStatus} className="mt-3 flex flex-wrap items-end gap-3">
                    <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
                      New status
                      <select className="cv-input" value={statusForm.status} onChange={(event) => setStatusForm((p) => ({ ...p, status: event.target.value }))}>
                        <option value="">Select…</option>
                        {nextStatuses.map((value) => <option key={value} value={value}>{value.replaceAll("_", " ")}</option>)}
                      </select>
                    </label>
                    <label className="flex flex-1 flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
                      Public note (visible to student)
                      <input className="cv-input" value={statusForm.publicNote} onChange={(event) => setStatusForm((p) => ({ ...p, publicNote: event.target.value }))} />
                    </label>
                    <button type="submit" className="cv-primary-btn text-xs">Update</button>
                  </form>
                )}
              </section>

              <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
                <h2 className="text-sm font-bold">Interview</h2>
                <form onSubmit={handleInterview} className="mt-3 grid gap-3 sm:grid-cols-2">
                  <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">Type
                    <input className="cv-input" value={interviewForm.interviewType} onChange={(event) => setInterviewForm((p) => ({ ...p, interviewType: event.target.value }))} />
                  </label>
                  <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">Date & time
                    <input className="cv-input" type="datetime-local" value={interviewForm.scheduledAt} onChange={(event) => setInterviewForm((p) => ({ ...p, scheduledAt: event.target.value }))} required />
                  </label>
                  <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">Time zone
                    <input className="cv-input" value={interviewForm.timeZone} onChange={(event) => setInterviewForm((p) => ({ ...p, timeZone: event.target.value }))} />
                  </label>
                  <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">Duration (minutes)
                    <input className="cv-input" type="number" min="5" value={interviewForm.durationMinutes} onChange={(event) => setInterviewForm((p) => ({ ...p, durationMinutes: event.target.value }))} />
                  </label>
                  <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">Meeting URL
                    <input className="cv-input" value={interviewForm.meetingUrl} onChange={(event) => setInterviewForm((p) => ({ ...p, meetingUrl: event.target.value }))} />
                  </label>
                  <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">Location
                    <input className="cv-input" value={interviewForm.location} onChange={(event) => setInterviewForm((p) => ({ ...p, location: event.target.value }))} />
                  </label>
                  <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)] sm:col-span-2">Instructions for student
                    <textarea className="cv-input min-h-16" value={interviewForm.instructions} onChange={(event) => setInterviewForm((p) => ({ ...p, instructions: event.target.value }))} />
                  </label>
                  <div className="sm:col-span-2">
                    <button type="submit" className="cv-primary-btn text-xs">{detail.interview ? "Update interview" : "Schedule interview"}</button>
                  </div>
                </form>

                {detail.interview && (
                  <div className="mt-4 rounded-xl border border-[var(--cv-border)] p-3">
                    <div className="flex items-center justify-between gap-2">
                      <StatusBadge status={detail.interview.status} />
                      <span className="text-xs text-[var(--cv-muted)]">{detail.interview.scheduledAt ? new Date(detail.interview.scheduledAt).toLocaleString() : ""}</span>
                    </div>
                    <label className="mt-3 flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">Private interviewer feedback
                      <textarea className="cv-input min-h-16" value={interviewFeedback} onChange={(event) => setInterviewFeedback(event.target.value)} />
                    </label>
                    <button type="button" onClick={handleInterviewUpdate} className="cv-secondary-btn mt-2 text-xs">Save feedback</button>
                  </div>
                )}
              </section>

              <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
                <h2 className="text-sm font-bold">Private recruiter notes</h2>
                <textarea className="cv-input mt-2 min-h-20" value={notes} onChange={(event) => setNotes(event.target.value)} placeholder="Never shown to the student…" />
                <button type="button" onClick={handleNotes} className="cv-secondary-btn mt-2 text-xs">Save notes</button>
              </section>

              <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
                <h2 className="text-sm font-bold">Status history</h2>
                <ol className="mt-3 space-y-2 text-sm">
                  {detail.history?.map((entry, index) => (
                    <li key={index} className="flex flex-wrap items-center gap-2 text-[var(--cv-muted)]">
                      <span className="font-medium">{entry.previousStatus ? entry.previousStatus.replaceAll("_", " ") : "Submitted"}</span>
                      <span aria-hidden="true">→</span>
                      <span className="font-medium">{entry.newStatus.replaceAll("_", " ")}</span>
                      {entry.publicNote && <span>· {entry.publicNote}</span>}
                      <span className="ml-auto text-[11px]">{entry.createdAt ? new Date(entry.createdAt).toLocaleString() : ""}</span>
                    </li>
                  ))}
                </ol>
              </section>
            </div>
          )}
        </div>
      </div>
    </div>
  )
}

export default AdminApplications
