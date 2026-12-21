import { describe, it, expect } from "vitest"
import { parseSafeVideoEmbed, isSafeHttpUrl } from "./VideoEmbedPreview"

describe("VideoEmbedPreview URL validation", () => {
  it("parses standard YouTube watch URLs safely", () => {
    const res = parseSafeVideoEmbed("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
    expect(res.valid).toBe(true)
    expect(res.provider).toBe("YOUTUBE")
    expect(res.embedUrl).toBe("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ")
  })

  it("parses youtu.be short URLs", () => {
    const res = parseSafeVideoEmbed("https://youtu.be/abc123XYZ_-")
    expect(res.valid).toBe(true)
    expect(res.provider).toBe("YOUTUBE")
  })

  it("parses Vimeo URLs", () => {
    const res = parseSafeVideoEmbed("https://vimeo.com/123456789")
    expect(res.valid).toBe(true)
    expect(res.provider).toBe("VIMEO")
    expect(res.embedUrl).toBe("https://player.vimeo.com/video/123456789")
  })

  it("accepts direct HTTPS video URLs", () => {
    const res = parseSafeVideoEmbed("https://cdn.example.com/videos/intro.mp4")
    expect(res.valid).toBe(true)
    expect(res.provider).toBe("DIRECT")
  })

  it("blocks javascript:, data:, userinfo, loopback, link-local, and localhost URLs", () => {
    expect(parseSafeVideoEmbed("javascript:alert(1)").valid).toBe(false)
    expect(parseSafeVideoEmbed("data:text/html,<script>alert(1)</script>").valid).toBe(false)
    expect(parseSafeVideoEmbed("https://user:pass@cdn.example.com/video.mp4").valid).toBe(false)
    expect(parseSafeVideoEmbed("http://localhost:8080/internal.mp4").valid).toBe(false)
    expect(parseSafeVideoEmbed("http://app.localhost/internal.mp4").valid).toBe(false)
    expect(parseSafeVideoEmbed("http://127.0.0.1/secret.mp4").valid).toBe(false)
    expect(parseSafeVideoEmbed("http://127.0.0.2/secret.mp4").valid).toBe(false)
    expect(parseSafeVideoEmbed("http://169.254.169.254/latest/meta-data/").valid).toBe(false)
    expect(parseSafeVideoEmbed("http://[::1]:8080/secret.mp4").valid).toBe(false)
  })

  it("does not treat spoofed provider hostnames as YouTube or Vimeo embeds", () => {
    const spoofYt = parseSafeVideoEmbed("https://evil-youtube.com/watch?v=dQw4w9WgXcQ")
    expect(spoofYt.provider).toBe("DIRECT")
    const spoofVimeo = parseSafeVideoEmbed("https://notvimeo.com/123456789")
    expect(spoofVimeo.provider).toBe("DIRECT")
  })

  it("validates external http/https links with isSafeHttpUrl", () => {
    expect(isSafeHttpUrl("https://kodingtree.com")).toBe(true)
    expect(isSafeHttpUrl("http://example.com")).toBe(true)
    expect(isSafeHttpUrl("javascript:void(0)")).toBe(false)
    expect(isSafeHttpUrl("not-a-url")).toBe(false)
  })
})
