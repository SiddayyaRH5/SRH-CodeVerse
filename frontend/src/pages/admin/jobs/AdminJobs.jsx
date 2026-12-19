import { useCallback, useEffect, useState } from "react"
import { Link } from "react-router-dom"
import { listAdminJobs, updateJobStatus } from "../../../api/adminJobApi"
import StatusBadge from "../../../components/jobs/StatusBadge"

const STATUSES = ["DRAFT", "PUBLISHED", "CLOSED", "ARCHIVED"]

function AdminJobs() {
  const [status, setStatus] = useState("")
  const [page, setPage] = useState(0)
  const [result, setResult] = useState({ content: [], totalPages: 0, totalElements: 0 })
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(true)

  const load = useCallback(() => {
    setLoading(true)
    listAdminJobs({ ...(status ? { status } : {}), page, size: 10 })
      .then((response) => setResult(response.data))
      .catch((err) => setError(err.response?.data?.message || "Could not load jobs"))
      .finally(() => setLoading(false))
  }, [status, page])

  useEffect(() => {
    load()
  }, [load])

  const changeStatus = async (job, next) => {
    try {
      await updateJobStatus(job.id, next)
      load()
    } catch (err) {
      setError(err.response?.data?.message || "Could not update job status")
    }
  }

  return (
    <div className="mx-auto max-w-6xl px-4 py-8">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-black tracking-tight">Job management</h1>
          <p className="mt-1 text-sm text-[var(--cv-muted)]">Create, publish and manage job postings and their applications.</p>
        </div>
        <Link to="/admin/jobs/new" className="cv-primary-btn text-sm">+ Create job</Link>
      </header>

      {error && <p role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-sm text-red-400">{error}</p>}

      <div className="mt-5 flex flex-wrap items-center gap-2">
        <button type="button" onClick={() => { setStatus(""); setPage(0) }} className={`cv-secondary-btn text-xs ${status === "" ? "border-emerald-400/60" : ""}`}>All</button>
        {STATUSES.map((value) => (
          <button key={value} type="button" onClick={() => { setStatus(value); setPage(0) }} className={`cv-secondary-btn text-xs ${status === value ? "border-emerald-400/60" : ""}`}>
            {value}
          </button>
        ))}
      </div>

      {loading && <p className="mt-6 text-[var(--cv-muted)]">Loading…</p>}

      {!loading && (
        <div className="mt-5 overflow-x-auto rounded-2xl border border-[var(--cv-border)]">
          <table className="w-full min-w-[760px] text-left text-sm">
            <thead className="bg-[var(--cv-surface-2)] text-xs uppercase tracking-wide text-[var(--cv-muted)]">
              <tr>
                <th className="px-4 py-3">Role</th>
                <th className="px-4 py-3">Company</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Deadline</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody>
              {result.content.map((job) => (
                <tr key={job.id} className="border-t border-[var(--cv-border)]">
                  <td className="px-4 py-3 font-semibold">{job.title}</td>
                  <td className="px-4 py-3 text-[var(--cv-muted)]">{job.companyName}</td>
                  <td className="px-4 py-3"><StatusBadge status={job.status} /></td>
                  <td className="px-4 py-3 text-[var(--cv-muted)]">{job.applicationDeadline ? new Date(job.applicationDeadline).toLocaleDateString() : "—"}</td>
                  <td className="px-4 py-3">
                    <div className="flex flex-wrap justify-end gap-2 text-xs">
                      <Link to={`/admin/jobs/${job.id}/edit`} className="font-semibold text-emerald-700 dark:text-emerald-400 hover:underline">Edit</Link>
                      <Link to={`/admin/jobs/${job.id}/applications`} className="font-semibold text-emerald-700 dark:text-lime-300 hover:underline">Applications</Link>
                      {job.status !== "PUBLISHED" && (
                        <button type="button" onClick={() => changeStatus(job, "PUBLISHED")} className="font-semibold text-emerald-700 dark:text-emerald-400 hover:underline">Publish</button>
                      )}
                      {job.status === "PUBLISHED" && (
                        <button type="button" onClick={() => changeStatus(job, "CLOSED")} className="font-semibold text-amber-400 hover:underline">Close</button>
                      )}
                      {job.status !== "ARCHIVED" && (
                        <button type="button" onClick={() => changeStatus(job, "ARCHIVED")} className="font-semibold text-zinc-400 hover:underline">Archive</button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
              {result.content.length === 0 && (
                <tr><td colSpan={5} className="px-4 py-10 text-center text-[var(--cv-muted)]">No jobs yet. Create your first posting.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      )}

      {result.totalPages > 1 && (
        <nav className="mt-5 flex items-center justify-center gap-3">
          <button type="button" className="cv-secondary-btn text-xs" disabled={page === 0} onClick={() => setPage((value) => value - 1)}>Previous</button>
          <span className="text-xs text-[var(--cv-muted)]">Page {page + 1} of {result.totalPages}</span>
          <button type="button" className="cv-secondary-btn text-xs" disabled={page + 1 >= result.totalPages} onClick={() => setPage((value) => value + 1)}>Next</button>
        </nav>
      )}
    </div>
  )
}

export default AdminJobs
