import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { clearAuthSession, extractApiError, resolveSessionRole, setAuthSession } from '../api'
import { Badge, Button, Notice } from '../components/UI'

export default function AuthPage({ initialPortal = 'student' }) {
  const [portal, setPortal] = useState(initialPortal === 'admin' ? 'admin' : 'student')
  const [mode, setMode] = useState('login')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [form, setForm] = useState({
    fullName: '',
    email: '',
    password: '',
    confirmPassword: '',
    degree: '',
    branch: '',
    graduationYear: new Date().getFullYear(),
  })
  const navigate = useNavigate()

  useEffect(() => {
    const nextPortal = initialPortal === 'admin' ? 'admin' : 'student'
    setPortal(nextPortal)
    if (nextPortal === 'admin') {
      setMode('login')
    }
    setError('')
  }, [initialPortal])

  function switchPortal(nextPortal) {
    setPortal(nextPortal)
    setMode('login')
    setError('')
    navigate(nextPortal === 'admin' ? '/admin/login' : '/login', { replace: true })
  }

  async function submit(e) {
    e.preventDefault()
    setError('')

    const isRegister = portal === 'student' && mode === 'register'
    if (isRegister) {
      if (!form.fullName.trim()) {
        setError('Please enter your full name.')
        return
      }
      if (form.password.length < 6) {
        setError('Password must be at least 6 characters.')
        return
      }
      if (form.password !== form.confirmPassword) {
        setError('Passwords do not match.')
        return
      }
    }

    setBusy(true)
    clearAuthSession()
    try {
      const url = isRegister ? '/api/auth/register' : '/api/auth/login'
      const payload = !isRegister
        ? { email: form.email.trim(), password: form.password }
        : {
            fullName: form.fullName.trim(),
            email: form.email.trim(),
            password: form.password,
            confirmPassword: form.confirmPassword,
            degree: form.degree.trim() || null,
            branch: form.branch.trim() || null,
            graduationYear: form.graduationYear ? Number(form.graduationYear) : null,
          }

      const { data } = await api.post(url, payload)
      const resolvedRole = resolveSessionRole(data)

      if (portal === 'admin' && resolvedRole !== 'ADMIN') {
        clearAuthSession()
        setError('This account does not have Administrator privileges. Use Student Sign In instead.')
        return
      }

      if (!resolvedRole) {
        clearAuthSession()
        setError('Unable to verify account role from login response.')
        return
      }

      setAuthSession(data)
      navigate(resolvedRole === 'ADMIN' ? '/admin' : '/dashboard', { replace: true })
    } catch (err) {
      clearAuthSession()
      setError(extractApiError(err, 'Unable to authenticate. Please check your credentials.'))
    } finally {
      setBusy(false)
    }
  }

  const isAdminPortal = portal === 'admin'
  const isRegister = !isAdminPortal && mode === 'register'

  return (
    <div className={`auth-page ${isAdminPortal ? 'admin-auth-page' : ''}`}>
      <section className="auth-story">
        <span className="eyebrow">
          {isAdminPortal ? 'AI CAREER MENTOR · ADMINISTRATION' : 'AI CAREER MENTOR FOR STUDENTS'}
        </span>
        <h1>
          {isAdminPortal
            ? 'Manage opportunities, roles, and student readiness.'
            : 'Turn your resume into a clear, actionable career plan.'}
        </h1>
        <p>
          {isAdminPortal
            ? 'Sign in with your administrator credentials to publish job and internship listings, track student engagement, and curate career resources.'
            : 'Parse PDF or DOCX resumes, benchmark skills against your target job role with Gemini AI, track personalized learning roadmaps, and discover tailored opportunities.'}
        </p>
        <div className="auth-highlights">
          <div>
            <strong>Resume + Role</strong>
            <span>Evidence-based skill gap report</span>
          </div>
          <div>
            <strong>Adaptive Roadmap</strong>
            <span>Milestones &amp; mini-projects saved</span>
          </div>
          <div>
            <strong>Matched Jobs</strong>
            <span>Tailored to your target role</span>
          </div>
        </div>
      </section>

      <section className="auth-panel">
        <form onSubmit={submit} className="auth-card" noValidate={false}>
          <div className="auth-head-row">
            <div className="auth-logo">CM</div>
            <Badge tone={isAdminPortal ? 'primary' : 'info'}>
              {isAdminPortal ? 'Admin Portal' : 'Student Portal'}
            </Badge>
          </div>

          <div className="portal-tabs" role="tablist" aria-label="Account portal">
            <button
              type="button"
              role="tab"
              aria-selected={!isAdminPortal}
              className={!isAdminPortal ? 'active' : ''}
              onClick={() => switchPortal('student')}
            >
              Student
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={isAdminPortal}
              className={isAdminPortal ? 'active' : ''}
              onClick={() => switchPortal('admin')}
            >
              Admin
            </button>
          </div>

          <h2>
            {isAdminPortal
              ? 'Administrator Sign In'
              : isRegister
              ? 'Create student account'
              : 'Student Sign In'}
          </h2>
          <p className="auth-sub">
            {isAdminPortal
              ? 'Sign in with administrator credentials to access the Admin Dashboard.'
              : isRegister
              ? 'Register as a student to start analyzing your resume and career readiness.'
              : 'Sign in with your student credentials to access your personalized workspace.'}
          </p>

          {isRegister && (
            <label htmlFor="auth-fullname">
              Full name
              <input
                id="auth-fullname"
                required
                placeholder="e.g. Priya Sharma"
                value={form.fullName}
                onChange={(e) => setForm({ ...form, fullName: e.target.value })}
              />
            </label>
          )}

          <label htmlFor="auth-email">
            Email address
            <input
              id="auth-email"
              type="email"
              required
              autoComplete="email"
              placeholder={isAdminPortal ? 'admin@domain.com' : 'you@university.edu'}
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
            />
          </label>

          <label htmlFor="auth-password">
            Password
            <input
              id="auth-password"
              type="password"
              required
              minLength={isRegister ? 6 : 1}
              autoComplete={isRegister ? 'new-password' : 'current-password'}
              placeholder={isRegister ? 'Minimum 6 characters' : 'Enter your password'}
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
            />
          </label>

          {isRegister && (
            <>
              <label htmlFor="auth-confirm">
                Confirm password
                <input
                  id="auth-confirm"
                  type="password"
                  required
                  autoComplete="new-password"
                  placeholder="Re-enter password"
                  value={form.confirmPassword}
                  onChange={(e) => setForm({ ...form, confirmPassword: e.target.value })}
                />
              </label>

              <div className="auth-optional-grid">
                <label htmlFor="auth-degree">
                  Degree (optional)
                  <input
                    id="auth-degree"
                    placeholder="e.g. B.Tech"
                    value={form.degree}
                    onChange={(e) => setForm({ ...form, degree: e.target.value })}
                  />
                </label>
                <label htmlFor="auth-branch">
                  Branch (optional)
                  <input
                    id="auth-branch"
                    placeholder="e.g. CSE"
                    value={form.branch}
                    onChange={(e) => setForm({ ...form, branch: e.target.value })}
                  />
                </label>
              </div>
            </>
          )}

          <Notice message={error} tone="error" />

          <Button type="submit" className="full-width" disabled={busy}>
            {busy
              ? 'Please wait…'
              : isAdminPortal
              ? 'Sign in to Admin Console'
              : isRegister
              ? 'Create student account'
              : 'Sign in'}
          </Button>

          {!isAdminPortal && (
            <button
              type="button"
              className="text-button"
              onClick={() => {
                setMode(mode === 'login' ? 'register' : 'login')
                setError('')
              }}
            >
              {mode === 'login' ? 'New student? Create an account' : 'Already have an account? Sign in'}
            </button>
          )}
        </form>
      </section>
    </div>
  )
}
