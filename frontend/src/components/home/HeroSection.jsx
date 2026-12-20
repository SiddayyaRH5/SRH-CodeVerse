import { Link } from "react-router-dom"
import { ArrowRight, Rocket } from "lucide-react"
import { useTheme } from "../../context/ThemeContext"
import "../../styles/knowledge-tree.css"

function HeroWaves() {
  return (
    <svg
      className="kt-hero-waves"
      viewBox="0 0 1440 240"
      fill="none"
      preserveAspectRatio="none"
      aria-hidden="true"
    >
      <path
        d="M0 164 C 240 206, 460 112, 740 120 C 1020 128, 1210 68, 1440 44 L1440 240 L0 240 Z"
        fill="#d1fae5"
        fillOpacity="0.54"
      />
      <path
        d="M0 186 C 300 132, 540 204, 860 168 C 1140 136, 1290 124, 1440 108 L1440 240 L0 240 Z"
        fill="#bbf7d0"
        fillOpacity="0.34"
      />
      <path
        d="M0 208 C 280 226, 620 182, 980 202 C 1220 215, 1340 198, 1440 190 L1440 240 L0 240 Z"
        fill="#ecfdf5"
        fillOpacity="0.55"
      />
    </svg>
  )
}

/**
 * KodingTree homepage hero matching the reference layout: bold copy with an
 * italic gradient-underlined "Future." and pill CTAs on the left, paired with
 * the glowing cropped knowledge tree illustration on the right.
 */
export default function HeroSection({ user, dashboard }) {
  const { theme } = useTheme()
  const isDark = theme === "dark"

  return (
    <section className="cv-hero kt-hero">
      <div className="kt-hero-glow kt-hero-glow--a" aria-hidden="true" />
      <div className="kt-hero-glow kt-hero-glow--b" aria-hidden="true" />
      <HeroWaves />

      <div className="kt-hero-grid max-w-[1440px] mx-auto w-full px-5 sm:px-8 lg:px-12">
        <div className="kt-hero-copy cv-reveal">
          <div className="kt-hero-pill">
            <Rocket size={13} strokeWidth={2.3} aria-hidden="true" />
            <span>Your Coding Journey Starts Here</span>
          </div>

          <h1 className="kt-hero-heading">
            Learn to Code.
            <br />
            Build Your
            <br />
            <span className="kt-future-wrap">
              <span className="kt-future-text">Future.</span>
              <svg
                className="kt-future-underline"
                viewBox="0 0 220 18"
                fill="none"
                aria-hidden="true"
              >
                <path
                  d="M4 13 C 58 4, 146 2, 216 9"
                  stroke="url(#ktFutureLine)"
                  strokeWidth="6"
                  strokeLinecap="round"
                />
                <defs>
                  <linearGradient
                    id="ktFutureLine"
                    x1="0"
                    y1="0"
                    x2="220"
                    y2="0"
                    gradientUnits="userSpaceOnUse"
                  >
                    <stop stopColor="#0B8A3C" />
                    <stop offset="0.55" stopColor="#16A34A" />
                    <stop offset="1" stopColor="#65D624" />
                  </linearGradient>
                </defs>
              </svg>
            </span>
          </h1>

          <p className="kt-hero-subtext">
            Interactive courses, coding challenges, real-world projects and a
            supportive community to help you become a better developer.
          </p>

          <div className="kt-hero-actions">
            <Link to={user ? dashboard : "/register"} className="kt-btn-primary">
              <span>{user ? "Open Dashboard" : "Start Learning"}</span>
              <ArrowRight size={17} strokeWidth={2.4} aria-hidden="true" />
            </Link>
            <Link to="/courses" className="kt-btn-secondary">
              <span>Explore Courses</span>
            </Link>
          </div>

          <div className="kt-hero-social">
            <div className="kt-avatars -space-x-2" aria-hidden="true">
              <span className="kt-avatar kt-avatar--1">R</span>
              <span className="kt-avatar kt-avatar--2">K</span>
              <span className="kt-avatar kt-avatar--3">A</span>
            </div>
            <span className="kt-social-divider" aria-hidden="true" />
            <div className="kt-hero-social-copy">
              <strong>10K+ Developers</strong>
              <p>are learning with Koding Tree</p>
            </div>
          </div>
        </div>

        <div className="kt-hero-visual">
          <div className="kt-hero-art-wrap">
            <div className="kt-hero-art-halo" aria-hidden="true" />
            <img
              src={
                isDark
                  ? "/assets/aistudio/kodingtree-hero-tree-dark.webp"
                  : "/assets/aistudio/kodingtree-hero-tree.webp"
              }
              alt="KodingTree glowing knowledge tree with coding symbol"
              width={1021}
              height={778}
              decoding="async"
              fetchPriority="high"
              className={`kt-hero-art-img kt-hero-crop-img ${isDark ? "kt-theme-dark-only" : "kt-theme-light-only"}`}
            />
          </div>
        </div>
      </div>
    </section>
  )
}
