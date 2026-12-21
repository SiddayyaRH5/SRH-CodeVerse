import { useEffect, useState } from "react"
import { Link, useSearchParams } from "react-router-dom"
import { acceptTrainerInvitation, validateTrainerInvitation } from "../../api/adminApi"
import { Banner, getApiErrorMessage } from "../../components/management/ui"

export default function TrainerAcceptInvite() {
  const [searchParams] = useSearchParams()
  const initialToken = searchParams.get("token") || ""

  const [token, setToken] = useState(initialToken)
  const [invite, setInvite] = useState(null)
  const [checking, setChecking] = useState(Boolean(initialToken))
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState("")
  const [completed, setCompleted] = useState(null)
  const [form, setForm] = useState({
    username: "",
    fullName: "",
    password: "",
    confirmPassword: "",
    headline: "",
    phone: "",
  })

  useEffect(() => {
    if (!initialToken) {
      setChecking(false)
      return
    }
    let active = true
    setChecking(true)
    setError("")
    validateTrainerInvitation(initialToken)
      .then((res) => {
        if (!active) return
        setInvite(res.data)
        setForm((prev) => ({
          ...prev,
          fullName: prev.fullName || res.data?.fullName || "",
        }))
      })
      .catch((err) => {
        if (!active) return
        setInvite(null)
        setError(getApiErrorMessage(err, "This invitation link is invalid or has expired."))
      })
      .finally(() => {
        if (active) setChecking(false)
      })
    return () => {
      active = false
    }
  }, [initialToken])

  const handleManualVerify = async (e) => {
    e.preventDefault()
    if (!token.trim()) return
    setChecking(true)
    setError("")
    try {
      const res = await validateTrainerInvitation(token.trim())
      setInvite(res.data)
      setForm((prev) => ({
        ...prev,
        fullName: prev.fullName || res.data?.fullName || "",
      }))
    } catch (err) {
      setInvite(null)
      setError(getApiErrorMessage(err, "This invitation token is invalid or has expired."))
    } finally {
      setChecking(false)
    }
  }

  const handleActivate = async (e) => {
    e.preventDefault()
    setError("")
    if (form.password.length < 8) {
      setError("Password must be at least 8 characters long.")
      return
    }
    if (form.password !== form.confirmPassword) {
      setError("Passwords do not match.")
      return
    }
    setSubmitting(true)
    try {
      const res = await acceptTrainerInvitation({
        token: token.trim(),
        username: form.username.trim(),
        fullName: form.fullName.trim(),
        password: form.password,
        headline: form.headline.trim(),
        phone: form.phone.trim(),
      })
      setCompleted(res.data)
    } catch (err) {
      setError(getApiErrorMessage(err, "Could not activate trainer account."))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="mx-auto max-w-lg px-5 py-12">
      <div className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-6 shadow-sm">
        <p className="text-xs font-semibold uppercase tracking-wide text-emerald-700 dark:text-emerald-400">
          KodingTree Trainer Studio
        </p>
        <h1 className="mt-1 text-2xl font-bold text-[var(--cv-text)]">Activate Trainer Account</h1>
        <p className="mt-1 text-sm text-[var(--cv-muted)]">
          Set up your credentials using your administrator-issued trainer invitation.
        </p>

        <div className="mt-4">
          <Banner tone="error" message={error} onDismiss={() => setError("")} />
        </div>

        {completed ? (
          <div className="mt-4 space-y-4 text-sm">
            <Banner
              tone="success"
              message={`Trainer account @${completed.username} is active. You can now sign in to Trainer Studio.`}
            />
            <Link
              to="/login"
              className="inline-flex w-full items-center justify-center rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700"
            >
              Sign in to Trainer Studio
            </Link>
          </div>
        ) : checking ? (
          <p className="mt-6 text-sm text-[var(--cv-muted)]">Validating invitation...</p>
        ) : !invite ? (
          <form onSubmit={handleManualVerify} className="mt-5 space-y-3 text-sm">
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--cv-muted)]">
                Invitation Token
              </label>
              <input
                required
                value={token}
                onChange={(e) => setToken(e.target.value)}
                placeholder="Paste your invitation token"
                className="cv-input !py-2.5 w-full font-mono text-xs"
              />
            </div>
            <button
              type="submit"
              disabled={!token.trim()}
              className="w-full rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              Verify Invitation
            </button>
          </form>
        ) : (
          <form onSubmit={handleActivate} className="mt-5 space-y-3 text-sm">
            <div className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-800 dark:text-emerald-300">
              Invited email: <span className="font-semibold">{invite.email}</span>
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--cv-muted)]">Username</label>
              <input
                required
                value={form.username}
                onChange={(e) => setForm({ ...form, username: e.target.value })}
                placeholder="e.g. trainer_alex"
                className="cv-input !py-2 w-full"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--cv-muted)]">Full Name</label>
              <input
                value={form.fullName}
                onChange={(e) => setForm({ ...form, fullName: e.target.value })}
                className="cv-input !py-2 w-full"
              />
            </div>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--cv-muted)]">Password</label>
                <input
                  required
                  type="password"
                  minLength={8}
                  value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                  className="cv-input !py-2 w-full"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-[var(--cv-muted)]">Confirm Password</label>
                <input
                  required
                  type="password"
                  minLength={8}
                  value={form.confirmPassword}
                  onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })}
                  className="cv-input !py-2 w-full"
                />
              </div>
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--cv-muted)]">Headline (optional)</label>
              <input
                value={form.headline}
                onChange={(e) => setForm({ ...form, headline: e.target.value })}
                placeholder="Senior Java & QA Mentor"
                className="cv-input !py-2 w-full"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--cv-muted)]">Phone (optional)</label>
              <input
                value={form.phone}
                onChange={(e) => setForm({ ...form, phone: e.target.value })}
                className="cv-input !py-2 w-full"
              />
            </div>
            <button
              type="submit"
              disabled={submitting}
              className="w-full rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              {submitting ? "Activating..." : "Activate Account"}
            </button>
          </form>
        )}

        <p className="mt-5 text-center text-xs text-[var(--cv-muted)]">
          Already have an account?{" "}
          <Link to="/login" className="font-semibold text-emerald-700 dark:text-emerald-400 hover:underline">
            Sign in
          </Link>
        </p>
      </div>
    </div>
  )
}
