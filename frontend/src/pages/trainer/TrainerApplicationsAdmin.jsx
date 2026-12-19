import { useEffect, useState } from "react"
import {
  approveTrainerApplication,
  listTrainerApplications,
  rejectTrainerApplication,
} from "../../api/trainerApplicationApi"
import { useToast } from "../../context/ToastContext"

const STATUS_FILTERS = ["PENDING_APPROVAL", "APPROVED", "REJECTED", "ALL"]

const STATUS_BADGE = {
  PENDING_APPROVAL: "bg-amber-400/20 text-amber-200",
  APPROVED: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-200",
  REJECTED: "bg-red-400/20 text-red-300",
}

function TrainerApplicationsAdmin() {
  const [status, setStatus] = useState("PENDING_APPROVAL")
  const [applications, setApplications] = useState([])
  const [selected, setSelected] = useState(null)
  const [note, setNote] = useState("")
  const [loading, setLoading] = useState(true)
  const [working, setWorking] = useState(false)
  const [error, setError] = useState("")
  const { showToast } = useToast()

  const load = async () => {
    setLoading(true)
    setError("")
    try {
      const response = await listTrainerApplications(status === "ALL" ? undefined : status)
      setApplications(response.data || [])
    } catch (err) {
      setError(err.response?.data?.message || "Could not load trainer applications.")
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load()
    // Reload when the filter changes.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [status])

  const review = async (action) => {
    if (!selected) return
    setWorking(true)
    setError("")
    try {
      if (action === "approve") {
        await approveTrainerApplication(selected.id, note)
        showToast?.("Trainer application approved.", "success")
      } else {
        await rejectTrainerApplication(selected.id, note)
        showToast?.("Trainer application rejected.", "success")
      }
      setSelected(null)
      setNote("")
      await load()
    } catch (err) {
      setError(err.response?.data?.message || "Could not review the application.")
    } finally {
      setWorking(false)
    }
  }

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-5xl px-4 py-10">
        <p className="cv-kicker">ADMIN REVIEW</p>
        <h1 className="mt-2 text-[30px] font-black tracking-tight">
          Trainer <span className="cv-gradient-text">applications.</span>
        </h1>
        <p className="mt-2 text-[13px] leading-5 text-[var(--cv-muted)]">
          Approve or reject trainer applications. Approving creates a TRAINER account; it never
          overwrites an existing account or changes an existing user's role.
        </p>

        <div className="mt-4 flex flex-wrap gap-2">
          {STATUS_FILTERS.map((filter) => (
            <button
              key={filter}
              type="button"
              onClick={() => setStatus(filter)}
              className={`rounded-full border px-3 py-1.5 text-[12px] font-bold transition ${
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
          <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-2.5 text-[13px] text-red-400">
            {error}
          </div>
        )}

        <div className="mt-4 grid gap-4 lg:grid-cols-[1.4fr_1fr]">
          <div className="cv-panel overflow-hidden">
            {loading ? (
              <p className="p-4 text-[13px] text-[var(--cv-muted)]">Loading applications…</p>
            ) : applications.length === 0 ? (
              <p className="p-4 text-[13px] text-[var(--cv-muted)]">No applications for this filter.</p>
            ) : (
              <ul className="divide-y divide-[var(--cv-border)]">
                {applications.map((application) => (
                  <li key={application.id}>
                    <button
                      type="button"
                      onClick={() => {
                        setSelected(application)
                        setNote("")
                      }}
                      className={`flex w-full flex-col gap-1 p-3.5 text-left transition hover:bg-emerald-500/10 ${
                        selected?.id === application.id ? "bg-emerald-500/10" : ""
                      }`}
                    >
                      <span className="flex flex-wrap items-center gap-2">
                        <span className="text-[13px] font-bold">{application.fullName}</span>
                        <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${STATUS_BADGE[application.status] || ""}`}>
                          {application.status}
                        </span>
                      </span>
                      <span className="text-[12px] text-[var(--cv-muted)]">
                        {application.username} · {application.email}
                      </span>
                      {application.professionalHeadline && (
                        <span className="text-[12px] text-[var(--cv-muted)]">{application.professionalHeadline}</span>
                      )}
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>

          <div className="cv-panel p-4">
            {!selected ? (
              <p className="text-[13px] text-[var(--cv-muted)]">Select an application to review it.</p>
            ) : (
              <div className="space-y-3">
                <h2 className="text-[15px] font-black">{selected.fullName}</h2>
                <dl className="space-y-1 text-[12px] text-[var(--cv-muted)]">
                  <p><b className="text-[var(--cv-text)]">Username:</b> {selected.username}</p>
                  <p><b className="text-[var(--cv-text)]">Email:</b> {selected.email}</p>
                  <p><b className="text-[var(--cv-text)]">Areas:</b> {selected.areasOfExpertise || "—"}</p>
                  <p><b className="text-[var(--cv-text)]">Status:</b> {selected.status}</p>
                </dl>
                {selected.status === "PENDING_APPROVAL" ? (
                  <>
                    <label className="block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="review-note">
                      Reviewer note (optional)
                    </label>
                    <textarea
                      id="review-note"
                      className="cv-input min-h-[80px]"
                      value={note}
                      onChange={(event) => setNote(event.target.value)}
                      placeholder="Why is this application approved or rejected?"
                      disabled={working}
                    />
                    <div className="flex gap-2">
                      <button
                        type="button"
                        onClick={() => review("approve")}
                        disabled={working}
                        className="cv-primary-btn flex-1 !py-2.5 disabled:cursor-not-allowed disabled:opacity-60"
                      >
                        {working ? "Working…" : "Approve"}
                      </button>
                      <button
                        type="button"
                        onClick={() => review("reject")}
                        disabled={working}
                        className="cv-secondary-btn flex-1 !py-2.5 disabled:cursor-not-allowed disabled:opacity-60"
                      >
                        Reject
                      </button>
                    </div>
                  </>
                ) : (
                  <p className="text-[12px] text-[var(--cv-muted)]">
                    This application was already reviewed{selected.reviewedBy ? ` by ${selected.reviewedBy}` : ""}.
                    {selected.reviewNote ? ` Note: ${selected.reviewNote}` : ""}
                  </p>
                )}
              </div>
            )}
          </div>
        </div>
      </section>
    </main>
  )
}

export default TrainerApplicationsAdmin
