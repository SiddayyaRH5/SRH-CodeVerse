import { useEffect, useState } from "react"
import { useNavigate, useParams } from "react-router-dom"
import { createJob, getAdminJob, updateJob } from "../../../api/adminJobApi"

const EMPTY = {
  title: "", companyName: "", companyDescription: "", companyLogoUrl: "",
  description: "", responsibilities: "", requiredSkills: "", preferredSkills: "",
  employmentType: "FULL_TIME", workArrangement: "REMOTE", location: "",
  experienceRequirement: "", requiredExperienceYears: "", salaryMin: "", salaryMax: "", currency: "INR",
  eligibleEducationLevels: "", eligibleGraduationYears: "", eligibleBranches: "", minCgpa: "", otherCriteria: "",
  applicationOpenAt: "", applicationDeadline: "", maxApplications: "",
  resumeRequired: true, coverLetterRequired: false, customQuestions: "",
}

const EMPLOYMENT_TYPES = ["FULL_TIME", "INTERNSHIP", "CONTRACT", "PART_TIME"]
const ARRANGEMENTS = ["ON_SITE", "HYBRID", "REMOTE"]

const SHORT_FIELDS = [
  ["title", "Job title *"], ["companyName", "Company name *"], ["companyLogoUrl", "Company logo URL"],
  ["location", "Location"], ["experienceRequirement", "Experience label"],
  ["requiredExperienceYears", "Required experience (years)", "number"],
  ["salaryMin", "Salary min", "number"], ["salaryMax", "Salary max", "number"], ["currency", "Currency"],
  ["eligibleEducationLevels", "Eligible education levels"], ["eligibleGraduationYears", "Eligible graduation years (comma separated)"],
  ["eligibleBranches", "Eligible branches"], ["minCgpa", "Minimum CGPA", "number"], ["maxApplications", "Max applications", "number"],
]

const LONG_FIELDS = [
  ["companyDescription", "Company description"],
  ["description", "Job description *"],
  ["responsibilities", "Responsibilities"],
  ["requiredSkills", "Required skills (comma separated)"],
  ["preferredSkills", "Preferred skills (comma separated)"],
  ["otherCriteria", "Other eligibility criteria"],
  ["customQuestions", "Custom application questions (one per line)"],
]

function toForm(job) {
  return {
    ...EMPTY,
    ...Object.fromEntries(Object.keys(EMPTY).map((key) => {
      const value = job[key]
      if (Array.isArray(value)) {
        return [key, key === "customQuestions" ? value.join("\n") : value.join(", ")]
      }
      if (value == null) return [key, ""]
      if (key === "applicationOpenAt" || key === "applicationDeadline") return [key, String(value).slice(0, 16)]
      return [key, typeof value === "boolean" ? value : String(value)]
    })),
  }
}

function numberOrNull(value) {
  return value === "" || value == null ? null : Number(value)
}

function AdminJobForm() {
  const { jobId } = useParams()
  const navigate = useNavigate()
  const editing = Boolean(jobId)
  const [form, setForm] = useState(EMPTY)
  const [error, setError] = useState("")
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (!jobId) return
    getAdminJob(jobId)
      .then((response) => setForm(toForm(response.data)))
      .catch((err) => setError(err.response?.data?.message || "Could not load job"))
  }, [jobId])

  const set = (name, value) => setForm((previous) => ({ ...previous, [name]: value }))

  const handleSubmit = async (event) => {
    event.preventDefault()
    setSaving(true)
    setError("")
    try {
      const payload = {
        ...form,
        requiredExperienceYears: numberOrNull(form.requiredExperienceYears),
        salaryMin: numberOrNull(form.salaryMin),
        salaryMax: numberOrNull(form.salaryMax),
        minCgpa: numberOrNull(form.minCgpa),
        maxApplications: numberOrNull(form.maxApplications),
        applicationOpenAt: form.applicationOpenAt || null,
        applicationDeadline: form.applicationDeadline || null,
        customQuestions: form.customQuestions.split("\n").map((line) => line.trim()).filter(Boolean),
      }
      if (editing) await updateJob(jobId, payload)
      else await createJob(payload)
      navigate("/admin/jobs")
    } catch (err) {
      setError(err.response?.data?.message || "Could not save job")
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="mx-auto max-w-4xl px-4 py-8">
      <h1 className="text-2xl font-black tracking-tight">{editing ? "Edit job" : "Create job"}</h1>
      <p className="mt-1 text-sm text-[var(--cv-muted)]">Drafts stay hidden from students until you publish them.</p>

      {error && <p role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-sm text-red-400">{error}</p>}

      <form onSubmit={handleSubmit} className="mt-6 space-y-5">
        <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
          <h2 className="text-sm font-bold">Basic details</h2>
          <div className="mt-3 grid gap-3 sm:grid-cols-2">
            {SHORT_FIELDS.map(([name, label, type]) => (
              <label key={name} className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
                {label}
                <input className="cv-input" type={type || "text"} value={form[name]} onChange={(event) => set(name, event.target.value)} />
              </label>
            ))}
            <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
              Employment type
              <select className="cv-input" value={form.employmentType} onChange={(event) => set("employmentType", event.target.value)}>
                {EMPLOYMENT_TYPES.map((type) => <option key={type} value={type}>{type.replaceAll("_", " ")}</option>)}
              </select>
            </label>
            <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
              Work arrangement
              <select className="cv-input" value={form.workArrangement} onChange={(event) => set("workArrangement", event.target.value)}>
                {ARRANGEMENTS.map((type) => <option key={type} value={type}>{type.replaceAll("_", " ")}</option>)}
              </select>
            </label>
          </div>
        </section>

        <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
          <h2 className="text-sm font-bold">Description</h2>
          <div className="mt-3 space-y-3">
            {LONG_FIELDS.map(([name, label]) => (
              <label key={name} className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
                {label}
                <textarea className="cv-input min-h-20" value={form[name]} onChange={(event) => set(name, event.target.value)} />
              </label>
            ))}
          </div>
        </section>

        <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
          <h2 className="text-sm font-bold">Application settings</h2>
          <div className="mt-3 grid gap-3 sm:grid-cols-2">
            <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
              Applications open at
              <input className="cv-input" type="datetime-local" value={form.applicationOpenAt} onChange={(event) => set("applicationOpenAt", event.target.value)} />
            </label>
            <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
              Application deadline
              <input className="cv-input" type="datetime-local" value={form.applicationDeadline} onChange={(event) => set("applicationDeadline", event.target.value)} />
            </label>
          </div>
          <div className="mt-4 flex flex-wrap gap-5 text-sm">
            <label className="flex items-center gap-2">
              <input type="checkbox" checked={form.resumeRequired} onChange={(event) => set("resumeRequired", event.target.checked)} />
              Resume required
            </label>
            <label className="flex items-center gap-2">
              <input type="checkbox" checked={form.coverLetterRequired} onChange={(event) => set("coverLetterRequired", event.target.checked)} />
              Cover letter required
            </label>
          </div>
        </section>

        <div className="flex justify-end gap-3">
          <button type="button" onClick={() => navigate("/admin/jobs")} className="cv-secondary-btn text-sm">Cancel</button>
          <button type="submit" disabled={saving} className="cv-primary-btn text-sm disabled:opacity-60">{saving ? "Saving…" : editing ? "Save changes" : "Create draft"}</button>
        </div>
      </form>
    </div>
  )
}

export default AdminJobForm
