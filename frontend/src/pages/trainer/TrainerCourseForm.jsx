import { useEffect, useState } from "react"
import { Link, useNavigate, useParams } from "react-router-dom"
import {
  createTrainerCourse,
  getTrainerCourse,
  updateTrainerCourse,
} from "../../api/trainerCourseApi"
import { useToast } from "../../context/ToastContext"

const INITIAL_FORM = {
  slug: "",
  title: "",
  shortDescription: "",
  detailedDescription: "",
  category: "",
  difficulty: "BEGINNER",
  level: "Beginner",
  thumbnail: "",
  instructor: "",
  estimatedDurationMinutes: "",
  courseType: "FREE",
  price: "",
  currency: "INR",
  published: false,
  enrollmentEnabled: true,
  language: "English",
  tags: "",
  learningObjectives: "",
  prerequisites: "",
  skillsGained: "",
}

const LABEL = "mb-1.5 block text-[13px] font-medium text-[var(--cv-muted)]"

function TrainerCourseForm() {
  const { slug } = useParams()
  const editing = Boolean(slug)
  const navigate = useNavigate()
  const { showToast } = useToast()

  const [form, setForm] = useState(INITIAL_FORM)
  const [loading, setLoading] = useState(editing)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState("")

  useEffect(() => {
    if (!editing) return
    let active = true
    getTrainerCourse(slug)
      .then((response) => {
        if (!active) return
        const course = response.data || {}
        setForm((previous) => ({
          ...previous,
          slug: course.slug ?? slug,
          title: course.title ?? "",
          shortDescription: course.shortDescription ?? "",
          detailedDescription: course.detailedDescription ?? "",
          category: course.category ?? "",
          difficulty: course.difficulty ?? "BEGINNER",
          level: course.level ?? "Beginner",
          thumbnail: course.thumbnail ?? "",
          instructor: course.instructor ?? "",
          estimatedDurationMinutes: course.estimatedDurationMinutes ?? "",
          courseType: course.courseType ?? "FREE",
          price: course.price ?? "",
          currency: course.currency ?? "INR",
          published: Boolean(course.published),
          enrollmentEnabled: course.enrollmentEnabled !== false,
          language: course.language ?? "English",
          tags: course.tags ?? "",
          learningObjectives: course.learningObjectives ?? "",
          prerequisites: course.prerequisites ?? "",
          skillsGained: course.skillsGained ?? "",
        }))
      })
      .catch((err) => setError(err.response?.data?.message || "Could not load the course."))
      .finally(() => active && setLoading(false))
    return () => {
      active = false
    }
  }, [editing, slug])

  const update = (event) => {
    const { name, value, type, checked } = event.target
    setForm((previous) => ({ ...previous, [name]: type === "checkbox" ? checked : value }))
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (saving) return
    setError("")

    if (!form.slug.trim() || !form.title.trim() || !form.shortDescription.trim() || !form.category.trim()) {
      setError("Slug, title, short description and category are required.")
      return
    }
    if (form.courseType === "PAID" && !(Number(form.price) > 0)) {
      setError("A paid course requires a positive price.")
      return
    }

    const payload = {
      ...form,
      slug: form.slug.trim(),
      title: form.title.trim(),
      shortDescription: form.shortDescription.trim(),
      category: form.category.trim(),
      price: form.courseType === "PAID" ? Number(form.price) : 0,
      estimatedDurationMinutes: form.estimatedDurationMinutes === ""
        ? null
        : Number(form.estimatedDurationMinutes),
    }

    setSaving(true)
    try {
      if (editing) {
        await updateTrainerCourse(slug, payload)
      } else {
        await createTrainerCourse(payload)
      }
      showToast?.("Course saved.", "success")
      navigate("/trainer/courses")
    } catch (err) {
      setError(err.response?.data?.message || "Could not save the course.")
    } finally {
      setSaving(false)
    }
  }

  if (loading) {
    return (
      <main className="cv-premium-page">
        <div className="mx-auto max-w-3xl px-4 py-10">
          <p className="text-[13px] text-[var(--cv-muted)]">Loading course…</p>
        </div>
      </main>
    )
  }

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-3xl px-4 py-8">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="cv-kicker">TRAINER WORKSPACE</p>
            <h1 className="mt-2 text-[28px] font-black tracking-tight">
              {editing ? "Edit" : "Create"} <span className="cv-gradient-text">course.</span>
            </h1>
          </div>
          <Link to="/trainer/courses" className="cv-secondary-btn !px-4 !py-2 text-sm">
            Back to courses
          </Link>
        </div>

        {error && (
          <div role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="cv-panel mt-5 space-y-2 rounded-2xl p-5" noValidate>
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className={LABEL} htmlFor="course-slug">Slug *</label>
              <input
                id="course-slug"
                name="slug"
                className="cv-input"
                value={form.slug}
                onChange={update}
                placeholder="java-spring-basics"
                required
                disabled={saving || editing}
              />
              {editing && <p className="mt-1 text-[11px] text-[var(--cv-muted)]">The slug identifies the course and cannot be changed.</p>}
            </div>
            <div>
              <label className={LABEL} htmlFor="course-category">Category *</label>
              <input id="course-category" name="category" className="cv-input" value={form.category} onChange={update} placeholder="Java" required disabled={saving} />
            </div>
          </div>

          <div>
            <label className={LABEL} htmlFor="course-title">Title *</label>
            <input id="course-title" name="title" className="cv-input" value={form.title} onChange={update} placeholder="Spring Boot Fundamentals" required disabled={saving} />
          </div>

          <div>
            <label className={LABEL} htmlFor="course-shortDescription">Short description *</label>
            <input id="course-shortDescription" name="shortDescription" className="cv-input" value={form.shortDescription} onChange={update} placeholder="One-line summary shown in the marketplace" required disabled={saving} />
          </div>

          <div>
            <label className={LABEL} htmlFor="course-detailedDescription">Detailed description</label>
            <textarea id="course-detailedDescription" name="detailedDescription" className="cv-input min-h-[100px]" rows={4} value={form.detailedDescription} onChange={update} placeholder="What students will learn, module by module" disabled={saving} />
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className={LABEL} htmlFor="course-difficulty">Difficulty</label>
              <select id="course-difficulty" name="difficulty" className="cv-input" value={form.difficulty} onChange={update} disabled={saving}>
                {["BEGINNER", "INTERMEDIATE", "ADVANCED"].map((value) => <option key={value} value={value}>{value}</option>)}
              </select>
            </div>
            <div>
              <label className={LABEL} htmlFor="course-level">Level</label>
              <input id="course-level" name="level" className="cv-input" value={form.level} onChange={update} placeholder="Beginner" disabled={saving} />
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className={LABEL} htmlFor="course-thumbnail">Thumbnail URL</label>
              <input id="course-thumbnail" name="thumbnail" className="cv-input" value={form.thumbnail} onChange={update} placeholder="/course-thumbnails/java-programming.svg" disabled={saving} />
            </div>
            <div>
              <label className={LABEL} htmlFor="course-instructor">Instructor</label>
              <input id="course-instructor" name="instructor" className="cv-input" value={form.instructor} onChange={update} placeholder="Displayed instructor name" disabled={saving} />
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-3">
            <div>
              <label className={LABEL} htmlFor="course-estimatedDurationMinutes">Estimated minutes</label>
              <input id="course-estimatedDurationMinutes" name="estimatedDurationMinutes" type="number" min="0" className="cv-input" value={form.estimatedDurationMinutes} onChange={update} disabled={saving} />
            </div>
            <div>
              <label className={LABEL} htmlFor="course-courseType">Pricing</label>
              <select id="course-courseType" name="courseType" className="cv-input" value={form.courseType} onChange={update} disabled={saving}>
                <option value="FREE">FREE</option>
                <option value="PAID">PAID</option>
              </select>
            </div>
            <div>
              <label className={LABEL} htmlFor="course-price">Price {form.courseType === "PAID" ? "*" : ""}</label>
              <input id="course-price" name="price" type="number" min="0" step="0.01" className="cv-input" value={form.price} onChange={update} disabled={saving || form.courseType !== "PAID"} />
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className={LABEL} htmlFor="course-language">Language</label>
              <input id="course-language" name="language" className="cv-input" value={form.language} onChange={update} placeholder="English" disabled={saving} />
            </div>
            <div>
              <label className={LABEL} htmlFor="course-tags">Tags (comma-separated)</label>
              <input id="course-tags" name="tags" className="cv-input" value={form.tags} onChange={update} placeholder="java, backend, spring" disabled={saving} />
            </div>
          </div>

          <div>
            <label className={LABEL} htmlFor="course-learningObjectives">Learning objectives</label>
            <textarea id="course-learningObjectives" name="learningObjectives" className="cv-input min-h-[70px]" rows={2} value={form.learningObjectives} onChange={update} placeholder="What learners will achieve" disabled={saving} />
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className={LABEL} htmlFor="course-prerequisites">Prerequisites</label>
              <textarea id="course-prerequisites" name="prerequisites" className="cv-input min-h-[70px]" rows={2} value={form.prerequisites} onChange={update} disabled={saving} />
            </div>
            <div>
              <label className={LABEL} htmlFor="course-skillsGained">Skills gained</label>
              <textarea id="course-skillsGained" name="skillsGained" className="cv-input min-h-[70px]" rows={2} value={form.skillsGained} onChange={update} disabled={saving} />
            </div>
          </div>

          <div className="flex flex-wrap gap-5 pt-2 text-[13px] text-[var(--cv-muted)]">
            <label className="flex cursor-pointer items-center gap-2">
              <input type="checkbox" name="published" className="cv-check" checked={form.published} onChange={update} disabled={saving} />
              Published
            </label>
            <label className="flex cursor-pointer items-center gap-2">
              <input type="checkbox" name="enrollmentEnabled" className="cv-check" checked={form.enrollmentEnabled} onChange={update} disabled={saving} />
              Enrollment enabled
            </label>
          </div>

          <div className="flex flex-wrap gap-2 pt-3">
            <button type="submit" disabled={saving} className="cv-primary-btn !px-5 !py-2.5 disabled:cursor-not-allowed disabled:opacity-60">
              {saving ? "Saving..." : editing ? "Save changes" : "Create course"}
            </button>
            <Link to="/trainer/courses" className="cv-secondary-btn !px-5 !py-2.5">
              Cancel
            </Link>
          </div>
        </form>
      </section>
    </main>
  )
}

export default TrainerCourseForm
