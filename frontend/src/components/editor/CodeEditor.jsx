import { Suspense, lazy, memo, useCallback, useMemo } from "react"

const MonacoEditor = lazy(() => import("@monaco-editor/react"))

const defaultOptions = {
  minimap: { enabled: false },
  fontSize: 14,
  automaticLayout: true,
  scrollBeyondLastLine: false,
  wordWrap: "on",
  padding: { top: 12 },
  tabSize: 4,
}

function EditorSkeleton({ height = "100%" }) {
  return (
    <div
      style={{ height }}
      className="flex min-h-[220px] w-full flex-col gap-2.5 bg-[#0C2419]/95 p-4"
      role="status"
      aria-label="Loading code editor"
    >
      <div className="h-3.5 w-44 rounded bg-emerald-400/15 animate-pulse" />
      <div className="h-3.5 w-72 rounded bg-emerald-400/10 animate-pulse" />
      <div className="h-3.5 w-60 rounded bg-emerald-400/10 animate-pulse" />
      <div className="h-3.5 w-36 rounded bg-emerald-400/10 animate-pulse" />
    </div>
  )
}

function CodeEditor({
  value,
  onChange,
  theme = "vs-dark",
  language = "java",
  height = "100%",
  onMount,
  options = {},
}) {
  const handleChange = useCallback(
    (newValue) => onChange?.(newValue ?? ""),
    [onChange],
  )

  const mergedOptions = useMemo(
    () => ({
      ...defaultOptions,
      ...options,
      minimap: {
        ...defaultOptions.minimap,
        ...options.minimap,
      },
      padding: {
        ...defaultOptions.padding,
        ...options.padding,
      },
    }),
    [options],
  )

  return (
    <Suspense fallback={<EditorSkeleton height={height} />}>
      <MonacoEditor
        height={height}
        language={language}
        theme={theme}
        value={value}
        onChange={handleChange}
        onMount={onMount}
        options={mergedOptions}
      />
    </Suspense>
  )
}

export default memo(CodeEditor)
