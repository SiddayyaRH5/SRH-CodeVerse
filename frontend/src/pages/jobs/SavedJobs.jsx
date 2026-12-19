import { useEffect, useState } from "react"
import { Link } from "react-router-dom"
import { getSavedJobs, unsaveJob } from "../../api/jobApi"

function SavedJobs() {
  const [saved, setSaved] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  const load = () => {
    setLoading(true)
    getSavedJobs()
      .then((response) => setSaved(response.data))
      .catch((err) => setError(err.response?.data?.message || "Could not load saved jobs"))
      .finally(() => setLoading(false))
  }

  useEffect(() => {
    load()
  }, [])

  const remove = async (jobId) => {
    try {
      await unsaveJob(jobId)
      setSaved((previous) => previous.filter((item) => item.jobId !== jobId))
    } catch {
      setError("Could not remove this saved job")
    }
  }

  return (
    <div className="mx-auto max-w-4xl px-4 py-8">
      <h1 className="text-2xl font-black tracking-tight">Saved jobs</h1>
      <p className="mt-1 text-sm text-[var(--cv-muted)]">Keep interesting roles handy before you apply.</p>

      {loading && <p className="mt-6 text-[var(--cv-muted)]">Loading…</p>}
      {error && <p role="alert" className="mt-6 text-red-400">{error}</p>}
      {!loading && saved.length === 0 && (
        <div className="mt-6 rounded-2xl border border-dashed border-[var(--cv-border)] p-10 text-center">
          <p className="font-semibold">No saved jobs yet</p>
          <Link to="/jobs" className="mt-2 inline-block text-sm font-semibold text-emerald-700 dark:text-emerald-400">Browse jobs →</Link>
        </div>
      )}

      <ul className="mt-6 space-y-3">
        {saved.map((item) => (
          <li key={item.jobId} className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4">
            <div>
              <Link to={`/jobs/${item.jobId}`} className="font-bold hover:text-emerald-700 dark:text-emerald-400">{item.title}</Link>
              <p className="text-sm text-[var(--cv-muted)]">{item.companyName}{item.location ? ` · ${item.location}` : ""}</p>
            </div>
            <div className="flex gap-2">
              <Link to={`/jobs/${item.jobId}`} className="cv-secondary-btn text-xs">View</Link>
              <button type="button" onClick={() => remove(item.jobId)} className="cv-secondary-btn text-xs">Remove</button>
            </div>
          </li>
        ))}
      </ul>
    </div>
  )
}

export default SavedJobs
