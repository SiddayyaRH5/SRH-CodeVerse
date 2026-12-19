import { useEffect, useRef, useState } from "react"
import { Link } from "react-router-dom"
import { ArrowUp, Heart, Mail, MapPin, Send } from "lucide-react"

const GitHubIcon = (props) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...props}>
    <path d="M12 2C6.477 2 2 6.59 2 12.253c0 4.515 2.865 8.342 6.839 9.693.5.095.682-.221.682-.492 0-.242-.009-.885-.014-1.737-2.782.62-3.369-1.37-3.369-1.37-.455-1.185-1.11-1.5-1.11-1.5-.908-.637.069-.624.069-.624 1.003.072 1.531 1.056 1.531 1.056.892 1.566 2.341 1.114 2.91.852.091-.662.35-1.114.636-1.37-2.22-.259-4.555-1.139-4.555-5.07 0-1.12.39-2.036 1.029-2.754-.103-.26-.446-1.303.098-2.716 0 0 .84-.275 2.75 1.052A9.38 9.38 0 0 1 12 7.96c.85.004 1.705.118 2.504.346 1.909-1.327 2.748-1.052 2.748-1.052.546 1.413.202 2.456.1 2.716.64.718 1.028 1.634 1.028 2.754 0 3.941-2.339 4.808-4.566 5.062.359.318.679.944.679 1.902 0 1.373-.012 2.48-.012 2.817 0 .273.18.591.688.491C19.138 20.592 22 16.767 22 12.253 22 6.59 17.523 2 12 2Z" />
  </svg>
)

const LinkedInIcon = (props) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...props}>
    <path d="M20.447 20.452h-3.554v-5.569c0-1.328-.027-3.037-1.852-3.037-1.853 0-2.136 1.445-2.136 2.939v5.667H9.351V9h3.414v1.561h.046c.477-.9 1.637-1.85 3.37-1.85 3.601 0 4.267 2.37 4.267 5.455v6.286ZM5.337 7.433a2.062 2.062 0 1 1 0-4.125 2.062 2.062 0 0 1 0 4.125ZM3.56 20.452h3.556V9H3.56v11.452Z" />
  </svg>
)

const WhatsAppIcon = (props) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...props}>
    <path d="M19.11 4.93A9.84 9.84 0 0 0 12.1 2a9.9 9.9 0 0 0-8.57 14.82L2.2 22l5.3-1.39A9.86 9.86 0 0 0 12.09 22h.01A9.9 9.9 0 0 0 22 12.1a9.84 9.84 0 0 0-2.89-7.17ZM12.1 20.33h-.01a8.2 8.2 0 0 1-4.18-1.14l-.3-.18-3.15.83.84-3.07-.2-.32a8.22 8.22 0 1 1 7 3.88Zm4.5-6.15c-.25-.12-1.47-.72-1.7-.8-.22-.08-.39-.12-.55.12-.17.25-.64.8-.78.97-.14.16-.29.18-.54.06-.25-.12-1.05-.39-2-1.23-.74-.66-1.24-1.47-1.39-1.72-.14-.25-.01-.38.11-.5.11-.11.25-.29.37-.43.12-.14.17-.25.25-.41.08-.17.04-.31-.02-.43-.06-.12-.55-1.33-.76-1.82-.2-.48-.4-.41-.55-.42h-.47c-.16 0-.43.06-.66.31-.22.25-.86.84-.86 2.05 0 1.21.88 2.38 1 2.54.13.17 1.73 2.64 4.2 3.7.59.25 1.05.4 1.41.52.59.19 1.13.16 1.56.1.48-.07 1.47-.6 1.68-1.18.21-.58.21-1.08.15-1.18-.06-.1-.23-.16-.48-.28Z" />
  </svg>
)

const TelegramIcon = (props) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...props}>
    <path d="M21.94 4.66a1.25 1.25 0 0 0-1.3-.2L2.7 11.7a1.1 1.1 0 0 0 .03 2.04l4.56 1.57 1.76 5.56c.12.37.43.65.82.71.05.01.11.02.16.02.34 0 .67-.16.87-.44l2.53-3.45 4.78 3.5c.19.14.42.21.65.21.15 0 .3-.03.44-.09.36-.16.62-.49.69-.88l2.24-14.02c.09-.54-.11-1.09-.55-1.41ZM9.2 14.2l8.36-6.51-6.63 7.65-.35 2.84L9.2 14.2Z" />
  </svg>
)

function Footer() {
  const year = new Date().getFullYear()
  const footerRef = useRef(null)
  const [visible, setVisible] = useState(false)
  const [email, setEmail] = useState("")
  const [notice, setNotice] = useState("")

  useEffect(() => {
    const node = footerRef.current
    if (!node) return undefined

    let cancelled = false
    const reveal = () => {
      if (!cancelled) setVisible(true)
    }

    const reduceMotion =
      typeof window !== "undefined" &&
      typeof window.matchMedia === "function" &&
      window.matchMedia("(prefers-reduced-motion: reduce)").matches

    // Keep the footer readable when animations are disabled or when the
    // observer API is unavailable (for example in older browsers/jsdom).
    if (reduceMotion || typeof IntersectionObserver !== "function") {
      reveal()
      return () => {
        cancelled = true
      }
    }

    const observer = new IntersectionObserver(
      (entries) => {
        if (cancelled) return
        if (entries.some((entry) => entry.isIntersecting)) {
          reveal()
          observer.disconnect()
        }
      },
      { threshold: 0.12 }
    )
    observer.observe(node)

    return () => {
      cancelled = true
      observer.disconnect()
    }
  }, [])

  const exploreLinks = [
    { label: "Home", to: "/" },
    { label: "Courses", to: "/courses" },
    { label: "Practice", to: "/playground" },
    { label: "Coding Problems", to: "/problems" },
    { label: "Live Arena", to: "/live-coding" },
    { label: "Projects", href: "https://github.com/SiddayyaRH5", external: true },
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
    { label: "About KodingTree", to: "/" },
    { label: "Contact Us", href: "mailto:siddusrh@gmail.com" },
    { label: "Help Center", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20Help%20Center" },
    { label: "FAQs", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20FAQs" },
    { label: "Privacy Policy", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20Privacy%20Policy" },
    { label: "Terms & Conditions", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20Terms%20and%20Conditions" },
  ]

  const socialLinks = [
    { label: "GitHub", href: "https://github.com/SiddayyaRH5", Icon: GitHubIcon },
    { label: "LinkedIn", href: "https://www.linkedin.com/in/siddayyahiremath/", Icon: LinkedInIcon },
    { label: "WhatsApp", href: "https://wa.me/918088285205", Icon: WhatsAppIcon },
    { label: "Telegram", href: "https://t.me/siddusrh", Icon: TelegramIcon },
  ]

  const handleSubscribe = (e) => {
    e.preventDefault()
    const trimmed = email.trim()
    if (!trimmed) return
    const subject = encodeURIComponent("KodingTree Newsletter Subscription")
    const body = encodeURIComponent(
      `Hi KodingTree team,\n\nPlease add this email to coding tips, learning resources, and platform updates:\n${trimmed}\n`
    )
    window.location.href = `mailto:siddusrh@gmail.com?subject=${subject}&body=${body}`
    setNotice("Your email app will open to send the subscription request. No automated subscription is recorded.")
  }

  const renderLink = (item) => {
    const className = "cv-footer-link"
    if (item.to) {
      return (
        <Link key={item.label} to={item.to} className={className}>
          <span className="cv-footer-link-label">{item.label}</span>
        </Link>
      )
    }
    const external = item.external || /^https?:/i.test(item.href)
    return (
      <a
        key={item.label}
        href={item.href}
        className={className}
        {...(external ? { target: "_blank", rel: "noopener noreferrer" } : {})}
      >
        <span className="cv-footer-link-label">{item.label}</span>
      </a>
    )
  }

  return (
    <footer ref={footerRef} className={`cv-footer ${visible ? "is-visible" : ""}`} id="footer" aria-label="KodingTree footer">
      <div className="cv-footer-inner">
        <div className="cv-footer-brand-col">
          <Link to="/" className="cv-footer-brand" aria-label="KodingTree home">
            <img src="/srh-codeverse-logo.png" alt="KodingTree logo" className="cv-footer-logo" />
          </Link>
          <p className="cv-footer-tagline">Learn. Practice. Build.</p>
          <p className="cv-footer-description">
            Empowering developers with interactive learning, practical coding challenges, and real-world projects.
          </p>
          <div className="cv-footer-socials" aria-label="Social links">
            {socialLinks.map(({ label, href, Icon }) => (
              <a
                key={label}
                href={href}
                className="cv-footer-social"
                target="_blank"
                rel="noopener noreferrer"
                aria-label={label}
                title={label}
              >
                <Icon className="cv-footer-social-icon" />
              </a>
            ))}
          </div>
          <p className="cv-footer-location">
            <MapPin size={15} strokeWidth={1.8} aria-hidden="true" />
            <span>Bangalore, India</span>
          </p>
        </div>

        <nav className="cv-footer-col" aria-label="Explore">
          <h3 className="cv-footer-heading">Explore</h3>
          <ul className="cv-footer-list">
            {exploreLinks.map((item) => (
              <li key={item.label}>{renderLink(item)}</li>
            ))}
          </ul>
        </nav>

        <nav className="cv-footer-col" aria-label="Community">
          <h3 className="cv-footer-heading">Community</h3>
          <ul className="cv-footer-list">
            {communityLinks.map((item) => (
              <li key={item.label}>{renderLink(item)}</li>
            ))}
          </ul>
        </nav>

        <nav className="cv-footer-col" aria-label="Support">
          <h3 className="cv-footer-heading">Support</h3>
          <ul className="cv-footer-list">
            {supportLinks.map((item) => (
              <li key={item.label}>{renderLink(item)}</li>
            ))}
          </ul>
        </nav>
      </div>

      <div className="cv-footer-newsletter">
        <div className="cv-footer-newsletter-copy">
          <p className="cv-footer-newsletter-eyebrow">Newsletter</p>
          <h3 className="cv-footer-newsletter-title">Stay Ahead in Your Coding Journey</h3>
          <p className="cv-footer-newsletter-text">
            Get coding tips, learning resources, and platform updates.
          </p>
        </div>
        <form className="cv-footer-newsletter-form" onSubmit={handleSubscribe}>
          <label className="cv-footer-sr-only" htmlFor="footer-newsletter-email">Email address</label>
          <input
            id="footer-newsletter-email"
            type="email"
            name="email"
            autoComplete="email"
            inputMode="email"
            placeholder="Enter your email address"
            className="cv-footer-input"
            value={email}
            onChange={(e) => { setEmail(e.target.value); if (notice) setNotice("") }}
            required
          />
          <button type="submit" className="cv-footer-subscribe">
            <span>Subscribe</span>
            <Send size={16} strokeWidth={1.8} aria-hidden="true" />
          </button>
          <p className="cv-footer-newsletter-note">
            Opens your email app to send a subscription request (no automatic signup).
          </p>
          {notice ? <p className="cv-footer-newsletter-notice" role="status">{notice}</p> : null}
        </form>
      </div>

      <div className="cv-footer-bottom">
        <p className="cv-footer-copy">&copy; {year} KodingTree. All rights reserved.</p>
        <p className="cv-footer-made">
          <span>Made with</span>
          <Heart size={14} className="cv-footer-heart" aria-hidden="true" />
          <span>for developers</span>
        </p>
        <button
          type="button"
          className="cv-footer-backtop"
          onClick={() => window.scrollTo({ top: 0, behavior: "smooth" })}
          aria-label="Back to top"
        >
          <ArrowUp size={16} strokeWidth={1.8} aria-hidden="true" />
          <span>Back to top</span>
        </button>
      </div>
    </footer>
  )
}

export default Footer
