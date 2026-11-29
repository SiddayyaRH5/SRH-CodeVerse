import { useId } from "react"

/**
 * AI Code Mentor identity: a large four-point intelligence star with a bright
 * core and three orbiting sparks. Pure SVG, transparent background, no external
 * icon dependency. Unique gradient IDs keep multiple instances crisp.
 */
export default function MentorIdentity({ size = 24, className = "" }) {
  const uid = useId().replace(/:/g, "")
  const gradientId = `cv-mentor-star-${uid}`
  const coreId = `cv-mentor-core-${uid}`
  const glowId = `cv-mentor-glow-${uid}`

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 48 48"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={className}
      aria-hidden="true"
      focusable="false"
      shapeRendering="geometricPrecision"
    >
      <defs>
        <linearGradient id={gradientId} x1="6" y1="6" x2="42" y2="42" gradientUnits="userSpaceOnUse">
          <stop stopColor="#7dd3fc" />
          <stop offset="0.35" stopColor="#22d3ee" />
          <stop offset="0.7" stopColor="#3b82f6" />
          <stop offset="1" stopColor="#8b5cf6" />
        </linearGradient>
        <radialGradient id={coreId} cx="0" cy="0" r="1" gradientTransform="translate(24 24) scale(5)" gradientUnits="userSpaceOnUse">
          <stop stopColor="#ffffff" />
          <stop offset="0.55" stopColor="#e0f2fe" />
          <stop offset="1" stopColor="#38bdf8" stopOpacity="0" />
        </radialGradient>
        <filter id={glowId} x="-40%" y="-40%" width="180%" height="180%">
          <feGaussianBlur stdDeviation="1.1" result="blur" />
          <feMerge>
            <feMergeNode in="blur" />
            <feMergeNode in="SourceGraphic" />
          </feMerge>
        </filter>
      </defs>

      {/* Large, simple four-point intelligence star */}
      <path
        d="M24 3 C26.4 15.6 32.4 21.6 45 24 C32.4 26.4 26.4 32.4 24 45 C21.6 32.4 15.6 26.4 3 24 C15.6 21.6 21.6 15.6 24 3 Z"
        fill={`url(#${gradientId})`}
        filter={`url(#${glowId})`}
      />

      {/* Bright central core */}
      <circle cx="24" cy="24" r="4.2" fill={`url(#${coreId})`} />
      <circle cx="24" cy="24" r="2" fill="#ffffff" opacity="0.96" />

      {/* Orbiting sparks — kept large enough to read at small sizes */}
      <path
        d="M39 5 C39.8 8.2 41.8 10.2 45 11 C41.8 11.8 39.8 13.8 39 17 C38.2 13.8 36.2 11.8 33 11 C36.2 10.2 38.2 8.2 39 5 Z"
        fill={`url(#${gradientId})`}
        opacity="0.95"
      />
      <path
        d="M8 32 C8.7 35 10.7 37 14 38 C10.7 38.7 8.7 40.7 8 44 C7.3 40.7 5.3 38.7 2 38 C5.3 37 7.3 35 8 32 Z"
        fill={`url(#${gradientId})`}
        opacity="0.9"
      />
      <circle cx="40" cy="40" r="2.6" fill="#a5f3fc" opacity="0.9" />
    </svg>
  )
}
