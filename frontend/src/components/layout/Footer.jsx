import { useEffect, useRef, useState } from "react"
import { Link } from "react-router-dom"
import {
  ArrowUp, Check, ChevronRight, Heart, Headset, Layers, Mail,
  Send, Users,
} from "lucide-react"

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
const InstagramIcon = (props) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...props}>
    <path d="M7 2h10a5 5 0 0 1 5 5v10a5 5 0 0 1-5 5H7a5 5 0 0 1-5-5V7a5 5 0 0 1 5-5Zm0 2a3 3 0 0 0-3 3v10a3 3 0 0 0 3 3h10a3 3 0 0 0 3-3V7a3 3 0 0 0-3-3H7Zm5 3a5 5 0 1 1 0 10 5 5 0 0 1 0-10Zm0 2a3 3 0 1 0 0 6 3 3 0 0 0 0-6Zm5.5-3a1.25 1.25 0 1 1 0 2.5 1.25 1.25 0 0 1 0-2.5Z" />
  </svg>
)
const FacebookIcon = (props) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...props}>
    <path d="M13.5 22v-8.2h2.8l.42-3.2H13.5V8.56c0-.93.26-1.56 1.6-1.56h1.72V4.14A22.5 22.5 0 0 0 14.3 4c-2.5 0-4.2 1.52-4.2 4.32v2.28H7.3v3.2h2.8V22h3.4Z" />
  </svg>
)
const YouTubeIcon = (props) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" {...props}>
    <path d="M23.5 6.2a3 3 0 0 0-2.1-2.12C19.55 3.56 12 3.56 12 3.56s-7.55 0-9.4.52A3 3 0 0 0 .5 6.2 31.2 31.2 0 0 0 0 12a31.2 31.2 0 0 0 .5 5.8 3 3 0 0 0 2.1 2.12c1.85.52 9.4.52 9.4.52s7.55 0 9.4-.52a3 3 0 0 0 2.1-2.12A31.2 31.2 0 0 0 24 12a31.2 31.2 0 0 0-.5-5.8ZM9.6 15.6V8.4l6.2 3.6-6.2 3.6Z" />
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
      { threshold: 0.08 }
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
    { label: "Community", to: "/study-hub" },
    { label: "Discussion Forum", to: "/study-hub" },
    { label: "Leaderboard", to: "/leaderboard" },
    { label: "Events", to: "/calendar" },
    { label: "Jobs & Internships", to: "/jobs" },
    { label: "Success Stories", to: "/announcements" },
  ]
  const supportLinks = [
    { label: "About Us", href: "https://kodingtree.com/about-us/", external: true },
    { label: "Contact Us", href: "mailto:siddusrh@gmail.com" },
    { label: "Help Center", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20Help%20Center" },
    { label: "FAQs", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20FAQs" },
    { label: "Privacy Policy", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20Privacy%20Policy" },
    { label: "Terms & Conditions", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20Terms%20and%20Conditions" },
  ]
  const socialLinks = [
    { label: "Instagram", href: "https://www.instagram.com/koding_tree/", Icon: InstagramIcon },
    { label: "Facebook", href: "https://www.facebook.com/people/Koding-Tree/pfbid02TBun9Sn7hkXVHgKAL9b615znmqTUZdaS4ZBCDaSDrvBepJFriBiJC9tnjrMEsb2el/", Icon: FacebookIcon },
    { label: "YouTube", href: "https://www.youtube.com/watch?v=J5JfmpFn6zA", Icon: YouTubeIcon },
    { label: "LinkedIn", href: "https://www.linkedin.com/company/kodingtree/", Icon: LinkedInIcon },
  ]

  const renderLinks = (items) => items.map((item) => {
    const content = <><ChevronRight size={16} aria-hidden="true" /><span>{item.label}</span></>
    return (
      <li key={item.label}>
        {item.to ? <Link to={item.to} className="cv-footer-link">{content}</Link> : (
          <a className="cv-footer-link" href={item.href}
            {...(item.external ? { target: "_blank", rel: "noopener noreferrer" } : {})}>{content}</a>
        )}
      </li>
    )
  })

  const handleSubscribe = (event) => {
    event.preventDefault()
    const address = email.trim()
    if (!address) return
    const subject = encodeURIComponent("KodingTree Newsletter Subscription")
    const body = encodeURIComponent(`Please add this email to KodingTree updates: ${address}`)
    window.location.href = `mailto:siddusrh@gmail.com?subject=${subject}&body=${body}`
    setNotice("Your email app will open with a subscription request. You are not subscribed automatically.")
  }

  return (
    <footer ref={footerRef} id="footer" className={`cv-footer cv-footer-reference ${visible ? "is-visible" : ""}`} aria-label="KodingTree footer">
      <div className="cv-footer-reference-inner">
        <section className="cv-footer-brand-col" aria-label="About KodingTree">
          <Link to="/" className="cv-footer-brand" aria-label="KodingTree home">
            <img src="/srh-codeverse-logo.png" alt="KodingTree" className="cv-footer-logo" />
          </Link>
          <p className="cv-footer-tagline">Learn. Practice. Build.</p>
          <p className="cv-footer-description">
            Empowering developers with interactive learning, practical coding challenges and real-world projects.
          </p>
          <div className="cv-footer-socials" aria-label="Social media">
            {socialLinks.map(({ label, href, Icon }) => (
              <a key={label} href={href} className="cv-footer-social" target="_blank" rel="noopener noreferrer"
                aria-label={label} title={label}><Icon className="cv-footer-social-icon" /></a>
            ))}
          </div>
        </section>

        <nav className="cv-footer-reference-col" aria-label="Explore">
          <h3 className="cv-footer-reference-heading"><Layers aria-hidden="true" />Explore</h3>
          <ul className="cv-footer-list">{renderLinks(exploreLinks)}</ul>
        </nav>
        <nav className="cv-footer-reference-col" aria-label="Community">
          <h3 className="cv-footer-reference-heading"><Users aria-hidden="true" />Community</h3>
          <ul className="cv-footer-list">{renderLinks(communityLinks)}</ul>
        </nav>
        <nav className="cv-footer-reference-col" aria-label="Support">
          <h3 className="cv-footer-reference-heading"><Headset aria-hidden="true" />Support</h3>
          <ul className="cv-footer-list">{renderLinks(supportLinks)}</ul>
        </nav>

        <section className="cv-footer-reference-newsletter" aria-labelledby="cv-footer-newsletter-title">
          <div className="cv-footer-reference-newsletter-heading">
            <div>
              <h3 id="cv-footer-newsletter-title">Stay Ahead in Your <span>Coding Journey.</span></h3>
              <p>Get coding tips, learning resources and platform updates.</p>
            </div>
            <Send className="cv-footer-reference-send" aria-hidden="true" />
          </div>
          <form className="cv-footer-newsletter-form" onSubmit={handleSubscribe}>
            <label className="cv-footer-sr-only" htmlFor="footer-newsletter-email">Email address</label>
            <div className="cv-footer-reference-input-wrap">
              <Mail size={20} aria-hidden="true" />
              <input id="footer-newsletter-email" type="email" name="email" autoComplete="email"
                placeholder="Enter your email address" value={email}
                onChange={(event) => { setEmail(event.target.value); setNotice("") }} required />
            </div>
            <button type="submit" className="cv-footer-subscribe">Subscribe <ArrowUp size={18} className="cv-footer-subscribe-arrow" /></button>
            <div className="cv-footer-reference-benefits">
              <span><Check aria-hidden="true" />Learning tips</span>
              <span><Check aria-hidden="true" />New courses</span>
              <span><Check aria-hidden="true" />Platform updates</span>
            </div>
            {notice && <p className="cv-footer-newsletter-notice" role="status">{notice}</p>}
          </form>
        </section>
      </div>

      <div className="cv-footer-reference-bottom">
        <p>© {year} <strong>KodingTree.</strong> All rights reserved.</p>
        <p className="cv-footer-made">Made with <Heart aria-label="love" /> for developers.</p>
        <button type="button" className="cv-footer-backtop" onClick={() => window.scrollTo({ top: 0, behavior: "smooth" })} aria-label="Back to top">
          <ArrowUp aria-hidden="true" />
        </button>
      </div>
    </footer>
  )
}

export default Footer
