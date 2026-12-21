import { useState, useRef, useEffect } from "react"
import { Link, useLocation, useNavigate } from "react-router-dom"
import { useAuth } from "../../context/AuthContext"
import { useTheme } from "../../context/ThemeContext"
import { prefetchRoute } from "../../routes/routeLoaders"
import {
  Award,
  BarChart3,
  Bell,
  BookOpen,
  Briefcase,
  ChevronDown,
  ClipboardList,
  Code2,
  FileText,
  House,
  LogOut,
  Map,
  Menu,
  Mic2,
  Moon,
  Route,
  Search,
  Settings,
  Star,
  Sun,
  Terminal,
  Trophy,
  UserRound,
  X,
} from "lucide-react"

const PRIMARY_LINKS = [
  { label: "Home", to: "/", icon: House },
  { label: "Courses", to: "/courses", icon: BookOpen },
  { label: "Practice", to: "/problems", icon: Code2 },
  { label: "Jobs", to: "/jobs", icon: Briefcase },
  { label: "Live Arena", to: "/live-coding", icon: Terminal },
]

const MORE_LINKS = [
  { label: "Interview Arena", to: "/interview-arena", icon: Mic2 },
  { label: "Learning Path", to: "/learning-path", icon: Route },
  { label: "Analytics", to: "/analytics", icon: BarChart3 },
  { label: "Roadmap", to: "/roadmap", icon: Map },
  { label: "Certificates", to: "/certificates", icon: Award },
  { label: "Leaderboard", to: "/leaderboard", icon: Trophy },
]

const MOBILE_MORE_LINKS = [
  ...MORE_LINKS,
  { label: "My Submissions", to: "/my-submissions", icon: ClipboardList },
]

function Navbar() {
  const { user, logout } = useAuth()
  const { theme, toggleTheme } = useTheme()
  const navigate = useNavigate()
  const location = useLocation()

  const [menuOpen, setMenuOpen] = useState(false)
  const [moreOpen, setMoreOpen] = useState(false)
  const [mobileNavOpen, setMobileNavOpen] = useState(false)
  const [query, setQuery] = useState("")

  const menuRef = useRef(null)
  const moreRef = useRef(null)
  const moreButtonRef = useRef(null)
  const wasMoreOpen = useRef(false)

  useEffect(() => {
    const close = (event) => {
      if (menuRef.current && !menuRef.current.contains(event.target)) setMenuOpen(false)
      if (moreRef.current && !moreRef.current.contains(event.target)) setMoreOpen(false)
    }
    const onKeyDown = (event) => {
      if (event.key === "Escape") {
        setMenuOpen(false)
        setMoreOpen(false)
        setMobileNavOpen(false)
      }
    }
    document.addEventListener("mousedown", close)
    document.addEventListener("keydown", onKeyDown)
    return () => {
      document.removeEventListener("mousedown", close)
      document.removeEventListener("keydown", onKeyDown)
    }
  }, [])

  useEffect(() => {
    setMobileNavOpen(false)
    setMoreOpen(false)
  }, [location.pathname])

  useEffect(() => {
    if (moreOpen) {
      document.getElementById("cv-nav-inline-links")?.querySelector("a")?.focus()
    } else if (wasMoreOpen.current) {
      moreButtonRef.current?.focus()
    }
    wasMoreOpen.current = moreOpen
  }, [moreOpen])

  // Prevent the page behind the drawer from scrolling while it is open.
  useEffect(() => {
    if (!mobileNavOpen) return undefined
    const previous = document.body.style.overflow
    document.body.style.overflow = "hidden"
    return () => { document.body.style.overflow = previous }
  }, [mobileNavOpen])

  const handleLogout = () => {
    logout()
    setMenuOpen(false)
    setMobileNavOpen(false)
    navigate("/login")
  }

  const isActive = (path) =>
    location.pathname === path ||
    (path !== "/" && location.pathname.startsWith(path))

  const moreActive = MORE_LINKS.some(({ to }) => isActive(to))

  const navLinkClass = (to, extra = "") =>
    `cv-nav-link font-medium ${extra} ${isActive(to) ? "active" : ""}`

  const mobileLinkClass = (to) =>
    `cv-mobile-nav-link px-3 rounded-xl flex items-center gap-2.5 ${
      isActive(to)
        ? "bg-emerald-500/10 text-emerald-700 dark:text-emerald-400 font-bold"
        : "text-[var(--cv-muted)] hover:bg-[var(--cv-surface-2)]"
    }`

  const searchField = (mobile = false) => (
    <div className={`cv-nav-search${mobile ? " cv-nav-search--mobile mb-3" : ""}`}>
      <span className="cv-nav-search-icon">
        <Search size={16} strokeWidth={2} aria-hidden="true" />
      </span>
      <input
        aria-label="Search courses, problems, skills"
        value={query}
        onChange={(event) => setQuery(event.target.value)}
        onKeyDown={(event) => {
          if (event.key === "Enter") {
            navigate(`/problems?search=${encodeURIComponent(query)}`)
            if (mobile) setMobileNavOpen(false)
          }
        }}
        placeholder="Search courses, problems, skills..."
        className="cv-input cv-nav-search-input"
      />
    </div>
  )

  const themeButton = () => (
    <button
      className="cv-icon-btn"
      onClick={toggleTheme}
      title="Toggle theme"
      aria-label={`Switch to ${theme === "dark" ? "light" : "dark"} theme`}
    >
      {theme === "dark" ? (
        <Sun size={18} strokeWidth={2} aria-hidden="true" />
      ) : (
        <Moon size={18} strokeWidth={2} aria-hidden="true" />
      )}
    </button>
  )

  const notificationButton = () => (
    <Link to="/notifications" className="cv-icon-btn" title="Notifications" aria-label="Notifications">
      <Bell size={18} strokeWidth={2} aria-hidden="true" />
    </Link>
  )

  const profileMenu = user ? (
    <div className="relative" ref={menuRef}>
      <button
        onClick={() => setMenuOpen((value) => !value)}
        aria-haspopup="menu"
        aria-expanded={menuOpen}
        className="cv-profile-trigger flex items-center gap-2 rounded-full border border-[var(--cv-border)] bg-[var(--cv-surface)] transition"
      >
        <span className="cv-profile-avatar shrink-0 rounded-full grid place-items-center bg-gradient-to-br from-green-700 to-lime-500 text-white font-bold leading-none" aria-hidden="true">
          {user.username?.slice(0, 1)?.toUpperCase() || "S"}
        </span>
        <span className="cv-profile-name">{user.username}</span>
        <ChevronDown size={14} strokeWidth={2} aria-hidden="true" />
      </button>

      {menuOpen && (
        <div className="cv-user-menu absolute right-0 mt-2 w-56 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-1.5 shadow-2xl z-50" role="menu">
          {[
            [
              ["SUPER_ADMIN", "ADMIN", "ORG_ADMIN"].includes(user.role)
                ? "/admin/dashboard"
                : user.role === "TRAINER"
                ? "/trainer/dashboard"
                : "/dashboard",
              ["SUPER_ADMIN", "ADMIN", "ORG_ADMIN"].includes(user.role)
                ? "Admin Console"
                : user.role === "TRAINER"
                ? "Trainer Studio"
                : "Dashboard",
              House,
            ],
            ...(user.role === "STUDENT" ? [
              ["/dashboard/career", "Career Dashboard", Briefcase],
              ["/saved-jobs", "Saved Jobs", Star],
              ["/my-resumes", "My Resumes", FileText],
              ["/career-profile", "Career Profile", UserRound],
            ] : []),
            ...(["SUPER_ADMIN", "ADMIN", "ORG_ADMIN"].includes(user.role)
              ? [
                  ["/trainer/dashboard", "Trainer Studio", BookOpen],
                  ["/admin/jobs", "Manage Jobs", Briefcase],
                ]
              : []),
            ["/profile", "Profile", UserRound],
            ["/my-submissions", "My Submissions", ClipboardList],
            ["/notifications", "Notifications", Bell],
            ["/analytics", "Developer Analytics", BarChart3],
            ["/settings", "Settings", Settings],
          ].map(([to, label, Icon]) => (
            <Link key={to} to={to} role="menuitem" className="cv-user-menu-item" onClick={() => setMenuOpen(false)}>
              <Icon size={15} strokeWidth={1.9} aria-hidden="true" />
              <span>{label}</span>
            </Link>
          ))}
          <button onClick={handleLogout} role="menuitem" className="cv-user-menu-item cv-user-menu-logout">
            <LogOut size={15} strokeWidth={1.9} aria-hidden="true" />
            <span>Logout</span>
          </button>
        </div>
      )}
    </div>
  ) : (
    <>
      <Link to="/login" className="cv-nav-auth-btn cv-secondary-btn">Login</Link>
      <Link to="/register" className="cv-nav-auth-btn cv-primary-btn">Sign Up</Link>
    </>
  )

  return (
    <nav className="cv-nav-premium cv-navbar sticky top-0 z-50 border-b">
      <div className="max-w-[1600px] mx-auto h-[68px] px-3 sm:px-5 flex items-center cv-navbar-row">
        <Link to="/" className="shrink-0 flex items-center" aria-label="Koding Tree home" onClick={() => setMoreOpen(false)}>
          <img
            src={theme === "dark" ? "/koding-tree-logo-dark.png" : "/koding-tree-logo.webp"}
            alt="Koding Tree"
            width={theme === "dark" ? 395 : 420}
            height={theme === "dark" ? 91 : 145}
            decoding="async"
            className={`cv-navbar-logo shrink-0 object-contain ${theme === "dark" ? "kt-theme-dark-only" : "kt-theme-light-only"}`}
          />
        </Link>

        {/* Desktop: compact links + inline expansion */}
        <div
          className="hidden lg:flex items-center flex-1 min-w-0 cv-nav-primary"
          aria-expanded={moreOpen}
          aria-controls="cv-nav-inline-links"
          onClick={(event) => {
            if (moreOpen && !event.target.closest(".cv-nav-inline-link")) setMoreOpen(false)
          }}
        >
          {PRIMARY_LINKS.map(({ label, to }) => (
            <Link
              key={to}
              to={to}
              className={navLinkClass(to)}
              onMouseEnter={() => prefetchRoute(to)}
              onFocus={() => prefetchRoute(to)}
            >
              {label}
            </Link>
          ))}

          <div className="cv-nav-more-wrap" ref={moreRef}>
            {!moreOpen && (
              <button
                ref={moreButtonRef}
                type="button"
                className={`cv-nav-more-trigger ${moreActive ? "active" : ""}`}
                aria-haspopup="true"
                aria-expanded="false"
                aria-controls="cv-nav-inline-links"
                onClick={() => setMoreOpen(true)}
              >
                More
                <ChevronDown size={14} strokeWidth={2} aria-hidden="true" className="transition-transform" />
              </button>
            )}

            <div
              id="cv-nav-inline-links"
              className={`cv-nav-inline-links${moreOpen ? " is-open" : ""}`}
            >
              {MORE_LINKS.map(({ label, to }) => (
                <Link
                  key={to}
                  to={to}
                  className={navLinkClass(to, "cv-nav-inline-link")}
                  tabIndex={moreOpen ? 0 : -1}
                  onMouseEnter={() => prefetchRoute(to)}
                  onFocus={() => prefetchRoute(to)}
                  onClick={() => setMoreOpen(false)}
                >
                  {label}
                </Link>
              ))}
            </div>
          </div>
        </div>

        <div className="flex items-center cv-navbar-actions">
          {searchField()}
          {themeButton()}
          {notificationButton()}
          <div className="hidden lg:flex items-center gap-2.5">{profileMenu}</div>
          <button
            type="button"
            className="cv-icon-btn cv-mobile-menu-trigger"
            onClick={() => setMobileNavOpen((value) => !value)}
            aria-label={mobileNavOpen ? "Close menu" : "Open menu"}
            aria-expanded={mobileNavOpen}
            aria-controls="cv-mobile-nav"
          >
            {mobileNavOpen ? <X size={20} strokeWidth={2} aria-hidden="true" /> : <Menu size={20} strokeWidth={2} aria-hidden="true" />}
          </button>
        </div>
      </div>

      <div
        id="cv-mobile-nav"
        className={`cv-mobile-nav lg:hidden${mobileNavOpen ? " is-open" : ""}`}
        aria-hidden={!mobileNavOpen}
      >
        {searchField(true)}

        <p className="cv-mobile-nav-heading">Explore</p>
        <div className="grid gap-1">
          {PRIMARY_LINKS.map(({ label, to, icon: Icon }) => (
            <Link key={to} to={to} className={mobileLinkClass(to)} tabIndex={mobileNavOpen ? 0 : -1}>
              <Icon size={16} strokeWidth={1.9} aria-hidden="true" /> {label}
            </Link>
          ))}
        </div>

        <p className="cv-mobile-nav-heading">More</p>
        <div className="grid gap-1">
          {MOBILE_MORE_LINKS.map(({ label, to, icon: Icon }) => (
            <Link key={to} to={to} className={mobileLinkClass(to)} tabIndex={mobileNavOpen ? 0 : -1}>
              <Icon size={16} strokeWidth={1.9} aria-hidden="true" /> {label}
            </Link>
          ))}
        </div>

        <div className="cv-mobile-nav-actions mt-3 pt-3 border-t border-[var(--cv-border)] flex gap-2">
          {user ? (
            <>
              <Link
                to={
                  ["SUPER_ADMIN", "ADMIN", "ORG_ADMIN"].includes(user.role)
                    ? "/admin/dashboard"
                    : user.role === "TRAINER"
                    ? "/trainer/dashboard"
                    : "/dashboard"
                }
                className="cv-secondary-btn flex-1 !py-2"
                tabIndex={mobileNavOpen ? 0 : -1}
              >
                {["SUPER_ADMIN", "ADMIN", "ORG_ADMIN"].includes(user.role)
                  ? "Admin Console"
                  : user.role === "TRAINER"
                  ? "Trainer Studio"
                  : "Dashboard"}
              </Link>
              <button onClick={handleLogout} className="cv-secondary-btn !text-red-500 !py-2" tabIndex={mobileNavOpen ? 0 : -1}>Logout</button>
            </>
          ) : (
            <>
              <Link to="/login" className="cv-secondary-btn flex-1 !py-2" tabIndex={mobileNavOpen ? 0 : -1}>Login</Link>
              <Link to="/register" className="cv-primary-btn flex-1 !py-2" tabIndex={mobileNavOpen ? 0 : -1}>Sign Up</Link>
            </>
          )}
        </div>
      </div>
    </nav>
  )
}

export default Navbar
