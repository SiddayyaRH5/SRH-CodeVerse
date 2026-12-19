import { useCallback, useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import {
  getAssignmentSubmission,
  getTrainerAssignment,
  gradeAssignmentSubmission,
  listAssignmentSubmissions,
} from "../../api/assignmentApi"
import EmptyState from "../../components/common/EmptyState"
import { SkeletonTable } from "../../components/common/Skeleton"
import { useToast } from "../../context/ToastContext"

const STATUS_BADGE = {
  SUBMITTED: "bg-lime-500/15 text-lime-800 dark:text-lime-300",
  UNDER_REVIEW: "bg-amber-400/15 text-amber-300",
  GRADED: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300",
  RESUBMISSION_REQUESTED: "bg-red-400/15 text-red-300",
}

function AssignmentSubmissions() {
  const { slug, assignmentId } = useParams()
  const { showToast } = useToast()
  const [assignment, setAssignment] = useState(null)
  const [submissions, setSubmissions] = useState([])
  const [filters, setFilters] = useState({ status: "ALL", late: "", search: "", sort: "submitted_desc" })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [selected, setSelected] = useState(null)
  const [gradeForm, setGradeForm] = useState({ marksAwarded: "", feedback: "", requestResubmission: false })
  const [working, setWorking] = useState(false)

  const loadSubmissions = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      const response = await listAssignmentSubmissions(slug, assignmentId, {
        status: filters.status === "ALL" ? undefined : filters.status,
        late: filters.late === "" ? undefined : filters.late,
        search: filters.search || undefined,
        sort: filters.sort,
      })
      setSubmissions(response.data || [])
    } catch (err) {
      setError(err.response?.data?.message || "Could not load submissions.")
    } finally {
      setLoading(false)
    }
  }, [slug, assignmentId, filters])

  useEffect(() => {
    getTrainerAssignment(slug, assignmentId)
      .then((response) => setAssignment(response.data))
      .catch((err) => setError(err.response?.data?.message || "Could not load the assignment."))
  }, [slug, assignmentId])

  useEffect(() => {
    loadSubmissions()
  }, [loadSubmissions])

  const openSubmission = async (submissionId) => {
    setError("")
    try {
      const response = await getAssignmentSubmission(slug, assignmentId, submissionId)
      setSelected(response.data)
      setGradeForm({
        marksAwarded: response.data.marksAwarded ?? "",
        feedback: response.data.feedback ?? "",
        requestResubmission: response.data.status === "RESUBMISSION_REQUESTED",
      })
    } catch (err) {
      setError(err.response?.data?.message || "Could not load the submission.")
    }
  }

  const saveGrade = async (event) => {
    event.preventDefault()
    if (!selected) return
    const marks = gradeForm.marksAwarded === "" ? null : Number(gradeForm.marksAwarded)
    setWorking(true)
    setError("")
    try {
      const response = await gradeAssignmentSubmission(slug, assignmentId, selected.id, {
        marksAwarded: marks,
        feedback: gradeForm.feedback,
        requestResubmission: gradeForm.requestResubmission,
      })
      setSelected(response.data)
      showToast?.("Submission reviewed.", "success")
      await loadSubmissions()
    } catch (err) {
      setError(err.response?.data?.message || "Could not save the grade.")
    } finally {
      setWorking(false)
    }
  }

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-6xl px-4 py-8">
        <Link to={`/trainer/courses/${slug}/assignments`} className="text-[12px] text-[var(--cv-muted)] hover:text-emerald-800 dark:hover:text-emerald-300">
          ← Back to assignments
        </Link>
        <h1 className="mt-2 text-[26px] font-black tracking-tight">
          {assignment ? assignment.title : "Submissions"}{" "}
          <span className="text-[var(--cv-muted)]">· submissions</span>
        </h1>
        {assignment && (
          <p className="mt-1 text-[12px] text-[var(--cv-muted)]">
            {assignment.maxMarks} marks · pass {assignment.passingMarks} · {assignment.status}
          </p>
        )}

        {error && (
          <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        <div className="mt-4 flex flex-wrap items-end gap-2">
          <div className="min-w-[180px] flex-1">
            <label className="mb-1 block text-[11px] text-[var(--cv-muted)]" htmlFor="submission-search">Search student</label>
            <input id="submission-search" className="cv-input !py-2 text-sm" value={filters.search}
              onChange={(event) => setFilters({ ...filters, search: event.target.value })}
              placeholder="Username or email" />
          </div>
          <div>
            <label className="mb-1 block text-[11px] text-[var(--cv-muted)]" htmlFor="submission-status">Status</label>
            <select id="submission-status" className="cv-input !py-2 text-sm" value={filters.status}
              onChange={(event) => setFilters({ ...filters, status: event.target.value })}>
              {["ALL", "SUBMITTED", "UNDER_REVIEW", "GRADED", "RESUBMISSION_REQUESTED"].map((status) => (
                <option key={status} value={status}>{status}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-[11px] text-[var(--cv-muted)]" htmlFor="submission-late">Late</label>
            <select id="submission-late" className="cv-input !py-2 text-sm" value={filters.late}
              onChange={(event) => setFilters({ ...filters, late: event.target.value })}>
              <option value="">All</option>
              <option value="true">Late only</option>
              <option value="false">On time only</option>
            </select>
          </div>
          <div>
            <label className="mb-1 block text-[11px] text-[var(--cv-muted)]" htmlFor="submission-sort">Sort</label>
            <select id="submission-sort" className="cv-input !py-2 text-sm" value={filters.sort}
              onChange={(event) => setFilters({ ...filters, sort: event.target.value })}>
              <option value="submitted_desc">Newest first</option>
              <option value="submitted_asc">Oldest first</option>
              <option value="marks_desc">Marks high → low</option>
              <option value="marks_asc">Marks low → high</option>
            </select>
          </div>
        </div>

        <div className="mt-4 grid gap-4 lg:grid-cols-[1.3fr_1fr]">
          <div className="min-w-0">
            {loading ? (
              <SkeletonTable rows={4} columns={4} />
            ) : submissions.length === 0 ? (
              <div className="cv-panel">
                <EmptyState icon="📥" title="No submissions yet"
                  description="Student submissions appear here once they are sent." />
              </div>
            ) : (
              <div className="cv-panel overflow-x-auto">
                <table className="w-full min-w-[600px] text-sm">
                  <thead>
                    <tr className="border-b border-[var(--cv-border)] text-left text-[11px] uppercase tracking-wide text-[var(--cv-muted)]">
                      <th className="p-3">Student</th>
                      <th className="p-3">Attempt</th>
                      <th className="p-3">Submitted</th>
                      <th className="p-3">Status</th>
                      <th className="p-3">Marks</th>
                      <th className="p-3"></th>
                    </tr>
                  </thead>
                  <tbody>
                    {submissions.map((submission) => (
                      <tr key={submission.id} className="border-b border-[var(--cv-border)] last:border-b-0">
                        <td className="p-3 font-medium">{submission.studentUsername}</td>
                        <td className="p-3">{submission.attemptNumber}</td>
                        <td className="p-3 text-[11px] text-[var(--cv-muted)]">
                          {new Date(submission.submittedAt).toLocaleString()}
                          {submission.late && <span className="ml-1 text-amber-300">(late)</span>}
                        </td>
                        <td className="p-3">
                          <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${STATUS_BADGE[submission.status] || ""}`}>
                            {submission.status}
                          </span>
                        </td>
                        <td className="p-3 text-[12px]">
                          {submission.marksAwarded == null ? "—" : `${submission.marksAwarded}/${submission.maxMarks}`}
                        </td>
                        <td className="p-3">
                          <button type="button" onClick={() => openSubmission(submission.id)}
                            className="text-[12px] font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-lime-300">
                            Review
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <aside className="cv-panel h-fit rounded-2xl p-4">
            {!selected ? (
              <p className="text-[13px] text-[var(--cv-muted)]">Select a submission to review and grade it.</p>
            ) : (
              <div className="space-y-3">
                <div>
                  <h2 className="text-[14px] font-black">{selected.studentUsername}</h2>
                  <p className="text-[11px] text-[var(--cv-muted)]">
                    Attempt {selected.attemptNumber} · {selected.submissionType} ·{" "}
                    {new Date(selected.submittedAt).toLocaleString()}
                    {selected.late ? " · late" : ""}
                  </p>
                </div>
                {selected.content && (
                  <div>
                    <p className="text-[11px] font-bold text-[var(--cv-muted)]">Answer</p>
                    <pre className="mt-1 max-h-52 overflow-auto whitespace-pre-wrap rounded-lg bg-[var(--cv-surface-2)] p-2 text-[12px]">{selected.content}</pre>
                  </div>
                )}
                {selected.codeContent && (
                  <div>
                    <p className="text-[11px] font-bold text-[var(--cv-muted)]">Code</p>
                    <pre className="mt-1 max-h-52 overflow-auto rounded-lg bg-[var(--cv-surface-2)] p-2 text-[12px]">{selected.codeContent}</pre>
                  </div>
                )}
                {selected.externalUrl && (
                  <p className="text-[12px]">
                    Link:{" "}
                    <a href={selected.externalUrl} target="_blank" rel="noreferrer" className="text-emerald-700 dark:text-lime-300 underline">
                      {selected.externalUrl}
                    </a>
                  </p>
                )}

                <form onSubmit={saveGrade} className="space-y-2 border-t border-[var(--cv-border)] pt-3">
                  <div>
                    <label className="mb-1 block text-[12px] text-[var(--cv-muted)]" htmlFor="grade-marks">
                      Marks (max {selected.maxMarks})
                    </label>
                    <input id="grade-marks" type="number" min="0" max={selected.maxMarks} className="cv-input !py-2 text-sm"
                      value={gradeForm.marksAwarded}
                      onChange={(event) => setGradeForm({ ...gradeForm, marksAwarded: event.target.value })} />
                  </div>
                  <div>
                    <label className="mb-1 block text-[12px] text-[var(--cv-muted)]" htmlFor="grade-feedback">Feedback</label>
                    <textarea id="grade-feedback" rows={3} className="cv-input !py-2 text-sm"
                      value={gradeForm.feedback}
                      onChange={(event) => setGradeForm({ ...gradeForm, feedback: event.target.value })} />
                  </div>
                  <label className="flex items-center gap-2 text-[12px] text-[var(--cv-muted)]">
                    <input type="checkbox" className="cv-check" checked={gradeForm.requestResubmission}
                      onChange={(event) => setGradeForm({ ...gradeForm, requestResubmission: event.target.checked })} />
                    Request resubmission (feedback required)
                  </label>
                  <button type="submit" disabled={working} className="cv-primary-btn w-full !py-2 text-sm disabled:opacity-60">
                    {working ? "Saving…" : "Save review"}
                  </button>
                </form>

                {selected.gradeHistory?.length > 0 && (
                  <div className="border-t border-[var(--cv-border)] pt-3">
                    <p className="text-[11px] font-bold text-[var(--cv-muted)]">Grading history</p>
                    <ul className="mt-1 space-y-1 text-[11px] text-[var(--cv-muted)]">
                      {selected.gradeHistory.map((record, index) => (
                        <li key={index}>
                          {new Date(record.gradedAt).toLocaleString()} · {record.status} ·{" "}
                          {record.marksAwarded ?? "no marks"} {record.gradedBy ? `by ${record.gradedBy}` : ""}
                          {record.feedback ? ` — ${record.feedback}` : ""}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            )}
          </aside>
        </div>
      </section>
    </main>
  )
}

export default AssignmentSubmissions
