import { useState, useRef, useEffect } from "react"
import { Link, useLocation, useNavigate } from "react-router-dom"
import { useAuth } from "../../context/AuthContext"
import { useTheme } from "../../context/ThemeContext"
import {
  Award,
  BarChart3,
  Bell,
  BookOpen,
  ChevronDown,
  ChevronUp,
  Code2,
  House,
  Map,
  Menu,
  Mic2,
  Moon,
  Route,
  Search,
  Sun,
  Terminal,
  Trophy,
  X,
} from "lucide-react"

const PRIMARY_LINKS = [
  { label: "Home", to: "/", icon: House },
  { label: "Courses", to: "/courses", icon: BookOpen },
  { label: "Practice", to: "/problems", icon: Code2 },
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
    `px-3 py-2.5 rounded-xl flex items-center gap-2.5 ${
      isActive(to)
        ? "bg-violet-500/10 text-violet-400 font-bold"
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
        className="cv-profile-trigger flex items-center gap-2 px-2.5 py-1.5 rounded-full border border-[var(--cv-border)] bg-[var(--cv-surface)] hover:border-violet-400/50 transition"
      >
        <span className="w-8 h-8 rounded-full grid place-items-center bg-gradient-to-br from-violet-600 to-cyan-400 text-white font-medium">
          {user.username?.slice(0, 1)?.toUpperCase() || "S"}
        </span>
        <span className="max-w-20 truncate font-medium">{user.username}</span>
        <ChevronDown size={14} strokeWidth={2} aria-hidden="true" />
      </button>

      {menuOpen && (
        <div className="cv-user-menu absolute right-0 mt-2 w-52 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-2 shadow-2xl z-50" role="menu">
          {[
            [user.role === "TRAINER" ? "/trainer/dashboard" : "/dashboard", "Dashboard"],
            ["/profile", "Profile"],
            ["/my-submissions", "My Submissions"],
            ["/notifications", "Notifications"],
            ["/workspace/select", "Workspaces"],
            ["/analytics", "Developer Analytics"],
            ["/settings", "Settings"],
          ].map(([to, label]) => (
            <Link key={to} to={to} role="menuitem" className="block px-3 py-2 rounded-xl hover:bg-[var(--cv-surface-2)]" onClick={() => setMenuOpen(false)}>
              {label}
            </Link>
          ))}
          <button onClick={handleLogout} role="menuitem" className="w-full text-left px-3 py-2 rounded-xl text-red-500 hover:bg-red-500/10">
            Logout
          </button>
        </div>
      )}
    </div>
  ) : (
    <>
      <Link to="/login" className="cv-secondary-btn !px-4 !py-2 !rounded-full">Login</Link>
      <Link to="/register" className="cv-primary-btn !px-5 !py-2 !rounded-full">Sign Up</Link>
    </>
  )

  return (
    <nav className="cv-nav-premium cv-navbar sticky top-0 z-50 border-b">
      <div className="max-w-[1600px] mx-auto h-[68px] px-3 sm:px-5 flex items-center cv-navbar-row">
        <Link to="/" className="shrink-0 flex items-center" aria-label="SRH CodeVerse home">
          <img
            src="/srh-codeverse-logo.png"
            alt="SRH CodeVerse"
            className="w-10 h-10 object-contain shrink-0 rounded-xl border border-violet-400/30 bg-slate-950/80 p-1 shadow-md shadow-violet-500/10 ring-1 ring-white/5 transition-all duration-300 hover:border-cyan-400/60"
          />
        </Link>

        {/* Desktop: compact links + inline expansion */}
        <div className="hidden lg:flex items-center flex-1 min-w-0 cv-nav-primary">
          {PRIMARY_LINKS.map(({ label, to }) => (
            <Link key={to} to={to} className={navLinkClass(to)}>{label}</Link>
          ))}

          <div className="cv-nav-more-wrap" ref={moreRef}>
            <button
              type="button"
              className={`cv-nav-more-trigger ${moreActive ? "active" : ""}`}
              aria-haspopup="true"
              aria-expanded={moreOpen}
              aria-controls="cv-nav-inline-links"
              onClick={() => setMoreOpen((value) => !value)}
            >
              {moreOpen ? "Less" : "More"}
              {moreOpen ? (
                <ChevronUp size={14} strokeWidth={2} aria-hidden="true" />
              ) : (
                <ChevronDown size={14} strokeWidth={2} aria-hidden="true" />
              )}
            </button>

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
          <div className="hidden lg:block">{profileMenu}</div>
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
        <div className="grid sm:grid-cols-2 gap-1">
          {PRIMARY_LINKS.map(({ label, to, icon: Icon }) => (
            <Link key={to} to={to} className={mobileLinkClass(to)} tabIndex={mobileNavOpen ? 0 : -1}>
              <Icon size={16} strokeWidth={1.9} aria-hidden="true" /> {label}
            </Link>
          ))}
        </div>

        <p className="cv-mobile-nav-heading">More</p>
        <div className="grid sm:grid-cols-2 gap-1">
          {MORE_LINKS.map(({ label, to, icon: Icon }) => (
            <Link key={to} to={to} className={mobileLinkClass(to)} tabIndex={mobileNavOpen ? 0 : -1}>
              <Icon size={16} strokeWidth={1.9} aria-hidden="true" /> {label}
            </Link>
          ))}
        </div>

        <div className="mt-3 pt-3 border-t border-[var(--cv-border)] grid sm:grid-cols-2 gap-1">
          {user && (
            <>
              <Link to="/my-submissions" className={mobileLinkClass("/my-submissions")} tabIndex={mobileNavOpen ? 0 : -1}>My Submissions</Link>
              <Link to="/notifications" className={mobileLinkClass("/notifications")} tabIndex={mobileNavOpen ? 0 : -1}>Notifications</Link>
              <Link to="/workspace/select" className={mobileLinkClass("/workspace/select")} tabIndex={mobileNavOpen ? 0 : -1}>Workspaces</Link>
            </>
          )}
        </div>

        <div className="mt-3 pt-3 border-t border-[var(--cv-border)] flex gap-2">
          {user ? (
            <>
              <Link to={user.role === "TRAINER" ? "/trainer/dashboard" : "/dashboard"} className="cv-secondary-btn flex-1 !py-2" tabIndex={mobileNavOpen ? 0 : -1}>
                Dashboard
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
