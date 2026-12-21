import { Suspense, lazy, useEffect } from "react"
import { Routes, Route, useLocation } from "react-router-dom"
import PageLayout from "../components/layout/PageLayout"
import ProtectedRoute from "./ProtectedRoute"
// Workspace portal routes removed; Student/Trainer platform only.
import Landing from "../pages/student/Landing"
import NotFound from "../pages/student/NotFound"
import { getRouteLoader } from "./routeLoaders"

const ForgotPassword = lazy(getRouteLoader("/forgot-password"))
const MySubmissions = lazy(getRouteLoader("/my-submissions"))
const Notifications = lazy(getRouteLoader("/notifications"))
const CourseLessonDetail = lazy(() => import("../pages/student/CourseLessonDetail"))
const Login = lazy(getRouteLoader("/login"))
const OAuthCallback = lazy(() => import("../pages/student/OAuthCallback"))
const Register = lazy(getRouteLoader("/register"))
const Problems = lazy(getRouteLoader("/problems"))
const Dashboard = lazy(getRouteLoader("/dashboard"))
const TrainerDashboard = lazy(getRouteLoader("/trainer/dashboard"))
const TrainerProblems = lazy(() => import("../pages/trainer/TrainerProblems"))
const ProblemForm = lazy(() => import("../pages/trainer/ProblemForm"))
const ProblemDetail = lazy(() => import("../pages/student/ProblemDetail"))
const Leaderboard = lazy(getRouteLoader("/leaderboard"))
const Profile = lazy(getRouteLoader("/profile"))
const Settings = lazy(getRouteLoader("/settings"))
const Students = lazy(() => import("../pages/trainer/Students"))
const Achievements = lazy(() => import("../pages/student/Achievements"))
const StudentDetail = lazy(() => import("../pages/trainer/StudentDetail"))
const StudyHub = lazy(getRouteLoader("/study-hub"))
const InterviewArena = lazy(getRouteLoader("/interview-arena"))
const Roadmap = lazy(getRouteLoader("/roadmap"))
const Playground = lazy(getRouteLoader("/playground"))
const LiveCodingArena = lazy(getRouteLoader("/live-coding"))
const MockInterview = lazy(() => import("../pages/student/MockInterview"))
const Analytics = lazy(getRouteLoader("/analytics"))
const LearningPath = lazy(getRouteLoader("/learning-path"))
const CourseOverview = lazy(() => getRouteLoader("/learning-path")().then((m) => ({ default: m.CourseOverview })))
const LessonView = lazy(() => getRouteLoader("/learning-path")().then((m) => ({ default: m.LessonView })))
const Certificates = lazy(getRouteLoader("/certificates"))
const CertificateVerify = lazy(() => import("../pages/student/CertificateVerify"))
const Courses = lazy(getRouteLoader("/courses"))
const CourseDetail = lazy(() => import("../pages/student/CourseDetail"))
const CourseProblemDetail = lazy(() => import("../pages/student/CourseProblemDetail"))
const Announcements = lazy(getRouteLoader("/announcements"))
const Calendar = lazy(getRouteLoader("/calendar"))
const TrainerProfile = lazy(() => import("../pages/trainer/Profile"))
const TrainerCourses = lazy(() => import("../pages/trainer/TrainerCourses"))
const TrainerCourseForm = lazy(() => import("../pages/trainer/TrainerCourseForm"))
const CurriculumBuilder = lazy(() => import("../pages/trainer/CurriculumBuilder"))
const TrainerApplicationStatus = lazy(() => import("../pages/trainer/TrainerApplicationStatus"))
const TrainerApplicationsAdmin = lazy(() => import("../pages/trainer/TrainerApplicationsAdmin"))
const CourseStudents = lazy(() => import("../pages/trainer/CourseStudents"))
const StudentCourseProgress = lazy(() => import("../pages/trainer/StudentCourseProgress"))
const TrainerAssignments = lazy(() => import("../pages/trainer/TrainerAssignments"))
const AssignmentSubmissions = lazy(() => import("../pages/trainer/AssignmentSubmissions"))
const CourseAssignments = lazy(() => import("../pages/student/CourseAssignments"))
const TrainerAssessments = lazy(() => import("../pages/trainer/TrainerAssessments"))
const StudentAssessments = lazy(() => import("../pages/student/StudentAssessments"))
const Jobs = lazy(() => import("../pages/jobs/Jobs"))
const JobDetail = lazy(() => import("../pages/jobs/JobDetail"))
const JobApply = lazy(() => import("../pages/jobs/JobApply"))
const SavedJobs = lazy(() => import("../pages/jobs/SavedJobs"))
const CareerDashboard = lazy(() => import("../pages/jobs/CareerDashboard"))
const ResumeManager = lazy(() => import("../pages/jobs/ResumeManager"))
const CareerProfile = lazy(() => import("../pages/jobs/CareerProfile"))
const AdminJobs = lazy(() => import("../pages/admin/jobs/AdminJobs"))
const AdminJobForm = lazy(() => import("../pages/admin/jobs/AdminJobForm"))
const AdminApplications = lazy(() => import("../pages/admin/jobs/AdminApplications"))
const AdminJobIngestion = lazy(() => import("../pages/admin/jobs/AdminJobIngestion"))
const AdminDashboard = lazy(getRouteLoader("/admin/dashboard"))
const AdminAnalytics = lazy(getRouteLoader("/admin/analytics"))
const AdminStudents = lazy(getRouteLoader("/admin/students"))
const AdminTrainers = lazy(getRouteLoader("/admin/trainers"))
const AdminCourses = lazy(getRouteLoader("/admin/courses"))
const AdminCategories = lazy(getRouteLoader("/admin/categories"))
const AdminCompanies = lazy(getRouteLoader("/admin/companies"))
const AdminAnnouncements = lazy(getRouteLoader("/admin/announcements"))
const AdminAuditLogs = lazy(getRouteLoader("/admin/audit-logs"))
const AdminSettings = lazy(getRouteLoader("/admin/settings"))
const TrainerCourseContent = lazy(() => import("../pages/trainer/TrainerCourseContent"))
const TrainerCoursePreview = lazy(() => import("../pages/trainer/TrainerCoursePreview"))
const TrainerJobs = lazy(getRouteLoader("/trainer/jobs"))
const TrainerAcceptInvite = lazy(getRouteLoader("/trainer/accept-invite"))

const ADMIN_ROLES = ["ADMIN", "ORG_ADMIN", "SUPER_ADMIN"]
const TRAINER_AND_ADMIN_ROLES = ["TRAINER", "ADMIN", "ORG_ADMIN", "SUPER_ADMIN"]

function ScrollToTop() {
  const { pathname, hash } = useLocation()

  useEffect(() => {
    if (hash || typeof window === "undefined" || typeof window.scrollTo !== "function") return
    window.scrollTo({ top: 0, left: 0, behavior: "instant" in window ? "instant" : "auto" })
  }, [pathname, hash])

  return null
}

function RouteFallback() {
  return (
    <div
      className="max-w-[1280px] mx-auto w-full px-5 sm:px-8 py-10 min-h-[62vh]"
      role="status"
      aria-live="polite"
      aria-busy="true"
    >
      <div className="space-y-4">
        <div className="h-3.5 w-28 rounded-full bg-emerald-500/15 animate-pulse" />
        <div className="h-9 w-72 max-w-[75%] rounded-xl bg-[var(--cv-surface-2)] animate-pulse" />
        <div className="h-4 w-[520px] max-w-full rounded-lg bg-[var(--cv-surface-2)] animate-pulse" />
      </div>
      <div className="mt-8 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {[0, 1, 2].map((item) => (
          <div
            key={item}
            className="h-40 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] animate-pulse"
          />
        ))}
      </div>
      <span className="sr-only">Loading page...</span>
    </div>
  )
}

// Enterprise routes removed.
function AppRoutes() {
  return (
    <PageLayout>
      <ScrollToTop />
      <Suspense fallback={<RouteFallback />}>
        <Routes>
        {/* Enterprise routes removed. */}
        <Route path="/" element={<Landing />} />
        <Route path="/login" element={<Login />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/oauth/callback" element={<OAuthCallback />} />
        <Route path="/register" element={<Register />} />
        <Route path="/trainer/application" element={<TrainerApplicationStatus />} />
        <Route path="/trainer/accept-invite" element={<TrainerAcceptInvite />} />
        <Route
          path="/admin/trainer-applications"
          element={
            <ProtectedRoute allowedRoles={["ADMIN", "ORG_ADMIN", "SUPER_ADMIN"]}>
              <TrainerApplicationsAdmin />
            </ProtectedRoute>
          }
        />
        {/* Job portal (students + authorized admins). */}
        <Route path="/jobs" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><Jobs /></ProtectedRoute>} />
        <Route path="/jobs/:jobId" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><JobDetail /></ProtectedRoute>} />
        <Route path="/jobs/:jobId/apply" element={<ProtectedRoute allowedRoles={["STUDENT"]}><JobApply /></ProtectedRoute>} />
        <Route path="/saved-jobs" element={<ProtectedRoute allowedRoles={["STUDENT"]}><SavedJobs /></ProtectedRoute>} />
        <Route path="/dashboard/career" element={<ProtectedRoute allowedRoles={["STUDENT"]}><CareerDashboard /></ProtectedRoute>} />
        <Route path="/my-resumes" element={<ProtectedRoute allowedRoles={["STUDENT"]}><ResumeManager /></ProtectedRoute>} />
        <Route path="/career-profile" element={<ProtectedRoute allowedRoles={["STUDENT"]}><CareerProfile /></ProtectedRoute>} />
        {/* Admin Console routes */}
        <Route path="/admin" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminDashboard /></ProtectedRoute>} />
        <Route path="/admin/dashboard" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminDashboard /></ProtectedRoute>} />
        <Route path="/admin/analytics" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminAnalytics /></ProtectedRoute>} />
        <Route path="/admin/students" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminStudents /></ProtectedRoute>} />
        <Route path="/admin/trainers" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminTrainers /></ProtectedRoute>} />
        <Route path="/admin/courses" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminCourses /></ProtectedRoute>} />
        <Route path="/admin/categories" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminCategories /></ProtectedRoute>} />
        <Route path="/admin/companies" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminCompanies /></ProtectedRoute>} />
        <Route path="/admin/announcements" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminAnnouncements /></ProtectedRoute>} />
        <Route path="/admin/audit-logs" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminAuditLogs /></ProtectedRoute>} />
        <Route path="/admin/settings" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminSettings /></ProtectedRoute>} />
        <Route path="/admin/jobs" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminJobs /></ProtectedRoute>} />
        <Route path="/admin/jobs/new" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminJobForm /></ProtectedRoute>} />
        <Route path="/admin/jobs/:jobId/edit" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminJobForm /></ProtectedRoute>} />
        <Route path="/admin/jobs/:jobId/applications" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminApplications /></ProtectedRoute>} />
        <Route path="/admin/jobs/ingestion" element={<ProtectedRoute allowedRoles={ADMIN_ROLES}><AdminJobIngestion /></ProtectedRoute>} />
        {/* Workspace portal routes removed. */}
        <Route path="/courses" element={<Courses />} />
        <Route path="/courses/:slug" element={<CourseDetail />} />
<Route
  path="/courses/:slug/lessons/:lessonId"
  element={
    <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
      <CourseLessonDetail />
    </ProtectedRoute>
  }
/>
        <Route
          path="/dashboard"
          element={
            <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
              <Dashboard />
            </ProtectedRoute>
          }
        />
        <Route
          path="/problems"
          element={
            <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
              <Problems />
            </ProtectedRoute>
          }
        />

        <Route
          path="/trainer/dashboard"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerDashboard />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/jobs"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerJobs />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerCourses />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/new"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerCourseForm />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/edit"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerCourseForm />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/curriculum"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <CurriculumBuilder />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/content"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerCourseContent />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/preview"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerCoursePreview />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/students"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <CourseStudents />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/students/:studentId"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <StudentCourseProgress />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/assignments"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerAssignments />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/assignments/:assignmentId/submissions"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <AssignmentSubmissions />
            </ProtectedRoute>
          }
        />
        <Route
          path="/courses/:slug/assignments"
          element={
            <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
              <CourseAssignments />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/assessments"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerAssessments />
            </ProtectedRoute>
          }
        />
        <Route
          path="/courses/:slug/assessments"
          element={
            <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
              <StudentAssessments />
            </ProtectedRoute>
          }
        />


        <Route
          path="/trainer/problems"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <TrainerProblems />
            </ProtectedRoute>
          }
        />

        <Route
            path="/trainer/problems/new"
            element={
              <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
                <ProblemForm />
              </ProtectedRoute>
            }
          />
          <Route
            path="/trainer/problems/:id/edit"
            element={
              <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
                <ProblemForm />
              </ProtectedRoute>
            }
          />

          <Route
            path="/problems/:id"
            element={
              <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
                <ProblemDetail />
              </ProtectedRoute>
            }
          />


          <Route
            path="/leaderboard"
            element={
              <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
                <Leaderboard />
              </ProtectedRoute>
            }
          />

          {/* <Route
          path="/trainer/analytics"
          element={
            <ProtectedRoute allowedRoles={["TRAINER"]}>
              <Analytics />
            </ProtectedRoute>
          }
        /> */}


        <Route
          path="/study-hub"
          element={
            <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
              <StudyHub />
            </ProtectedRoute>
          }
        />

        <Route path="/interview-arena" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><InterviewArena /></ProtectedRoute>} />
        <Route path="/mock-interview" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><MockInterview /></ProtectedRoute>} />
        <Route path="/live-coding" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><LiveCodingArena /></ProtectedRoute>} />
        <Route path="/analytics" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><Analytics /></ProtectedRoute>} />
        <Route path="/roadmap" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><Roadmap /></ProtectedRoute>} />
        <Route path="/learning-path" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><LearningPath /></ProtectedRoute>} />
        <Route path="/learning-path/courses/:slug" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><CourseOverview /></ProtectedRoute>} />
        <Route path="/learning-path/lessons/:lessonId" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><LessonView /></ProtectedRoute>} />
        <Route path="/certificates" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><Certificates /></ProtectedRoute>} />
        {/* Public certificate verification: no authentication required. */}
        <Route path="/verify/:verificationCode" element={<CertificateVerify />} />
        <Route path="/playground" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><Playground /></ProtectedRoute>} />

<Route path="/trainer/profile" element={<ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}><TrainerProfile /></ProtectedRoute>} />
        <Route path="/profile" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><Profile /></ProtectedRoute>} />
        <Route path="/settings" element={<ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}><Settings /></ProtectedRoute>} />
<Route path="/announcements" element={<ProtectedRoute allowedRoles={[ "STUDENT", "TRAINER" ]}><Announcements /></ProtectedRoute>} />
        <Route path="/calendar" element={<ProtectedRoute allowedRoles={[ "STUDENT", "TRAINER" ]}><Calendar /></ProtectedRoute>} />
        <Route
          path="/my-submissions"
          element={
            <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
              <MySubmissions />
            </ProtectedRoute>
          }
        />
        <Route
          path="/notifications"
          element={
            <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
              <Notifications />
            </ProtectedRoute>
          }
        />

        <Route
          path="/trainer/students"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <Students />
            </ProtectedRoute>
          }
        />

        <Route
  path="/courses/:slug/problems/:problemId"
  element={
    <ProtectedRoute allowedRoles={['STUDENT', 'TRAINER']}>
      <CourseProblemDetail />
    </ProtectedRoute>
  }
/>

        <Route
          path="/achievements"
          element={
            <ProtectedRoute allowedRoles={["STUDENT", "TRAINER"]}>
              <Achievements />
            </ProtectedRoute>
          }
        />

        <Route
          path="/trainer/students/:username"
          element={
            <ProtectedRoute allowedRoles={TRAINER_AND_ADMIN_ROLES}>
              <StudentDetail />
            </ProtectedRoute>
          }
        />

        {/* Catch-all: unknown URLs always render a real page, never a blank shell. */}
        <Route path="*" element={<NotFound />} />
        </Routes>
      </Suspense>
    </PageLayout>
  )
}

export default AppRoutes
