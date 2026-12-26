import { useEffect, useRef, useState } from "react"
import { Link, useNavigate } from "react-router-dom"
import {
  initiateRecovery,
  resendRecoveryOtp,
  completeRecovery,
  mapOtpError,
} from "../../api/otpApi"
import OtpInput from "../../components/common/OtpInput"
import { ArrowLeft, Eye, EyeOff } from "lucide-react"

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

function ForgotPassword() {
  const [email, setEmail] = useState("")
  const [stage, setStage] = useState("email")
  const [otp, setOtp] = useState("")
  const [newPassword, setNewPassword] = useState("")
  const [confirmPassword, setConfirmPassword] = useState("")
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState("")
  const [notice, setNotice] = useState("")
  const [loading, setLoading] = useState(false)
  const [resendSeconds, setResendSeconds] = useState(0)
  const submittingRef = useRef(false)
  const navigate = useNavigate()

  useEffect(() => {
    if (resendSeconds <= 0) return undefined
    const timer = setInterval(() => setResendSeconds((value) => Math.max(0, value - 1)), 1000)
    return () => clearInterval(timer)
  }, [resendSeconds])

  const handleEmailSubmit = async (event) => {
    event.preventDefault()
    if (submittingRef.current) return
    const trimmed = email.trim()
    if (!EMAIL_PATTERN.test(trimmed)) {
      setError("Enter a valid email address.")
      return
    }
    submittingRef.current = true
    setError("")
    setLoading(true)
    try {
      const response = await initiateRecovery({ email: trimmed })
      setNotice(response.data?.message || "If an account exists for that email, a recovery code has been sent.")
      setStage("otp")
      setResendSeconds(60)
      setOtp("")
    } catch (err) {
      setError(mapOtpError(err))
    } finally {
      submittingRef.current = false
      setLoading(false)
    }
  }

  const handleResend = async () => {
    if (submittingRef.current || resendSeconds > 0) return
    submittingRef.current = true
    setError("")
    setLoading(true)
    try {
      const response = await resendRecoveryOtp({ email: email.trim() })
      setNotice(response.data?.message || "If an account exists for that email, a new code has been sent.")
      setResendSeconds(60)
      setOtp("")
    } catch (err) {
      setError(mapOtpError(err))
    } finally {
      submittingRef.current = false
      setLoading(false)
    }
  }

  const handleBackToEmail = () => {
    if (loading) return
    setStage("email")
    setOtp("")
    setError("")
    setNotice("")
    setResendSeconds(0)
  }

  const handleOtpSubmit = (event) => {
    event.preventDefault()
    if (otp.length !== 6) {
      setError("Enter the six-digit verification code.")
      return
    }
    setError("")
    setStage("password")
  }

  const handlePasswordSubmit = async (event) => {
    event.preventDefault()
    if (submittingRef.current) return
    if (newPassword.length < 6) {
      setError("Your new password must be at least 6 characters.")
      return
    }
    if (newPassword !== confirmPassword) {
      setError("Passwords do not match.")
      return
    }
    submittingRef.current = true
    setError("")
    setLoading(true)
    try {
      const response = await completeRecovery({ email: email.trim(), otp, newPassword })
      setNotice(response.data?.message || "Your password has been updated.")
      setStage("done")
      setTimeout(() => navigate("/login"), 1200)
    } catch (err) {
      setError(mapOtpError(err))
      if (err?.response?.status === 400) {
        setOtp("")
        setStage("otp")
      }
    } finally {
      submittingRef.current = false
      setLoading(false)
    }
  }

  const stepIndex = stage === "email" ? 1 : stage === "otp" ? 2 : 3

  return (
    <main className="cv-auth-forgot cv-premium-page cv-auth-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />

      <div className="cv-auth-shell relative z-10">
        <section className="cv-auth-form-side min-w-0">
          <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
            <Link to="/" className="flex items-center gap-2.5">
              <img src="/koding-tree-logo.webp" alt="Koding Tree" width={420} height={145} decoding="async" className="cv-auth-brand-logo kt-theme-light-only" />
              <img src="/koding-tree-logo-dark.webp" alt="Koding Tree" width={395} height={91} decoding="async" className="cv-auth-brand-logo kt-theme-dark-only" />
            </Link>
            <span className="text-[13px] text-[var(--cv-muted)]">
              Remembered it?{" "}
              <Link to="/login" className="font-bold text-emerald-500 transition hover:text-emerald-700 dark:text-lime-300">
                Back to login
              </Link>
            </span>
          </div>

          <div className="mx-auto w-full max-w-md min-w-0">
            <p className="cv-kicker">PASSWORD RESET</p>
            <h1 className="mt-2 text-[30px] font-black tracking-tight">
              Reset your <span className="cv-gradient-text">password.</span>
            </h1>
            <p className="mt-2 text-[14px] leading-5 text-[var(--cv-muted)]">
              Verify your email with a one-time code, then choose a new password.
            </p>
            <div className="cv-otp-steps" aria-hidden="true">
              {[1, 2, 3].map((step) => (
                <span key={step} className={`cv-otp-step${step <= stepIndex ? " is-active" : ""}`} />
              ))}
            </div>

            {stage === "email" && (
              <form onSubmit={handleEmailSubmit} className="mt-4" noValidate>
                <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="forgot-password-email">
                  Email address
                </label>
                <input
                  id="forgot-password-email"
                  name="email"
                  type="email"
                  value={email}
                  onChange={(event) => {
                    setEmail(event.target.value)
                    if (error) setError("")
                  }}
                  placeholder="you@example.com"
                  autoComplete="email"
                  autoCapitalize="none"
                  spellCheck={false}
                  required
                  disabled={loading}
                  aria-invalid={error ? "true" : "false"}
                  className="cv-input block w-full min-w-0"
                />
                {error && <p role="alert" className="mt-2 text-[13px] text-red-400">{error}</p>}
                <button type="submit" disabled={loading}
                  className="cv-primary-btn mt-4 flex w-full items-center justify-center gap-2 !py-2.5 disabled:cursor-not-allowed disabled:opacity-60">
                  {loading ? "Sending code..." : "Send verification code"}
                </button>
              </form>
            )}

            {stage === "otp" && (
              <form onSubmit={handleOtpSubmit} className="mt-4" noValidate>
                <p className="cv-otp-notice">
                  {notice} Check the inbox for <span className="cv-otp-destination">{email.trim()}</span>.
                </p>
                <label className="mb-1.5 mt-3 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="recovery-otp-0">
                  Verification code
                </label>
                <OtpInput idPrefix="recovery-otp" value={otp} onChange={setOtp} loading={loading} error={Boolean(error)} />
                {error && <p role="alert" className="mt-2 text-[13px] text-red-400">{error}</p>}
                <div className="cv-otp-meta">
                  <span>The code expires in 5 minutes.</span>
                  <button type="button" className="cv-otp-resend" onClick={handleResend}
                    disabled={loading || resendSeconds > 0}>
                    {resendSeconds > 0 ? `Resend in ${resendSeconds}s` : "Resend OTP"}
                  </button>
                </div>
                <button type="submit" disabled={loading || otp.length !== 6}
                  className="cv-primary-btn mt-4 w-full !py-2.5 disabled:cursor-not-allowed disabled:opacity-60">
                  Continue
                </button>
                <button type="button" onClick={handleBackToEmail} disabled={loading}
                  className="cv-secondary-btn mt-3 w-full !py-2.5 disabled:cursor-not-allowed disabled:opacity-60">
                  Back to email
                </button>
              </form>
            )}

            {stage === "password" && (
              <form onSubmit={handlePasswordSubmit} className="mt-4" noValidate>
                <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="new-password">
                  New password
                </label>
                <div className="relative">
                  <input id="new-password" type={showPassword ? "text" : "password"} value={newPassword}
                    onChange={(event) => setNewPassword(event.target.value)}
                    autoComplete="new-password" className="cv-input pr-11" minLength={6} required />
                  <button type="button" onClick={() => setShowPassword((value) => !value)}
                    aria-label={showPassword ? "Hide passwords" : "Show passwords"}
                    className="absolute right-3 top-1/2 -translate-y-1/2 text-[var(--cv-subtle)] hover:text-emerald-700 dark:text-emerald-400 focus:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/40">
                    {showPassword ? <EyeOff size={16} aria-hidden="true" /> : <Eye size={16} aria-hidden="true" />}
                  </button>
                </div>
                <label className="mb-1.5 mt-3 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="confirm-password">
                  Confirm password
                </label>
                <input id="confirm-password" type={showPassword ? "text" : "password"} value={confirmPassword}
                  onChange={(event) => setConfirmPassword(event.target.value)}
                  autoComplete="new-password" className="cv-input" minLength={6} required />
                {error && <p role="alert" className="mt-2 text-[13px] text-red-400">{error}</p>}
                <button type="submit" disabled={loading}
                  className="cv-primary-btn mt-4 w-full !py-2.5 disabled:cursor-not-allowed disabled:opacity-60">
                  {loading ? "Updating password..." : "Set new password"}
                </button>
              </form>
            )}

            {stage === "done" && (
              <div role="status" className="mt-4 rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-4 text-[13px] text-emerald-800 dark:text-emerald-300">
                <p className="font-semibold">{notice}</p>
                <p className="mt-1">Redirecting you to sign in…</p>
              </div>
            )}

            <p className="mt-4 text-center text-[13px] text-[var(--cv-muted)]">
              <Link to="/login" className="inline-flex items-center gap-1.5 font-bold text-emerald-500 transition hover:text-emerald-700 dark:text-lime-300">
                <ArrowLeft size={14} strokeWidth={2} aria-hidden="true" />
                Return to login
              </Link>
            </p>
          </div>
        </section>
      </div>
    </main>
  )
}

export default ForgotPassword
