import { useState } from "react"
import { ArrowUpRight, BookOpen, Bot, Braces, Bug, CheckCircle2, ChevronDown, Code2, Database, Network, ShieldCheck, Sparkles } from "lucide-react"

const programs = [
  {
    title: "Java Full Stack Development with Gen AI",
    category: "Full Stack Development",
    description: "Build a strong Java foundation and progress into modern application development, backend services and AI-assisted workflows.",
    topics: ["Core Java, OOP and collections", "Functional programming and Java 8+", "JDBC, persistence and backend development", "Web application fundamentals and real-world projects"],
    projects: ["Flight-booking API", "E-commerce application", "Secure banking portal"],
    href: "https://kodingtree.com/java-full-stack-development-with-gen-ai/",
    icon: Code2,
    featured: true,
  },
  {
    title: "Python Full Stack Development with Gen AI",
    category: "Full Stack Development",
    description: "Learn Python from programming fundamentals through object-oriented design, data handling, concurrency and application development.",
    topics: ["Python syntax, data types and control flow", "Collections, functions and modules", "OOP, exceptions and file handling", "Decorators, iterators, generators and threading"],
    projects: ["Build practical Python applications", "Work with JSON and data files", "Create a job-ready project portfolio"],
    href: "https://kodingtree.com/python/",
    icon: Braces,
  },
  {
    title: "Manual Testing with AI",
    category: "Software Testing",
    description: "Learn how to analyse requirements, design test cases, validate applications and work through a professional software testing lifecycle.",
    topics: ["SDLC, STLC and software testing fundamentals", "White-box, black-box and functional testing", "Integration, system, regression and non-functional testing", "Test design, defect tracking, Agile and Jira"],
    projects: ["Flight-booking API", "E-commerce platform", "Smart banking and hospital management systems"],
    href: "https://kodingtree.com/manual-testing-with-ai/",
    icon: Bug,
  },
  {
    title: "Selenium Automation Testing",
    category: "Test Automation",
    description: "Progress from Java programming fundamentals to browser automation, reusable test frameworks and continuous integration.",
    topics: ["Java fundamentals and object-oriented programming", "Selenium WebDriver, locators and waits", "Browser interactions, windows, frames and screenshots", "TestNG, Page Object Model, Maven, Git and Jenkins"],
    projects: ["Build reusable automation frameworks", "Create data-driven test suites", "Run and report automated browser tests"],
    href: "https://kodingtree.com/selenium-automation-testing/",
    icon: ShieldCheck,
  },
  {
    title: "Playwright with AI",
    category: "Modern Test Automation",
    description: "Get started with Microsoft's Playwright and learn modern asynchronous browser testing across major browser engines.",
    topics: ["Playwright setup with Node.js and JavaScript", "Async/await, tests and built-in fixtures", "Chromium, Firefox and WebKit browser coverage", "VS Code workflow and test execution"],
    projects: ["Create browser automation tests", "Validate cross-browser user journeys", "Build maintainable end-to-end test suites"],
    href: "https://kodingtree.com/playwright-with-ai/",
    icon: Bot,
    featured: true,
  },
  {
    title: "Advanced Selenium, Rest Assured & DevOps Tools",
    category: "Advanced QA Engineering",
    description: "Extend automation skills into advanced framework design, API testing, reporting and CI/CD workflows.",
    topics: ["Advanced TestNG, listeners and data providers", "Design patterns and advanced Page Object Model", "REST API testing with Postman and Rest Assured", "Maven, Git, Jenkins, reporting and Selenium Grid"],
    projects: ["Point-of-sale automation project", "End-to-end API automation framework", "CI/CD-enabled test execution"],
    href: "https://kodingtree.com/advanced-selenium-rest-assured-with-devops-tools/",
    icon: Network,
    featured: true,
  },
]

const benefits = [
  ["Project-based learning", "The reference site describes hands-on projects as a core part of its programs."],
  ["Experienced trainers", "Koding Tree advertises trainers with industry experience."],
  ["Career preparation", "Resume guidance, mock interviews and job-referral support are highlighted."],
  ["Small-batch approach", "The site describes personalised learning and smaller batches."],
]

const faqs = [
  ["Who can join these programs?", "The programs are presented for students, graduates, job seekers, working professionals and people moving into IT. Check the individual syllabus to choose a suitable starting point."],
  ["Are the courses suitable for beginners?", "The site describes beginner-friendly pathways that start with fundamentals and build toward practical skills."],
  ["Is practical training included?", "The program pages highlight hands-on exercises and real-world project work. The exact project plan can vary by course."],
  ["Is placement support available?", "Koding Tree advertises placement assistance, including resume preparation, mock interviews and job referrals. Placement is support, not a job guarantee."],
  ["How do I enrol?", "Open a program's official details page or contact Koding Tree to confirm the current batch, duration, fees and enrolment process."],
]

function KodingTreePrograms() {
  const [expanded, setExpanded] = useState({})
  const [faqOpen, setFaqOpen] = useState(0)

  return (
    <section className="relative overflow-hidden border-y border-emerald-200/70 bg-gradient-to-b from-emerald-50/80 via-white to-white py-16 text-slate-900 dark:border-emerald-900/50 dark:from-emerald-950/30 dark:via-slate-950 dark:to-slate-950 dark:text-slate-100 sm:py-20">
      <div className="pointer-events-none absolute -left-32 top-20 h-72 w-72 rounded-full bg-emerald-300/20 blur-3xl" />
      <div className="pointer-events-none absolute -right-32 bottom-20 h-72 w-72 rounded-full bg-lime-300/20 blur-3xl" />
      <div className="relative mx-auto max-w-[1280px] px-5 sm:px-8">
        <div className="mx-auto max-w-3xl text-center">
          <span className="inline-flex items-center gap-2 rounded-full border border-emerald-200 bg-emerald-100/80 px-4 py-2 text-xs font-extrabold tracking-[.16em] text-emerald-800 dark:border-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300"><Sparkles size={14} /> KODING TREE PROFESSIONAL PROGRAMS</span>
          <h2 className="mt-5 text-3xl font-black tracking-tight sm:text-4xl lg:text-5xl">Learn skills that move your <span className="text-emerald-600 dark:text-emerald-400">career forward.</span></h2>
          <p className="mx-auto mt-4 max-w-2xl text-sm leading-7 text-slate-600 dark:text-slate-300 sm:text-base">Explore the six training programs featured by Koding Tree. Each program includes a practical learning path, curriculum highlights and a link to its official course information.</p>
        </div>

        <div className="mt-10 grid gap-5 md:grid-cols-2 xl:grid-cols-3">
          {programs.map((program, index) => {
            const Icon = program.icon
            const isOpen = Boolean(expanded[index])
            return (
              <article key={program.title} className="group flex min-w-0 flex-col rounded-3xl border border-emerald-100 bg-white/90 p-5 shadow-[0_12px_40px_-28px_rgba(5,150,105,.45)] transition duration-300 hover:-translate-y-1 hover:border-emerald-300 hover:shadow-[0_22px_50px_-28px_rgba(5,150,105,.5)] dark:border-emerald-900/70 dark:bg-slate-900/80 dark:hover:border-emerald-700 sm:p-6">
                <div className="flex items-start justify-between gap-3">
                  <span className="grid h-12 w-12 shrink-0 place-items-center rounded-2xl bg-emerald-100 text-emerald-700 transition group-hover:scale-105 group-hover:bg-emerald-600 group-hover:text-white dark:bg-emerald-900/60 dark:text-emerald-300"><Icon size={23} /></span>
                  {program.featured && <span className="rounded-full bg-lime-100 px-3 py-1 text-[11px] font-extrabold uppercase tracking-wide text-lime-800 dark:bg-lime-900/40 dark:text-lime-300">Featured</span>}
                </div>
                <p className="mt-5 text-xs font-extrabold uppercase tracking-[.14em] text-emerald-700 dark:text-emerald-400">{program.category}</p>
                <h3 className="mt-2 text-xl font-black leading-snug">{program.title}</h3>
                <p className="mt-3 min-h-[5rem] text-sm leading-6 text-slate-600 dark:text-slate-300">{program.description}</p>
                <div className="mt-5 flex flex-wrap gap-2">
                  <span className="rounded-full bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300">Hands-on curriculum</span>
                  <span className="rounded-full bg-slate-100 px-3 py-1.5 text-xs font-semibold text-slate-700 dark:bg-slate-800 dark:text-slate-300">Career focused</span>
                </div>
                <button type="button" aria-expanded={isOpen} onClick={() => setExpanded((current) => ({ ...current, [index]: !current[index] }))} className="mt-6 flex w-full items-center justify-between border-t border-emerald-100 pt-4 text-left text-sm font-bold text-emerald-700 transition hover:text-emerald-900 dark:border-emerald-900 dark:text-emerald-400 dark:hover:text-emerald-300">
                  <span>{isOpen ? "Hide curriculum highlights" : "Explore curriculum"}</span><ChevronDown size={17} className={isOpen ? "rotate-180 transition-transform" : "transition-transform"} />
                </button>
                {isOpen && <div className="mt-3 space-y-4 rounded-2xl bg-emerald-50/80 p-4 dark:bg-emerald-950/40">
                  <div><h4 className="text-xs font-extrabold uppercase tracking-wider text-emerald-800 dark:text-emerald-300">Topics covered</h4><ul className="mt-2 space-y-2">{program.topics.map((topic) => <li key={topic} className="flex gap-2 text-sm leading-5 text-slate-700 dark:text-slate-200"><CheckCircle2 size={15} className="mt-0.5 shrink-0 text-emerald-600 dark:text-emerald-400" />{topic}</li>)}</ul></div>
                  <div><h4 className="text-xs font-extrabold uppercase tracking-wider text-emerald-800 dark:text-emerald-300">Project focus</h4><ul className="mt-2 space-y-1.5">{program.projects.map((project) => <li key={project} className="text-sm text-slate-700 dark:text-slate-200">• {project}</li>)}</ul></div>
                </div>}
                <a href={program.href} target="_blank" rel="noopener noreferrer" className="mt-auto inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-600 px-4 py-3 mt-5 text-sm font-extrabold text-white shadow-sm transition hover:-translate-y-0.5 hover:bg-emerald-700 focus:outline-none focus:ring-2 focus:ring-emerald-500 focus:ring-offset-2 dark:focus:ring-offset-slate-900">Official course details <ArrowUpRight size={16} /></a>
              </article>
            )
          })}
        </div>

        <div className="mt-12 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {benefits.map(([title, description]) => <div key={title} className="rounded-2xl border border-emerald-100 bg-white/80 p-5 dark:border-emerald-900/60 dark:bg-slate-900/70"><span className="grid h-9 w-9 place-items-center rounded-xl bg-emerald-100 text-emerald-700 dark:bg-emerald-900/60 dark:text-emerald-300"><CheckCircle2 size={18} /></span><h3 className="mt-3 font-extrabold">{title}</h3><p className="mt-1 text-sm leading-6 text-slate-600 dark:text-slate-300">{description}</p></div>)}
        </div>

        <div className="mt-14 grid gap-8 lg:grid-cols-[.75fr_1.25fr]">
          <div><p className="text-xs font-extrabold tracking-[.16em] text-emerald-700 dark:text-emerald-400">NEED A HAND?</p><h2 className="mt-3 text-3xl font-black">Frequently asked questions</h2><p className="mt-3 text-sm leading-6 text-slate-600 dark:text-slate-300">A quick guide to choosing a program and getting started. Confirm current fees, schedules and availability with the institute.</p><a href="https://kodingtree.com/home-copy/" target="_blank" rel="noopener noreferrer" className="mt-5 inline-flex items-center gap-2 font-bold text-emerald-700 hover:text-emerald-900 dark:text-emerald-400">Visit Koding Tree <ArrowUpRight size={16} /></a></div>
          <div className="space-y-3">{faqs.map(([question, answer], index) => <div key={question} className="overflow-hidden rounded-2xl border border-emerald-100 bg-white/85 dark:border-emerald-900/60 dark:bg-slate-900/75"><button type="button" aria-expanded={faqOpen === index} onClick={() => setFaqOpen(faqOpen === index ? -1 : index)} className="flex w-full items-center justify-between gap-4 px-5 py-4 text-left font-bold"><span>{question}</span><ChevronDown size={18} className={faqOpen === index ? "rotate-180 text-emerald-600 transition-transform" : "text-emerald-600 transition-transform"} /></button>{faqOpen === index && <p className="px-5 pb-5 text-sm leading-6 text-slate-600 dark:text-slate-300">{answer}</p>}</div>)}</div>
        </div>
        <p className="mt-10 text-center text-xs leading-5 text-slate-500 dark:text-slate-400">Program information summarised from Koding Tree's publicly available website. Course schedules, fees, syllabus and placement support may change; please confirm directly with Koding Tree.</p>
      </div>
    </section>
  )
}

export default KodingTreePrograms
