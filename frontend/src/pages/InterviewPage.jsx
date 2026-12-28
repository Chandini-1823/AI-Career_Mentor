import React, { useEffect, useState } from 'react'
import api, { extractApiError, userStorageKey } from '../api'
import { Shell } from '../components/Layout'
import { Badge, Button, Card, EmptyState, Notice, ProgressBar } from '../components/UI'

const CATEGORIES = ['All', 'Technical', 'Programming', 'Role-specific', 'Resume-based', 'HR']

export default function InterviewPage() {
  const [roles, setRoles] = useState([])
  const [role, setRole] = useState('Full Stack Developer')
  const [focus, setFocus] = useState('')
  const [useResumeContext, setUseResumeContext] = useState(true)
  const [activeCategory, setActiveCategory] = useState('All')
  const [generating, setGenerating] = useState(false)
  const [error, setError] = useState('')
  const [sessions, setSessions] = useState([])
  const [activeSessionId, setActiveSessionId] = useState('')
  const [revealedAnswers, setRevealedAnswers] = useState({})
  const [recommendedTopics, setRecommendedTopics] = useState([])

  useEffect(() => {
    try {
      const saved = JSON.parse(localStorage.getItem(userStorageKey('interview_sessions')) || '[]')
      if (Array.isArray(saved) && saved.length > 0) {
        setSessions(saved)
        setActiveSessionId(saved[0].id)
      }
    } catch {
      // ignore corrupted local storage
    }

    Promise.all([
      api.get('/api/job-roles'),
      api.get('/api/interview/questions').catch(() => null),
    ])
      .then(([rolesRes, topicsRes]) => {
        setRoles(Array.isArray(rolesRes.data) ? rolesRes.data : [])
        if (topicsRes?.data?.targetRole) {
          setRole(topicsRes.data.targetRole)
        }
        if (Array.isArray(topicsRes?.data?.recommendedTopics)) {
          setRecommendedTopics(topicsRes.data.recommendedTopics)
        }
      })
      .catch(() => {})
  }, [])

  function persistSessions(next) {
    setSessions(next)
    localStorage.setItem(userStorageKey('interview_sessions'), JSON.stringify(next))
  }

  async function generate(e) {
    e.preventDefault()
    if (!role.trim()) {
      setError('Select or enter a target role.')
      return
    }
    setError('')
    setGenerating(true)
    try {
      const { data } = await api.post('/api/interview/generate', {
        role: role.trim(),
        focus: focus.trim(),
        useResumeContext,
      })
      const questions = Array.isArray(data.questions) ? data.questions : []
      const newSession = {
        id: String(Date.now()),
        role: data.role,
        source: data.source,
        usedResumeContext: Boolean(data.usedResumeContext),
        resumeFilename: data.resumeFilename || '',
        createdAt: new Date().toISOString(),
        questions: questions.map((q, idx) => ({
          ...q,
          qid: `${Date.now()}-${idx}`,
          practiced: false,
          notes: '',
        })),
      }
      const next = [newSession, ...sessions].slice(0, 10)
      persistSessions(next)
      setActiveSessionId(newSession.id)
      setActiveCategory('All')
      setRevealedAnswers({})
    } catch (err) {
      setError(
        extractApiError(
          err,
          'AI interview question generation is unavailable right now. Please verify Gemini configuration.'
        )
      )
    } finally {
      setGenerating(false)
    }
  }

  const currentSession = sessions.find((s) => s.id === activeSessionId) || sessions[0] || null

  function togglePracticed(qid) {
    if (!currentSession) return
    const updated = sessions.map((s) => {
      if (s.id !== currentSession.id) return s
      return {
        ...s,
        questions: s.questions.map((q) => (q.qid === qid ? { ...q, practiced: !q.practiced } : q)),
      }
    })
    persistSessions(updated)
  }

  function updateNotes(qid, notes) {
    if (!currentSession) return
    const updated = sessions.map((s) => {
      if (s.id !== currentSession.id) return s
      return {
        ...s,
        questions: s.questions.map((q) => (q.qid === qid ? { ...q, notes } : q)),
      }
    })
    persistSessions(updated)
  }

  const visibleQuestions = (currentSession?.questions || []).filter((q) => {
    if (activeCategory === 'All') return true
    return (q.category || '').toLowerCase().includes(activeCategory.toLowerCase())
  })

  const totalCount = currentSession?.questions?.length || 0
  const practicedCount = currentSession?.questions?.filter((q) => q.practiced).length || 0
  const practicedPct = totalCount ? Math.round((practicedCount * 100) / totalCount) : 0

  return (
    <Shell
      title="Interview Preparation"
      subtitle="Generate tailored technical, programming, resume-based, and HR questions with Gemini AI"
    >
      <Card
        title="Generate Practice Set"
        subtitle={
          recommendedTopics.length > 0
            ? `Recommended resume topics: ${recommendedTopics.slice(0, 5).join(', ')}`
            : 'Questions adapt to your target role and saved resume analysis'
        }
      >
        <form className="stack-form" onSubmit={generate}>
          <div className="toolbar wrap-toolbar">
            <select
              aria-label="Target role"
              value={roles.some((r) => r.name === role) ? role : '__custom__'}
              onChange={(e) => {
                if (e.target.value !== '__custom__') setRole(e.target.value)
              }}
              disabled={generating}
            >
              {roles.map((r) => (
                <option key={r.id} value={r.name}>
                  {r.name}
                </option>
              ))}
              <option value="__custom__">Custom role…</option>
            </select>

            <input
              aria-label="Role name"
              value={role}
              onChange={(e) => setRole(e.target.value)}
              placeholder="Target role"
              disabled={generating}
            />

            <input
              aria-label="Optional focus area"
              value={focus}
              onChange={(e) => setFocus(e.target.value)}
              placeholder="Optional focus (e.g. REST APIs, DSA)"
              disabled={generating}
            />

            <Button type="submit" disabled={generating}>
              {generating ? 'Generating Questions…' : 'Generate Questions'}
            </Button>
          </div>

          <label className="inline-checkbox">
            <input
              type="checkbox"
              checked={useResumeContext}
              onChange={(e) => setUseResumeContext(e.target.checked)}
              disabled={generating}
            />
            <span>Include my saved resume analysis &amp; projects as context</span>
          </label>
        </form>

        {generating && (
          <div className="notice notice-info">
            <span className="spinner inline-spinner" aria-hidden="true" /> Creating role-specific, programming, resume-based, and HR questions with sample answers…
          </div>
        )}
        <Notice message={error} tone="error" onClose={() => setError('')} />
      </Card>

      {sessions.length > 0 && currentSession ? (
        <>
          <Card
            title={`Practice Session: ${currentSession.role}`}
            subtitle={
              currentSession.usedResumeContext
                ? `Personalized with resume${currentSession.resumeFilename ? ` (${currentSession.resumeFilename})` : ''}`
                : 'Role-focused practice set'
            }
            action={
              <div className="inline-actions">
                <Badge tone="success">Source: {currentSession.source || 'Gemini'}</Badge>
                {sessions.length > 1 && (
                  <select
                    aria-label="Select previous practice session"
                    value={currentSession.id}
                    onChange={(e) => setActiveSessionId(e.target.value)}
                  >
                    {sessions.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.role} ({new Date(s.createdAt).toLocaleDateString()})
                      </option>
                    ))}
                  </select>
                )}
              </div>
            }
          >
            <ProgressBar
              value={practicedPct}
              label={`Practiced ${practicedCount} of ${totalCount} questions`}
              tone="success"
            />
            <div className="filter-pills">
              {CATEGORIES.map((cat) => (
                <button
                  key={cat}
                  type="button"
                  className={activeCategory === cat ? 'active' : ''}
                  onClick={() => setActiveCategory(cat)}
                >
                  {cat}
                </button>
              ))}
            </div>
          </Card>

          {visibleQuestions.map((q, idx) => {
            const answerVisible = Boolean(revealedAnswers[q.qid])
            return (
              <Card
                key={q.qid}
                title={`Q${idx + 1}. ${q.question}`}
                action={
                  <div className="inline-actions">
                    {q.category && <Badge tone="primary">{q.category}</Badge>}
                    {q.difficulty && (
                      <Badge
                        tone={
                          q.difficulty === 'Hard' ? 'danger' : q.difficulty === 'Easy' ? 'success' : 'warning'
                        }
                      >
                        {q.difficulty}
                      </Badge>
                    )}
                    {q.topic && <Badge tone="neutral">{q.topic}</Badge>}
                  </div>
                }
              >
                <div className="interview-controls">
                  <label className="inline-checkbox">
                    <input
                      type="checkbox"
                      checked={Boolean(q.practiced)}
                      onChange={() => togglePracticed(q.qid)}
                    />
                    <span>{q.practiced ? 'Practiced & reviewed' : 'Mark as practiced'}</span>
                  </label>

                  <Button
                    type="button"
                    variant="secondary"
                    size="sm"
                    onClick={() =>
                      setRevealedAnswers((prev) => ({ ...prev, [q.qid]: !prev[q.qid] }))
                    }
                  >
                    {answerVisible ? 'Hide Sample Answer' : 'Show Sample Answer & Key Points'}
                  </Button>
                </div>

                {answerVisible && (
                  <div className="answer-box">
                    {q.sampleAnswer && (
                      <div>
                        <strong>Sample Answer:</strong>
                        <p>{q.sampleAnswer}</p>
                      </div>
                    )}
                    {Array.isArray(q.expectedAnswerPoints) && q.expectedAnswerPoints.length > 0 && (
                      <div>
                        <strong>Key Points to Cover:</strong>
                        <ul className="bullet-list">
                          {q.expectedAnswerPoints.map((pt, i) => (
                            <li key={i}>{pt}</li>
                          ))}
                        </ul>
                      </div>
                    )}
                    {q.preparationTip && (
                      <p className="muted small-text">
                        <strong>Tip:</strong> {q.preparationTip}
                      </p>
                    )}
                  </div>
                )}

                <label className="practice-note-label" htmlFor={`note-${q.qid}`}>
                  Your practice notes / outline
                  <textarea
                    id={`note-${q.qid}`}
                    rows={2}
                    placeholder="Draft your key talking points or STAR story here…"
                    value={q.notes || ''}
                    onChange={(e) => updateNotes(q.qid, e.target.value)}
                  />
                </label>
              </Card>
            )
          })}
        </>
      ) : (
        <Card>
          <EmptyState
            title="No Interview Sessions Yet"
            description="Choose a target role above and click Generate Questions to start an interactive interview practice session."
          />
        </Card>
      )}
    </Shell>
  )
}
