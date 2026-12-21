/**
 * Safe video preview component for YouTube, Vimeo, and direct HTTPS/HTTP media URLs.
 * Rejects unsafe schemes (javascript:, data:, blob:, etc.) and never uses dangerouslySetInnerHTML.
 */
export function parseSafeVideoEmbed(rawUrl) {
  if (!rawUrl || typeof rawUrl !== "string") return { valid: false, reason: "empty" }
  const trimmed = rawUrl.trim()
  if (!trimmed) return { valid: false, reason: "empty" }

  let parsed
  try {
    parsed = new URL(trimmed)
  } catch {
    return { valid: false, reason: "invalid" }
  }

  if (parsed.protocol !== "https:" && parsed.protocol !== "http:") {
    return { valid: false, reason: "unsafe_scheme" }
  }

  if (parsed.username || parsed.password) {
    return { valid: false, reason: "blocked_userinfo" }
  }

  const host = parsed.hostname.toLowerCase().replace(/^\[|\]$/g, "")
  if (
    host === "localhost" ||
    host.endsWith(".localhost") ||
    host === "127.0.0.1" ||
    host.startsWith("127.") ||
    host.startsWith("169.254.") ||
    host === "::1" ||
    host === "0:0:0:0:0:0:0:1" ||
    host.startsWith("fc") ||
    host.startsWith("fd") ||
    host.startsWith("fe80:") ||
    host.endsWith(".local")
  ) {
    return { valid: false, reason: "blocked_host" }
  }

  if (host === "youtu.be") {
    const id = parsed.pathname.replace(/^\//, "").split("/")[0]
    if (/^[a-zA-Z0-9_-]{6,20}$/.test(id)) {
      return {
        valid: true,
        provider: "YOUTUBE",
        embedUrl: `https://www.youtube-nocookie.com/embed/${id}`,
        originalUrl: parsed.href,
      }
    }
  }

  if (host === "youtube.com" || host === "www.youtube.com" || host === "m.youtube.com") {
    const v = parsed.searchParams.get("v")
    const embedMatch = parsed.pathname.match(/^\/(embed|shorts)\/([a-zA-Z0-9_-]{6,20})/)
    const id = v || (embedMatch ? embedMatch[2] : "")
    if (/^[a-zA-Z0-9_-]{6,20}$/.test(id)) {
      return {
        valid: true,
        provider: "YOUTUBE",
        embedUrl: `https://www.youtube-nocookie.com/embed/${id}`,
        originalUrl: parsed.href,
      }
    }
  }

  if (host === "vimeo.com" || host === "www.vimeo.com" || host === "player.vimeo.com") {
    const match = parsed.pathname.match(/(\d{6,15})/)
    if (match) {
      return {
        valid: true,
        provider: "VIMEO",
        embedUrl: `https://player.vimeo.com/video/${match[1]}`,
        originalUrl: parsed.href,
      }
    }
  }

  return {
    valid: true,
    provider: "DIRECT",
    embedUrl: parsed.href,
    originalUrl: parsed.href,
  }
}

export function isSafeHttpUrl(rawUrl) {
  if (!rawUrl || typeof rawUrl !== "string") return false
  try {
    const parsed = new URL(rawUrl.trim())
    return parsed.protocol === "https:" || parsed.protocol === "http:"
  } catch {
    return false
  }
}

export default function VideoEmbedPreview({ url, title = "Lesson video", className = "" }) {
  const info = parseSafeVideoEmbed(url)

  if (!info.valid) {
    if (info.reason === "empty") return null
    return (
      <div
        className={`rounded-xl border border-amber-500/40 bg-amber-500/10 px-4 py-3 text-xs text-amber-700 dark:text-amber-300 ${className}`}
      >
        This video URL could not be previewed safely. Use a valid https:// YouTube, Vimeo, or direct media URL.
      </div>
    )
  }

  if (info.provider === "YOUTUBE" || info.provider === "VIMEO") {
    return (
      <div className={`overflow-hidden rounded-xl border border-[var(--cv-border)] bg-black ${className}`}>
        <div className="aspect-video w-full">
          <iframe
            src={info.embedUrl}
            title={title}
            className="h-full w-full"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
            allowFullScreen
            referrerPolicy="strict-origin-when-cross-origin"
            sandbox="allow-scripts allow-same-origin allow-presentation allow-popups"
          />
        </div>
      </div>
    )
  }

  return (
    <div className={`overflow-hidden rounded-xl border border-[var(--cv-border)] bg-black ${className}`}>
      <video
        src={info.embedUrl}
        controls
        preload="metadata"
        className="aspect-video w-full"
        title={title}
      >
        Your browser does not support embedded video playback.
      </video>
    </div>
  )
}
