import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react"
import { useNavigate } from "react-router-dom"
import { clearCache } from "../utils/cache"
import { safeGetItem, safeRemoveItem, safeSetItem } from "../utils/storage"
import { setUnauthorizedHandler } from "../api/axiosInstance"

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const navigate = useNavigate()

  useEffect(() => {
    const token = safeGetItem("srhcodeverse_token")
    const username = safeGetItem("srhcodeverse_username")
    const role = safeGetItem("srhcodeverse_role")

    if (token && username && role) {
      setUser({ token, username, role })
    }
    setLoading(false)
  }, [])

  const login = useCallback((authResponse) => {
    clearCache()
    safeSetItem("srhcodeverse_token", authResponse.token)
    safeSetItem("srhcodeverse_username", authResponse.username)
    safeSetItem("srhcodeverse_role", authResponse.role)
    setUser(authResponse)
  }, [])

  const logout = useCallback(() => {
    safeRemoveItem("srhcodeverse_token")
    safeRemoveItem("srhcodeverse_username")
    safeRemoveItem("srhcodeverse_role")
    clearCache()
    setUser(null)
  }, [])

  // Keep the latest logout available without re-registering the handler.
  const logoutRef = useRef(logout)
  useEffect(() => {
    logoutRef.current = logout
  }, [logout])

  // Centralised handling for expired or invalid sessions. Reads pathname directly
  // so route navigation never re-renders AuthProvider and all useAuth() consumers.
  useEffect(() => {
    return setUnauthorizedHandler(() => {
      logoutRef.current()

      const pathname = typeof window !== "undefined" ? window.location.pathname : ""
      if (pathname === "/login" || pathname.startsWith("/oauth/callback")) return

      navigate("/login?reason=session-expired", { replace: true })
    })
  }, [navigate])

  const value = useMemo(
    () => ({ user, login, logout, loading }),
    [user, login, logout, loading],
  )

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  return useContext(AuthContext)
}
