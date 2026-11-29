import { useState, useRef, useEffect } from "react"
import { Link, useLocation, useNavigate } from "react-router-dom"
import { useAuth } from "../../context/AuthContext"
import { useTheme } from "../../context/ThemeContext"
import {
  Award,
  BarChart3,
  Bell,
  ChevronDown,
  Code2,
  House,
  Map,
  Menu,
  Mic2,
  Moon,
  Route,
  Search,
  Sun,
  Trophy,
  X,
} from "lucide-react"

const PRIMARY_LINKS = [
  { label: "Home", to: "/", icon: House },
  { label: "Courses", to: "/courses", icon: BookIcon },
  { label: "Practice", to: "/problems", icon: Code2 },
  { label: "Live Arena", to: "/live-coding", icon: TerminalIcon },
]

const MORE_LINKS = [
  { label: "Interview Arena", to: "/interview-arena", icon: Mic2 },
  { label: "Learning Path", to: "/learning-path", icon: Route },
  { label: "Analytics", to: "/analytics", icon: BarChart3 },
  { label: "Roadmap", to: "/roadmap", icon: Map },
  { label: "Certificates", to: "/certificates", icon: Award },
  { label: "Leaderboard", to: "/leaderboard", icon: Trophy },
]

function BookIcon(props) {
  return <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" {...props}><path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v16H6.5A2.5 2.5 0 0 0 4 21.5z" /><path d="M4 5.5v16" /></svg>
}

function TerminalIcon(props) {
  return <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" {...props}><rect x="3" y="4" width="18" height="16" rx="2" /><path d="m7 9 3 3-3 3M13 15h4" /></svg>
}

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
      if (event.key === "Escape") { setMenuOpen(false); setMoreOpen(false) }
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
    navigate("/login")
  }

  const isActive = (path) =>
    location.pathname === path ||
    (path !== "/" && location.pathname.startsWith(path))

  const moreActive = MORE_LINKS.some(({ to }) => isActive(to))
  const allLinks = [...PRIMARY_LINKS, ...MORE_LINKS]

  const navLinkClass = (to) =>
    `cv-nav-link text-sm whitespace-nowrap shrink-0 ${isActive(to) ? "active" : ""}`

  const mobileLinkClass = (to) =>
    `px-3 py-2.5 rounded-xl text-sm flex items-center gap-2.5 ${
      isActive(to)
        ? "bg-violet-500/10 text-violet-400 font-bold"
        : "text-[var(--cv-muted)] hover:bg-[var(--cv-surface-2)]"
    }`

  const searchField = (mobile = false) => (
    <div className={`cv-nav-search${mobile ? " cv-nav-search--mobile mb-3" : " hidden xl:flex"}`}>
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

  const themeButton = (title) => (
    <button
      className="cv-icon-btn"
      onClick={toggleTheme}
      title={title}
      aria-label={`Switch to ${theme === "dark" ? "light" : "dark"} theme`}
    >
      {theme === "dark" ? (
        <Sun size={18} strokeWidth={2} aria-hidden="true" />
      ) : (
        <Moon size={18} strokeWidth={2} aria-hidden="true" />
      )}
    </button>
  )

  const profileMenu = user ? (
    <div className="relative" ref={menuRef}>
      <button
        onClick={() => setMenuOpen((value) => !value)}
        aria-haspopup="menu"
        aria-expanded={menuOpen}
        className="cv-profile-trigger flex items-center gap-2 px-2.5 py-1.5 rounded-full border border-[var(--cv-border)] bg-[var(--cv-surface)] hover:border-violet-400/50 transition"
      >
        <span className="w-8 h-8 rounded-full grid place-items-center bg-gradient-to-br from-violet-600 to-cyan-400 text-white text-sm font-black">
          {user.username?.slice(0, 1)?.toUpperCase() || "S"}
        </span>
        <span className="max-w-20 truncate text-sm font-bold">{user.username}</span>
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
            <Link key={to} to={to} role="menuitem" className="block px-3 py-2 rounded-xl text-sm hover:bg-[var(--cv-surface-2)]">
              {label}
            </Link>
          ))}
          <button onClick={handleLogout} role="menuitem" className="w-full text-left px-3 py-2 rounded-xl text-sm text-red-500 hover:bg-red-500/10">
            Logout
          </button>
        </div>
      )}
    </div>
  ) : (
    <>
      <Link to="/login" className="cv-secondary-btn !px-4 !py-2.5 !rounded-full text-sm">Login</Link>
      <Link to="/register" className="cv-primary-btn !px-5 !py-2.5 !rounded-full text-sm">Sign Up</Link>
    </>
  )

  return (
    <nav className="cv-nav-premium cv-navbar sticky top-0 z-50 border-b">
      <div className="max-w-[1600px] mx-auto h-[72px] px-4 sm:px-6 flex items-center gap-2 sm:gap-3">
        <Link to="/" className="shrink-0 flex items-center gap-2.5 group" aria-label="SRH CodeVerse home">
          <img
            src="/srh-codeverse-logo.png"
            alt="SRH CodeVerse"
            className="w-11 h-11 object-contain shrink-0 rounded-xl border border-violet-400/30 bg-slate-950/80 p-1 shadow-md shadow-violet-500/10 ring-1 ring-white/5 transition-all duration-300 group-hover:border-cyan-400/60 group-hover:scale-105"
          />
        </Link>

        {/* Desktop: primary links + More dropdown */}
        <div className="hidden lg:flex items-center gap-1 ml-1 flex-1 min-w-0">
          {PRIMARY_LINKS.map(({ label, to }) => (
            <Link key={to} to={to} className={navLinkClass(to)}>{label}</Link>
          ))}

          <div className="relative" ref={moreRef}>
            <button
              type="button"
              className={`cv-nav-more-trigger text-sm ${moreActive ? "active" : ""}`}
              aria-haspopup="menu"
              aria-expanded={moreOpen}
              onClick={() => setMoreOpen((value) => !value)}
            >
              More
              <ChevronDown size={14} strokeWidth={2} aria-hidden="true" className={moreOpen ? "rotate-180 transition-transform" : "transition-transform"} />
            </button>

            {moreOpen && (
              <div className="cv-nav-more-menu absolute left-0 mt-2 w-60 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-2 shadow-2xl z-50" role="menu" aria-label="More navigation">
                {MORE_LINKS.map(({ label, to, icon: Icon }) => (
                  <Link
                    key={to}
                    to={to}
                    role="menuitem"
                    className={`cv-nav-more-item flex items-center gap-2.5 px-3 py-2.5 rounded-xl text-sm ${isActive(to) ? "active" : ""}`}
                    onClick={() => setMoreOpen(false)}
                  >
                    <Icon size={16} strokeWidth={1.9} aria-hidden="true" />
                    <span>{label}</span>
                  </Link>
                ))}
              </div>
            )}
          </div>
        </div>

        <div className="flex items-center gap-2 ml-auto shrink-0">
          {searchField()}
          {themeButton("Toggle theme")}
          <button className="cv-icon-btn hidden sm:inline-flex" title="Notifications" aria-label="Notifications">
            <Bell size={18} strokeWidth={2} aria-hidden="true" />
          </button>
          <div className="hidden lg:block">{profileMenu}</div>
          <button
            className="cv-icon-btn lg:hidden"
            onClick={() => setMobileNavOpen((value) => !value)}
            aria-label={mobileNavOpen ? "Close menu" : "Open menu"}
            aria-expanded={mobileNavOpen}
          >
            {mobileNavOpen ? <X size={20} strokeWidth={2} aria-hidden="true" /> : <Menu size={20} strokeWidth={2} aria-hidden="true" />}
          </button>
        </div>
      </div>

      {mobileNavOpen && (
        <div className="cv-mobile-nav lg:hidden border-t border-[var(--cv-border)] bg-[var(--cv-surface)] px-4 py-4 shadow-xl max-h-[calc(100vh-72px)] overflow-y-auto">
          {searchField(true)}

          <p className="cv-mobile-nav-heading">Explore</p>
          <div className="grid sm:grid-cols-2 gap-1">
            {PRIMARY_LINKS.map(({ label, to, icon: Icon }) => (
              <Link key={to} to={to} className={mobileLinkClass(to)}>
                <Icon size={16} strokeWidth={1.9} aria-hidden="true" /> {label}
              </Link>
            ))}
          </div>

          <p className="cv-mobile-nav-heading">More</p>
          <div className="grid sm:grid-cols-2 gap-1">
            {MORE_LINKS.map(({ label, to, icon: Icon }) => (
              <Link key={to} to={to} className={mobileLinkClass(to)}>
                <Icon size={16} strokeWidth={1.9} aria-hidden="true" /> {label}
              </Link>
            ))}
          </div>

          <div className="mt-3 pt-3 border-t border-[var(--cv-border)] grid sm:grid-cols-2 gap-1">
            {user && (
              <>
                <Link to="/my-submissions" className={mobileLinkClass("/my-submissions")}>My Submissions</Link>
                <Link to="/notifications" className={mobileLinkClass("/notifications")}>Notifications</Link>
                <Link to="/workspace/select" className={mobileLinkClass("/workspace/select")}>Workspaces</Link>
              </>
            )}
          </div>

          <div className="mt-3 pt-3 border-t border-[var(--cv-border)] flex gap-2">
            {user ? (
              <>
                <Link to={user.role === "TRAINER" ? "/trainer/dashboard" : "/dashboard"} className="cv-secondary-btn flex-1 !py-2.5">
                  Dashboard
                </Link>
                <button onClick={handleLogout} className="cv-secondary-btn !text-red-500 !py-2.5">Logout</button>
              </>
            ) : (
              <>
                <Link to="/login" className="cv-secondary-btn flex-1 !py-2.5">Login</Link>
                <Link to="/register" className="cv-primary-btn flex-1 !py-2.5">Sign Up</Link>
              </>
            )}
          </div>
        </div>
      )}
    </nav>
  )
}

export default Navbar
