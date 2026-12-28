import React, { useEffect, useState } from 'react'
import api, { extractApiError } from '../../api'
import { Shell } from '../../components/Layout'
import { Badge, Card, EmptyState, LoadingState, Notice } from '../../components/UI'

export default function AdminStudentsPage() {
  const [students, setStudents] = useState([])
  const [query, setQuery] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    api
      .get('/api/admin/students')
      .then(({ data }) => {
        if (active) setStudents(Array.isArray(data) ? data : [])
      })
      .catch((err) => {
        if (active) setError(extractApiError(err, 'Unable to load student overview.'))
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [])

  const q = query.trim().toLowerCase()
  const filtered = students.filter((s) => {
    if (!q) return true
    return (
      (s.fullName || '').toLowerCase().includes(q) ||
      (s.email || '').toLowerCase().includes(q) ||
      (s.collegeName || '').toLowerCase().includes(q) ||
      (s.degree || '').toLowerCase().includes(q) ||
      (s.branch || '').toLowerCase().includes(q) ||
      (s.latestTargetRole || '').toLowerCase().includes(q)
    )
  })

  return (
    <Shell
      title="Student Overview"
      subtitle="View registered students, academic profiles, and platform engagement"
      admin
    >
      <Card>
        <div className="toolbar wrap-toolbar">
          <input
            aria-label="Search students"
            placeholder="Search by name, email, college, degree, branch, or target role…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          <Badge tone="info">{filtered.length} of {students.length} students</Badge>
        </div>
        <Notice message={error} tone="error" />
      </Card>

      {loading ? (
        <LoadingState message="Loading registered students…" />
      ) : filtered.length === 0 ? (
        <Card>
          <EmptyState
            title="No Matching Students"
            description={q ? 'Try clearing the search query.' : 'No student accounts are registered yet.'}
          />
        </Card>
      ) : (
        <Card title="Registered Students">
          <div className="data-table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Student</th>
                  <th>Academic Info</th>
                  <th>Target Role</th>
                  <th>Activity</th>
                  <th>Joined</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((s) => (
                  <tr key={s.id}>
                    <td>
                      <strong>{s.fullName}</strong>
                      <div className="muted small-text">{s.email}</div>
                    </td>
                    <td>
                      <div>{s.collegeName || '—'}</div>
                      <div className="muted small-text">
                        {[s.degree, s.branch, s.graduationYear].filter(Boolean).join(' · ') || 'Profile incomplete'}
                      </div>
                    </td>
                    <td>
                      {s.latestTargetRole ? (
                        <Badge tone="primary">{s.latestTargetRole}</Badge>
                      ) : (
                        <span className="muted small-text">Not analyzed</span>
                      )}
                    </td>
                    <td>
                      <span className="muted small-text">
                        {s.resumesCount ?? 0} resumes · {s.analysesCount ?? 0} analyses · {s.roadmapsCount ?? 0} roadmaps
                      </span>
                    </td>
                    <td className="muted small-text">
                      {s.createdAt ? new Date(s.createdAt).toLocaleDateString() : '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}
    </Shell>
  )
}
