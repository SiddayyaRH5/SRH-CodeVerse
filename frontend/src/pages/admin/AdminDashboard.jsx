import { useEffect, useState } from "react"
import { Link } from "react-router-dom"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, Panel, StatCard, TableSkeleton, formatShortDate, getApiErrorMessage } from "../../components/management/ui"
import { getAdminDashboard } from "../../api/adminApi"

export default function AdminDashboard() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  const load = () => {
    setLoading(true)
    setError("")
    getAdminDashboard()
      .then((res) => {
        if (res.data && typeof res.data === "object" && !Array.isArray(res.data)) {
          setData(res.data)
        } else {
          setData(null)
          setError("Could not reach the backend API for live admin metrics.")
        }
      })
      .catch((err) => setError(getApiErrorMessage(err, "Unable to load admin dashboard")))
      .finally(() => setLoading(false))
  }

  useEffect(() => {
    load()
  }, [])

  return (
    <ManagementShell
      mode="admin"
      title="Admin Dashboard"
      subtitle="Live overview of users, courses, revenue, jobs, and recent platform activity."
      actions={
        <button
          type="button"
          onClick={load}
          className="rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] px-3.5 py-2 text-xs font-semibold text-[var(--cv-text)] hover:bg-[var(--cv-surface-2)]"
        >
          Refresh
        </button>
      }
    >
      <Banner tone="error" message={error} onDismiss={() => setError("")} />

      {loading ? (
        <div className="space-y-4">
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            {Array.from({ length: 8 }).map((_, i) => (
              <div key={i} className="h-24 rounded-2xl bg-[var(--cv-surface)] border border-[var(--cv-border)] animate-pulse" />
            ))}
          </div>
          <Panel title="Recent Activity">
            <TableSkeleton rows={5} />
          </Panel>
        </div>
      ) : data ? (
        <div className="space-y-6">
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            <StatCard label="Students" value={data.totalStudents ?? 0} hint={`${data.uniqueEnrolledStudents ?? 0} enrolled`} />
            <StatCard label="Trainers" value={data.totalTrainers ?? 0} hint={`${data.pendingInvitations ?? 0} pending invites`} />
            <StatCard label="Courses" value={data.totalCourses ?? 0} hint={`${data.publishedCourses ?? 0} published`} />
            <StatCard
              label="Pending Approvals"
              value={data.pendingCourseApprovals ?? 0}
              hint={`${data.draftCourses ?? 0} drafts`}
            />
            <StatCard label="Enrollments" value={data.totalEnrollments ?? 0} />
            <StatCard label="Revenue (Captured)" value={`₹${Number(data.capturedRevenueInr ?? 0).toLocaleString("en-IN")}`} />
            <StatCard label="Jobs" value={data.totalJobs ?? 0} hint={`${data.publishedJobs ?? 0} published`} />
            <StatCard label="Job Applications" value={data.totalJobApplications ?? 0} hint={`${data.totalCompanies ?? 0} companies`} />
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
            <Panel title="Quick Management" className="lg:col-span-1">
              <div className="flex flex-col gap-2 text-sm">
                <Link to="/admin/students" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                  Manage Students ({data.totalStudents ?? 0})
                </Link>
                <Link to="/admin/trainers" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                  Manage Trainers & Permissions
                </Link>
                <Link to="/admin/courses" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                  Review & Approve Courses ({data.pendingCourseApprovals ?? 0})
                </Link>
                <Link to="/admin/jobs" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                  Manage Jobs & Applications
                </Link>
                <Link to="/admin/announcements" className="rounded-xl border border-[var(--cv-border)] px-3 py-2 hover:bg-emerald-500/10 text-[var(--cv-text)]">
                  Send Announcement / Broadcast
                </Link>
              </div>
            </Panel>

            <Panel title="Recent Audit Activity" className="lg:col-span-2" actions={
              <Link to="/admin/audit-logs" className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                View all logs
              </Link>
            }>
              {!data.recentAuditLogs?.length ? (
                <p className="text-sm text-[var(--cv-muted)]">No audit events recorded yet.</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-sm">
                    <thead>
                      <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                        <th className="py-2 pr-3">Action</th>
                        <th className="py-2 pr-3">Actor</th>
                        <th className="py-2 pr-3">Target</th>
                        <th className="py-2">Date</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[var(--cv-border)]">
                      {data.recentAuditLogs.map((log) => (
                        <tr key={log.id}>
                          <td className="py-2 pr-3 font-medium text-[var(--cv-text)] whitespace-nowrap">{log.action}</td>
                          <td className="py-2 pr-3 text-[var(--cv-muted)]">{log.actor || "—"}</td>
                          <td className="py-2 pr-3 text-[var(--cv-muted)] truncate max-w-[180px]">{log.target || "—"}</td>
                          <td className="py-2 text-[var(--cv-muted)] whitespace-nowrap">{formatShortDate(log.createdAt)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Panel>
          </div>
        </div>
      ) : null}
    </ManagementShell>
  )
}
