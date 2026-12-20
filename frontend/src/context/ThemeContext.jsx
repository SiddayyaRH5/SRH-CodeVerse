import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react"
import { safeGetItem, safeSetItem } from "../utils/storage"

const ThemeContext = createContext(null)

function getInitialTheme() {
  const saved = safeGetItem("srh-codeverse-theme")
  if (saved === "light" || saved === "dark") return saved
  try {
    return typeof window !== "undefined" && window.matchMedia?.("(prefers-color-scheme: dark)")?.matches
      ? "dark"
      : "light"
  } catch {
    return "light"
  }
}

export function ThemeProvider({ children }) {
  const [theme, setTheme] = useState(getInitialTheme)

  useEffect(() => {
    document.documentElement.dataset.theme = theme
    document.documentElement.style.colorScheme = theme
    safeSetItem("srh-codeverse-theme", theme)
  }, [theme])

  const toggleTheme = useCallback(() => {
    setTheme((current) => (current === "dark" ? "light" : "dark"))
  }, [])

  const value = useMemo(() => ({ theme, toggleTheme }), [theme, toggleTheme])

  return <ThemeContext.Provider value={value}>{children}</ThemeContext.Provider>
}

export function useTheme() {
  return useContext(ThemeContext)
}
