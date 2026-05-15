import { BrowserRouter, Route, Routes } from 'react-router-dom'
import SearchPage from './pages/SearchPage'
import ResultsPage from './pages/ResultsPage'
import TournamentEntryPage from './pages/TournamentEntryPage'
import TournamentPlayPage from './pages/TournamentPlayPage'
import TournamentResultPage from './pages/TournamentResultPage'
import CheaperPage from './pages/CheaperPage'
import './App.css'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<SearchPage />} />
        <Route path="/results" element={<ResultsPage />} />
        <Route path="/tournament" element={<TournamentEntryPage />} />
        <Route path="/tournament/play" element={<TournamentPlayPage />} />
        <Route path="/tournament/result" element={<TournamentResultPage />} />
        <Route path="/cheaper" element={<CheaperPage />} />
      </Routes>
    </BrowserRouter>
  )
}
