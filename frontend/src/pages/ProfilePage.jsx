import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { extractApiError, userStorageKey } from '../api'
import { Shell } from '../components/Layout'
import { Badge, Button, Card, LoadingState, Notice, SkillChips } from '../components/UI'

export default function ProfilePage() {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [profile, setProfile] = useState(null)
  const [roles, setRoles] = useState([])
  const [prefs, setPrefs] = useState({ preferredRole: '', careerInterests: '', additionalSkills: '' })
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  useEffect(() => {
    let active = true
    async function load() {
      setLoading(true)
      try {
        const [profRes, rolesRes] = await Promise.all([
          api.get('/api/profile'),
          api.get('/api/job-roles'),
        ])
        if (!active) return
        setProfile(profRes.data)
        setRoles(Array.isArray(rolesRes.data) ? rolesRes.data : [])
        try {
          const savedPrefs = localStorage.getItem(userStorageKey('profile_prefs'))
          if (savedPrefs) {
            setPrefs(JSON.parse(savedPrefs))
          } else if (profRes.data.latestTargetRole) {
            setPrefs((prev) => ({ ...prev, preferredRole: profRes.data.latestTargetRole }))
          }
        } catch {
          // Ignore malformed local preference
        }
      } catch (err) {
        if (active) setError(extractApiError(err, 'Unable to load profile.'))
      } finally {
        if (active) setLoading(false)
      }
    }
    load()
    return () => { active = false }
  }, [])

  async function save(e) {
    e.preventDefault()
    setError('')
    setSuccess('')

    if (!profile.fullName || !profile.fullName.trim()) {
      setError('Full name is required.')
      return
    }
    if (profile.graduationYear) {
      const yr = Number(profile.graduationYear)
      if (Number.isNaN(yr) || yr < 1950 || yr > 2100) {
        setError('Graduation year must be between 1950 and 2100.')
        return
      }
    }

    setSaving(true)
    try {
      const payload = {
        fullName: profile.fullName.trim(),
        phoneNumber: profile.phoneNumber || '',
        collegeName: profile.collegeName || '',
        degree: profile.degree || '',
        branch: profile.branch || '',
        graduationYear: profile.graduationYear ? Number(profile.graduationYear) : '',
      }
      const { data } = await api.put('/api/profile', payload)
      setProfile(data)
      localStorage.setItem(userStorageKey('profile_prefs'), JSON.stringify(prefs))

      // Sync updated fullName into stored session summary
      try {
        const stored = JSON.parse(localStorage.getItem('user') || '{}')
        stored.fullName = data.fullName
        localStorage.setItem('user', JSON.stringify(stored))
      } catch {
        // ignore
      }

      setSuccess('Profile saved to database successfully.')
    } catch (err) {
      setError(extractApiError(err, 'Unable to update profile.'))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Shell title="My Profile" subtitle="Manage your personal details, education, skills, and target career direction">
      {loading ? (
        <LoadingState message="Loading profile…" />
      ) : !profile ? (
        <Notice message={error || 'Profile unavailable'} tone="error" />
      ) : (
        <div className="two-col-grid">
          <Card title="Personal & Academic Details" subtitle="Persisted directly in your student account">
            <Notice message={success} tone="success" onClose={() => setSuccess('')} />
            <Notice message={error} tone="error" onClose={() => setError('')} />

            <form className="form-grid" onSubmit={save}>
              <label htmlFor="prof-name">
                Full name *
                <input
                  id="prof-name"
                  required
                  value={profile.fullName ?? ''}
                  onChange={(e) => setProfile({ ...profile, fullName: e.target.value })}
                />
              </label>

              <label htmlFor="prof-email">
                Email address (account login)
                <input id="prof-email" type="email" value={profile.email ?? ''} disabled readOnly />
              </label>

              <label htmlFor="prof-phone">
                Phone number
                <input
                  id="prof-phone"
                  placeholder="e.g. +91 98765 43210"
                  value={profile.phoneNumber ?? ''}
                  onChange={(e) => setProfile({ ...profile, phoneNumber: e.target.value })}
                />
              </label>

              <label htmlFor="prof-college">
                College / University
                <input
                  id="prof-college"
                  placeholder="e.g. NIT / State Engineering College"
                  value={profile.collegeName ?? ''}
                  onChange={(e) => setProfile({ ...profile, collegeName: e.target.value })}
                />
              </label>

              <label htmlFor="prof-degree">
                Degree
                <input
                  id="prof-degree"
                  placeholder="e.g. B.Tech / B.Sc / MCA"
                  value={profile.degree ?? ''}
                  onChange={(e) => setProfile({ ...profile, degree: e.target.value })}
                />
              </label>

              <label htmlFor="prof-branch">
                Branch / Specialization
                <input
                  id="prof-branch"
                  placeholder="e.g. Computer Science"
                  value={profile.branch ?? ''}
                  onChange={(e) => setProfile({ ...profile, branch: e.target.value })}
                />
              </label>

              <label htmlFor="prof-year">
                Graduation year
                <input
                  id="prof-year"
                  type="number"
                  min="1950"
                  max="2100"
                  placeholder="e.g. 2027"
                  value={profile.graduationYear ?? ''}
                  onChange={(e) => setProfile({ ...profile, graduationYear: e.target.value })}
                />
              </label>

              <label htmlFor="prof-role">
                Target job role (workspace default)
                <select
                  id="prof-role"
                  value={prefs.preferredRole || profile.latestTargetRole || ''}
                  onChange={(e) => setPrefs({ ...prefs, preferredRole: e.target.value })}
                >
                  <option value="">Select a target job role</option>
                  {roles.map((r) => (
                    <option key={r.id} value={r.name}>
                      {r.name}
                    </option>
                  ))}
                </select>
              </label>

              <label htmlFor="prof-interests" className="span-2">
                Career interests
                <input
                  id="prof-interests"
                  placeholder="e.g. Cloud backends, distributed systems, AI developer tools"
                  value={prefs.careerInterests}
                  onChange={(e) => setPrefs({ ...prefs, careerInterests: e.target.value })}
                />
              </label>

              <label htmlFor="prof-skills" className="span-2">
                Additional self-declared skills (comma-separated)
                <input
                  id="prof-skills"
                  placeholder="e.g. Docker, TypeScript, System Design"
                  value={prefs.additionalSkills}
                  onChange={(e) => setPrefs({ ...prefs, additionalSkills: e.target.value })}
                />
              </label>

              <div className="span-2">
                <Button type="submit" disabled={saving}>
                  {saving ? 'Saving changes…' : 'Save profile'}
                </Button>
              </div>
            </form>
          </Card>

          <div className="stack-col">
            <Card
              title="Connected Career Profile"
              subtitle="Derived from your saved resume analyses & roadmaps"
              action={
                <Button variant="secondary" size="sm" onClick={() => navigate('/resume')}>
                  Update via Resume
                </Button>
              }
            >
              <div className="kv-list">
                <div>
                  <span>Analyzed Target Role</span>
                  <strong>{profile.latestTargetRole || prefs.preferredRole || 'Not analyzed yet'}</strong>
                </div>
                <div>
                  <span>Latest Skill Match</span>
                  <strong>
                    {profile.latestMatchPercentage != null ? `${profile.latestMatchPercentage}%` : '—'}
                  </strong>
                </div>
                <div>
                  <span>Resumes / Analyses</span>
                  <strong>{profile.resumeCount || 0} / {profile.analysisCount || 0}</strong>
                </div>
                <div>
                  <span>Roadmaps / Saved Jobs</span>
                  <strong>{profile.roadmapCount || 0} / {profile.savedOpportunityCount || 0}</strong>
                </div>
              </div>

              <div className="subsection">
                <h4>Skills Evidenced in Latest Resume</h4>
                <SkillChips
                  items={profile.extractedSkills || []}
                  tone="primary"
                  emptyText="Upload and analyze a resume to populate verified skills from your resume."
                />
              </div>

              {prefs.additionalSkills && (
                <div className="subsection">
                  <h4>Self-Declared Skills (Workspace Preference)</h4>
                  <SkillChips
                    items={prefs.additionalSkills.split(',').map((s) => s.trim()).filter(Boolean)}
                    tone="neutral"
                  />
                </div>
              )}

              <div className="subsection">
                <Badge tone="info">Tip</Badge>{' '}
                <span className="muted small-text">
                  Personal &amp; education fields persist in MySQL. Target role &amp; skills sync automatically whenever you run a Resume &amp; Career Analysis.
                </span>
              </div>
            </Card>
          </div>
        </div>
      )}
    </Shell>
  )
}
