import { Component, Suspense, lazy, useCallback, useState } from "react"
import KnowledgeTreeFallback from "./KnowledgeTreeFallback"
import "../../styles/knowledge-tree.css"

const LazyKnowledgeTree3D = lazy(() => import("./KnowledgeTree3D"))

function canUseWebGL() {
  if (typeof window === "undefined" || typeof document === "undefined") return false
  if (
    typeof window.WebGLRenderingContext === "undefined" &&
    typeof window.WebGL2RenderingContext === "undefined"
  ) {
    return false
  }
  try {
    const canvas = document.createElement("canvas")
    return Boolean(
      canvas.getContext("webgl2") ||
        canvas.getContext("webgl") ||
        canvas.getContext("experimental-webgl")
    )
  } catch {
    return false
  }
}

/** Catches WebGL scene failures (including a lazy-chunk import failure). */
class SceneErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { failed: false }
  }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  componentDidCatch() {
    this.props.onError?.()
  }

  render() {
    return this.state.failed ? null : this.props.children
  }
}

/**
 * Hero knowledge-tree showcase. Renders the lazy Three.js scene when WebGL is
 * available and falls back to the original layered SVG illustration otherwise.
 */
export default function KnowledgeTreeStage({ className = "" }) {
  const [webglAvailable] = useState(canUseWebGL)
  const [sceneFailed, setSceneFailed] = useState(false)
  const [ready, setReady] = useState(false)

  const handleReady = useCallback(() => setReady(true), [])
  const handleError = useCallback(() => setSceneFailed(true), [])

  const use3d = webglAvailable && !sceneFailed

  return (
    <div
      className={`kt-stage ${use3d ? "kt-stage--3d" : "kt-stage--fallback"} ${
        use3d && ready ? "is-ready" : ""
      } ${className}`.trim()}
      aria-hidden="true"
    >
      <div className="kt-stage-backdrop" />
      {use3d ? (
        <>
          <SceneErrorBoundary onError={handleError}>
            <Suspense fallback={null}>
              <LazyKnowledgeTree3D onReady={handleReady} onError={handleError} />
            </Suspense>
          </SceneErrorBoundary>
          {!ready ? (
            <div className="kt-stage-loading">
              <span className="kt-stage-spinner" />
              <span className="kt-stage-loading-text">Growing your knowledge tree…</span>
            </div>
          ) : null}
        </>
      ) : (
        <div className="kt-fallback-wrap">
          <KnowledgeTreeFallback />
        </div>
      )}
    </div>
  )
}
