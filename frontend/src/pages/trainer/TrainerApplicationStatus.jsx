import { useEffect, useState } from "react"
import { Link } from "react-router-dom"
import { getTrainerApplicationStatus } from "../../api/trainerApplicationApi"

const STORAGE_KEY = "srhcodeverse_trainer_application"

const STATUS_META = {
  PENDING_APPROVAL: {
    title: "Application under review",
    description: "An administrator is reviewing your application. Trainer access is not available yet.",
    tone: "border-amber-500/30 bg-amber-500/10 text-amber-200",
    badge: "bg-amber-400/20 text-amber-200",
  },
  APPROVED: {
    title: "Application approved",
    description: "Your trainer account is active. You can now log in and open the Trainer Dashboard.",
    tone: "border-emerald-500/30 bg-emerald-500/10 text-emerald-800 dark:text-emerald-200",
    badge: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-200",
  },
  REJECTED: {
    title: "Application rejected",
    description: "Your application was not approved. Review the note below and reapply if appropriate.",
    tone: "border-red-500/30 bg-red-500/10 text-red-300",
    badge: "bg-red-400/20 text-red-300",
  },
}

function readStoredApplication() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

function TrainerApplicationStatus() {
  const stored = readStoredApplication()
  const [lookup, setLookup] = useState({ id: stored?.id ?? "", email: stored?.email ?? "" })
  const [application, setApplication] = useState(null)
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(false)

  const check = async (id, email) => {
    if (!id || !email) {
      setError("Enter your application ID and email address.")
      return
    }
    setError("")
    setLoading(true)
    try {
      const response = await getTrainerApplicationStatus(id, email)
      setApplication(response.data)
    } catch (err) {
      setApplication(null)
      setError(err.response?.data?.message || "We could not find that application.")
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (stored?.id && stored?.email) {
      check(stored.id, stored.email)
    }
    // Run once for the stored application.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const meta = application ? STATUS_META[application.status] : null

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-lg px-4 py-12">
        <p className="cv-kicker">TRAINER APPLICATION</p>
        <h1 className="mt-2 text-[30px] font-black tracking-tight">
          Application <span className="cv-gradient-text">status.</span>
        </h1>
        <p className="mt-2 text-[13px] leading-5 text-[var(--cv-muted)]">
          Check whether your trainer application has been reviewed. Approval is required before a
          trainer account can log in.
        </p>

        {meta && (
          <div role="status" className={`mt-4 rounded-xl border p-4 text-sm ${meta.tone}`}>
            <span className={`inline-block rounded-full px-2.5 py-0.5 text-[11px] font-bold ${meta.badge}`}>
              {application.status}
            </span>
            <p className="mt-2 font-bold">{meta.title}</p>
            <p className="mt-1">{meta.description}</p>
            {application.reviewNote && (
              <p className="mt-2 text-[12px] opacity-90">Reviewer note: {application.reviewNote}</p>
            )}
          </div>
        )}

        {application?.status === "APPROVED" && (
          <Link to="/login" className="cv-primary-btn mt-3 flex w-full items-center justify-center !py-2.5">
            Log in as Trainer
          </Link>
        )}
        {application?.status === "REJECTED" && (
          <Link to="/register" className="cv-secondary-btn mt-3 flex w-full items-center justify-center !py-2.5">
            Apply again
          </Link>
        )}

        <form
          className="mt-5 space-y-3"
          onSubmit={(event) => {
            event.preventDefault()
            check(lookup.id.trim(), lookup.email.trim())
          }}
        >
          <div>
            <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="application-id">
              Application ID
            </label>
            <input
              id="application-id"
              className="cv-input"
              value={lookup.id}
              onChange={(event) => setLookup({ ...lookup, id: event.target.value })}
              placeholder="e.g. 12"
              inputMode="numeric"
              required
            />
          </div>
          <div>
            <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="application-email">
              Email address
            </label>
            <input
              id="application-email"
              type="email"
              className="cv-input"
              value={lookup.email}
              onChange={(event) => setLookup({ ...lookup, email: event.target.value })}
              placeholder="you@example.com"
              required
            />
          </div>
          {error && (
            <div role="alert" className="rounded-xl border border-red-500/20 bg-red-500/10 p-2.5 text-[13px] text-red-400">
              {error}
            </div>
          )}
          <button
            type="submit"
            disabled={loading}
            className="cv-primary-btn w-full !py-2.5 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loading ? "Checking..." : "Check status"}
          </button>
        </form>

        <p className="mt-4 text-center text-[13px] text-[var(--cv-muted)]">
          Already approved?{" "}
          <Link to="/login" className="font-bold text-emerald-500 transition hover:text-emerald-700 dark:text-lime-300">
            Login
          </Link>
        </p>
      </section>
    </main>
  )
}

export default TrainerApplicationStatus
