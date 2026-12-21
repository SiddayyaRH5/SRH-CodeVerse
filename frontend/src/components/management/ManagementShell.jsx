import { useState } from "react"
import { NavLink, Link } from "react-router-dom"
import { Menu, X, ArrowLeft } from "lucide-react"
import { adminNavSections } from "./adminNav"
import { trainerNavSections } from "./trainerNav"

export default function ManagementShell({
  mode = "admin",
  title,
  subtitle,
  actions = null,
  children,
}) {
  const [drawerOpen, setDrawerOpen] = useState(false)
  const sections = mode === "admin" ? adminNavSections : trainerNavSections
  const label = mode === "admin" ? "Admin Console" : "Trainer Studio"
  const homeTo = mode === "admin" ? "/admin/dashboard" : "/trainer/dashboard"

  const renderNav = (onSelect) => (
    <nav className="flex flex-col gap-5" aria-label={`${label} navigation`}>
      {sections.map((section) => (
        <div key={section.heading}>
          <p className="px-3 mb-1.5 text-[11px] font-semibold uppercase tracking-wider text-[var(--cv-muted)]">
            {section.heading}
          </p>
          <ul className="flex flex-col gap-0.5">
            {section.items.map((item) => (
              <li key={item.to}>
                <NavLink
                  to={item.to}
                  end={item.to === "/admin/dashboard" || item.to === "/trainer/dashboard" || item.to === "/admin/jobs" || item.to === "/trainer/courses"}
                  onClick={onSelect}
                  className={({ isActive }) =>
                    `block rounded-xl px-3 py-2 text-sm font-medium transition-colors ${
                      isActive
                        ? "bg-emerald-600 text-white shadow-sm"
                        : "text-[var(--cv-text)] hover:bg-emerald-500/10 hover:text-emerald-700 dark:hover:text-emerald-300"
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </div>
      ))}
      <div className="pt-3 border-t border-[var(--cv-border)] flex flex-col gap-1">
        {mode === "admin" ? (
          <Link
            to="/trainer/dashboard"
            onClick={onSelect}
            className="px-3 py-2 text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline"
          >
            Switch to Trainer Studio
          </Link>
        ) : (
          <Link
            to="/courses"
            onClick={onSelect}
            className="flex items-center gap-1.5 px-3 py-2 text-xs font-medium text-[var(--cv-muted)] hover:text-[var(--cv-text)]"
          >
            <ArrowLeft className="w-3.5 h-3.5" /> Student Courses
          </Link>
        )}
      </div>
    </nav>
  )

  return (
    <div className="min-h-[calc(100vh-80px)] bg-[var(--cv-surface-2)]">
      <div className="mx-auto max-w-[1440px] px-4 sm:px-6 py-5 flex gap-6">
        {/* Desktop Sidebar */}
        <aside className="hidden lg:block w-60 shrink-0">
          <div className="sticky top-20 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4">
            <Link to={homeTo} className="block px-3 pb-3 mb-3 border-b border-[var(--cv-border)]">
              <p className="text-[11px] font-semibold uppercase tracking-wider text-emerald-600 dark:text-emerald-400">
                KodingTree
              </p>
              <p className="text-base font-bold text-[var(--cv-text)]">{label}</p>
            </Link>
            {renderNav(undefined)}
          </div>
        </aside>

        {/* Mobile Drawer Overlay */}
        {drawerOpen && (
          <div className="fixed inset-0 z-50 lg:hidden flex">
            <div
              className="fixed inset-0 bg-black/50"
              onClick={() => setDrawerOpen(false)}
              aria-hidden="true"
            />
            <div className="relative z-10 w-72 max-w-[85vw] bg-[var(--cv-surface)] border-r border-[var(--cv-border)] p-4 overflow-y-auto">
              <div className="flex items-center justify-between px-2 pb-3 mb-3 border-b border-[var(--cv-border)]">
                <div>
                  <p className="text-[11px] font-semibold uppercase tracking-wider text-emerald-600 dark:text-emerald-400">
                    KodingTree
                  </p>
                  <p className="text-base font-bold text-[var(--cv-text)]">{label}</p>
                </div>
                <button
                  type="button"
                  onClick={() => setDrawerOpen(false)}
                  className="p-2 rounded-lg text-[var(--cv-text)] hover:bg-[var(--cv-surface-2)]"
                  aria-label="Close navigation menu"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
              {renderNav(() => setDrawerOpen(false))}
            </div>
          </div>
        )}

        {/* Main Content */}
        <main className="flex-1 min-w-0">
          <div className="mb-5 flex flex-wrap items-start justify-between gap-3">
            <div className="flex items-start gap-3 min-w-0">
              <button
                type="button"
                onClick={() => setDrawerOpen(true)}
                className="lg:hidden mt-0.5 p-2 rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] text-[var(--cv-text)]"
                aria-label="Open navigation menu"
              >
                <Menu className="w-5 h-5" />
              </button>
              <div className="min-w-0">
                <h1 className="text-xl sm:text-2xl font-bold text-[var(--cv-text)] tracking-tight">
                  {title}
                </h1>
                {subtitle && (
                  <p className="text-sm text-[var(--cv-muted)] mt-0.5">{subtitle}</p>
                )}
              </div>
            </div>
            {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
          </div>
          {children}
        </main>
      </div>
    </div>
  )
}
