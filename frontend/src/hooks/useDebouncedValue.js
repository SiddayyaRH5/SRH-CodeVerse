import { useEffect, useState } from "react"

/**
 * Returns a debounced copy of `value` after `delayMs` milliseconds of inactivity.
 * Keeps typing responsive while avoiding redundant filtering or API calls.
 */
export function useDebouncedValue(value, delayMs = 350) {
  const [debouncedValue, setDebouncedValue] = useState(value)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedValue(value)
    }, delayMs)

    return () => window.clearTimeout(timer)
  }, [value, delayMs])

  return debouncedValue
}

export default useDebouncedValue
