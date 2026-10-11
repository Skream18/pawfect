import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { INTRO_ENABLED } from './intro/introGate'
import { PawfectIntro } from './intro/PawfectIntro'
import Landing from './pages/Landing'
import NotBuilt from './pages/NotBuilt'
import Styleguide from './pages/Styleguide'

export default function App() {
  return (
    <BrowserRouter>
      {/* Mounted once, outside the routes, so it shows on first load or a hard refresh only. */}
      {INTRO_ENABLED && <PawfectIntro />}
      <Routes>
        <Route path="/" element={<Landing />} />
        <Route path="/styleguide" element={<Styleguide />} />
        <Route path="*" element={<NotBuilt />} />
      </Routes>
    </BrowserRouter>
  )
}
