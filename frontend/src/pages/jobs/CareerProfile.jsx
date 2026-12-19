import { useEffect, useState } from "react"
import { getCareerProfile, updateCareerProfile } from "../../api/careerApi"

const TEXT_FIELDS = [
  ["headline", "Professional headline", "e.g. Backend developer · Java + Spring"],
  ["phone", "Phone (optional)", "+91…"],
  ["educationLevel", "Education level", "e.g. B.Tech"],
  ["branch", "Branch / discipline", "e.g. CSE"],
  ["portfolioUrl", "Portfolio URL", "https://"],
  ["githubUrl", "GitHub URL", "https://github.com/…"],
  ["linkedinUrl", "LinkedIn URL", "https://linkedin.com/in/…"],
]

const NUMBER_FIELDS = [
  ["graduationYear", "Graduation year", "2026"],
  ["cgpa", "CGPA", "8.5"],
  ["experienceYears", "Years of experience", "0"],
]

const LONG_FIELDS = [
  ["skills", "Skills (comma separated)", "Java, Spring Boot, React"],
  ["projects", "Projects", "One project per line…"],
  ["certifications", "Certifications", "One certification per line…"],
  ["internshipExperience", "Internship experience", "Describe internships…"],
  ["workExperience", "Work experience", "Describe work experience…"],
]

const EMPTY = {
  headline: "", phone: "", educationLevel: "", graduationYear: "", branch: "", cgpa: "",
  skills: "", projects: "", certifications: "", internshipExperience: "", workExperience: "",
  experienceYears: "", portfolioUrl: "", githubUrl: "", linkedinUrl: "",
}

function toForm(profile) {
  const form = { ...EMPTY }
  for (const key of Object.keys(EMPTY)) {
    form[key] = profile?.[key] == null ? "" : String(profile[key])
  }
  return form
}

function CareerProfile() {
  const [form, setForm] = useState(EMPTY)
  const [completion, setCompletion] = useState(0)
  const [error, setError] = useState("")
  const [message, setMessage] = useState("")
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    getCareerProfile()
      .then((response) => {
        setForm(toForm(response.data))
        setCompletion(response.data.completionPercent || 0)
      })
      .catch((err) => setError(err.response?.data?.message || "Could not load your career profile"))
  }, [])

  const set = (name, value) => setForm((previous) => ({ ...previous, [name]: value }))

  const isFormComplete = (form) => {
  const nonEmptyFields = Object.entries(form).filter(
    ([, value]) => value != null && value.toString().trim() !== ""
  )
  return nonEmptyFields.length > 0
}

const handleSubmit = async (event) => {
    event.preventDefault()
    setSaving(true)
    setError("")
    setMessage("")

    if (!isFormComplete(form)) {
      setError("Please fill in at least one field before saving.")
      setSaving(false)
      return
    }

    try {
      const payload = {
        ...form,
        graduationYear: form.graduationYear ? Number(form.graduationYear) : null,
        experienceYears: form.experienceYears ? Number(form.experienceYears) : null,
        cgpa: form.cgpa ? Number(form.cgpa) : null,
        phone: form.phone || null,
      }
      const response = await updateCareerProfile(payload)
      setCompletion(response.data.completionPercent || 0)
      setMessage("Career profile saved")
    } catch (err) {
      setError(err.response?.data?.message || "Could not save your career profile")
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="mx-auto max-w-4xl px-4 py-8">
      <h1 className="text-2xl font-black tracking-tight">Career profile</h1>
      <p className="mt-1 text-sm text-[var(--cv-muted)]">This information powers explainable eligibility matching. It is never shared publicly.</p>

      <div className="mt-4 rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4">
        <div className="flex items-center justify-between text-sm font-semibold">
          <span>Profile completion</span><span>{completion}%</span>
        </div>
        <div className="mt-2 h-2 overflow-hidden rounded-full bg-[var(--cv-surface-2)]">
          <div className="h-full rounded-full bg-gradient-to-r from-emerald-500 to-lime-400" style={{ width: `${completion}%` }} />
        </div>
      </div>

      {error && <p role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-sm text-red-400">{error}</p>}
      {message && <p className="mt-4 rounded-xl border border-emerald-500/20 bg-emerald-500/10 p-3 text-sm text-emerald-700 dark:text-emerald-400">{message}</p>}

      <form onSubmit={handleSubmit} className="mt-6 space-y-5">
        <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
          <h2 className="text-sm font-bold">Basics & education</h2>
          <div className="mt-3 grid gap-3 sm:grid-cols-2">
            {[...TEXT_FIELDS.slice(0, 4), ...NUMBER_FIELDS].map(([name, label, placeholder]) => (
              <label key={name} className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
                {label}
                <input
                  className="cv-input"
                  type={NUMBER_FIELDS.some(([field]) => field === name) ? "number" : "text"}
                  step={name === "cgpa" ? "0.01" : undefined}
                  value={form[name]}
                  onChange={(event) => set(name, event.target.value)}
                  placeholder={placeholder}
                />
              </label>
            ))}
          </div>
        </section>

        <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
          <h2 className="text-sm font-bold">Skills & experience</h2>
          <div className="mt-3 space-y-3">
            {LONG_FIELDS.map(([name, label, placeholder]) => (
              <label key={name} className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
                {label}
                <textarea className="cv-input min-h-20" value={form[name]} onChange={(event) => set(name, event.target.value)} placeholder={placeholder} />
              </label>
            ))}
          </div>
        </section>

        <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
          <h2 className="text-sm font-bold">Links</h2>
          <div className="mt-3 grid gap-3 sm:grid-cols-3">
            {TEXT_FIELDS.slice(4).map(([name, label, placeholder]) => (
              <label key={name} className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
                {label}
                <input className="cv-input" value={form[name]} onChange={(event) => set(name, event.target.value)} placeholder={placeholder} />
              </label>
            ))}
          </div>
        </section>

        <div className="flex justify-end">
          <button type="submit" disabled={saving} className="cv-primary-btn text-sm disabled:opacity-60">
            {saving ? "Saving…" : "Save profile"}
          </button>
        </div>
      </form>
    </div>
  )
}

export default CareerProfile
