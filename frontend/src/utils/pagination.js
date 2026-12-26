export const DEFAULT_MAX_PAGE_SIZE = 50

export function clampPageSize(size, fallback = 20, maxSize = DEFAULT_MAX_PAGE_SIZE) {
  const numeric = Number(size)
  if (!Number.isFinite(numeric) || numeric <= 0) {
    return Math.max(1, Math.min(fallback, maxSize))
  }
  return Math.max(1, Math.min(Math.floor(numeric), maxSize))
}

export function paginateItems(items, page = 0, pageSize = 20, maxSize = DEFAULT_MAX_PAGE_SIZE) {
  const list = Array.isArray(items) ? items : []
  const size = clampPageSize(pageSize, 20, maxSize)
  const total = list.length
  const totalPages = total === 0 ? 0 : Math.ceil(total / size)
  const rawPage = Number.isFinite(Number(page)) ? Math.floor(Number(page)) : 0
  const safePage = totalPages === 0 ? 0 : Math.max(0, Math.min(rawPage, totalPages - 1))
  const start = safePage * size
  const end = Math.min(start + size, total)

  return {
    items: list.slice(start, end),
    page: safePage,
    size,
    total,
    totalPages,
  }
}
