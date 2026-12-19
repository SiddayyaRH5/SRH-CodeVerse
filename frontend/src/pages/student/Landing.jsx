import { useEffect, useMemo, useState } from "react"
import { Link } from "react-router-dom"
import { useAuth } from "../../context/AuthContext"
import { getProblems } from "../../api/problemApi"
import { getCourses } from "../../api/courseApi"
import KnowledgeTreeStage from "../../components/home/KnowledgeTreeStage"
import {
  ArrowRight,
  Boxes,
  Braces,
  Code2,
  Rocket,
  Terminal,
  TrendingUp,
} from "lucide-react"

const POPULAR_IMPORTED_SLUGS = [
  "java-full-stack-development-with-gen-ai",
  "python-full-stack-development-with-gen-ai",
  "manual-testing-with-ai",
  "selenium-automation-testing",
  "playwright-with-ai",
  "advanced-selenium-rest-assured-with-devops-tools",
]

const IMPORTED_CARD_STYLES = {
  "java-full-stack-development-with-gen-ai": { icon: "JV", accent: "#ef4444" },
  "python-full-stack-development-with-gen-ai": { icon: "PY", accent: "#f59e0b" },
  "manual-testing-with-ai": { icon: "MT", accent: "#22c55e" },
  "selenium-automation-testing": { icon: "SA", accent: "#10b981" },
  "playwright-with-ai": { icon: "PW", accent: "#65a30d" },
  "advanced-selenium-rest-assured-with-devops-tools": { icon: "AS", accent: "#15803d" },
}

const EXISTING_POPULAR_COURSES = [
  { slug: "java-programming", icon: "JV", title: "Java", description: "Complete Java from basics to advanced", lessonsLabel: "Java track", accent: "#ef4444" },
  { slug: "python-programming", icon: "PY", title: "Python", description: "From basics to real-world applications", lessonsLabel: "Python track", accent: "#f59e0b" },
  { slug: "javascript", icon: "JS", title: "JavaScript", description: "Modern JavaScript for web development", lessonsLabel: "JavaScript track", accent: "#eab308" },
  { slug: "react-js", icon: "RE", title: "React", description: "Frontend development with real projects", lessonsLabel: "React track", accent: "#10b981" },
  { slug: "spring-boot", icon: "SB", title: "Spring Boot", description: "Build powerful backend applications", lessonsLabel: "Backend track", accent: "#22c55e" },
  { slug: "html-css", icon: "WD", title: "Web Development", description: "HTML, CSS, Tailwind CSS and more", lessonsLabel: "Web track", accent: "#84cc16" },
]

function buildPopularCourses(catalog) {
  const fallback = EXISTING_POPULAR_COURSES.map((course) => ({ ...course }))
  if (!Array.isArray(catalog) || catalog.length === 0) return fallback

  const bySlug = new Map(
    catalog.filter((course) => course && course.slug).map((course) => [course.slug, course])
  )
  const items = []
  const seen = new Set()

  for (const slug of POPULAR_IMPORTED_SLUGS) {
    const course = bySlug.get(slug)
    if (!course || seen.has(slug)) continue
    const style = IMPORTED_CARD_STYLES[slug] || { icon: "KT", accent: "#22c55e" }
    seen.add(slug)
    items.push({
      slug,
      icon: style.icon,
      title: course.title,
      description: course.shortDescription || course.title,
      lessonsLabel: course.lessonCount ? `${course.lessonCount} lessons` : "Course track",
      accent: style.accent,
    })
  }

  for (const course of EXISTING_POPULAR_COURSES) {
    if (seen.has(course.slug) || !bySlug.has(course.slug)) continue
    seen.add(course.slug)
    items.push({ ...course })
  }

  return items.length > 0 ? items : fallback
}

const features = [
  [Code2, "Interactive Learning", "Well-structured lessons with hands-on examples."],
  [Braces, "Coding Challenges", "Practice problems with multiple difficulty levels."],
  [Boxes, "Real Projects", "Build and showcase practical developer projects."],
  [TrendingUp, "Track Progress", "Monitor learning, streaks and achievements."],
]

function Landing() {
  const { user } = useAuth()
  const dashboard = user?.role === "TRAINER" ? "/trainer/dashboard" : "/dashboard"
  const [problems, setProblems] = useState(null)
  const [catalog, setCatalog] = useState(null)

  useEffect(() => {
    let active = true

    getCourses()
      .then((response) => {
        if (active) setCatalog(Array.isArray(response.data) ? response.data : [])
      })
      .catch(() => {
        if (active) setCatalog(null)
      })

    // Problem statistics require authentication on the backend. Calling this
    // endpoint anonymously returns 401 and the global handler logs the visitor
    // out, so only request it for a signed-in student.
    if (user?.token) {
      getProblems()
        .then((response) => {
          if (active) setProblems(Array.isArray(response.data) ? response.data : [])
        })
        .catch(() => {
          if (active) setProblems(null)
        })
    } else {
      setProblems(null)
    }

    return () => {
      active = false
    }
  }, [user?.token])

  const problemCountByDifficulty = useMemo(
    () => {
      if (!problems) return null

      return problems.reduce((counts, problem) => {
        const difficulty = String(problem.difficulty || "").toUpperCase()
        if (difficulty === "EASY" || difficulty === "MEDIUM" || difficulty === "HARD") {
          counts[difficulty] += 1
        }
        return counts
      }, { EASY: 0, MEDIUM: 0, HARD: 0 })
    },
    [problems]
  )

  const problemCountLabel = (difficulty) => {
    if (!problemCountByDifficulty) return "View problems"
    const count = problemCountByDifficulty[difficulty]
    return `${count} ${count === 1 ? "Problem" : "Problems"}`
  }

  const popularCourses = useMemo(() => buildPopularCourses(catalog), [catalog])

  return <main className="cv-premium-page">
    <section className="cv-hero kt-hero min-h-[700px] lg:min-h-[760px] flex items-center">
      <div className="kt-hero-glow kt-hero-glow--a" aria-hidden="true" />
      <div className="kt-hero-glow kt-hero-glow--b" aria-hidden="true" />
      <div className="kt-hero-grid max-w-[1320px] mx-auto w-full px-5 sm:px-8">
        <div className="kt-hero-copy cv-reveal">
          <div className="cv-pill"><span className="cv-live-dot"/> <Rocket size={13} aria-hidden="true" /> Your Coding Journey Starts Here</div>
          <h1 className="mt-7 text-5xl sm:text-6xl lg:text-[72px] font-black tracking-[-.055em] leading-[.94]">Learn to Code.<br/>Build Your <span className="cv-gradient-text">Future.</span></h1>
          <p className="mt-7 max-w-xl text-base sm:text-lg leading-8 text-[var(--cv-muted)]">Interactive courses, coding challenges, real-world projects and a supportive community to help you become a better developer.</p>
          <div className="flex flex-wrap gap-3 mt-8"><Link to={user ? dashboard : "/register"} className="cv-primary-btn">{user ? "Open Dashboard" : "Start Learning"} <ArrowRight size={16} strokeWidth={2} aria-hidden="true" /></Link><Link to="/courses" className="cv-secondary-btn">Explore Courses</Link></div>
          <div className="flex items-center gap-4 mt-9"><div className="kt-avatars -space-x-2"><span className="kt-avatar kt-avatar--1">S</span><span className="kt-avatar kt-avatar--2">A</span><span className="kt-avatar kt-avatar--3">R</span><span className="kt-avatar kt-avatar--4">+</span></div><div><b className="text-sm">10K+ Developers</b><p className="text-sm text-[var(--cv-muted)]">are learning with KodingTree</p></div></div>
        </div>
        <div className="kt-hero-visual">
          <KnowledgeTreeStage />
        </div>
      </div>
    </section>

    <section className="relative z-20 -mt-10 max-w-[1280px] mx-auto px-4 sm:px-6">
      <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-3">
          {[
            [Braces, problems?.length ?? "—", "Coding Problems"],
            [Boxes, catalog?.length ?? "—", "Courses"],
            [Terminal, catalog?.reduce((n, c) => n + (Number(c.lessonCount) || 0), 0) || "—", "Lessons"],
            [Code2, "4", "Learning Tracks"],
          ].map(([Icon, num, label]) => (
            <div className="cv-premium-surface rounded-2xl p-5 flex items-center gap-4" key={label}>
              <span className="w-12 h-12 rounded-xl grid place-items-center bg-emerald-500/10 text-emerald-700 dark:text-emerald-300"><Icon size={20} strokeWidth={2} aria-hidden="true" /></span>
              <div><b className="text-2xl tracking-tight">{num}</b><p className="text-sm text-[var(--cv-muted)] mt-0.5">{label}</p></div>
            </div>
          ))}
        </div>
      </section>

    <section className="cv-premium-section cv-home-courses max-w-[1280px] mx-auto w-full">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between mb-6 sm:mb-8">
        <div className="min-w-0">
          <p className="cv-kicker">LEARN WITH STRUCTURE</p>
          <h2 className="text-2xl sm:text-3xl lg:text-4xl font-black mt-2">Popular Courses</h2>
          <p className="text-[var(--cv-muted)] mt-2 max-w-xl leading-6">Learn from structured courses designed for beginners to advanced learners.</p>
        </div>
        <Link to="/courses" className="self-start sm:self-end shrink-0 text-[13px] font-bold text-emerald-700 dark:text-emerald-300 hover:translate-x-1 transition-transform inline-flex items-center gap-1.5">View All Courses <ArrowRight size={15} strokeWidth={2} aria-hidden="true" /></Link>
      </div>
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-3 sm:gap-4">
        {popularCourses.map((course) => <Link to={`/courses/${course.slug}`} key={course.slug} className="cv-course-card cv-home-course-card flex h-full min-h-[178px] flex-col rounded-2xl p-4 sm:p-5 group">
          <span className="w-10 h-10 rounded-xl grid place-items-center text-xl" style={{background:`color-mix(in srgb, ${course.accent} 10%, var(--cv-surface))`}}>{course.icon}</span>
          <h3 className="font-bold mt-3">{course.title}</h3>
          <p className="text-[13px] leading-5 text-[var(--cv-muted)] mt-1.5">{course.description}</p>
          <div className="mt-auto pt-4 flex items-center justify-between gap-2">
            <span className="text-[13px] font-semibold text-[var(--cv-muted)]">{course.lessonsLabel}</span>
            <span className="w-8 h-8 rounded-full grid place-items-center bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 group-hover:bg-emerald-600 group-hover:text-white transition"><ArrowRight size={15} strokeWidth={2} aria-hidden="true" /></span>
          </div>
        </Link>)}
      </div>
      <div className="h-20 sm:hidden" aria-hidden="true" />
    </section>

    <section className="max-w-[1280px] mx-auto px-5 sm:px-8 pb-20 grid lg:grid-cols-[1.45fr_.75fr] gap-5">
      <div className="cv-section-panel rounded-3xl p-6 sm:p-8"><p className="cv-kicker">WHY CHOOSE US</p><h2 className="text-3xl font-black mt-2">Why Choose <span className="cv-gradient-text">KodingTree?</span></h2><p className="text-[var(--cv-muted)] mt-2">More than just courses — a complete platform to help you grow as a developer.</p><div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-3 mt-7">{features.map(([Icon,title,desc]) => <div key={title} className="rounded-2xl p-4 bg-[var(--cv-surface-2)] border border-[var(--cv-border)] hover:-translate-y-1 transition"><span className="w-10 h-10 rounded-xl grid place-items-center bg-emerald-500/10 text-emerald-700 dark:text-emerald-300"><Icon size={18} strokeWidth={2} aria-hidden="true" /></span><h3 className="text-sm font-bold mt-4">{title}</h3><p className="text-sm leading-5 text-[var(--cv-muted)] mt-1">{desc}</p></div>)}</div></div>
      <div className="cv-section-panel rounded-3xl p-6 sm:p-8"><div className="flex items-start justify-between"><div><p className="cv-kicker">PRACTICE</p><h2 className="text-2xl font-black mt-2">Practice Problems</h2><p className="text-sm text-[var(--cv-muted)] mt-1">Sharpen your skills with coding challenges.</p></div><Link to="/problems" className="text-sm font-bold text-emerald-700 dark:text-emerald-300">View All →</Link></div><div className="space-y-3 mt-7">{[["Easy","EASY","#22c55e"],["Medium","MEDIUM","#f59e0b"],["Hard","HARD","#ef4444"]].map(([name,difficulty,color]) => <Link to={`/problems?difficulty=${difficulty}`} key={name} className="flex items-center justify-between rounded-2xl p-4 bg-[var(--cv-surface-2)] border border-[var(--cv-border)] hover:-translate-y-1 transition"><div className="flex items-center gap-3"><span className="w-10 h-10 rounded-xl grid place-items-center font-bold" style={{color,background:`color-mix(in srgb, ${color} 10%, var(--cv-surface))`}}>◆</span><div><b className="text-sm">{name}</b><p className="text-sm text-[var(--cv-muted)]">{problemCountLabel(difficulty)}</p></div></div><span className="text-[var(--cv-muted)]">→</span></Link>)}</div></div>
    </section>

    <section className="max-w-[1280px] mx-auto px-5 sm:px-8 pb-24"><div className="rounded-[28px] overflow-hidden relative p-8 sm:p-12 bg-gradient-to-r from-emerald-950 via-emerald-800 to-emerald-600 text-white shadow-2xl"><div className="absolute -right-20 -top-20 w-72 h-72 rounded-full bg-lime-300/15 blur-3xl"/><div className="relative z-10 max-w-2xl"><p className="text-sm font-black tracking-[.18em] text-lime-200/90">LEARN. PRACTICE. BUILD.</p><h2 className="text-3xl sm:text-4xl font-black mt-3">Your next level starts with one solved problem.</h2><p className="mt-3 text-sm sm:text-base text-white/80">Build consistent habits, create real projects and get interview-ready with KodingTree.</p><div className="mt-7"><Link to={user ? dashboard : "/register"} className="inline-flex items-center gap-2 rounded-xl bg-white text-emerald-950 px-5 py-3 font-extrabold hover:-translate-y-1 transition">{user ? "Open Dashboard" : "Join KodingTree"} →</Link></div></div></div></section>
  </main>
}

export default Landing
