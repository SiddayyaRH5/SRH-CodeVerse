import { useEffect, useRef, useState } from "react"
import { useNavigate, Link, useSearchParams } from "react-router-dom"
import { loginUser, OAUTH_INITIATION_URLS, getOAuthProviders } from "../../api/authApi"
import { useAuth } from "../../context/AuthContext"

const GoogleIcon = () => (
  <svg className="h-5 w-5 shrink-0" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
    <path fill="#4285F4" d="M23.49 12.27c0-.81-.07-1.59-.2-2.34H12v4.51h6.44c-.28 1.45-1.12 2.68-2.37 3.5v2.92h3.84c2.25-2.07 3.58-5.12 3.58-8.59z" />
    <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.94-2.93l-3.84-2.92c-1.08.72-2.46 1.15-4.1 1.15-3.15 0-5.82-2.13-6.77-5H1.26v3.01C3.24 21.11 7.29 24 12 24z" />
    <path fill="#FBBC05" d="M5.23 14.3c-.24-.72-.38-1.5-.38-2.3s.14-1.58.38-2.3V6.69H1.26C.46 8.29 0 10.08 0 12s.46 3.71 1.26 5.31l3.97-3.01z" />
    <path fill="#EA4335" d="M12 4.78c1.77 0 3.35.61 4.6 1.81l3.44-3.44C17.95 1.2 15.24 0 12 0 7.29 0 3.24 2.89 1.26 6.69l3.97 3.01c.95-2.87 3.62-4.92 6.77-4.92z" />
  </svg>
)

const StudentIcon = () => (
  <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d="M22 10 12 5 2 10l10 5 10-5Z" />
    <path d="M6 12v5c0 1.5 2.7 3 6 3s6-1.5 6-3v-5" />
  </svg>
)

const TrainerIcon = () => (
  <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <rect x="3" y="3" width="18" height="13" rx="2" />
    <path d="M12 16v5" />
    <path d="M8 21h8" />
    <path d="M7 8h10" />
    <path d="M7 12h6" />
  </svg>
)

// The selection is a UX hint only: the backend derives the real role from the account.
const ACCOUNT_TYPES = [
  { id: "student", title: "Student", description: "Learn, practice and track progress.", icon: StudentIcon },
  { id: "trainer", title: "Trainer", description: "Manage courses and students.", icon: TrainerIcon },
]

// Maps the verified role to its landing page. The selected account type never grants access.
function landingPathForRole(role) {
  if (role === "ADMIN") return "/admin/dashboard"
  if (role === "TRAINER") return "/trainer/dashboard"
  if (role === "STUDENT") return "/dashboard"
  return "/"
}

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
            hover:-translate-y-0.5 hover:border-emerald-400/60 hover:shadow-lg hover:shadow-emerald-500/20
            active:translate-y-0 active:scale-[0.98]
            focus:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/50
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

function Login() {
  const [searchParams] = useSearchParams()
  const sessionExpired = searchParams.get("reason") === "session-expired"

  const [form, setForm] = useState({
    identifier: "",
    password: "",
  })

  const [error, setError] = useState("")
  const [loading, setLoading] = useState(false)
  const [showPassword, setShowPassword] = useState(false)
  const [accountType, setAccountType] = useState("student")
  const submittingRef = useRef(false)

  const navigate = useNavigate()
  const { login } = useAuth()

  const handleChange = (event) => {
    const { name, value } = event.target

    setForm((previous) => ({
      ...previous,
      [name]: value,
    }))
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (submittingRef.current) return
    const identifier = form.identifier.trim()
    if (!identifier) {
      setError("Please enter your username or email address.")
      return
    }
    if (!form.password) {
      setError("Please enter your password.")
      return
    }
    submittingRef.current = true
    setError("")
    setLoading(true)

    try {
      const response = await loginUser({ identifier, password: form.password })
      const role = response.data.role
      const isAdmin = role === "ADMIN"
      const isTrainer = role === "TRAINER"

      // The selected account type must match Student/Trainer; it never grants access.
      if (!isAdmin && accountType === "trainer" && !isTrainer) {
        setError("This account is not registered as a Trainer. Switch to Student or use a trainer account.")
        return
      }
      if (!isAdmin && accountType === "student" && isTrainer) {
        setError("This is a Trainer account. Select Trainer to continue.")
        return
      }

      login(response.data)
      navigate(landingPathForRole(role))
    } catch (err) {
      setError(
        err.response?.data?.message ||
          (err.code === "ECONNABORTED"
            ? "The server is taking longer than expected to wake up. Please try again."
            : "Login failed. Please check your credentials.")
      )
    } finally {
      submittingRef.current = false
      setLoading(false)
    }
  }

  return (
    <main className="cv-auth-login cv-premium-page cv-auth-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />

      <div className="cv-auth-shell relative z-10">
        {/* Login form panel */}
        <section className="cv-auth-form-side min-w-0">
          {/* Brand header */}
          <div className="mb-5 flex flex-wrap items-center justify-between gap-3 sm:mb-6">
            <Link to="/" className="flex items-center gap-2.5">
              <img src="/koding-tree-logo.webp" alt="Koding Tree" width={420} height={145} decoding="async" className="cv-auth-brand-logo kt-theme-light-only" />
              <img src="/koding-tree-logo-dark.webp" alt="Koding Tree" width={395} height={91} decoding="async" className="cv-auth-brand-logo kt-theme-dark-only" />
            </Link>

            <span className="text-sm text-[var(--cv-muted)]">
              New here?{" "}
              <Link
                to="/register"
                className="font-bold text-emerald-500 transition hover:text-emerald-700 dark:text-lime-300"
              >
                Sign Up
              </Link>
            </span>
          </div>

          <div className="mx-auto w-full max-w-md min-w-0">
            <p className="cv-kicker">WELCOME BACK</p>

            <h1 className="mt-2 text-[30px] font-black tracking-tight sm:text-[32px]">
              Welcome <span className="cv-gradient-text">Back!</span>
            </h1>

            <p className="mt-2 leading-5 text-[var(--cv-muted)]">
              Login to continue your learning journey with Koding Tree.
            </p>

            {/* Account type selection (visual only; the backend decides the real role) */}
            <div
              className="mt-4 grid grid-cols-2 gap-2.5"
              role="radiogroup"
              aria-label="Account type"
            >
              {ACCOUNT_TYPES.map((type) => {
                const selected = accountType === type.id
                const Icon = type.icon
                return (
                  <button
                    key={type.id}
                    id={`account-type-${type.id}`}
                    type="button"
                    role="radio"
                    aria-checked={selected}
                    disabled={loading}
                    onClick={() => {
                      setAccountType(type.id)
                      setError("")
                    }}
                    className={`group relative overflow-hidden rounded-xl border p-3 text-left transition-all duration-300 ease-out focus:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/50 disabled:cursor-not-allowed disabled:opacity-60 ${
                      selected
                        ? "-translate-y-0.5 border-emerald-500/70 bg-emerald-500/15 shadow-lg shadow-emerald-500/20"
                        : "border-[var(--cv-border)] bg-[var(--cv-surface)] hover:-translate-y-0.5 hover:border-emerald-400/50 hover:shadow-md hover:shadow-emerald-500/10"
                    }`}
                  >
                    <span className="flex items-center gap-2">
                      <span
                        className={`grid h-8 w-8 shrink-0 place-items-center rounded-lg transition-all duration-300 ${
                          selected
                            ? "scale-105 bg-gradient-to-br from-emerald-600 to-lime-400 text-white"
                            : "bg-[var(--cv-surface-2)] text-[var(--cv-muted)] group-hover:scale-105"
                        }`}
                      >
                        <Icon />
                      </span>
                      <span className="text-[13px] font-bold">{type.title}</span>
                    </span>
                    <span className="mt-1.5 block text-[11px] leading-4 text-[var(--cv-muted)]">
                      {type.description}
                    </span>
                    {selected && (
                      <span
                        className="absolute right-2 top-2 h-2 w-2 rounded-full bg-lime-400 shadow-[0_0_8px_rgba(34,211,238,0.8)]"
                        aria-hidden="true"
                      />
                    )}
                  </button>
                )
              })}
            </div>

            {sessionExpired && !error && (
              <div
                role="status"
                className="mt-3 rounded-xl border border-amber-500/30 bg-amber-500/10 p-2.5 text-[13px] text-amber-300"
              >
                Your session expired. Please sign in again.
              </div>
            )}

            {error && (
              <div
                role="alert"
                className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-2.5 text-[13px] text-red-400"
              >
                {error}
              </div>
            )}

            {/* Login form */}
            <form onSubmit={handleSubmit} className="mt-4 space-y-3">
              {/* Identifier (username or email) */}
              <div>
                <label
                  htmlFor="login-identifier"
                  className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]"
                >
                  Username or Email Address
                </label>

                <div className="relative">
                  <input
                    id="login-identifier"
                    name="identifier"
                    type="text"
                    value={form.identifier}
                    onChange={handleChange}
                    placeholder="Enter your username or email address"
                    autoComplete="username"
                    autoCapitalize="none"
                    spellCheck={false}
                    required
                    disabled={loading}
                    className="cv-input block w-full min-w-0 !py-2.5 !pl-4 !pr-4"
                  />
                </div>
              </div>

              {/* Password */}
              <div>
                <label
                  htmlFor="login-password"
                  className="mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]"
                >
                  Password
                </label>

                <div className="relative">
                  <span
                    aria-hidden="true"
                    className="pointer-events-none absolute left-4 top-1/2 z-10 -translate-y-1/2 select-none text-base text-[var(--cv-muted)]"
                  >
                    <svg
                      width="18"
                      height="18"
                      viewBox="0 0 24 24"
                      fill="none"
                      stroke="currentColor"
                      strokeWidth="1.7"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    >
                      <rect x="4" y="10" width="16" height="11" rx="2" />
                      <path d="M8 10V7a4 4 0 0 1 8 0v3" />
                    </svg>
                  </span>

                  <input
                    id="login-password"
                    name="password"
                    type={showPassword ? "text" : "password"}
                    value={form.password}
                    onChange={handleChange}
                    placeholder="Enter your password"
                    autoComplete="current-password"
                    required
                    disabled={loading}
                    className="cv-input block w-full min-w-0 !py-2.5 !pl-12 !pr-14"
                  />

                  <button
                    type="button"
                    onClick={() => setShowPassword((visible) => !visible)}
                    aria-label={
                      showPassword ? "Hide password" : "Show password"
                    }
                    aria-pressed={showPassword}
                    className="absolute right-3 top-1/2 z-10 grid h-8 w-8 -translate-y-1/2 place-items-center rounded-lg text-[var(--cv-muted)] transition hover:bg-emerald-500/10 hover:text-emerald-700 dark:text-emerald-400 focus:outline-none focus:ring-2 focus:ring-emerald-500/40"
                  >
                    {showPassword ? (
                      <svg
                        width="19"
                        height="19"
                        viewBox="0 0 24 24"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth="1.7"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                        aria-hidden="true"
                      >
                        <path d="M3 3l18 18" />
                        <path d="M10.6 10.6a2 2 0 0 0 2.8 2.8" />
                        <path d="M9.9 5.2A10.8 10.8 0 0 1 12 5c5.5 0 9 7 9 7a16 16 0 0 1-3.1 3.9" />
                        <path d="M6.2 6.2C3.9 7.8 3 12 3 12s3.5 7 9 7a10 10 0 0 0 4-.8" />
                      </svg>
                    ) : (
                      <svg
                        width="19"
                        height="19"
                        viewBox="0 0 24 24"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth="1.7"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                        aria-hidden="true"
                      >
                        <path d="M2.5 12s3.5-7 9.5-7 9.5 7 9.5 7-3.5 7-9.5 7-9.5-7-9.5-7Z" />
                        <circle cx="12" cy="12" r="3" />
                      </svg>
                    )}
                  </button>
                </div>
              </div>

              {/* Remember me and forgot password */}
              <div className="flex flex-wrap items-center justify-between gap-2 text-[13px]">
                <label className="flex cursor-pointer items-center gap-2 text-[var(--cv-muted)]">
                  <input
                    type="checkbox"
                    name="rememberMe"
                    className="cv-check"
                  />
                  Remember me
                </label>

                <Link
                  to="/forgot-password"
                  className="font-bold text-emerald-500 transition hover:text-emerald-700 dark:text-lime-300"
                >
                  Forgot password?
                </Link>
              </div>

              {/* Submit */}
              <button
                type="submit"
                disabled={loading}
                className="cv-primary-btn flex w-full items-center justify-center gap-2 !py-2.5 disabled:cursor-not-allowed disabled:opacity-60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/50"
              >
                {loading ? (
                  <>
                    <span
                      className="h-4 w-4 animate-spin rounded-full border-2 border-current border-r-transparent"
                      aria-hidden="true"
                    />
                    Logging in...
                  </>
                ) : (
                  <>
                    Login <span aria-hidden="true">→</span>
                  </>
                )}
              </button>
            </form>

            {/* Divider */}
            <div className="my-4 flex items-center gap-3 text-[13px] text-[var(--cv-muted)]">
              <span className="h-px flex-1 bg-[var(--cv-border)]" />
              OR
              <span className="h-px flex-1 bg-[var(--cv-border)]" />
            </div>

            <SocialButtons />

            <p className="mt-4 text-center text-[13px] text-[var(--cv-muted)]">
              Don&apos;t have an account?{" "}
              <Link
                to="/register"
                className="font-bold text-emerald-500 transition hover:text-emerald-700 dark:text-lime-300"
              >
                Sign Up
              </Link>
            </p>
          </div>
        </section>

        {/* Decorative right panel */}
        <section className="cv-auth-visual relative overflow-hidden">
          <span className="cv-auth-orb one" aria-hidden="true" />
          <span className="cv-auth-orb two" aria-hidden="true" />

          <div className="relative z-10 max-w-sm self-start">
            <p className="text-sm font-bold text-white/75">KODING TREE</p>

            <h2 className="mt-3 text-[36px] font-black leading-[1.02] tracking-tight sm:text-[42px]">
              Learn.
              <br />
              Practice.
              <br />
              <span className="text-lime-200">Build.</span>
              <br />
              <span className="text-emerald-100">Grow.</span>
            </h2>

            <p className="mt-3 leading-6 text-white/80">
              Build stronger coding habits, solve practical problems and
              become the developer you want to be.
            </p>
          </div>

          <div className="cv-mini-code relative z-10">
            <div className="mb-4 flex gap-1.5" aria-hidden="true">
              <i className="h-2 w-2 rounded-full bg-red-400" />
              <i className="h-2 w-2 rounded-full bg-amber-300" />
              <i className="h-2 w-2 rounded-full bg-green-400" />
            </div>

            <code className="text-sm leading-6 sm:text-sm">
              <span className="text-emerald-300">const</span> developer = {"{"}
              <br />
              <span className="inline-block pl-4">
                learn: <span className="text-lime-200">true</span>,
              </span>
              <br />
              <span className="inline-block pl-4">
                practice: <span className="text-lime-200">true</span>,
              </span>
              <br />
              <span className="inline-block pl-4">
                future: <span className="text-emerald-200">"yours"</span>
              </span>
              <br />
              {"};"}
            </code>
          </div>
        </section>
      </div>
    </main>
  )
}

export default Login