/**
 * Applies a boolean optimistic UI update, awaits the server mutation,
 * reconciles with the authoritative response value, and rolls back on failure.
 */
export async function runOptimisticToggle({
  currentValue,
  request,
  apply,
  extractValue = (response) => Boolean(response?.data?.bookmarked),
}) {
  const previous = Boolean(currentValue)
  const optimistic = !previous
  apply(optimistic)

  try {
    const response = await request()
    const confirmed = extractValue(response)
    apply(confirmed)
    return { ok: true, value: confirmed }
  } catch (error) {
    apply(previous)
    return { ok: false, value: previous, error }
  }
}
