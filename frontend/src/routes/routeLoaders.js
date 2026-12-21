// Centralized lazy route loaders with deduplicated prefetching on hover/focus.
// Keeps initial bundle light while making common navigations feel instant.

const prefetched = new Set()

const loaders = {
  "/courses": () => import("../pages/student/Courses"),
  "/problems": () => import("../pages/student/Problems"),
  "/jobs": () => import("../pages/jobs/Jobs"),
  "/live-coding": () => import("../pages/student/LiveCodingArena"),
  "/interview-arena": () => import("../pages/student/InterviewArena"),
  "/learning-path": () => import("../pages/student/LearningPath"),
  "/analytics": () => import("../pages/student/Analytics"),
  "/roadmap": () => import("../pages/student/Roadmap"),
  "/certificates": () => import("../pages/student/Certificates"),
  "/leaderboard": () => import("../pages/student/Leaderboard"),
  "/dashboard": () => import("../pages/student/Dashboard"),
  "/trainer/dashboard": () => import("../pages/trainer/TrainerDashboard"),
  "/my-submissions": () => import("../pages/student/MySubmissions"),
  "/notifications": () => import("../pages/student/Notifications"),
  "/login": () => import("../pages/student/Login"),
  "/register": () => import("../pages/student/Register"),
  "/forgot-password": () => import("../pages/student/ForgotPassword"),
  "/profile": () => import("../pages/student/Profile"),
  "/settings": () => import("../pages/student/Settings"),
  "/playground": () => import("../pages/student/Playground"),
  "/study-hub": () => import("../pages/student/StudyHub"),
  "/announcements": () => import("../pages/student/Announcements"),
  "/calendar": () => import("../pages/student/Calendar"),
  "/admin/dashboard": () => import("../pages/admin/AdminDashboard"),
  "/admin/analytics": () => import("../pages/admin/AdminAnalytics"),
  "/admin/students": () => import("../pages/admin/AdminStudents"),
  "/admin/trainers": () => import("../pages/admin/AdminTrainers"),
  "/admin/courses": () => import("../pages/admin/AdminCourses"),
  "/admin/categories": () => import("../pages/admin/AdminCategories"),
  "/admin/companies": () => import("../pages/admin/AdminCompanies"),
  "/admin/announcements": () => import("../pages/admin/AdminAnnouncements"),
  "/admin/audit-logs": () => import("../pages/admin/AdminAuditLogs"),
  "/admin/settings": () => import("../pages/admin/AdminSettings"),
  "/trainer/jobs": () => import("../pages/trainer/TrainerJobs"),
  "/trainer/accept-invite": () => import("../pages/trainer/TrainerAcceptInvite"),
}

export function getRouteLoader(path) {
  return loaders[path] || null
}

/**
 * Prefetches a single route chunk once. Safe to call from hover/focus handlers.
 * Silently ignores network failures because React.lazy retries on navigation.
 */
export function prefetchRoute(path) {
  if (!path || prefetched.has(path)) return
  const loader = loaders[path]
  if (!loader) return
  // Respect data-saver mode so mobile users on metered connections aren't charged.
  if (typeof navigator !== "undefined" && navigator.connection?.saveData) return
  prefetched.add(path)
  loader().catch(() => {
    prefetched.delete(path)
  })
}
