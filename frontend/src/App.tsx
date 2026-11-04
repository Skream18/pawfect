import { BrowserRouter, Route, Routes } from 'react-router-dom'
import ReportsPage from './moderation/ReportsPage'
import AccountHistoryPage from './moderation/AccountHistoryPage'
import AccountsPage from './moderation/AccountsPage'
import { AreaLayout } from './app/AreaLayout'
import { AuthProvider } from './auth/AuthProvider'
import { DemoInbox } from './auth/DemoInbox'
import { PawTrail } from './components/PawTrail'
import { INTRO_ENABLED } from './intro/introGate'
import { PawfectIntro } from './intro/PawfectIntro'
import { AuthLayout } from './pages/auth/AuthLayout'
import ForgotPasswordPage from './pages/auth/ForgotPasswordPage'
import LoginPage from './pages/auth/LoginPage'
import RegisterChoice from './pages/auth/RegisterChoice'
import RegisterPage from './pages/auth/RegisterPage'
import Landing from './pages/Landing'
import NotBuilt from './pages/NotBuilt'
import Styleguide from './pages/Styleguide'
import MessagesPage from './messages/MessagesPage'
import ApplicationReview from './pages/admin/ApplicationReview'
import VerificationQueue from './pages/admin/VerificationQueue'
import OwnerBookingPage from './pages/owner/OwnerBookingPage'
import OwnerDashboard from './pages/owner/OwnerDashboard'
import PayPage from './pages/owner/PayPage'
import RequestBookingPage from './pages/owner/RequestBookingPage'
import SearchPage from './pages/owner/SearchPage'
import SitterProfilePage from './pages/owner/SitterProfilePage'
import ApplicationPage from './pages/sitter/ApplicationPage'
import CalendarPage from './pages/sitter/CalendarPage'
import EarningsPage from './pages/sitter/EarningsPage'
import ProfilePage from './pages/sitter/ProfilePage'
import SitterBookingPage from './pages/sitter/SitterBookingPage'
import SitterDashboard from './pages/sitter/SitterDashboard'
import { ApprovedOnly } from './pages/sitter/SitterHome'

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        {/* Mounted once, outside the routes, so it shows on first load or a hard refresh only. */}
        {INTRO_ENABLED && <PawfectIntro />}
        <PawTrail />
        <DemoInbox />
        <Routes>
          <Route path="/" element={<Landing />} />
          <Route path="/styleguide" element={<Styleguide />} />
          <Route element={<AuthLayout />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route path="/register" element={<RegisterChoice />} />
            <Route path="/register/:role" element={<RegisterPage />} />
          </Route>
          <Route path="/owner" element={<AreaLayout role="OWNER" />}>
            <Route index element={<OwnerDashboard />} />
            <Route path="reports" element={<ReportsPage />} />
            <Route path="search" element={<SearchPage />} />
            <Route path="sitters/:id" element={<SitterProfilePage />} />
            <Route path="sitters/:id/request" element={<RequestBookingPage />} />
            <Route path="bookings/:id" element={<OwnerBookingPage />} />
            <Route path="bookings/:id/pay" element={<PayPage />} />
            <Route path="messages" element={<MessagesPage />} />
            <Route path="messages/:conversationId" element={<MessagesPage />} />
          </Route>
          <Route path="/sitter" element={<AreaLayout role="SITTER" />}>
            <Route index element={<ApprovedOnly><SitterDashboard /></ApprovedOnly>} />
            <Route path="calendar" element={<ApprovedOnly><CalendarPage /></ApprovedOnly>} />
            <Route path="earnings" element={<ApprovedOnly><EarningsPage /></ApprovedOnly>} />
            <Route path="messages" element={<MessagesPage />} />
            <Route path="messages/:conversationId" element={<MessagesPage />} />
            <Route path="bookings/:id" element={<SitterBookingPage />} />
            <Route path="application" element={<ApplicationPage />} />
            <Route path="reports" element={<ReportsPage />} />
            <Route path="profile" element={<ProfilePage />} />
          </Route>
          <Route path="/admin" element={<AreaLayout role="ADMIN" />}>
            <Route index element={<VerificationQueue />} />
            <Route path="reports" element={<ReportsPage />} />
            <Route path="accounts" element={<AccountsPage />} />
            <Route path="accounts/:id" element={<AccountHistoryPage />} />
            <Route path="applications/:id" element={<ApplicationReview />} />
          </Route>
          <Route path="*" element={<NotBuilt />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  )
}
