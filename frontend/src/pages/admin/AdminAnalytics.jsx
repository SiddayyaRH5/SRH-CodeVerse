import { useEffect, useState } from "react"
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, Panel, StatCard, TableSkeleton, getApiErrorMessage } from "../../components/management/ui"
import { getAdminAnalytics } from "../../api/adminApi"

function toChartData(obj) {
  if (!obj || typeof obj !== "object") return []
  return Object.entries(obj).map(([name, value]) => ({ name, value: Number(value) || 0 }))
}

export default function AdminAnalytics() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  useEffect(() => {
    getAdminAnalytics()
      .then((res) => {
        if (res.data && typeof res.data === "object" && !Array.isArray(res.data)) {
          setData(res.data)
        } else {
          setError("Could not reach the backend API for analytics.")
        }
      })
      .catch((err) => setError(getApiErrorMessage(err, "Unable to load analytics")))
      .finally(() => setLoading(false))
  }, [])

  const overview = data?.overview || {}
  const categoryData = toChartData(data?.coursesByCategory)
  const jobStatusData = toChartData(data?.jobAnalytics?.jobsByStatus)
  const appStatusData = toChartData(data?.jobAnalytics?.applicationsByStatus)

  return (
    <ManagementShell
      mode="admin"
      title="Platform Analytics"
      subtitle="Enrollments, category distribution, user breakdowns, and hiring pipeline metrics."
    >
      <Banner tone="error" message={error} onDismiss={() => setError("")} />
      {loading ? (
        <Panel><TableSkeleton rows={6} /></Panel>
      ) : data ? (
        <div className="space-y-6">
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            <StatCard label="Active Users" value={overview.activeUsers ?? 0} />
            <StatCard label="Suspended Users" value={overview.suspendedUsers ?? 0} />
            <StatCard label="Total Enrollments" value={overview.totalEnrollments ?? 0} />
            <StatCard label="Revenue (INR)" value={`₹${Number(overview.capturedRevenueInr ?? 0).toLocaleString("en-IN")}`} />
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <Panel title="Courses by Category">
              {categoryData.length === 0 ? (
                <p className="text-sm text-[var(--cv-muted)]">No course data yet.</p>
              ) : (
                <div className="h-64 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={categoryData}>
                      <CartesianGrid strokeDasharray="3 3" strokeOpacity={0.2} />
                      <XAxis dataKey="name" tick={{ fontSize: 11 }} />
                      <YAxis allowDecimals={false} tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="value" fill="#059669" radius={[6, 6, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              )}
            </Panel>

            <Panel title="Job Postings by Status">
              {jobStatusData.length === 0 ? (
                <p className="text-sm text-[var(--cv-muted)]">No job data yet.</p>
              ) : (
                <div className="h-64 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={jobStatusData}>
                      <CartesianGrid strokeDasharray="3 3" strokeOpacity={0.2} />
                      <XAxis dataKey="name" tick={{ fontSize: 11 }} />
                      <YAxis allowDecimals={false} tick={{ fontSize: 11 }} />
                      <Tooltip />
                      <Bar dataKey="value" fill="#16a34a" radius={[6, 6, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              )}
            </Panel>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <Panel title="Top Courses by Enrollment">
              {(data.topCourses || []).length === 0 ? (
                <p className="text-sm text-[var(--cv-muted)]">No enrollments yet.</p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-sm">
                    <thead>
                      <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                        <th className="py-2 pr-3">Course</th>
                        <th className="py-2 pr-3">Category</th>
                        <th className="py-2 text-right">Enrolled</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[var(--cv-border)]">
                      {data.topCourses.map((c) => (
                        <tr key={c.slug}>
                          <td className="py-2 pr-3 font-medium text-[var(--cv-text)]">{c.title}</td>
                          <td className="py-2 pr-3 text-[var(--cv-muted)]">{c.category}</td>
                          <td className="py-2 text-right font-semibold tabular-nums text-[var(--cv-text)]">{c.enrolledStudents}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </Panel>

            <Panel title="Job Applications by Status">
              {appStatusData.length === 0 ? (
                <p className="text-sm text-[var(--cv-muted)]">No applications yet.</p>
              ) : (
                <div className="space-y-2">
                  {appStatusData.map((row) => (
                    <div key={row.name} className="flex items-center justify-between rounded-xl border border-[var(--cv-border)] px-3 py-2 text-sm">
                      <span className="text-[var(--cv-text)]">{row.name}</span>
                      <span className="font-bold tabular-nums text-emerald-700 dark:text-emerald-400">{row.value}</span>
                    </div>
                  ))}
                </div>
              )}
            </Panel>
          </div>
        </div>
      ) : null}
    </ManagementShell>
  )
}
