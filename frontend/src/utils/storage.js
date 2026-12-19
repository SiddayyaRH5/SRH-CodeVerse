// Safe wrapper around window.localStorage for sandboxed iframes, strict
// privacy modes, or quota-exceeded browsers where direct access throws.
const memoryFallback = new Map()

function getStorage() {
  try {
    if (typeof window === "undefined") return null
    return window.localStorage ?? null
  } catch {
    return null
  }
}

export function safeGetItem(key) {
  const storage = getStorage()
  if (storage) {
    try {
      return storage.getItem(key)
    } catch {
      // Fall through to in-memory fallback.
    }
  }
  return memoryFallback.has(key) ? memoryFallback.get(key) : null
}

export function safeSetItem(key, value) {
  const stringValue = String(value)
  const storage = getStorage()
  if (storage) {
    try {
      storage.setItem(key, stringValue)
      return
    } catch {
      // Fall through to in-memory fallback.
    }
  }
  memoryFallback.set(key, stringValue)
}

export function safeRemoveItem(key) {
  const storage = getStorage()
  if (storage) {
    try {
      storage.removeItem(key)
    } catch {
      // Ignore storage removal errors.
    }
  }
  memoryFallback.delete(key)
}
