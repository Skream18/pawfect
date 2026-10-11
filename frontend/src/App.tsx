import { BrowserRouter, Route, Routes } from 'react-router-dom'
import Landing from './pages/Landing'
import NotBuilt from './pages/NotBuilt'
import Styleguide from './pages/Styleguide'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Landing />} />
        <Route path="/styleguide" element={<Styleguide />} />
        <Route path="*" element={<NotBuilt />} />
      </Routes>
    </BrowserRouter>
  )
}
