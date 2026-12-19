import { useEffect, useRef, useState } from "react"
import { Link } from "react-router-dom"
import {
  ArrowUp, BookOpen, BriefcaseBusiness, CalendarDays, Code2, ExternalLink,
  GitBranch, HelpCircle, Instagram, Library, Linkedin, Mail, MapPin,
  MessageCircle, Mic2, Phone, Route, Send, ShieldCheck, Trophy, Youtube,
} from "lucide-react"

const exploreLinks = [
  { label: "Home", to: "/", icon: BookOpen },
  { label: "Courses", to: "/courses", icon: Library },
  { label: "Practice", to: "/problems", icon: Code2 },
  { label: "Coding Problems", to: "/problems", icon: Code2 },
  { label: "Live Arena", to: "/live-coding", icon: Mic2 },
  { label: "Projects", to: "/playground", icon: Route },
]

const communityLinks = [
  { label: "Community Updates", to: "/announcements", icon: MessageCircle },
  { label: "Discussion & Study Hub", to: "/study-hub", icon: Library },
  { label: "Leaderboard", to: "/leaderboard", icon: Trophy },
  { label: "Events & Calendar", to: "/calendar", icon: CalendarDays },
  { label: "Jobs & Internships", to: "/jobs", icon: BriefcaseBusiness },
  { label: "Interview Preparation", to: "/interview-arena", icon: Mic2 },
]

const supportLinks = [
  { label: "About KodingTree", href: "mailto:siddusrh@gmail.com?subject=About%20KodingTree", icon: HelpCircle },
  { label: "Contact Us", href: "mailto:siddusrh@gmail.com", icon: Mail },
  { label: "Help Center", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20Support", icon: HelpCircle },
  { label: "FAQs", href: "mailto:siddusrh@gmail.com?subject=KodingTree%20FAQs", icon: HelpCircle },
  { label: "Privacy Policy", href: "mailto:siddusrh@gmail.com?subject=Privacy%20Policy%20Request", icon: ShieldCheck },
  { label: "Terms & Conditions", href: "mailto:siddusrh@gmail.com?subject=Terms%20and%20Conditions%20Request", icon: ShieldCheck },
]

const socialLinks = [
  { label: "LinkedIn", href: "https://www.linkedin.com/in/siddayyahiremath/", icon: Linkedin },
  { label: "GitHub", href: "https://github.com/SiddayyaRH5", icon: GitBranch },
  { label: "WhatsApp", href: "https://wa.me/918088285205", icon: MessageCircle },
  { label: "Telegram", href: "https://t.me/siddusrh", icon: Send },
]

function Footer() {
  const year = new Date().getFullYear()
  const footerRef = useRef(null)
  const [visible, setVisible] = useState(false)
  const [showTop, setShowTop] = useState(false)
  const [newsletterEmail, setNewsletterEmail] = useState("")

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
      { threshold: 0.08 },
    )
    observer.observe(node)
    return () => observer.disconnect()
  }, [])

  useEffect(() => {
    const update = () => setShowTop(window.scrollY > 420)
    update()
    window.addEventListener("scroll", update, { passive: true })
    return () => window.removeEventListener("scroll", update)
  }, [])

  const handleNewsletter = (event) => {
    event.preventDefault()
    const email = newsletterEmail.trim()
    if (!email) return
    const subject = encodeURIComponent("KodingTree learning updates")
    const body = encodeURIComponent(`Please add this email to the KodingTree updates contact list if a newsletter service is available: ${email}`)
    window.location.href = `mailto:siddusrh@gmail.com?subject=${subject}&body=${body}`
  }

  return (
    <footer ref={footerRef} className={`cv-footer cv-footer-reveal ${visible ? "is-visible" : ""}`} id="footer">
      <div className="cv-footer-inner">
        <section className="cv-footer-brand-column" aria-label="KodingTree">
          <Link to="/" className="cv-footer-brand" aria-label="KodingTree home">
            <img
              src="/koding-tree-logo.webp"
              alt="Koding Tree — Software Training and Placement Institute"
              className="cv-footer-logo"
              loading="lazy"
            />
          </Link>
          <p className="cv-footer-tagline">Learn. <span>Practice.</span> Build.</p>
          <p className="cv-footer-description">
            Empowering developers with interactive learning, practical coding challenges and real-world projects.
          </p>
          <nav className="cv-footer-socials" aria-label="Social media">
            {socialLinks.map(({ label, href, icon: Icon }) => (
              <a key={label} href={href} target="_blank" rel="noopener noreferrer" aria-label={label} title={label}>
                <Icon size={17} strokeWidth={1.9} aria-hidden="true" />
                <span>{label}</span>
                <ExternalLink className="cv-footer-social-external" size={11} aria-hidden="true" />
              </a>
            ))}
          </nav>
          <div className="cv-footer-location"><MapPin size={15} aria-hidden="true" /> Bangalore, India</div>
        </section>

        <nav className="cv-footer-column" aria-label="Explore">
          <h3>Explore</h3>
          {exploreLinks.map(({ label, to, icon: Icon }) => (
            <Link key={label} to={to}><Icon size={15} aria-hidden="true" /><span>{label}</span></Link>
          ))}
        </nav>

        <nav className="cv-footer-column" aria-label="Community">
          <h3>Community</h3>
          {communityLinks.map(({ label, to, icon: Icon }) => (
            <Link key={label} to={to}><Icon size={15} aria-hidden="true" /><span>{label}</span></Link>
          ))}
        </nav>

        <nav className="cv-footer-column" aria-label="Support">
          <h3>Support</h3>
          {supportLinks.map(({ label, href, icon: Icon }) => (
            <a key={label} href={href}><Icon size={15} aria-hidden="true" /><span>{label}</span></a>
          ))}
          <a href="tel:+918088285205"><Phone size={15} aria-hidden="true" /><span>+91 8088285205</span></a>
        </nav>
      </div>

      <section className="cv-footer-newsletter" aria-labelledby="cv-footer-newsletter-title">
        <div className="cv-footer-newsletter-copy">
          <span className="cv-footer-eyebrow">THE KODINGTREE UPDATE</span>
          <h2 id="cv-footer-newsletter-title">Stay Ahead in Your Coding Journey.</h2>
          <p>Get coding tips, learning resources and platform updates.</p>
        </div>
        <form className="cv-footer-newsletter-form" onSubmit={handleNewsletter}>
          <label className="cv-footer-sr-only" htmlFor="cv-footer-email">Your email address</label>
          <input
            id="cv-footer-email"
            type="email"
            autoComplete="email"
            required
            value={newsletterEmail}
            onChange={(event) => setNewsletterEmail(event.target.value)}
            placeholder="Enter your email address"
          />
          <button type="submit"><span>Contact to Subscribe</span><Send size={16} aria-hidden="true" /></button>
          <p className="cv-footer-newsletter-note">Newsletter sign-up is not connected yet. This opens an email request; it does not automatically subscribe you.</p>
        </form>
      </section>

      <div className="cv-footer-bottom">
        <p>© {year} KodingTree. All rights reserved.</p>
        <p className="cv-footer-made">Made with <span aria-label="love">♥</span> for developers.</p>
        <button
          type="button"
          className={`cv-footer-back-to-top ${showTop ? "is-visible" : ""}`}
          onClick={() => window.scrollTo({ top: 0, behavior: "smooth" })}
          aria-label="Back to top"
          tabIndex={showTop ? 0 : -1}
        >
          <ArrowUp size={16} aria-hidden="true" /><span>Back to top</span>
        </button>
      </div>
    </footer>
  )
}

export default Footer
