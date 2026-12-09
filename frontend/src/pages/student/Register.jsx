import { useEffect, useRef, useState } from "react"
import { useNavigate, Link } from "react-router-dom"
import { OAUTH_INITIATION_URLS, getOAuthProviders } from "../../api/authApi"
import { requestRegistrationOtp, verifyRegistrationOtp, resendRegistrationOtp, mapOtpError } from "../../api/otpApi"
import OtpInput from "../../components/common/OtpInput"
import { useAuth } from "../../context/AuthContext"

const ACCOUNT_TYPES = [
  {
    id: "student",
    title: "Student",
    description: "Learn, practice, track progress and earn certificates.",
    real: true,
  },
  {
    id: "professional",
    title: "Professional",
    description: "Company employees, freelancers, independent developers and project teams.",
    real: false,
  },
  {
    id: "trainer",
    title: "Trainer",
    description: "Independent trainers and organization-linked instructors.",
    real: false,
  },
]

const GoogleIcon = () => (
  <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
    <path fill="#4285F4" d="M23.49 12.27c0-.81-.07-1.59-.2-2.34H12v4.51h6.44c-.28 1.45-1.12 2.68-2.37 3.5v2.92h3.84c2.25-2.07 3.58-5.12 3.58-8.59z" />
    <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.94-2.93l-3.84-2.92c-1.08.72-2.46 1.15-4.1 1.15-3.15 0-5.82-2.13-6.77-5H1.26v3.01C3.24 21.11 7.29 24 12 24z" />
    <path fill="#FBBC05" d="M5.23 14.3c-.24-.72-.38-1.5-.38-2.3s.14-1.58.38-2.3V6.69H1.26C.46 8.29 0 10.08 0 12s.46 3.71 1.26 5.31l3.97-3.01z" />
    <path fill="#EA4335" d="M12 4.78c1.77 0 3.35.61 4.6 1.81l3.44-3.44C17.95 1.2 15.24 0 12 0 7.29 0 3.24 2.89 1.26 6.69l3.97 3.01c.95-2.87 3.62-4.92 6.77-4.92z" />
  </svg>
)

const GitHubIcon = () => (
  <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
    <path fill="currentColor" d="M12 .297a12 12 0 0 0-3.79 23.385c.6.111.82-.261.82-.577v-2.234c-3.338.726-4.043-1.416-4.043-1.416-.546-1.387-1.333-1.756-1.333-1.756-1.09-.745.083-.729.083-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.807 1.305 3.492.998.108-.776.418-1.305.762-1.605-2.665-.305-5.467-1.334-5.467-5.931 0-1.311.469-2.381 1.236-3.221-.124-.303-.536-1.524.117-3.176 0 0 1.008-.322 3.301 1.23a11.5 11.5 0 0 1 6.008 0c2.292-1.552 3.299-1.23 3.299-1.23.655 1.652.243 2.873.12 3.176.77.84 1.235 1.91 1.235 3.221 0 4.61-2.807 5.623-5.479 5.921.43.372.814 1.102.814 2.222v3.293c0 .319.216.694.825.576A12 12 0 0 0 12 .297z" />
  </svg>
)

function SocialButtons() {
  const [visible, setVisible] = useState(false)
  const [available, setAvailable] = useState(null)

  useEffect(() => {
    const id = requestAnimationFrame(() => setVisible(true))
    getOAuthProviders()
      .then((data) => {
        const keys = Object.keys(data || {}).filter((key) => data[key])
        setAvailable(keys)
      })
      .catch(() => setAvailable([]))
    return () => cancelAnimationFrame(id)
  }, [])

  const allProviders = [
    { key: "google", label: "Continue with Google", icon: <GoogleIcon />, url: OAUTH_INITIATION_URLS.google },
    { key: "github", label: "Continue with GitHub", icon: <GitHubIcon />, url: OAUTH_INITIATION_URLS.github },
  ]

  const providers = available
    ? allProviders.filter((provider) => available.includes(provider.key))
    : []

  if (!providers.length) return null

  return (
    <div className="flex flex-col gap-3">
      {providers.map((provider, index) => (
        <button
          key={provider.key}
          type="button"
          onClick={() => window.location.assign(provider.url)}
          title={`${provider.key === "google" ? "Google" : "GitHub"} sign-in`}
          style={{ transitionDelay: visible ? `${index * 100}ms` : "0ms" }}
          className={`cv-secondary-btn group relative !flex w-full !min-h-0 items-center justify-center gap-3 overflow-hidden !px-4 !py-2.5 text-[13px] font-medium
            transform transition-all duration-500 ease-out
            hover:-translate-y-0.5 hover:border-violet-400/60 hover:shadow-lg hover:shadow-violet-500/20
            active:translate-y-0 active:scale-[0.98]
            focus:outline-none focus-visible:ring-2 focus-visible:ring-violet-500/50
            before:pointer-events-none before:absolute before:inset-y-0 before:left-0 before:w-1/2 before:-translate-x-full
            before:bg-gradient-to-r before:from-transparent before:via-white/10 before:to-transparent
            before:transition-transform before:duration-700 hover:before:translate-x-[250%]
            ${visible ? "translate-y-0 opacity-100" : "translate-y-3 opacity-0"}`}
        >
          <span className="transition-transform duration-300 group-hover:scale-110 group-hover:rotate-[-6deg]">
            {provider.icon}
          </span>
          <span>{provider.label}</span>
        </button>
      ))}
    </div>
  )
}

function StudentForm() {
  const [form, setForm] = useState({ username: "", email: "", password: "" })
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(false)
  const [showPassword, setShowPassword] = useState(false)
  const [stage, setStage] = useState("details")
  const [otp, setOtp] = useState("")
  const [notice, setNotice] = useState("")
  const [resendSeconds, setResendSeconds] = useState(0)
  const submittingRef = useRef(false)
  const navigate = useNavigate()
  const { login } = useAuth()

  useEffect(() => {
    if (resendSeconds <= 0) return undefined
    const timer = setInterval(() => setResendSeconds((value) => Math.max(0, value - 1)), 1000)
    return () => clearInterval(timer)
  }, [resendSeconds])
  const strength =
    form.password.length >= 10
      ? "Strong"
      : form.password.length >= 6
        ? "Good"
        : form.password.length
          ? "Weak"
          : ""

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (submittingRef.current) return
    if (!form.username.trim() || !form.email.trim() || form.password.length < 6) {
      setError("Enter a username, a valid email and a password of at least 6 characters.")
      return
    }
    submittingRef.current = true
    setError("")
    setLoading(true)
    try {
      const response = await requestRegistrationOtp(form)
      setNotice(response.data?.message || "We sent a verification code to your email address.")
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

  const handleVerify = async (e) => {
    e.preventDefault()
    if (submittingRef.current || otp.length !== 6) return
    submittingRef.current = true
    setError("")
    setLoading(true)
    try {
      const response = await verifyRegistrationOtp({ email: form.email.trim(), otp })
      login(response.data)
      navigate(response.data.role === "TRAINER" ? "/trainer/dashboard" : "/dashboard")
    } catch (err) {
      setError(mapOtpError(err))
      setOtp("")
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
      const response = await resendRegistrationOtp({ email: form.email.trim() })
      setNotice(response.data?.message || "A new code has been sent.")
      setResendSeconds(60)
      setOtp("")
    } catch (err) {
      setError(mapOtpError(err))
    } finally {
      submittingRef.current = false
      setLoading(false)
    }
  }

  const handleBackToDetails = () => {
    if (loading) return
    setStage("details")
    setOtp("")
    setError("")
    setNotice("")
    setResendSeconds(0)
  }

  if (stage === "otp") {
    return (
      <>
        <p className="cv-kicker">VERIFY YOUR EMAIL</p>
        <h2 className="mt-2 text-[26px] font-black tracking-tight">Enter your verification code</h2>
        <p className="mt-1 text-[13px] leading-5 text-[var(--cv-muted)]">
          We sent a six-digit code to <span className="cv-otp-destination">{form.email}</span>.
          The code expires in 5 minutes.
        </p>
        <p className="cv-otp-notice">{notice}</p>
        <div className="cv-otp-steps" aria-hidden="true">
          <span className="cv-otp-step is-active" />
          <span className="cv-otp-step is-active" />
        </div>
        <form onSubmit={handleVerify} className="mt-4" noValidate>
          <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="otp-0">
            Verification code
          </label>
          <OtpInput value={otp} onChange={setOtp} disabled={false} loading={loading} error={Boolean(error)} />
          {error && (
            <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-2.5 text-[13px] text-red-400">
              {error}
            </div>
          )}
          <div className="cv-otp-meta">
            <span>Didn&apos;t receive it? Check your spam folder.</span>
            <button type="button" className="cv-otp-resend" onClick={handleResend}
              disabled={loading || resendSeconds > 0 || submittingRef.current}>
              {resendSeconds > 0 ? `Resend in ${resendSeconds}s` : "Resend OTP"}
            </button>
          </div>
          <button type="submit" disabled={loading || otp.length !== 6}
            className="cv-primary-btn mt-4 w-full !py-2.5 disabled:cursor-not-allowed disabled:opacity-60">
            {loading ? "Verifying..." : "Verify Email"}
          </button>
        </form>
        <button
          type="button"
          onClick={handleBackToDetails}
          disabled={loading}
          className="cv-secondary-btn mt-3 w-full !py-2.5 disabled:cursor-not-allowed disabled:opacity-60"
        >
          Back to registration
        </button>
      </>
    )
  }

  return (
    <>
      <p className="mt-2 text-sm text-[var(--cv-muted)]">
        Student registration is connected to the real backend and always creates a STUDENT account.
      </p>
      {error && (
        <div
          role="alert"
          className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-2.5 text-[13px] text-red-400"
        >
          {error}
        </div>
      )}
      <form onSubmit={handleSubmit} className="mt-4 space-y-3">
        <div>
          <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="register-username">
            Username
          </label>
          <input
            id="register-username"
            name="username"
            placeholder="Enter your username"
            value={form.username}
            onChange={(e) => setForm({ ...form, username: e.target.value })}
            className="cv-input"
            required
            disabled={loading}
          />
        </div>
        <div>
          <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="register-email">
            Email address
          </label>
          <input
            id="register-email"
            name="email"
            type="email"
            placeholder="you@example.com"
            value={form.email}
            onChange={(e) => setForm({ ...form, email: e.target.value })}
            className="cv-input"
            required
            disabled={loading}
          />
        </div>
        <div>
          <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]" htmlFor="register-password">
            Password
          </label>
          <div className="relative">
            <input
              id="register-password"
              name="password"
              type={showPassword ? "text" : "password"}
              placeholder="Create a password"
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              className="cv-input pr-11"
              minLength={6}
              required
              disabled={loading}
            />
            <button
              type="button"
              onClick={() => setShowPassword((v) => !v)}
              className="absolute right-3 top-1/2 -translate-y-1/2 text-[var(--cv-subtle)]"
            >
              {showPassword ? "◉" : "◌"}
            </button>
          </div>
          {strength && (
            <div className="mt-2 flex items-center gap-2">
              <div className="h-1.5 flex-1 overflow-hidden rounded-full bg-[var(--cv-surface-2)]">
                <div
                  className={`h-full rounded-full bg-gradient-to-r from-violet-500 to-cyan-400 transition-all ${
                    strength === "Strong" ? "w-full" : strength === "Good" ? "w-2/3" : "w-1/3"
                  }`}
                />
              </div>
              <span className="text-sm text-[var(--cv-muted)]">{strength}</span>
            </div>
          )}
        </div>
        <button
          disabled={loading}
          className="cv-primary-btn w-full !py-2.5 disabled:cursor-not-allowed disabled:opacity-60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-violet-500/50"
        >
          {loading ? "Creating account..." : "Create Student Account"} →
        </button>
      </form>

      {/* Divider */}
      <div className="my-4 flex items-center gap-3 text-[13px] text-[var(--cv-muted)]">
        <span className="h-px flex-1 bg-[var(--cv-border)]" />
        OR
        <span className="h-px flex-1 bg-[var(--cv-border)]" />
      </div>

      <SocialButtons />
    </>
  )
}

function PrototypeForm({ title, fields, onBack }) {
  const [values, setValues] = useState(() => Object.fromEntries(fields.map((f) => [f.name, ""])))
  const [error, setError] = useState("")
  const [submitted, setSubmitted] = useState(false)

  const handleSubmit = (e) => {
    e.preventDefault()
    setError("")
    // Basic required-field validation only. No backend call is made.
    for (const field of fields) {
      if (field.required && !String(values[field.name] || "").trim()) {
        setError(`${field.label} is required.`)
        return
      }
    }
    if (values.password && values.confirmPassword && values.password !== values.confirmPassword) {
      setError("Passwords do not match.")
      return
    }
    setSubmitted(true)
  }

  return (
    <>
      <PrototypeNotice title={title} />
      <form onSubmit={handleSubmit} className="mt-4 space-y-3">
        {fields.map((field) => (
          <div key={field.name}>
            <label className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]">
              {field.label}
              {field.required ? " *" : ""}
            </label>
            {field.type === "select" ? (
              <select
                value={values[field.name]}
                onChange={(e) => setValues({ ...values, [field.name]: e.target.value })}
                className="cv-input"
                required={field.required}
              >
                <option value="">Select…</option>
                {field.options.map((opt) => (
                  <option key={opt} value={opt}>
                    {opt}
                  </option>
                ))}
              </select>
            ) : (
              <input
                type={field.type || "text"}
                placeholder={field.placeholder || field.label}
                value={values[field.name]}
                onChange={(e) => setValues({ ...values, [field.name]: e.target.value })}
                className="cv-input"
                required={field.required}
                minLength={field.minLength}
              />
            )}
          </div>
        ))}
        {error && (
          <div
            role="alert"
            className="rounded-xl border border-red-500/20 bg-red-500/10 p-3.5 text-sm text-red-400"
          >
            {error}
          </div>
        )}
        {submitted && (
          <div
            role="status"
            className="rounded-xl border border-amber-500/30 bg-amber-500/10 p-3.5 text-sm text-amber-300"
          >
            Form validated. No account was created because the backend does not yet support this
            account type. See the API contract document for the required endpoint.
          </div>
        )}
        <button type="submit" className="cv-primary-btn w-full !py-2.5">
          {submitted ? "Validated (prototype)" : `Create ${title} Account`} →
        </button>
      </form>

    </>
  )
}

function Register() {
  return (
    <main className="cv-auth-register cv-premium-page cv-auth-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />

      <div className="cv-auth-shell relative z-10">
        <section className="cv-auth-visual relative overflow-hidden">
          <span className="cv-auth-orb one" aria-hidden="true" />
          <span className="cv-auth-orb two" aria-hidden="true" />

          <div className="relative z-10 max-w-sm self-start">
            <p className="text-sm font-bold text-white/75">START YOUR JOURNEY</p>
            <h1 className="mt-3 text-[36px] font-black leading-[1.02] tracking-tight sm:text-[42px]">
              Learn.
              <br />
              Practice.
              <br />
              <span className="text-cyan-200">Build.</span>
              <br />
              <span className="text-violet-100">Grow.</span>
            </h1>
            <p className="mt-3 leading-6 text-white/80">
              Join SRH CodeVerse and turn every solved problem into progress you can see.
            </p>
          </div>

          <div className="cv-mini-code relative z-10">
            <div className="mb-3 text-sm text-white/50">learning_path.json</div>
            <div className="font-mono text-sm leading-7 sm:text-sm">
              {"{"}
              <br />
              <span className="inline-block pl-4">
                <span className="text-pink-200">"path"</span>:{" "}
                <span className="text-cyan-200">"Full Stack Developer"</span>,
              </span>
              <br />
              <span className="inline-block pl-4">
                <span className="text-pink-200">"streak"</span>: <span className="text-amber-200">7</span>,
              </span>
              <br />
              <span className="inline-block pl-4">
                <span className="text-pink-200">"next"</span>: <span className="text-cyan-200">"Spring Boot"</span>
              </span>
              <br />
              {"}"}
            </div>
          </div>
        </section>

        <section className="cv-auth-form-side min-w-0">
          <div className="mb-5 flex flex-wrap items-center justify-between gap-3 sm:mb-6">
            <Link to="/" className="flex items-center gap-2.5">
              <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-gradient-to-br from-violet-600 to-cyan-400 font-black text-white shadow-lg">
                {"</>"}
              </span>
              <span className="leading-none">
                <b className="block">SRH</b>
                <b className="cv-brand-gradient block">CodeVerse</b>
              </span>
            </Link>
            <span className="text-sm text-[var(--cv-muted)]">
              Already here?{" "}
              <Link to="/login" className="font-bold text-violet-500 transition hover:text-cyan-400">
                Login
              </Link>
            </span>
          </div>

          <div className="mx-auto w-full max-w-md min-w-0">
            <p className="cv-kicker">CREATE ACCOUNT</p>
            <h2 className="mt-2 text-[30px] font-black tracking-tight sm:text-[32px]">
              Build your <span className="cv-gradient-text">future.</span>
            </h2>
            <p className="mt-3 text-[var(--cv-muted)]">
              Create your Student account to start learning and practicing.
            </p>

            <StudentForm />
          </div>
        </section>
      </div>
    </main>
  )
}

export default Register