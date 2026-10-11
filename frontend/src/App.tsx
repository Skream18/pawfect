import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { AreaLayout } from './app/AreaLayout'
import { INTRO_ENABLED } from './intro/introGate'
import { PawfectIntro } from './intro/PawfectIntro'
import Landing from './pages/Landing'
import NotBuilt from './pages/NotBuilt'
import Styleguide from './pages/Styleguide'
import OwnerBookingPage from './pages/owner/OwnerBookingPage'
import OwnerDashboard from './pages/owner/OwnerDashboard'
import PayPage from './pages/owner/PayPage'
import RequestBookingPage from './pages/owner/RequestBookingPage'
import SearchPage from './pages/owner/SearchPage'
import SitterProfilePage from './pages/owner/SitterProfilePage'
import SitterComingNext from './pages/sitter/SitterComingNext'
import { ViewAsProvider } from './viewAs/ViewAsProvider'

export default function App() {
  return (
    <ViewAsProvider>
      <BrowserRouter>
        {/* Mounted once, outside the routes, so it shows on first load or a hard refresh only. */}
        {INTRO_ENABLED && <PawfectIntro />}
        <Routes>
          <Route path="/" element={<Landing />} />
          <Route path="/styleguide" element={<Styleguide />} />
          <Route path="/owner" element={<AreaLayout role="OWNER" />}>
            <Route index element={<OwnerDashboard />} />
            <Route path="search" element={<SearchPage />} />
            <Route path="sitters/:id" element={<SitterProfilePage />} />
            <Route path="sitters/:id/request" element={<RequestBookingPage />} />
            <Route path="bookings/:id" element={<OwnerBookingPage />} />
            <Route path="bookings/:id/pay" element={<PayPage />} />
          </Route>
          <Route path="/sitter" element={<AreaLayout role="SITTER" />}>
            <Route path="*" element={<SitterComingNext />} />
            <Route index element={<SitterComingNext />} />
          </Route>
          <Route path="*" element={<NotBuilt />} />
        </Routes>
      </BrowserRouter>
    </ViewAsProvider>
  )
}
