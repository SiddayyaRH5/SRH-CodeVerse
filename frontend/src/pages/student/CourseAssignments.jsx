import { useCallback, useEffect, useState } from "react"
import { useParams } from "react-router-dom"
import {
  getMyAssignmentSubmissions,
  getStudentAssignment,
  listStudentAssignments,
  submitStudentAssignment,
} from "../../api/assignmentApi"
import EmptyState from "../../components/common/EmptyState"
import { SkeletonList } from "../../components/common/Skeleton"
import { useToast } from "../../context/ToastContext"

const DEADLINE_BADGE = {
  OPEN: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300",
  LATE_ALLOWED: "bg-amber-400/15 text-amber-300",
  CLOSED: "bg-red-400/15 text-red-300",
  UPCOMING: "bg-slate-400/15 text-slate-300",
}

const SUBMISSION_STATUS = {
  SUBMITTED: "bg-lime-500/15 text-lime-800 dark:text-lime-300",
  UNDER_REVIEW: "bg-amber-400/15 text-amber-300",
  GRADED: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300",
  RESUBMISSION_REQUESTED: "bg-red-400/15 text-red-300",
}

function CourseAssignments() {
  const { slug } = useParams()
  const { showToast } = useToast()
  const [assignments, setAssignments] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [selected, setSelected] = useState(null)
  const [history, setHistory] = useState([])
  const [form, setForm] = useState({ submissionType: "TEXT", content: "", codeContent: "", externalUrl: "" })
  const [submitting, setSubmitting] = useState(false)

  const load = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      const response = await listStudentAssignments(slug)
      setAssignments(response.data || [])
    } catch (err) {
      setError(err.response?.data?.message || "Could not load assignments.")
    } finally {
      setLoading(false)
    }
  }, [slug])

  useEffect(() => {
    load()
  }, [load])

  const open = async (assignmentId) => {
    setError("")
    try {
      const [detail, mine] = await Promise.all([
        getStudentAssignment(slug, assignmentId),
        getMyAssignmentSubmissions(slug, assignmentId),
      ])
      setSelected(detail.data)
      setHistory(mine.data || [])
      const allowed = (detail.data.allowedSubmissionTypes || "TEXT").split(",").map((type) => type.trim())
      setForm({ submissionType: allowed[0] || "TEXT", content: "", codeContent: "", externalUrl: "" })
    } catch (err) {
      setError(err.response?.data?.message || "Could not load the assignment.")
    }
  }

  const submit = async (event) => {
    event.preventDefault()
    if (!selected || submitting) return
    setSubmitting(true)
    setError("")
    try {
      await submitStudentAssignment(slug, selected.id, form)
      showToast?.("Assignment submitted.", "success")
      await open(selected.id)
      await load()
    } catch (err) {
      setError(err.response?.data?.message || "Could not submit the assignment.")
    } finally {
      setSubmitting(false)
    }
  }

  const latest = selected?.latestSubmission

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-4xl px-4 py-8">
        <p className="cv-kicker">COURSE WORK</p>
        <h1 className="mt-1 text-[26px] font-black tracking-tight">
          Assignments <span className="text-[var(--cv-muted)]">· {slug}</span>
        </h1>

        {error && (
          <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        {selected ? (
          <div className="mt-4 space-y-4">
            <button type="button" onClick={() => setSelected(null)}
              className="text-[12px] text-[var(--cv-muted)] hover:text-emerald-800 dark:hover:text-emerald-300">
              ← All assignments
            </button>
            <article className="cv-panel rounded-2xl p-4">
              <div className="flex flex-wrap items-start justify-between gap-2">
                <h2 className="text-[18px] font-black">{selected.title}</h2>
                <div className="flex items-center gap-2 text-[11px]">
                  <span className={`rounded-full px-2.5 py-0.5 font-bold ${DEADLINE_BADGE[selected.deadlineState] || ""}`}>
                    {selected.deadlineState}
                  </span>
                  <span className="text-[var(--cv-muted)]">{selected.maxMarks} marks · pass {selected.passingMarks}</span>
                </div>
              </div>
              <p className="mt-2 text-[13px] text-[var(--cv-muted)]">{selected.description}</p>
              {selected.instructions && (
                <div className="mt-2">
                  <p className="text-[11px] font-bold uppercase tracking-wide text-[var(--cv-muted)]">Instructions</p>
                  <p className="mt-1 whitespace-pre-wrap text-[13px]">{selected.instructions}</p>
                </div>
              )}
              <div className="mt-2 flex flex-wrap gap-3 text-[11px] text-[var(--cv-muted)]">
                {selected.dueAt && <span>📅 Due {new Date(selected.dueAt).toLocaleString()}</span>}
                <span>🔁 Attempts {selected.attemptsUsed}/{selected.maxAttempts}</span>
                <span>🧾 Allowed: {selected.allowedSubmissionTypes}</span>
                {selected.resourceReferences && <span>🔗 {selected.resourceReferences}</span>}
              </div>
            </article>

            {latest && (
              <article className="cv-panel rounded-2xl p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h3 className="text-[14px] font-black">Latest submission</h3>
                  <span className={`rounded-full px-2.5 py-0.5 text-[10px] font-bold ${SUBMISSION_STATUS[latest.status] || ""}`}>
                    {latest.status}
                  </span>
                </div>
                <p className="mt-1 text-[11px] text-[var(--cv-muted)]">
                  Attempt {latest.attemptNumber} · {latest.submissionType} · {new Date(latest.submittedAt).toLocaleString()}
                  {latest.late ? " · late" : ""}
                </p>
                {latest.marksAwarded != null && (
                  <p className="mt-2 text-[13px] font-bold">
                    Marks: {latest.marksAwarded}/{latest.maxMarks}
                    {latest.marksAwarded >= selected.passingMarks ? " · Passed" : " · Below passing marks"}
                  </p>
                )}
                {latest.feedback && (
                  <div className="mt-2 rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-3 text-[13px]">
                    <p className="text-[11px] font-bold uppercase tracking-wide text-emerald-300">Trainer feedback</p>
                    <p className="mt-1 whitespace-pre-wrap">{latest.feedback}</p>
                  </div>
                )}
              </article>
            )}

            {selected.canSubmit ? (
              <form onSubmit={submit} className="cv-panel space-y-2 rounded-2xl p-4" noValidate>
                <h3 className="text-[14px] font-black">Submit work</h3>
                <div>
                  <label className="mb-1 block text-[12px] text-[var(--cv-muted)]" htmlFor="submission-type">Submission type</label>
                  <select id="submission-type" className="cv-input !py-2 text-sm" value={form.submissionType}
                    onChange={(event) => setForm({ ...form, submissionType: event.target.value })}>
                    {(selected.allowedSubmissionTypes || "TEXT").split(",").map((type) => (
                      <option key={type} value={type.trim()}>{type.trim()}</option>
                    ))}
                  </select>
                </div>
                {form.submissionType === "TEXT" && (
                  <div>
                    <label className="mb-1 block text-[12px] text-[var(--cv-muted)]" htmlFor="submission-content">Your answer *</label>
                    <textarea id="submission-content" rows={5} className="cv-input !py-2 text-sm"
                      value={form.content} onChange={(event) => setForm({ ...form, content: event.target.value })} required />
                  </div>
                )}
                {form.submissionType === "CODE" && (
                  <div>
                    <label className="mb-1 block text-[12px] text-[var(--cv-muted)]" htmlFor="submission-code">Your code *</label>
                    <textarea id="submission-code" rows={8} className="cv-input !py-2 font-mono text-[12px]"
                      value={form.codeContent} onChange={(event) => setForm({ ...form, codeContent: event.target.value })} required />
                  </div>
                )}
                {form.submissionType === "LINK" && (
                  <div>
                    <label className="mb-1 block text-[12px] text-[var(--cv-muted)]" htmlFor="submission-link">Project link (http/https) *</label>
                    <input id="submission-link" type="url" className="cv-input !py-2 text-sm"
                      value={form.externalUrl} onChange={(event) => setForm({ ...form, externalUrl: event.target.value })} required />
                  </div>
                )}
                <button type="submit" disabled={submitting} className="cv-primary-btn !px-4 !py-2 text-sm disabled:opacity-60">
                  {submitting ? "Submitting…" : "Submit assignment"}
                </button>
              </form>
            ) : (
              <p className="text-[12px] text-[var(--cv-muted)]">
                {selected.deadlineState === "CLOSED"
                  ? "The deadline has passed and late submissions are not allowed."
                  : selected.attemptsUsed >= selected.maxAttempts
                    ? "You have used all allowed attempts."
                    : "Submissions are not open yet."}
              </p>
            )}

            {history.length > 0 && (
              <article className="cv-panel rounded-2xl p-4">
                <h3 className="text-[14px] font-black">Submission history</h3>
                <ul className="mt-2 space-y-2">
                  {history.map((entry) => (
                    <li key={entry.id} className="rounded-xl border border-[var(--cv-border)] p-2.5 text-[12px]">
                      <div className="flex flex-wrap items-center gap-2">
                        <b>Attempt {entry.attemptNumber}</b>
                        <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${SUBMISSION_STATUS[entry.status] || ""}`}>
                          {entry.status}
                        </span>
                        <span className="text-[var(--cv-muted)]">{new Date(entry.submittedAt).toLocaleString()}</span>
                        <span className="ml-auto">{entry.marksAwarded ?? "—"}/{entry.maxMarks}</span>
                      </div>
                      {entry.feedback && <p className="mt-1 text-[var(--cv-muted)]">{entry.feedback}</p>}
                    </li>
                  ))}
                </ul>
              </article>
            )}
          </div>
        ) : loading ? (
          <div className="mt-4"><SkeletonList count={3} /></div>
        ) : assignments.length === 0 ? (
          <div className="cv-panel mt-4">
            <EmptyState icon="📚" title="No assignments yet"
              description="Published assignments for your enrolled courses appear here." />
          </div>
        ) : (
          <ul className="mt-4 grid gap-3 sm:grid-cols-2">
            {assignments.map((assignment) => (
              <li key={assignment.id}>
                <button type="button" onClick={() => open(assignment.id)}
                  className="cv-panel h-full w-full rounded-2xl p-4 text-left transition hover:-translate-y-0.5 hover:border-emerald-400/40">
                  <div className="flex items-start justify-between gap-2">
                    <h2 className="text-[15px] font-bold">{assignment.title}</h2>
                    <span className={`rounded-full px-2.5 py-0.5 text-[10px] font-bold ${DEADLINE_BADGE[assignment.deadlineState] || ""}`}>
                      {assignment.deadlineState}
                    </span>
                  </div>
                  <p className="mt-1 line-clamp-2 text-[12px] text-[var(--cv-muted)]">{assignment.description}</p>
                  <div className="mt-2 flex flex-wrap gap-3 text-[11px] text-[var(--cv-muted)]">
                    <span>🎯 {assignment.maxMarks} marks</span>
                    {assignment.dueAt && <span>📅 {new Date(assignment.dueAt).toLocaleDateString()}</span>}
                    <span>🔁 {assignment.attemptsUsed}/{assignment.maxAttempts} attempts</span>
                    {assignment.latestSubmission && (
                      <span className={`rounded-full px-2 py-0.5 font-bold ${SUBMISSION_STATUS[assignment.latestSubmission.status] || ""}`}>
                        {assignment.latestSubmission.status}
                      </span>
                    )}
                  </div>
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </main>
  )
}

export default CourseAssignments
