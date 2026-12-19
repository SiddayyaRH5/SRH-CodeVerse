import { Link } from "react-router-dom"
import { BookOpen, Code2, Layers, Target, Users } from "lucide-react"

const PLATFORM_SECTIONS = [
  { id: "courses", label: "Courses", to: "/courses", Icon: BookOpen },
  { id: "practice", label: "Practice", to: "/problems", Icon: Code2 },
  { id: "challenges", label: "Challenges", to: "/live-coding", Icon: Target },
  { id: "projects", label: "Projects", to: "/playground", Icon: Layers },
  { id: "community", label: "Community", to: "/announcements", Icon: Users },
]

/**
 * Futuristic circular 3D green metallic/glass learning platform anchored
 * beneath the Knowledge Tree roots with five interactive curved panels.
 */
export default function LearningPlatform3D() {
  return (
    <div className="kt-pedestal-wrap" aria-label="KodingTree learning ecosystem">
      {/* Concentric outer glowing floor rings */}
      <div className="kt-pedestal-floor-glow" aria-hidden="true" />
      <div className="kt-pedestal-ring kt-pedestal-ring--outer" aria-hidden="true" />
      <div className="kt-pedestal-ring kt-pedestal-ring--inner" aria-hidden="true" />

      {/* 3D circular deck and curved glass wall */}
      <div className="kt-pedestal-shell">
        <div className="kt-pedestal-deck" aria-hidden="true" />
        <nav className="kt-pedestal-panels" aria-label="Core platform sections">
          {PLATFORM_SECTIONS.map(({ id, label, to, Icon }, idx) => (
            <Link
              key={id}
              to={to}
              className={`kt-pedestal-panel kt-pedestal-panel--${idx}`}
            >
              <span className="kt-pedestal-panel-icon" aria-hidden="true">
                <Icon size={20} strokeWidth={2.2} />
              </span>
              <span className="kt-pedestal-panel-label">{label}</span>
            </Link>
          ))}
        </nav>
        <div className="kt-pedestal-lip" aria-hidden="true" />
      </div>
    </div>
  )
}
