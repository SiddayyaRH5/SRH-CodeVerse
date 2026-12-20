import { useEffect, useRef, useState } from "react"
import { Link } from "react-router-dom"
import { useTheme } from "../../context/ThemeContext"
import {
  ArrowRight,
  ArrowUp,
  CheckCircle2,
  ChevronRight,
  Headphones,
  Layers,
  Mail,
  Users,
} from "lucide-react"

const exploreLinks = [
  { label: "Home", to: "/" },
  { label: "Courses", to: "/courses" },
  { label: "Practice", to: "/problems" },
  { label: "Coding Problems", to: "/problems" },
  { label: "Live Arena", to: "/live-coding" },
  { label: "Projects", to: "/playground" },
]

const communityLinks = [
  { label: "Community Updates", to: "/announcements" },
  { label: "Discussion & Study Hub", to: "/study-hub" },
  { label: "Leaderboard", to: "/leaderboard" },
  { label: "Events & Calendar", to: "/calendar" },
  { label: "Jobs & Internships", to: "/jobs" },
  { label: "Interview Preparation", to: "/interview-arena" },
]

const supportLinks = [
  { label: "About KodingTree", href: "mailto:siddusrh@gmail.com?subject=About%20KodingTree" },
  { label: "Contact Us", href: "mailto:siddusrh@gmail.com" },
  { label: "Help Center", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20Support" },
  { label: "FAQs", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20FAQs" },
  { label: "Privacy Policy", href: "mailto:siddusrh@gmail.com?subject=Privacy%20Policy%20Request" },
  { label: "Terms & Conditions", href: "mailto:siddusrh@gmail.com?subject=Terms%20and%20Conditions%20Request" },
]

const newsletterPerks = ["Learning tips", "New courses", "Platform updates"]

function GitHubIcon() {
  return (
    <svg viewBox="0 0 24 24" width="22" height="22" fill="currentColor" aria-hidden="true">
      <path d="M12 2a10 10 0 0 0-3.16 19.49c.5.09.68-.22.68-.48v-1.7c-2.78.6-3.37-1.18-3.37-1.18-.45-1.15-1.11-1.46-1.11-1.46-.91-.62.07-.61.07-.61 1 .07 1.53 1.03 1.53 1.03.89 1.53 2.34 1.09 2.91.83.09-.65.35-1.09.63-1.34-2.22-.25-4.56-1.11-4.56-4.95 0-1.09.39-1.98 1.03-2.68-.1-.25-.45-1.27.1-2.65 0 0 .84-.27 2.75 1.02a9.58 9.58 0 0 1 5 0c1.91-1.29 2.75-1.02 2.75-1.02.55 1.38.2 2.4.1 2.65.64.7 1.03 1.59 1.03 2.68 0 3.85-2.34 4.7-4.57 4.95.36.31.68.92.68 1.85v2.75c0 .27.18.58.69.48A10 10 0 0 0 12 2Z" />
    </svg>
  )
}

function LinkedInIcon() {
  return (
    <svg viewBox="0 0 24 24" width="21" height="21" fill="currentColor" aria-hidden="true">
      <path d="M6.94 8.5H3.56V19.5H6.94V8.5ZM5.25 3.5a1.97 1.97 0 1 0 0 3.94 1.97 1.97 0 0 0 0-3.94ZM20.44 13.02c0-3.36-1.79-4.92-4.18-4.92-1.93 0-2.79 1.06-3.27 1.8V8.5H9.62c.04.9 0 11 0 11h3.37v-6.14c0-.33.02-.66.12-.89.27-.66.88-1.35 1.9-1.35 1.34 0 1.88 1.02 1.88 2.52v5.86h3.37l.18-6.48Z" />
    </svg>
  )
}

function WhatsAppIcon() {
  return (
    <svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5Z" />
      <path d="M9.5 9.2c.2-.3.5-.3.7-.2l1 .9c.2.2.2.5.1.7l-.4.6c.4.8 1.1 1.5 1.9 1.9l.6-.4c.2-.1.5-.1.7.1l.9 1c.1.2.1.5-.2.7-.6.5-1.4.7-2.2.4-2.1-.8-3.8-2.5-4.6-4.6-.3-.8-.1-1.6.5-2.1Z" fill="currentColor" stroke="none" />
    </svg>
  )
}

function TelegramIcon() {
  return (
    <svg viewBox="0 0 24 24" width="21" height="21" fill="currentColor" aria-hidden="true">
      <path d="M21.8 4.4 18.6 19.6c-.24 1.07-.88 1.33-1.78.83l-4.9-3.61-2.36 2.27c-.26.26-.48.48-.99.48l.35-5 9.1-8.22c.4-.35-.09-.55-.62-.2L6.15 13.23 1.3 11.71c-1.05-.33-1.07-1.05.22-1.56L20.47 2.86c.88-.32 1.64.21 1.33 1.54Z" />
    </svg>
  )
}

const socialLinks = [
  { label: "GitHub", href: "https://github.com/SiddayyaRH5", Icon: GitHubIcon },
  { label: "LinkedIn", href: "https://www.linkedin.com/in/siddayyahiremath/", Icon: LinkedInIcon },
  { label: "WhatsApp", href: "https://wa.me/918088285205", Icon: WhatsAppIcon },
  { label: "Telegram", href: "https://t.me/siddusrh", Icon: TelegramIcon },
]

function LeafSprigTopLeft() {
  return (
    <svg className="kt-footer-deco kt-footer-deco--tl" viewBox="0 0 220 140" fill="none" aria-hidden="true">
      <defs>
        <linearGradient id="ktLeafGradA" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stopColor="#16a34a" />
          <stop offset="55%" stopColor="#65a30d" />
          <stop offset="100%" stopColor="#a3e635" />
        </linearGradient>
        <linearGradient id="ktLeafGradB" x1="0" y1="1" x2="1" y2="0">
          <stop offset="0%" stopColor="#15803d" />
          <stop offset="100%" stopColor="#84cc16" />
        </linearGradient>
      </defs>
      <path d="M-12 -10 C 30 34, 68 58, 128 84" stroke="#65a30d" strokeWidth="2.5" strokeLinecap="round" opacity="0.5" />
      <path d="M12 14 C -2 48, 18 86, 52 108 C 58 68, 42 30, 12 14 Z" fill="url(#ktLeafGradB)" opacity="0.88" />
      <path d="M12 14 C 30 48, 40 76, 52 108" stroke="#ecfdf5" strokeWidth="1.2" opacity="0.55" />
      <path d="M52 12 C 32 34, 28 66, 48 92 C 74 72, 78 38, 52 12 Z" fill="url(#ktLeafGradA)" opacity="0.72" />
      <path d="M88 -6 C 72 22, 74 52, 96 70 C 118 46, 118 14, 88 -6 Z" fill="url(#ktLeafGradA)" opacity="0.85" />
      <path d="M88 -6 C 94 20, 96 44, 96 70" stroke="#f7fee7" strokeWidth="1" opacity="0.55" />
      <path d="M114 48 C 102 68, 110 92, 132 100 C 142 80, 134 58, 114 48 Z" fill="#84cc16" opacity="0.58" />
      <path d="M138 14 C 122 36, 130 62, 154 68 C 168 46, 160 22, 138 14 Z" fill="url(#ktLeafGradA)" opacity="0.75" />
      <path d="M170 4 C 154 18, 152 38, 168 46 C 186 38, 186 16, 170 4 Z" fill="#a3e635" opacity="0.7" />
    </svg>
  )
}

function LeafDriftTopRight() {
  return (
    <svg className="kt-footer-deco kt-footer-deco--tr" viewBox="0 0 180 120" fill="none" aria-hidden="true">
      <path d="M40 58 C 52 28, 88 18, 112 34 C 98 62, 66 74, 40 58 Z" fill="#65a30d" opacity="0.72" />
      <path d="M40 58 C 68 46, 90 38, 112 34" stroke="#ecfdf5" strokeWidth="1" opacity="0.6" />
      <path d="M126 62 C 138 42, 162 42, 174 58 C 162 76, 140 78, 126 62 Z" fill="#84cc16" opacity="0.68" />
      <path d="M98 18 C 110 4, 130 6, 138 20 C 126 32, 108 32, 98 18 Z" fill="#4ade80" opacity="0.45" />
    </svg>
  )
}

function LeafSprigBottomRight() {
  return (
    <svg className="kt-footer-deco kt-footer-deco--br" viewBox="0 0 160 150" fill="none" aria-hidden="true">
      <path d="M158 134 C 116 106, 92 78, 62 34" stroke="#15803d" strokeWidth="2.2" strokeLinecap="round" opacity="0.45" />
      <path d="M138 106 C 98 98, 70 112, 60 138 C 98 144, 130 130, 138 106 Z" fill="#22c55e" opacity="0.7" />
      <path d="M108 82 C 68 72, 42 84, 30 108 C 68 116, 100 104, 108 82 Z" fill="#84cc16" opacity="0.8" />
      <path d="M120 66 C 94 36, 94 12, 116 -2 C 138 16, 140 46, 120 66 Z" fill="#4ade80" opacity="0.62" />
      <path d="M84 56 C 54 34, 48 12, 66 2 C 92 14, 98 38, 84 56 Z" fill="#65a30d" opacity="0.76" />
    </svg>
  )
}

function PaperPlaneTrail() {
  return (
    <svg className="kt-footer-plane" viewBox="0 0 150 66" fill="none" aria-hidden="true">
      <path
        d="M4 58 C 28 58, 48 48, 46 36 C 44 26, 26 30, 30 42 C 36 58, 78 52, 102 28"
        stroke="#65a30d"
        strokeWidth="1.9"
        strokeDasharray="4.5 4.5"
        strokeLinecap="round"
        opacity="0.8"
      />
      <g transform="translate(96, 6) rotate(-14)">
        <path d="M2 18 L44 4 L28 34 L20 22 L2 18 Z" fill="url(#ktPlaneGrad)" />
        <path d="M20 22 L44 4 L24 25 L20 22 Z" fill="#15803d" opacity="0.55" />
      </g>
      <defs>
        <linearGradient id="ktPlaneGrad" x1="2" y1="18" x2="44" y2="4" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#16a34a" />
          <stop offset="100%" stopColor="#84cc16" />
        </linearGradient>
      </defs>
    </svg>
  )
}

function FooterWaves() {
  return (
    <svg
      className="kt-footer-waves"
      viewBox="0 0 1440 200"
      preserveAspectRatio="none"
      aria-hidden="true"
    >
      <path
        d="M0 118 C 210 58, 430 164, 720 124 C 980 88, 1180 34, 1440 86 L1440 200 L0 200 Z"
        fill="url(#ktWaveBack)"
      />
      <path
        d="M0 148 C 260 98, 540 192, 860 140 C 1100 100, 1270 112, 1440 132 L1440 200 L0 200 Z"
        fill="url(#ktWaveFront)"
      />
      <defs>
        <linearGradient id="ktWaveBack" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stopColor="#bbf7d0" stopOpacity="0.48" />
          <stop offset="50%" stopColor="#dcfce7" stopOpacity="0.32" />
          <stop offset="100%" stopColor="#bbf7d0" stopOpacity="0.48" />
        </linearGradient>
        <linearGradient id="ktWaveFront" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stopColor="#86efac" stopOpacity="0.32" />
          <stop offset="55%" stopColor="#d9f99d" stopOpacity="0.24" />
          <stop offset="100%" stopColor="#86efac" stopOpacity="0.34" />
        </linearGradient>
      </defs>
    </svg>
  )
}

function Footer() {
  const { theme } = useTheme()
  const year = new Date().getFullYear()
  const footerRef = useRef(null)
  const [visible, setVisible] = useState(false)
  const [newsletterEmail, setNewsletterEmail] = useState("")
  const [submittedNote, setSubmittedNote] = useState(false)

  useEffect(() => {
    const node = footerRef.current
    if (!node) return undefined

    if (!("IntersectionObserver" in window)) {
      setVisible(true)
      return undefined
    }

    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          setVisible(true)
          observer.disconnect()
        }
      },
      { threshold: 0.06 }
    )
    observer.observe(node)
    return () => observer.disconnect()
  }, [])

  const handleNewsletter = (event) => {
    event.preventDefault()
    const email = newsletterEmail.trim()
    if (!email) return
    setSubmittedNote(true)
    const subject = encodeURIComponent("KodingTree learning updates")
    const body = encodeURIComponent(
      `Please add this email to the KodingTree updates contact list: ${email}`
    )
    window.location.href = `mailto:siddusrh@gmail.com?subject=${subject}&body=${body}`
  }

  return (
    <footer
      ref={footerRef}
      className={`kt-footer ${visible ? "is-visible" : ""}`}
      id="footer"
    >
      <LeafSprigTopLeft />
      <LeafDriftTopRight />
      <FooterWaves />
      <LeafSprigBottomRight />

      <div className="kt-footer-inner">
        {/* Brand column */}
        <section className="kt-footer-brand-col" aria-label="KodingTree">
          <Link to="/" className="kt-footer-brand-link" aria-label="KodingTree home">
            <img
              src={theme === "dark" ? "/koding-tree-logo-dark.png" : "/koding-tree-logo.webp"}
              alt="Koding Tree — Software Training and Placement Institute"
              width={theme === "dark" ? 395 : 420}
              height={theme === "dark" ? 91 : 145}
              decoding="async"
              className={`kt-footer-logo ${theme === "dark" ? "kt-theme-dark-only" : "kt-theme-light-only"}`}
              loading="lazy"
            />
          </Link>
          <p className="kt-footer-tagline">Learn. Practice. Build.</p>
          <p className="kt-footer-desc">
            Empowering developers with interactive learning, practical coding challenges
            and real-world projects. Bangalore, India.
          </p>
          <nav className="kt-footer-socials" aria-label="Social media">
            {socialLinks.map(({ label, href, Icon }) => (
              <a
                key={label}
                href={href}
                target="_blank"
                rel="noopener noreferrer"
                aria-label={label}
                title={label}
              >
                <Icon />
              </a>
            ))}
          </nav>
        </section>

        {/* Explore column */}
        <nav className="kt-footer-col" aria-label="Explore">
          <h3>
            <Layers size={18} strokeWidth={2.2} className="kt-footer-col-icon" aria-hidden="true" />
            <span>Explore</span>
          </h3>
          <ul>
            {exploreLinks.map(({ label, to }) => (
              <li key={label}>
                <Link to={to}>
                  <ChevronRight size={14} strokeWidth={2.5} aria-hidden="true" />
                  <span>{label}</span>
                </Link>
              </li>
            ))}
          </ul>
        </nav>

        {/* Community column */}
        <nav className="kt-footer-col" aria-label="Community">
          <h3>
            <Users size={18} strokeWidth={2.2} className="kt-footer-col-icon" aria-hidden="true" />
            <span>Community</span>
          </h3>
          <ul>
            {communityLinks.map(({ label, to }) => (
              <li key={label}>
                <Link to={to}>
                  <ChevronRight size={14} strokeWidth={2.5} aria-hidden="true" />
                  <span>{label}</span>
                </Link>
              </li>
            ))}
          </ul>
        </nav>

        {/* Support column */}
        <nav className="kt-footer-col" aria-label="Support">
          <h3>
            <Headphones size={18} strokeWidth={2.2} className="kt-footer-col-icon" aria-hidden="true" />
            <span>Support</span>
          </h3>
          <ul>
            {supportLinks.map(({ label, href }) => (
              <li key={label}>
                <a href={href}>
                  <ChevronRight size={14} strokeWidth={2.5} aria-hidden="true" />
                  <span>{label}</span>
                </a>
              </li>
            ))}
          </ul>
        </nav>

        {/* Newsletter card */}
        <section className="kt-footer-newsletter" aria-labelledby="kt-footer-newsletter-title">
          <PaperPlaneTrail />
          <h2 id="kt-footer-newsletter-title">
            Stay Ahead in Your
            <br />
            <span>Coding Journey.</span>
          </h2>
          <p className="kt-footer-newsletter-sub">
            Get coding tips, learning resources and platform updates.
          </p>
          <form className="kt-footer-form" onSubmit={handleNewsletter}>
            <div className="kt-footer-input-wrap">
              <Mail size={16} strokeWidth={2} className="kt-footer-mail-icon" aria-hidden="true" />
              <label className="sr-only" htmlFor="kt-footer-email">
                Your email address
              </label>
              <input
                id="kt-footer-email"
                type="email"
                autoComplete="email"
                required
                value={newsletterEmail}
                onChange={(event) => {
                  setNewsletterEmail(event.target.value)
                  if (submittedNote) setSubmittedNote(false)
                }}
                placeholder="Enter your email address"
              />
            </div>
            <button type="submit" className="kt-footer-sub-btn">
              <span>Subscribe</span>
              <ArrowRight size={15} strokeWidth={2.4} aria-hidden="true" />
            </button>
          </form>
          {submittedNote ? (
            <p className="kt-footer-form-feedback" role="status">
              Opening your email app to confirm your update request.
            </p>
          ) : null}
          <ul className="kt-footer-perks" aria-label="Included updates">
            {newsletterPerks.map((perk) => (
              <li key={perk}>
                <CheckCircle2 size={15} strokeWidth={2.4} aria-hidden="true" />
                <span>{perk}</span>
              </li>
            ))}
          </ul>
        </section>
      </div>

      {/* Bottom bar */}
      <div className="kt-footer-bottom">
        <p className="kt-footer-copy">
          © {year} <strong>KodingTree</strong>. All rights reserved.
        </p>
        <p className="kt-footer-made">
          Made with <span className="kt-footer-heart" aria-label="love">♥</span> for developers.
        </p>
        <button
          type="button"
          className="kt-footer-top-btn"
          onClick={() => window.scrollTo({ top: 0, behavior: "smooth" })}
          aria-label="Back to top"
          title="Back to top"
        >
          <ArrowUp size={20} strokeWidth={2.6} aria-hidden="true" />
        </button>
      </div>
    </footer>
  )
}

export default Footer
