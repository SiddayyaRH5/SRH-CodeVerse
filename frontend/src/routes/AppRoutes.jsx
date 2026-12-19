import { Suspense, lazy } from "react"
import { Routes, Route } from "react-router-dom"
import PageLayout from "../components/layout/PageLayout"
import ProtectedRoute from "./ProtectedRoute"
// Workspace portal routes removed; Student/Trainer platform only.
import Landing from "../pages/student/Landing"
import ForgotPassword from "../pages/student/ForgotPassword"
import MySubmissions from "../pages/student/MySubmissions"
import Notifications from "../pages/student/Notifications"
import NotFound from "../pages/student/NotFound"

const CourseLessonDetail = lazy(() => import("../pages/student/CourseLessonDetail"))
const Login = lazy(() => import("../pages/student/Login"))
const OAuthCallback = lazy(() => import("../pages/student/OAuthCallback"))
const Register = lazy(() => import("../pages/student/Register"))
const Problems = lazy(() => import("../pages/student/Problems"))
const Dashboard = lazy(() => import("../pages/student/Dashboard"))
const TrainerDashboard = lazy(() => import("../pages/trainer/TrainerDashboard"))
const TrainerProblems = lazy(() => import("../pages/trainer/TrainerProblems"))
const ProblemForm = lazy(() => import("../pages/trainer/ProblemForm"))
const ProblemDetail = lazy(() => import("../pages/student/ProblemDetail"))
const Leaderboard = lazy(() => import("../pages/student/Leaderboard"))
const Profile = lazy(() => import("../pages/student/Profile"))
const Settings = lazy(() => import("../pages/student/Settings"))
const Students = lazy(() => import("../pages/trainer/Students"))
const Achievements = lazy(() => import("../pages/student/Achievements"))
const StudentDetail = lazy(() => import("../pages/trainer/StudentDetail"))
const StudyHub = lazy(() => import("../pages/student/StudyHub"))
const InterviewArena = lazy(() => import("../pages/student/InterviewArena"))
const Roadmap = lazy(() => import("../pages/student/Roadmap"))
const Playground = lazy(() => import("../pages/student/Playground"))
const LiveCodingArena = lazy(() => import("../pages/student/LiveCodingArena"))
const MockInterview = lazy(() => import("../pages/student/MockInterview"))
const Analytics = lazy(() => import("../pages/student/Analytics"))
const LearningPath = lazy(() => import("../pages/student/LearningPath"))
const CourseOverview = lazy(() => import("../pages/student/LearningPath").then((m) => ({ default: m.CourseOverview })))
const LessonView = lazy(() => import("../pages/student/LearningPath").then((m) => ({ default: m.LessonView })))
const Certificates = lazy(() => import("../pages/student/Certificates"))
const CertificateVerify = lazy(() => import("../pages/student/CertificateVerify"))
const Courses = lazy(() => import("../pages/student/Courses"))
const CourseDetail = lazy(() => import("../pages/student/CourseDetail"))
const CourseProblemDetail = lazy(() => import("../pages/student/CourseProblemDetail"))
const Announcements = lazy(() => import("../pages/student/Announcements"))
const Calendar = lazy(() => import("../pages/student/Calendar"))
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

function RouteFallback() {
  return (
    <div
      className="min-h-[50vh] flex items-center justify-center"
      role="status"
      aria-live="polite"
    >
      <span className="h-8 w-8 rounded-full border-2 border-emerald-500/25 border-t-emerald-600 dark:border-t-emerald-400 animate-spin" />
      <span className="sr-only">Loading page...</span>
    </div>
  )
}

// Enterprise routes removed.
function AppRoutes() {
  return (
    <PageLayout>
      <Suspense fallback={<RouteFallback />}>
        <Routes>
        {/* Enterprise routes removed. */}
        <Route path="/" element={<Landing />} />
        <Route path="/login" element={<Login />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
        <Route path="/oauth/callback" element={<OAuthCallback />} />
        <Route path="/register" element={<Register />} />
        <Route path="/trainer/application" element={<TrainerApplicationStatus />} />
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
        <Route path="/admin/jobs" element={<ProtectedRoute allowedRoles={["ADMIN", "ORG_ADMIN", "SUPER_ADMIN"]}><AdminJobs /></ProtectedRoute>} />
        <Route path="/admin/jobs/new" element={<ProtectedRoute allowedRoles={["ADMIN", "ORG_ADMIN", "SUPER_ADMIN"]}><AdminJobForm /></ProtectedRoute>} />
        <Route path="/admin/jobs/:jobId/edit" element={<ProtectedRoute allowedRoles={["ADMIN", "ORG_ADMIN", "SUPER_ADMIN"]}><AdminJobForm /></ProtectedRoute>} />
        <Route path="/admin/jobs/:jobId/applications" element={<ProtectedRoute allowedRoles={["ADMIN", "ORG_ADMIN", "SUPER_ADMIN"]}><AdminApplications /></ProtectedRoute>} />
        <Route path="/admin/jobs/ingestion" element={<ProtectedRoute allowedRoles={["ADMIN", "ORG_ADMIN", "SUPER_ADMIN"]}><AdminJobIngestion /></ProtectedRoute>} />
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
            <ProtectedRoute allowedRoles={["TRAINER"]}>
              <TrainerDashboard />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses"
          element={
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
              <TrainerCourses />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/new"
          element={
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
              <TrainerCourseForm />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/edit"
          element={
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
              <TrainerCourseForm />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/curriculum"
          element={
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
              <CurriculumBuilder />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/students"
          element={
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
              <CourseStudents />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/students/:studentId"
          element={
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
              <StudentCourseProgress />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/assignments"
          element={
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
              <TrainerAssignments />
            </ProtectedRoute>
          }
        />
        <Route
          path="/trainer/courses/:slug/assignments/:assignmentId/submissions"
          element={
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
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
            <ProtectedRoute allowedRoles={["TRAINER", "ADMIN"]}>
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
            <ProtectedRoute allowedRoles={["TRAINER"]}>
              <TrainerProblems />
            </ProtectedRoute>
          }
        />

        <Route
            path="/trainer/problems/new"
            element={
              <ProtectedRoute allowedRoles={["TRAINER"]}>
                <ProblemForm />
              </ProtectedRoute>
            }
          />
          <Route
            path="/trainer/problems/:id/edit"
            element={
              <ProtectedRoute allowedRoles={["TRAINER"]}>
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

<Route path="/trainer/profile" element={<ProtectedRoute allowedRoles={[ "TRAINER" ]}><TrainerProfile /></ProtectedRoute>} />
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
            <ProtectedRoute allowedRoles={["TRAINER"]}>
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
            <ProtectedRoute allowedRoles={["TRAINER"]}>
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
