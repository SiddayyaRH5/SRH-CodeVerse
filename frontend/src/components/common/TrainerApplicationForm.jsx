import { useState } from "react"
import { Link } from "react-router-dom"
import { submitTrainerApplication } from "../../api/trainerApplicationApi"

const STORAGE_KEY = "srhcodeverse_trainer_application"

const INITIAL_FORM = {
  fullName: "",
  username: "",
  email: "",
  password: "",
  confirmPassword: "",
  professionalHeadline: "",
  biography: "",
  areasOfExpertise: "",
  teachingExperience: "",
  qualifications: "",
  linkedinUrl: "",
  githubUrl: "",
  portfolioUrl: "",
}

const TEXT_FIELDS = [
  { name: "fullName", label: "Full name", required: true, placeholder: "Your full name", autoComplete: "name" },
  { name: "username", label: "Username", required: true, placeholder: "Choose a username", autoComplete: "username" },
  { name: "email", label: "Email address", required: true, type: "email", placeholder: "you@example.com", autoComplete: "email" },
]

const PROFILE_FIELDS = [
  { name: "professionalHeadline", label: "Professional headline", required: true, placeholder: "e.g. Senior Java & Spring Boot Trainer" },
  { name: "areasOfExpertise", label: "Areas of expertise", required: true, placeholder: "Java, Spring Boot, DSA, SQL…" },
  { name: "teachingExperience", label: "Teaching experience", placeholder: "e.g. 5 years training developers" },
  { name: "qualifications", label: "Qualifications", placeholder: "Degrees, certifications…" },
]

const LINK_FIELDS = [
  { name: "linkedinUrl", label: "LinkedIn profile", placeholder: "https://linkedin.com/in/…" },
  { name: "githubUrl", label: "GitHub profile", placeholder: "https://github.com/…" },
  { name: "portfolioUrl", label: "Portfolio / website", placeholder: "https://…" },
]

const LABEL_CLASS = "mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]"

function TrainerApplicationForm() {
  const [form, setForm] = useState(INITIAL_FORM)
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(false)
  const [submitted, setSubmitted] = useState(null)

  const update = (event) => {
    const { name, value } = event.target
    setForm((previous) => ({ ...previous, [name]: value }))
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (loading) return
    if (form.password.length < 6) {
      setError("Password must be at least 6 characters.")
      return
    }
    if (form.password !== form.confirmPassword) {
      setError("Passwords do not match.")
      return
    }
    if (!form.fullName.trim() || !form.username.trim() || !form.email.trim()) {
      setError("Full name, username and email are required.")
      return
    }
    if (!form.professionalHeadline.trim() || !form.biography.trim() || !form.areasOfExpertise.trim()) {
      setError("Professional headline, biography and areas of expertise are required.")
      return
    }
    setError("")
    setLoading(true)
    try {
      const response = await submitTrainerApplication(form)
      const application = { id: response.data?.id, email: form.email.trim() }
      try {
        window.localStorage.setItem(STORAGE_KEY, JSON.stringify(application))
      } catch {
        // Storage may be unavailable; the pending message still explains the next step.
      }
      setSubmitted(response.data)
      setForm(INITIAL_FORM)
    } catch (err) {
      setError(
        err.response?.data?.message ||
          "We could not submit your application. Please check your details and try again."
      )
    } finally {
      setLoading(false)
    }
  }

  if (submitted) {
    return (
      <div className="mt-4 space-y-3">
        <div role="status" className="rounded-xl border border-amber-500/30 bg-amber-500/10 p-3.5 text-sm text-amber-200">
          <p className="font-bold">Application submitted for review</p>
          <p className="mt-1">
            Status: <b>{submitted.status}</b>. An administrator must approve your application before
            you can log in as a Trainer. You will not have Trainer permissions until then.
          </p>
          {submitted.id && <p className="mt-1 text-[12px] text-amber-200/80">Application ID: {submitted.id}</p>}
        </div>
        <Link
          to="/trainer/application"
          className="cv-secondary-btn flex w-full items-center justify-center !py-2.5"
        >
          View application status
        </Link>
        <Link to="/login" className="cv-primary-btn flex w-full items-center justify-center !py-2.5">
          Back to login
        </Link>
      </div>
    )
  }

  return (
    <>
      <p className="mt-2 text-sm text-[var(--cv-muted)]">
        Trainer accounts are reviewed by an administrator. You will receive Trainer access only
        after approval.
      </p>
      {error && (
        <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-2.5 text-[13px] text-red-400">
          {error}
        </div>
      )}
      <form onSubmit={handleSubmit} className="mt-4 space-y-3" noValidate>
        {TEXT_FIELDS.map((field) => (
          <div key={field.name}>
            <label className={LABEL_CLASS} htmlFor={`trainer-${field.name}`}>
              {field.label}{field.required ? " *" : ""}
            </label>
            <input
              id={`trainer-${field.name}`}
              name={field.name}
              type={field.type || "text"}
              value={form[field.name]}
              onChange={update}
              placeholder={field.placeholder}
              autoComplete={field.autoComplete}
              className="cv-input"
              required={field.required}
              disabled={loading}
            />
          </div>
        ))}

        <div className="grid gap-3 sm:grid-cols-2">
          <div>
            <label className={LABEL_CLASS} htmlFor="trainer-password">Password *</label>
            <input
              id="trainer-password"
              name="password"
              type="password"
              value={form.password}
              onChange={update}
              placeholder="At least 6 characters"
              autoComplete="new-password"
              className="cv-input"
              minLength={6}
              required
              disabled={loading}
            />
          </div>
          <div>
            <label className={LABEL_CLASS} htmlFor="trainer-confirmPassword">Confirm password *</label>
            <input
              id="trainer-confirmPassword"
              name="confirmPassword"
              type="password"
              value={form.confirmPassword}
              onChange={update}
              placeholder="Repeat your password"
              autoComplete="new-password"
              className="cv-input"
              minLength={6}
              required
              disabled={loading}
            />
          </div>
        </div>

        {PROFILE_FIELDS.map((field) => (
          <div key={field.name}>
            <label className={LABEL_CLASS} htmlFor={`trainer-${field.name}`}>
              {field.label}{field.required ? " *" : ""}
            </label>
            <input
              id={`trainer-${field.name}`}
              name={field.name}
              value={form[field.name]}
              onChange={update}
              placeholder={field.placeholder}
              className="cv-input"
              required={field.required}
              disabled={loading}
            />
          </div>
        ))}

        <div>
          <label className={LABEL_CLASS} htmlFor="trainer-biography">Biography *</label>
          <textarea
            id="trainer-biography"
            name="biography"
            value={form.biography}
            onChange={update}
            placeholder="Tell students about your background and teaching style"
            className="cv-input min-h-[90px]"
            rows={4}
            required
            disabled={loading}
          />
        </div>

        {LINK_FIELDS.map((field) => (
          <div key={field.name}>
            <label className={LABEL_CLASS} htmlFor={`trainer-${field.name}`}>{field.label}</label>
            <input
              id={`trainer-${field.name}`}
              name={field.name}
              type="url"
              value={form[field.name]}
              onChange={update}
              placeholder={field.placeholder}
              className="cv-input"
              disabled={loading}
            />
          </div>
        ))}

        <button
          type="submit"
          disabled={loading}
          className="cv-primary-btn w-full !py-2.5 disabled:cursor-not-allowed disabled:opacity-60 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/50"
        >
          {loading ? "Submitting application..." : "Submit Trainer Application"} →
        </button>
      </form>
    </>
  )
}

export default TrainerApplicationForm
