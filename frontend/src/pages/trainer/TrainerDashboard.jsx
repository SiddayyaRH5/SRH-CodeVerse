import { useEffect, useState } from "react"
import { Link } from "react-router-dom"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, Panel, StatCard, StatusBadge, TableSkeleton, getApiErrorMessage } from "../../components/management/ui"
import { getTrainerDashboard, getRecentSubmissions, getProblemPerformance } from "../../api/trainerApi"
import { getTrainerDashboardOverview } from "../../api/trainerCourseApi"
import { getTrainerProblems } from "../../api/problemApi"
import { setTodaysChallenge } from "../../api/dailyChallengeApi"

function SetDailyChallengeCard() {
  const [problems, setProblems] = useState([])
  const [selectedId, setSelectedId] = useState("")
  const [rewardPoints, setRewardPoints] = useState(10)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState("")

  useEffect(() => {
    getTrainerProblems()
      .then((res) => setProblems(Array.isArray(res.data) ? res.data : []))
      .catch(() => setProblems([]))
  }, [])

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!selectedId) return
    setSaving(true)
    setMessage("")
    try {
      await setTodaysChallenge({ problemId: Number(selectedId), rewardPoints: Number(rewardPoints) })
      setMessage("Today's challenge updated.")
    } catch (err) {
      setMessage(getApiErrorMessage(err, "Failed to set challenge"))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Panel title="Set Daily Challenge">
      <form onSubmit={handleSubmit} className="flex flex-col gap-3 text-sm">
        {message && <p className="text-emerald-600 dark:text-emerald-400">{message}</p>}
        <select
          value={selectedId}
          onChange={(e) => setSelectedId(e.target.value)}
          className="cv-input !py-2"
          required
        >
          <option value="">Select a problem...</option>
          {[...problems].sort((a, b) => a.id - b.id).map((p) => (
            <option key={p.id} value={p.id}>
              {p.title} ({p.difficulty})
            </option>
          ))}
        </select>
        <div className="flex items-center gap-3">
          <label className="text-[var(--cv-muted)] whitespace-nowrap">Reward points</label>
          <input
            type="number"
            min={1}
            value={rewardPoints}
            onChange={(e) => setRewardPoints(e.target.value)}
            className="cv-input !py-1.5 !w-24"
          />
        </div>
        <button
          type="submit"
          disabled={saving || !selectedId}
          className="self-start rounded-xl bg-emerald-600 text-white font-semibold text-sm px-4 py-2 hover:bg-emerald-700 disabled:opacity-50"
        >
          {saving ? "Saving..." : "Set Today's Challenge"}
        </button>
      </form>
    </Panel>
  )
}

function TrainerDashboard() {
  const [overview, setOverview] = useState(null)
  const [legacy, setLegacy] = useState(null)
  const [recent, setRecent] = useState([])
  const [performance, setPerformance] = useState([])
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    Promise.allSettled([
      getTrainerDashboardOverview(),
      getTrainerDashboard(),
      getRecentSubmissions(),
      getProblemPerformance(),
    ])
      .then(([ovRes, dashRes, recentRes, perfRes]) => {
        const isObj = (v) => v && typeof v === "object" && !Array.isArray(v)
        const ovOk = ovRes.status === "fulfilled" && isObj(ovRes.value?.data)
        const dashOk = dashRes.status === "fulfilled" && isObj(dashRes.value?.data)
        if (ovOk) setOverview(ovRes.value.data)
        if (dashOk) setLegacy(dashRes.value.data)
        if (recentRes.status === "fulfilled" && Array.isArray(recentRes.value?.data)) {
          setRecent(recentRes.value.data)
        }
        if (perfRes.status === "fulfilled" && Array.isArray(perfRes.value?.data)) {
          setPerformance(perfRes.value.data)
        }
        if (!ovOk && !dashOk) {
          setError(
            ovRes.status === "rejected"
              ? getApiErrorMessage(ovRes.reason, "Failed to load dashboard")
              : "Could not reach the backend API."
          )
        }
      })
      .finally(() => setLoading(false))
  }, [])

  const perms = overview?.permissions || {}

  return (
    <ManagementShell
      mode="trainer"
      title="Trainer Dashboard"
      subtitle="Manage your assigned courses, grading queues, cohorts, and practice problems."
      actions={
        <Link
          to="/trainer/courses/new"
          className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
        >
          + Create Course
        </Link>
      }
    >
      <Banner tone="error" message={error} onDismiss={() => setError("")} />

      {loading ? (
        <Panel><TableSkeleton rows={6} /></Panel>
      ) : (
        <div className="space-y-6">
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            <StatCard
              label="Assigned Courses"
              value={overview?.assignedCourses ?? 0}
              hint={`${overview?.publishedCourses ?? 0} published`}
            />
            <StatCard
              label="Enrolled Students"
              value={overview?.enrolledStudents ?? legacy?.totalStudents ?? 0}
              hint={`${overview?.cohorts ?? 0} cohorts`}
            />
            <StatCard
              label="Pending Grading"
              value={(overview?.pendingAssignmentsToGrade ?? 0) + (overview?.pendingQuizAttemptsToGrade ?? 0)}
              hint={`${overview?.pendingAssignmentsToGrade ?? 0} assignments · ${overview?.pendingQuizAttemptsToGrade ?? 0} quizzes`}
            />
            <StatCard
              label="Practice Problems"
              value={legacy?.totalProblems ?? 0}
              hint={legacy ? `${legacy.successRate}% success rate` : undefined}
            />
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
            <Panel title="Quick Actions" className="lg:col-span-1">
              <div className="flex flex-col gap-2 text-sm">
                <Link to="/trainer/courses" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                  Manage My Courses
                </Link>
                <Link to="/trainer/courses/new" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 font-medium">
                  + Create New Course
                </Link>
                <Link to="/trainer/problems" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                  Manage Problems
                </Link>
                <Link to="/trainer/students" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                  View My Students
                </Link>
                {perms.canManageJobs && (
                  <Link to="/trainer/jobs" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                    Manage Job Postings
                  </Link>
                )}
              </div>
              {overview?.permissions && (
                <div className="mt-4 pt-3 border-t border-[var(--cv-border)]">
                  <p className="text-[11px] font-semibold uppercase text-[var(--cv-muted)] mb-2">Studio Permissions</p>
                  <div className="flex flex-wrap gap-1.5 text-[11px]">
                    <StatusBadge value={perms.canCreateCourses ? "ACTIVE" : "DEACTIVATED"} />
                    <span className="text-[var(--cv-muted)]">
                      {perms.canPublishDirectly ? "Direct publish" : "Approval required"}
                      {perms.canManageJobs ? " · Jobs enabled" : ""}
                    </span>
                  </div>
                </div>
              )}
            </Panel>

            <Panel title="My Courses" className="lg:col-span-2" actions={
              <Link to="/trainer/courses" className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                View all
              </Link>
            }>
              {!Array.isArray(overview?.courses) || overview.courses.length === 0 ? (
                <p className="text-sm text-[var(--cv-muted)]">No courses assigned yet.</p>
              ) : (
                <div className="divide-y divide-[var(--cv-border)]">
                  {overview.courses.slice(0, 6).map((c) => (
                    <div key={c.slug} className="py-2.5 flex flex-wrap items-center justify-between gap-2 text-sm">
                      <div>
                        <p className="font-semibold text-[var(--cv-text)]">{c.title}</p>
                        <p className="text-xs text-[var(--cv-muted)]">
                          {c.enrolledStudents ?? 0} students · {c.lessonCount ?? 0} lessons
                        </p>
                      </div>
                      <div className="flex items-center gap-3 text-xs">
                        <StatusBadge value={c.status} />
                        <Link to={`/trainer/courses/${c.slug}/curriculum`} className="font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                          Curriculum
                        </Link>
                        <Link to={`/trainer/courses/${c.slug}/content`} className="font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                          Content
                        </Link>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </Panel>
          </div>

          <SetDailyChallengeCard />

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            <Panel title="Recent Submissions">
              <div className="text-sm">
                <div className="grid grid-cols-4 text-xs uppercase text-[var(--cv-muted)] pb-2 border-b border-[var(--cv-border)] mb-2">
                  <span>Student</span>
                  <span>Problem</span>
                  <span>Status</span>
                  <span>Time</span>
                </div>
                {recent.length === 0 ? (
                  <p className="text-[var(--cv-muted)] py-2">No submissions yet.</p>
                ) : (
                  recent.map((r, i) => (
                    <div key={i} className="grid grid-cols-4 py-1.5 text-[var(--cv-muted)]">
                      <span className="text-[var(--cv-text)] truncate">{r.studentUsername}</span>
                      <span className="truncate pr-2">{r.problemTitle}</span>
                      <span className={r.status === "PASSED" ? "text-emerald-600 dark:text-emerald-400" : "text-red-500"}>
                        {r.status === "PASSED" ? "Passed" : "Failed"}
                      </span>
                      <span className="text-xs">{timeAgo(r.submittedAt)}</span>
                    </div>
                  ))
                )}
              </div>
            </Panel>

            <Panel title="Problem Performance">
              <div className="flex flex-col gap-1.5 text-sm">
                {performance.length === 0 ? (
                  <p className="text-[var(--cv-muted)]">No submission data yet.</p>
                ) : (
                  performance.map((p, i) => (
                    <div key={i} className="flex justify-between text-[var(--cv-muted)]">
                      <span className="text-[var(--cv-text)]">{p.problemTitle}</span>
                      <span>{p.successRate}% success</span>
                    </div>
                  ))
                )}
              </div>
            </Panel>
          </div>
        </div>
      )}
    </ManagementShell>
  )
}

function timeAgo(isoString) {
  const seconds = Math.floor((new Date() - new Date(isoString)) / 1000)
  if (Number.isNaN(seconds)) return "—"
  if (seconds < 60) return `${seconds}s ago`
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes}m ago`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours}h ago`
  const days = Math.floor(hours / 24)
  return `${days}d ago`
}

export default TrainerDashboard