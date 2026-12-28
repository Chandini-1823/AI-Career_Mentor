import React, { useState } from 'react'
import { Navigate, NavLink, useNavigate } from 'react-router-dom'
import { clearAuthSession, getNormalizedRole, getStoredUser } from '../api'
import { Button } from './UI'

const studentLinks = [
  { to: '/dashboard', label: 'Dashboard', icon: '◫' },
  { to: '/profile', label: 'My Profile', icon: '◎' },
  { to: '/resume', label: 'Resume & Career Analysis', icon: '◈' },
  { to: '/skills', label: 'Skill Gap', icon: '◧' },
  { to: '/roadmap', label: 'Roadmap', icon: '◩' },
  { to: '/opportunities', label: 'Opportunities', icon: '◇' },
  { to: '/saved', label: 'Saved Opportunities', icon: '★' },
  { to: '/interview', label: 'Interview Prep', icon: '◪' },
  { to: '/chat', label: 'AI Chatbot', icon: '◉' },
]

const adminLinks = [
  { to: '/admin', label: 'Admin Dashboard', icon: '◫' },
  { to: '/admin/students', label: 'Student Overview', icon: '◎' },
  { to: '/admin/opportunities', label: 'Opportunity Management', icon: '◇' },
]

export function Shell({ children, title, subtitle, admin = false, headerAction }) {
  const navigate = useNavigate()
  const [menuOpen, setMenuOpen] = useState(false)
  const user = getStoredUser()
  const actualRole = getNormalizedRole()

  if (!actualRole) {
    return <Navigate to={admin ? '/admin/login' : '/login'} replace />
  }
  if (admin && actualRole !== 'ADMIN') {
    return <Navigate to="/dashboard" replace />
  }
  if (!admin && actualRole === 'ADMIN') {
    return <Navigate to="/admin" replace />
  }

  const isAdmin = admin && actualRole === 'ADMIN'
  const links = isAdmin ? adminLinks : studentLinks

  function logout() {
    clearAuthSession()
    navigate(isAdmin ? '/admin/login' : '/login', { replace: true })
  }

  return (
    <div className={`app-shell ${isAdmin ? 'admin-shell' : ''}`}>
      <header className="mobile-topbar">
        <div className="mobile-brand">
          <span className="brand-mark">CM</span>
          <div>
            <b>Career Mentor</b>
            <small>{isAdmin ? 'Admin Console' : 'Student Portal'}</small>
          </div>
        </div>
        <div className="mobile-actions">
          <Button type="button" variant="secondary" size="sm" onClick={() => setMenuOpen((v) => !v)} aria-expanded={menuOpen}>
            {menuOpen ? 'Close' : 'Menu'}
          </Button>
          <Button type="button" variant="ghost" size="sm" onClick={logout}>
            Logout
          </Button>
        </div>
      </header>

      <aside className={`sidebar ${menuOpen ? 'open' : ''}`}>
        <div className="brand">
          <span className="brand-mark">CM</span>
          <div>
            <b>Career Mentor</b>
            <small>{isAdmin ? 'Administration' : 'Student Workspace'}</small>
          </div>
        </div>

        <nav aria-label={isAdmin ? 'Admin navigation' : 'Student navigation'}>
          {links.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.to === '/dashboard' || item.to === '/admin'}
              onClick={() => setMenuOpen(false)}
            >
              <span className="nav-icon" aria-hidden="true">{item.icon}</span>
              <span>{item.label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="sidebar-footer">
          {user && (
            <div className="user-pill">
              <div className="user-avatar" aria-hidden="true">
                {(user.fullName || user.email || 'U').charAt(0).toUpperCase()}
              </div>
              <div className="user-meta">
                <strong>{user.fullName || 'Account'}</strong>
                <small>{user.email}</small>
              </div>
            </div>
          )}
          <button type="button" className="logout-btn" onClick={logout}>
            Logout
          </button>
        </div>
      </aside>

      <main className="main-content">
        <header className="page-header">
          <div>
            <h1>{title}</h1>
            {subtitle && <p>{subtitle}</p>}
          </div>
          {headerAction && <div className="page-header-action">{headerAction}</div>}
        </header>
        {children}
      </main>
    </div>
  )
}
