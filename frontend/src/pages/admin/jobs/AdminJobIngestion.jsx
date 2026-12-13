import { useCallback, useEffect, useState } from "react"
import {
  expireStaleJobs,
  getIngestionRuns,
  getIngestionStatus,
  retryIngestion,
  runIngestion,
} from "../../../api/adminJobIngestionApi"
import { SkeletonTable } from "../../../components/common/Skeleton"
import { useToast } from "../../../context/ToastContext"

function StatCard({ label, value }) {
  return (
    <div className="rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-3">
      <p className="text-[11px] uppercase tracking-wide text-[var(--cv-muted)]">{label}</p>
      <p className="mt-1 text-xl font-black">{value ?? 0}</p>
    </div>
  )
}

function AdminJobIngestion() {
  const { showToast } = useToast()
  const [status, setStatus] = useState(null)
  const [runs, setRuns] = useState([])
  const [loading, setLoading] = useState(true)
  const [working, setWorking] = useState("")
  const [error, setError] = useState("")

  const load = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      const [statusResponse, runsResponse] = await Promise.all([getIngestionStatus(), getIngestionRuns()])
      setStatus(statusResponse.data)
      setRuns(runsResponse.data || [])
    } catch (err) {
      setError(err.response?.data?.message || "Could not load ingestion status.")
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const run = async (action, label) => {
    setWorking(action)
    setError("")
    try {
      if (action === "run") await runIngestion()
      if (action === "retry") await retryIngestion()
      if (action === "expire") await expireStaleJobs()
      showToast?.(`${label} completed.`, "success")
      await load()
    } catch (err) {
      setError(err.response?.data?.message || `${label} failed.`)
    } finally {
      setWorking("")
    }
  }

  const sourceWise = status?.sourceWise || {}

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-6xl px-4 py-8">
        <p className="cv-kicker">ADMIN · JOB DISCOVERY</p>
        <h1 className="mt-1 text-[26px] font-black tracking-tight">
          Ingestion <span className="cv-gradient-text">dashboard.</span>
        </h1>
        <p className="mt-1 text-[12px] text-[var(--cv-muted)]">
          Automated discovery runs daily at 06:00 IST. Postings expire after 14 days. Applications and
          status history are never deleted.
        </p>

        {error && (
          <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        <div className="mt-4 flex flex-wrap gap-2">
          <button type="button" onClick={() => run("run", "Discovery run")} disabled={Boolean(working)}
            className="cv-primary-btn !px-4 !py-2 text-sm disabled:opacity-60">
            {working === "run" ? "Running…" : "Run discovery now"}
          </button>
          <button type="button" onClick={() => run("retry", "Retry")} disabled={Boolean(working)}
            className="cv-secondary-btn !px-4 !py-2 text-sm disabled:opacity-60">
            Retry ingestion
          </button>
          <button type="button" onClick={() => run("expire", "Expiry")} disabled={Boolean(working)}
            className="cv-secondary-btn !px-4 !py-2 text-sm disabled:opacity-60">
            Expire stale jobs
          </button>
          <button type="button" onClick={load} disabled={loading}
            className="cv-secondary-btn !px-4 !py-2 text-sm disabled:opacity-60">
            Refresh
          </button>
        </div>

        {loading ? (
          <div className="mt-5"><SkeletonTable rows={3} columns={4} /></div>
        ) : (
          <>
            <div className="mt-5 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
              <StatCard label="Active jobs" value={status?.totalActiveJobs} />
              <StatCard label="Discovered today" value={status?.jobsDiscoveredToday} />
              <StatCard label="Published today" value={status?.jobsPublishedToday} />
              <StatCard label="Expired jobs" value={status?.expiredJobs} />
              <StatCard label="Rejected (last run)" value={status?.rejectedDuringValidation} />
              <StatCard label="Duplicates (last run)" value={status?.duplicateJobsSkipped} />
            </div>

            <div className="mt-4 grid gap-4 lg:grid-cols-[1fr_1.4fr]">
              <div className="cv-panel rounded-2xl p-4">
                <h2 className="text-[14px] font-black">Source-wise statistics</h2>
                {Object.keys(sourceWise).length === 0 ? (
                  <p className="mt-2 text-[12px] text-[var(--cv-muted)]">No ingested jobs yet.</p>
                ) : (
                  <ul className="mt-2 space-y-1.5 text-[12px]">
                    {Object.entries(sourceWise).map(([source, count]) => (
                      <li key={source} className="flex justify-between">
                        <span className="text-[var(--cv-muted)]">{source}</span>
                        <span>{count}</span>
                      </li>
                    ))}
                  </ul>
                )}
                <h2 className="mt-4 text-[14px] font-black">Last scheduler error</h2>
                <p className="mt-1 text-[12px] text-[var(--cv-muted)]">
                  {status?.lastSchedulerError || "None recorded."}
                </p>
              </div>

              <div className="cv-panel overflow-x-auto rounded-2xl p-4">
                <h2 className="text-[14px] font-black">Run history</h2>
                {runs.length === 0 ? (
                  <p className="mt-2 text-[12px] text-[var(--cv-muted)]">No ingestion runs recorded yet.</p>
                ) : (
                  <table className="mt-2 w-full min-w-[520px] text-[12px]">
                    <thead>
                      <tr className="border-b border-[var(--cv-border)] text-left text-[10px] uppercase tracking-wide text-[var(--cv-muted)]">
                        <th className="py-2">Started</th>
                        <th className="py-2">Trigger</th>
                        <th className="py-2">Status</th>
                        <th className="py-2">Found</th>
                        <th className="py-2">Published</th>
                        <th className="py-2">Dup</th>
                        <th className="py-2">Rejected</th>
                      </tr>
                    </thead>
                    <tbody>
                      {runs.map((entry) => (
                        <tr key={entry.runId} className="border-b border-[var(--cv-border)] last:border-b-0">
                          <td className="py-2 text-[var(--cv-muted)]">
                            {entry.startedAt ? new Date(entry.startedAt).toLocaleString() : "—"}
                          </td>
                          <td className="py-2">{entry.triggerType}</td>
                          <td className="py-2">{entry.status}</td>
                          <td className="py-2">{entry.discovered}</td>
                          <td className="py-2">{entry.published}</td>
                          <td className="py-2">{entry.duplicates}</td>
                          <td className="py-2">{entry.rejected}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>
            </div>
          </>
        )}
      </section>
    </main>
  )
}

export default AdminJobIngestion
