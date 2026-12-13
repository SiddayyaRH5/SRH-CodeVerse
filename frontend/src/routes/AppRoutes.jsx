import CourseLessonDetail from '../pages/student/CourseLessonDetail'
import { Routes, Route } from "react-router-dom"
import PageLayout from "../components/layout/PageLayout"
import ProtectedRoute from "./ProtectedRoute"
// Workspace portal routes removed; Student/Trainer platform only.
import Landing from "../pages/student/Landing"
import Login from "../pages/student/Login"
import OAuthCallback from "../pages/student/OAuthCallback"
import Register from "../pages/student/Register"
import Problems from "../pages/student/Problems"
import Dashboard from "../pages/student/Dashboard"
import TrainerDashboard from "../pages/trainer/TrainerDashboard"
import TrainerProblems from "../pages/trainer/TrainerProblems"
import ProblemForm from "../pages/trainer/ProblemForm"
import ProblemDetail from "../pages/student/ProblemDetail"
import Leaderboard from "../pages/student/Leaderboard"
// import Analytics from "../pages/trainer/Analytics"
import Profile from "../pages/student/Profile"
import Settings from "../pages/student/Settings"
import Students from "../pages/trainer/Students"
import Achievements from "../pages/student/Achievements"
import StudentDetail from "../pages/trainer/StudentDetail"
import StudyHub from "../pages/student/StudyHub"
import InterviewArena from "../pages/student/InterviewArena"
import Roadmap from "../pages/student/Roadmap"
import Playground from "../pages/student/Playground"
import LiveCodingArena from "../pages/student/LiveCodingArena"
import MockInterview from "../pages/student/MockInterview"
import Analytics from "../pages/student/Analytics"
import LearningPath, { CourseOverview, LessonView } from "../pages/student/LearningPath"
import Certificates from "../pages/student/Certificates"
import CertificateVerify from "../pages/student/CertificateVerify"
import Courses from "../pages/student/Courses"
import CourseDetail from "../pages/student/CourseDetail"
import CourseProblemDetail from "../pages/student/CourseProblemDetail";
import MySubmissions from "../pages/student/MySubmissions"
import Announcements from "../pages/student/Announcements"
import Calendar from "../pages/student/Calendar"
import Notifications from "../pages/student/Notifications"
import ForgotPassword from "../pages/student/ForgotPassword"
import NotFound from "../pages/student/NotFound"
import TrainerProfile from "../pages/trainer/Profile"
import TrainerCourses from "../pages/trainer/TrainerCourses"
import TrainerCourseForm from "../pages/trainer/TrainerCourseForm"
import CurriculumBuilder from "../pages/trainer/CurriculumBuilder"
import TrainerApplicationStatus from "../pages/trainer/TrainerApplicationStatus"
import TrainerApplicationsAdmin from "../pages/trainer/TrainerApplicationsAdmin"
import CourseStudents from "../pages/trainer/CourseStudents"
import StudentCourseProgress from "../pages/trainer/StudentCourseProgress"
import TrainerAssignments from "../pages/trainer/TrainerAssignments"
import AssignmentSubmissions from "../pages/trainer/AssignmentSubmissions"
import CourseAssignments from "../pages/student/CourseAssignments"
import TrainerAssessments from "../pages/trainer/TrainerAssessments"
import StudentAssessments from "../pages/student/StudentAssessments"
import Jobs from "../pages/jobs/Jobs"
import JobDetail from "../pages/jobs/JobDetail"
import JobApply from "../pages/jobs/JobApply"
import SavedJobs from "../pages/jobs/SavedJobs"
import CareerDashboard from "../pages/jobs/CareerDashboard"
import ResumeManager from "../pages/jobs/ResumeManager"
import CareerProfile from "../pages/jobs/CareerProfile"
import AdminJobs from "../pages/admin/jobs/AdminJobs"
import AdminJobForm from "../pages/admin/jobs/AdminJobForm"
import AdminApplications from "../pages/admin/jobs/AdminApplications"
import AdminJobIngestion from "../pages/admin/jobs/AdminJobIngestion"

// Enterprise routes removed.
function AppRoutes() {
  return (
    <PageLayout>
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
    </PageLayout>
  )
}

export default AppRoutes
