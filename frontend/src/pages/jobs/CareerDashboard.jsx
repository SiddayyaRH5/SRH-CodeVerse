import { useCallback, useEffect, useState } from "react"
import { Link } from "react-router-dom"
import { getCareerDashboard, getMyApplications, withdrawApplication } from "../../api/jobApi"
import StatusBadge from "../../components/jobs/StatusBadge"

const STAT_CARDS = [
  ["totalApplications", "Total"],
  ["underReview", "Under review"],
  ["shortlisted", "Shortlisted"],
  ["interviewsScheduled", "Interviews"],
  ["selected", "Selected"],
  ["rejected", "Rejected"],
]

const WITHDRAWABLE = new Set(["APPLIED", "UNDER_REVIEW", "SHORTLISTED", "ASSESSMENT", "INTERVIEW_SCHEDULED"])

function CareerDashboard() {
  const [stats, setStats] = useState(null)
  const [applications, setApplications] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  const load = useCallback(() => {
    setLoading(true)
    setError("")
    Promise.all([getCareerDashboard(), getMyApplications()])
      .then(([dashboard, list]) => {
        setStats(dashboard.data)
        setApplications(list.data)
      })
      .catch((err) => setError(err.response?.data?.message || "Could not load your applications"))
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const withdraw = async (applicationId) => {
    if (!window.confirm("Withdraw this application? This cannot be undone.")) return
    try {
      await withdrawApplication(applicationId, "Withdrawn by student")
      load()
    } catch (err) {
      setError(err.response?.data?.message || "Could not withdraw this application")
    }
  }

  return (
    <div className="mx-auto max-w-6xl px-4 py-8">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-black tracking-tight">Career dashboard</h1>
          <p className="mt-1 text-sm text-[var(--cv-muted)]">Track every application, interview and outcome in one place.</p>
        </div>
        <Link to="/jobs" className="cv-primary-btn text-sm">Find jobs</Link>
      </header>

      {error && <p role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-sm text-red-400">{error}</p>}

      {stats && (
        <div className="mt-6 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
          {STAT_CARDS.map(([key, label]) => (
            <div key={key} className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4">
              <p className="text-2xl font-black">{stats[key] ?? 0}</p>
              <p className="text-xs text-[var(--cv-muted)]">{label}</p>
            </div>
          ))}
        </div>
      )}

      <section className="mt-8">
        <h2 className="text-lg font-bold">My applications</h2>
        {loading && <p className="mt-3 text-[var(--cv-muted)]">Loading…</p>}
        {!loading && applications.length === 0 && (
          <div className="mt-3 rounded-2xl border border-dashed border-[var(--cv-border)] p-10 text-center">
            <p className="font-semibold">You have not applied to any job yet</p>
            <Link to="/jobs" className="mt-2 inline-block text-sm font-semibold text-emerald-700 dark:text-emerald-400">Explore open roles →</Link>
          </div>
        )}
        {applications.length > 0 && (
          <div className="mt-3 overflow-x-auto rounded-2xl border border-[var(--cv-border)]">
            <table className="w-full min-w-[640px] text-left text-sm">
              <thead className="bg-[var(--cv-surface-2)] text-xs uppercase tracking-wide text-[var(--cv-muted)]">
                <tr>
                  <th className="px-4 py-3">Role</th>
                  <th className="px-4 py-3">Company</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Applied</th>
                  <th className="px-4 py-3">Updated</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {applications.map((application) => (
                  <tr key={application.id} className="border-t border-[var(--cv-border)]">
                    <td className="px-4 py-3 font-semibold">
                      <Link to={`/jobs/${application.jobId}`} className="hover:text-emerald-700 dark:text-emerald-400">{application.jobTitle}</Link>
                    </td>
                    <td className="px-4 py-3 text-[var(--cv-muted)]">{application.companyName}</td>
                    <td className="px-4 py-3"><StatusBadge status={application.status} /></td>
                    <td className="px-4 py-3 text-[var(--cv-muted)]">{new Date(application.appliedAt).toLocaleDateString()}</td>
                    <td className="px-4 py-3 text-[var(--cv-muted)]">{application.updatedAt ? new Date(application.updatedAt).toLocaleDateString() : "—"}</td>
                    <td className="px-4 py-3 text-right">
                      {WITHDRAWABLE.has(application.status) && (
                        <button type="button" onClick={() => withdraw(application.id)} className="text-xs font-semibold text-red-400 hover:underline">
                          Withdraw
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  )
}

export default CareerDashboard
