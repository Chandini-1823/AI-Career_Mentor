import React from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import './style.css'
import { clearAuthSession, getNormalizedRole } from './api'
import AuthPage from './pages/AuthPage'
import StudentDashboard from './pages/StudentDashboard'
import ProfilePage from './pages/ProfilePage'
import CareerAnalysisPage from './pages/CareerAnalysisPage'
import SkillGapPage from './pages/SkillGapPage'
import RoadmapPage from './pages/RoadmapPage'
import OpportunitiesPage from './pages/OpportunitiesPage'
import InterviewPage from './pages/InterviewPage'
import ChatPage from './pages/ChatPage'
import AdminDashboardPage from './pages/admin/AdminDashboardPage'
import AdminStudentsPage from './pages/admin/AdminStudentsPage'
import AdminOpportunitiesPage from './pages/admin/AdminOpportunitiesPage'

function Protected({ children, role }) {
  const token = localStorage.getItem('token')
  const actual = getNormalizedRole()
  if (!token || !actual) {
    clearAuthSession()
    return <Navigate to="/login" replace />
  }
  if (role && actual !== role) {
    return <Navigate to={actual === 'ADMIN' ? '/admin' : '/dashboard'} replace />
  }
  return children
}

function HomeRedirect() {
  const token = localStorage.getItem('token')
  const actual = getNormalizedRole()
  if (!token || !actual) {
    clearAuthSession()
    return <Navigate to="/login" replace />
  }
  return <Navigate to={actual === 'ADMIN' ? '/admin' : '/dashboard'} replace />
}

createRoot(document.getElementById('root')).render(
  <BrowserRouter>
    <Routes>
      <Route path="/" element={<HomeRedirect />} />
      <Route path="/login" element={<AuthPage initialPortal="student" />} />
      <Route path="/admin/login" element={<AuthPage initialPortal="admin" />} />
      <Route path="/dashboard" element={<Protected role="STUDENT"><StudentDashboard /></Protected>} />
      <Route path="/profile" element={<Protected role="STUDENT"><ProfilePage /></Protected>} />
      <Route path="/resume" element={<Protected role="STUDENT"><CareerAnalysisPage /></Protected>} />
      <Route path="/skills" element={<Protected role="STUDENT"><SkillGapPage /></Protected>} />
      <Route path="/roadmap" element={<Protected role="STUDENT"><RoadmapPage /></Protected>} />
      <Route path="/opportunities" element={<Protected role="STUDENT"><OpportunitiesPage /></Protected>} />
      <Route path="/saved" element={<Protected role="STUDENT"><OpportunitiesPage savedOnly /></Protected>} />
      <Route path="/interview" element={<Protected role="STUDENT"><InterviewPage /></Protected>} />
      <Route path="/chat" element={<Protected role="STUDENT"><ChatPage /></Protected>} />
      <Route path="/admin" element={<Protected role="ADMIN"><AdminDashboardPage /></Protected>} />
      <Route path="/admin/students" element={<Protected role="ADMIN"><AdminStudentsPage /></Protected>} />
      <Route path="/admin/opportunities" element={<Protected role="ADMIN"><AdminOpportunitiesPage /></Protected>} />
      <Route path="*" element={<HomeRedirect />} />
    </Routes>
  </BrowserRouter>
)
