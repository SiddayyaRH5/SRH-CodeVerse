import { Suspense, lazy, useState } from "react"
import { useAuth } from "../../context/AuthContext"
import { STUDENT_AND_TRAINER_ROLES } from "../../utils/roles"
import MentorIdentity from "./MentorIdentity"

const loadMentorDrawer = () => import("./AIMentorDrawer")
const LazyAIMentorDrawer = lazy(loadMentorDrawer)

function prefetchMentor() {
  if (typeof navigator !== "undefined" && navigator.connection?.saveData) return
  loadMentorDrawer().catch(() => {})
}

/**
 * Lightweight shell mounted inside PageLayout so AIMentorDrawer, its markdown
 * renderer, and its API helpers stay out of the initial bundle until opened.
 * Matches backend /api/ai/mentor/** policy: STUDENT and TRAINER only.
 */
export default function AIMentorLazy() {
  const { user } = useAuth()
  const [activated, setActivated] = useState(false)

  if (!user || !STUDENT_AND_TRAINER_ROLES.includes(user.role)) return null

  if (activated) {
    return (
      <Suspense
        fallback={
          <button
            type="button"
            disabled
            aria-label="Opening AI Code Mentor"
            className="cv-mentor-fab"
          >
            <MentorIdentity size={32} />
            <span className="cv-mentor-fab-dot" aria-hidden="true" />
          </button>
        }
      >
        <LazyAIMentorDrawer defaultOpen />
      </Suspense>
    )
  }

  return (
    <button
      type="button"
      onClick={() => setActivated(true)}
      onMouseEnter={prefetchMentor}
      onFocus={prefetchMentor}
      aria-label="Open AI Code Mentor"
      title="AI Code Mentor"
      aria-expanded="false"
      className="cv-mentor-fab"
    >
      <MentorIdentity size={32} />
      <span className="cv-mentor-fab-dot" aria-hidden="true" />
    </button>
  )
}
