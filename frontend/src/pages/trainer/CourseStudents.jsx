import { useCallback, useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import {
  enrollCourseStudent,
  exportCourseStudents,
  listCourseStudents,
  removeCourseStudent,
} from "../../api/trainerCourseStudentsApi"
import ConfirmModal from "../../components/common/ConfirmModal"
import EmptyState from "../../components/common/EmptyState"
import { SkeletonTable } from "../../components/common/Skeleton"
import { useToast } from "../../context/ToastContext"

const STATUS_FILTERS = ["ALL", "NOT_STARTED", "IN_PROGRESS", "COMPLETED", "RECENTLY_ACTIVE", "INACTIVE"]
const SORT_OPTIONS = [
  { value: "username_asc", label: "Username (A–Z)" },
  { value: "username_desc", label: "Username (Z–A)" },
  { value: "progress_desc", label: "Progress (high → low)" },
  { value: "progress_asc", label: "Progress (low → high)" },
  { value: "recent", label: "Most recent activity" },
]

const STATUS_BADGE = {
  NOT_STARTED: "bg-slate-400/15 text-slate-300",
  IN_PROGRESS: "bg-lime-500/15 text-lime-800 dark:text-lime-300",
  COMPLETED: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300",
  NO_CURRICULUM: "bg-amber-400/15 text-amber-300",
}

function StatCard({ label, value }) {
  return (
    <div className="rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-3">
      <p className="text-[11px] uppercase tracking-wide text-[var(--cv-muted)]">{label}</p>
      <p className="mt-1 text-xl font-black">{value}</p>
    </div>
  )
}

function CourseStudents() {
  const { slug } = useParams()
  const { showToast } = useToast()

  const [data, setData] = useState(null)
  const [page, setPage] = useState(0)
  const [size] = useState(10)
  const [status, setStatus] = useState("ALL")
  const [sort, setSort] = useState("username_asc")
  const [searchInput, setSearchInput] = useState("")
  const [search, setSearch] = useState("")
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [identifier, setIdentifier] = useState("")
  const [adding, setAdding] = useState(false)
  const [pendingRemove, setPendingRemove] = useState(null)
  const [working, setWorking] = useState(false)
  const [exporting, setExporting] = useState(false)

  const load = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      const response = await listCourseStudents(slug, { page, size, status, sort, search: search || undefined })
      setData(response.data)
    } catch (err) {
      setError(err.response?.data?.message || "Could not load the course students.")
    } finally {
      setLoading(false)
    }
  }, [slug, page, size, status, sort, search])

  useEffect(() => {
    load()
  }, [load])

  const handleAdd = async (event) => {
    event.preventDefault()
    if (!identifier.trim()) return
    setAdding(true)
    setError("")
    try {
      await enrollCourseStudent(slug, identifier.trim())
      showToast?.("Student enrolled.", "success")
      setIdentifier("")
      await load()
    } catch (err) {
      const message = err.response?.data?.message || "Could not enroll the student."
      setError(message)
      showToast?.(message, "error")
    } finally {
      setAdding(false)
    }
  }

  const handleRemove = async () => {
    if (!pendingRemove) return
    setWorking(true)
    try {
      await removeCourseStudent(slug, pendingRemove.id)
      showToast?.("Enrollment removed.", "success")
      setPendingRemove(null)
      await load()
    } catch (err) {
      const message = err.response?.data?.message || "Could not remove the enrollment."
      setError(message)
      showToast?.(message, "error")
      setPendingRemove(null)
    } finally {
      setWorking(false)
    }
  }

  const handleExport = async () => {
    setExporting(true)
    try {
      const response = await exportCourseStudents(slug)
      const blob = new Blob([response.data], { type: "text/csv;charset=utf-8" })
      const url = URL.createObjectURL(blob)
      const link = document.createElement("a")
      link.href = url
      link.download = `course-${slug}-students.csv`
      document.body.appendChild(link)
      link.click()
      link.remove()
      URL.revokeObjectURL(url)
      showToast?.("Student report exported.", "success")
    } catch (err) {
      setError(err.response?.data?.message || "Could not export the student report.")
    } finally {
      setExporting(false)
    }
  }

  const stats = data?.stats
  const items = data?.items ?? []

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-6xl px-4 py-8">
        <Link to="/trainer/courses" className="text-[12px] text-[var(--cv-muted)] hover:text-emerald-800 dark:hover:text-emerald-300">
          ← Back to courses
        </Link>
        <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="cv-kicker">TRAINER WORKSPACE</p>
            <h1 className="mt-1 text-[26px] font-black tracking-tight">
              Course <span className="cv-gradient-text">students.</span>
            </h1>
            <p className="mt-1 font-mono text-[12px] text-[var(--cv-muted)]">{slug}</p>
          </div>
          <button
            type="button"
            onClick={handleExport}
            disabled={exporting || loading}
            className="cv-secondary-btn !px-4 !py-2 text-sm disabled:opacity-60"
          >
            {exporting ? "Exporting…" : "Export CSV"}
          </button>
        </div>

        {stats && (
          <div className="mt-5 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
            <StatCard label="Enrolled" value={stats.totalStudents} />
            <StatCard label="Started" value={stats.started} />
            <StatCard label="Completed" value={stats.completed} />
            <StatCard label="Not started" value={stats.notStarted} />
            <StatCard label="Avg completion" value={`${stats.averageCompletionPercent}%`} />
          </div>
        )}

        <div className="mt-5 grid gap-4 lg:grid-cols-[1fr_320px]">
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              <form
                className="flex min-w-0 flex-1 gap-2"
                onSubmit={(event) => {
                  event.preventDefault()
                  setPage(0)
                  setSearch(searchInput.trim())
                }}
              >
                <input
                  type="search"
                  value={searchInput}
                  onChange={(event) => setSearchInput(event.target.value)}
                  placeholder="Search by username or email…"
                  aria-label="Search students"
                  className="cv-input min-w-0 flex-1 !py-2 text-sm"
                />
                <button type="submit" className="cv-secondary-btn !px-3 !py-2 text-sm">Search</button>
              </form>
              <select
                aria-label="Sort students"
                value={sort}
                onChange={(event) => { setPage(0); setSort(event.target.value) }}
                className="cv-input !w-auto !py-2 text-sm"
              >
                {SORT_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
            </div>

            <div className="mt-3 flex flex-wrap gap-2">
              {STATUS_FILTERS.map((filter) => (
                <button
                  key={filter}
                  type="button"
                  onClick={() => { setPage(0); setStatus(filter) }}
                  className={`rounded-full border px-3 py-1 text-[11px] font-bold transition ${
                    status === filter
                      ? "border-emerald-500/70 bg-emerald-500/15 text-emerald-800 dark:text-emerald-200"
                      : "border-[var(--cv-border)] text-[var(--cv-muted)] hover:border-emerald-400/50"
                  }`}
                >
                  {filter.replace("_", " ")}
                </button>
              ))}
            </div>

            {error && (
              <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
                {error}
              </div>
            )}

            <div className="mt-3">
              {loading ? (
                <SkeletonTable rows={4} columns={4} />
              ) : items.length === 0 ? (
                <div className="cv-panel">
                  <EmptyState
                    icon="🎓"
                    title="No students found"
                    description={search || status !== "ALL"
                      ? "Try a different search or filter."
                      : "Enroll a student to get started."}
                  />
                </div>
              ) : (
                <div className="cv-panel overflow-x-auto">
                  <table className="w-full min-w-[720px] text-sm">
                    <thead>
                      <tr className="border-b border-[var(--cv-border)] text-left text-[11px] uppercase tracking-wide text-[var(--cv-muted)]">
                        <th className="p-3">Student</th>
                        <th className="p-3">Progress</th>
                        <th className="p-3">Lessons</th>
                        <th className="p-3">Status</th>
                        <th className="p-3">Last progress</th>
                        <th className="p-3">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {items.map((student) => (
                        <tr key={student.id} className="border-b border-[var(--cv-border)] last:border-b-0">
                          <td className="p-3">
                            <p className="font-bold">{student.username}</p>
                            <p className="text-[11px] text-[var(--cv-muted)]">{student.email}</p>
                          </td>
                          <td className="p-3">
                            <div className="flex items-center gap-2">
                              <div className="h-1.5 w-20 overflow-hidden rounded-full bg-[var(--cv-surface-2)]">
                                <div className="h-full rounded-full bg-gradient-to-r from-emerald-500 to-lime-400" style={{ width: `${student.progressPercent}%` }} />
                              </div>
                              <span className="text-[12px]">{student.progressPercent}%</span>
                            </div>
                            {student.currentLessonTitle && (
                              <p className="mt-1 text-[11px] text-[var(--cv-muted)]">Current: {student.currentLessonTitle}</p>
                            )}
                          </td>
                          <td className="p-3 text-[12px]">{student.completedLessons}/{student.totalLessons}</td>
                          <td className="p-3">
                            <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${STATUS_BADGE[student.status] || ""}`}>
                              {student.status}
                            </span>
                          </td>
                          <td className="p-3 text-[11px] text-[var(--cv-muted)]">
                            {student.lastProgressAt ? new Date(student.lastProgressAt).toLocaleString() : "—"}
                          </td>
                          <td className="p-3">
                            <div className="flex flex-wrap gap-2 text-[12px]">
                              <Link to={`/trainer/courses/${slug}/students/${student.id}`} className="font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-lime-300">
                                View
                              </Link>
                              <button
                                type="button"
                                onClick={() => setPendingRemove(student)}
                                className="text-red-400 hover:text-red-300"
                              >
                                Remove
                              </button>
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {data && data.totalPages > 1 && (
              <div className="mt-3 flex items-center justify-between text-[12px] text-[var(--cv-muted)]">
                <button
                  type="button"
                  onClick={() => setPage((value) => Math.max(0, value - 1))}
                  disabled={page === 0 || loading}
                  className="cv-secondary-btn !px-3 !py-1.5 disabled:opacity-40"
                >
                  ← Previous
                </button>
                <span>Page {data.page + 1} of {data.totalPages} · {data.total} students</span>
                <button
                  type="button"
                  onClick={() => setPage((value) => Math.min(data.totalPages - 1, value + 1))}
                  disabled={page >= data.totalPages - 1 || loading}
                  className="cv-secondary-btn !px-3 !py-1.5 disabled:opacity-40"
                >
                  Next →
                </button>
              </div>
            )}
          </div>

          <aside className="cv-panel h-fit rounded-2xl p-4">
            <h2 className="text-[14px] font-black">Add student</h2>
            <p className="mt-1 text-[12px] leading-5 text-[var(--cv-muted)]">
              Enroll an existing student account by username or email. Paid courses require an
              existing payment.
            </p>
            <form onSubmit={handleAdd} className="mt-3 space-y-2">
              <label className="block text-[12px] font-medium text-[var(--cv-muted)]" htmlFor="enroll-identifier">
                Student username or email
              </label>
              <input
                id="enroll-identifier"
                className="cv-input !py-2 text-sm"
                value={identifier}
                onChange={(event) => setIdentifier(event.target.value)}
                placeholder="e.g. alice or alice@example.com"
                required
              />
              <button type="submit" disabled={adding} className="cv-primary-btn w-full !py-2 text-sm disabled:opacity-60">
                {adding ? "Enrolling…" : "Enroll student"}
              </button>
            </form>
            <p className="mt-3 text-[11px] leading-4 text-[var(--cv-muted)]">
              Removal is only allowed when the enrollment has no learning, payment or certificate
              records.
            </p>
          </aside>
        </div>
      </section>

      <ConfirmModal
        open={Boolean(pendingRemove)}
        title="Remove enrollment?"
        message={`Remove ${pendingRemove?.username ?? "this student"} from this course? This is refused if any learning, payment or certificate records exist.`}
        confirmLabel="Remove"
        loading={working}
        onConfirm={handleRemove}
        onCancel={() => (!working ? setPendingRemove(null) : null)}
      />
    </main>
  )
}

export default CourseStudents
