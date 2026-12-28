import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { extractApiError } from '../api'
import { Shell } from '../components/Layout'
import { Badge, Button, Card, LoadingState, Notice, ProgressBar, SkillChips } from '../components/UI'

export default function StudentDashboard() {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [profile, setProfile] = useState(null)
  const [analyses, setAnalyses] = useState([])
  const [roadmaps, setRoadmaps] = useState([])
  const [savedOpps, setSavedOpps] = useState([])
  const [aiStatus, setAiStatus] = useState(null)

  useEffect(() => {
    let active = true
    async function load() {
      setLoading(true)
      try {
        const [p, a, r, s, ai] = await Promise.all([
          api.get('/api/profile'),
          api.get('/api/analysis'),
          api.get('/api/roadmaps'),
          api.get('/api/opportunities/saved'),
          api.get('/api/ai/status').catch(() => ({ data: { configured: false } })),
        ])
        if (!active) return
        setProfile(p.data)
        setAnalyses(Array.isArray(a.data) ? a.data : [])
        setRoadmaps(Array.isArray(r.data) ? r.data : [])
        setSavedOpps(Array.isArray(s.data) ? s.data : [])
        setAiStatus(ai.data)
      } catch (err) {
        if (active) setError(extractApiError(err, 'Unable to load dashboard data.'))
      } finally {
        if (active) setLoading(false)
      }
    }
    load()
    return () => { active = false }
  }, [])

  const latestAnalysis = analyses[0]?.analysis || null
  const latestRoadmap = roadmaps[0] || null
  const roadmapProgress = latestRoadmap?.progressPercentage ?? 0

  return (
    <Shell
      title={`Welcome back${profile?.fullName ? `, ${profile.fullName.split(' ')[0]}` : ''}`}
      subtitle="Your personalized AI career preparation hub"
      headerAction={
        aiStatus && (
          <Badge tone={aiStatus.configured ? 'success' : 'warning'}>
            {aiStatus.configured ? `Gemini AI Ready (${aiStatus.model || 'Configured'})` : 'Gemini AI Not Configured'}
          </Badge>
        )
      }
    >
      <Notice message={error} tone="error" />
      {loading ? (
        <LoadingState message="Loading your career workspace…" />
      ) : (
        <>
          <div className="metrics metrics-4">
            <Card title="Latest Skill Match">
              <strong className="metric-value">
                {latestAnalysis ? `${latestAnalysis.matchPercentage ?? 0}%` : '—'}
              </strong>
              <p className="muted small-text">
                {latestAnalysis ? latestAnalysis.targetRole : 'Run resume analysis'}
              </p>
            </Card>
            <Card title="Roadmap Progress">
              <strong className="metric-value">{roadmapProgress}%</strong>
              <p className="muted small-text">
                {latestRoadmap
                  ? `${latestRoadmap.completedCount ?? 0} of ${latestRoadmap.totalCount ?? 0} milestones`
                  : 'No roadmap generated yet'}
              </p>
            </Card>
            <Card title="Saved Analyses">
              <strong className="metric-value">{analyses.length}</strong>
              <p className="muted small-text">
                {profile?.resumeCount || 0} resume{profile?.resumeCount === 1 ? '' : 's'} uploaded
              </p>
            </Card>
            <Card title="Saved Opportunities">
              <strong className="metric-value">{savedOpps.length}</strong>
              <p className="muted small-text">Bookmarked roles &amp; internships</p>
            </Card>
          </div>

          <div className="dashboard-grid">
            <Card
              title="Recommended Workflow"
              subtitle="Follow these steps from resume parsing to interview readiness"
            >
              <div className="workflow-steps">
                <div className="workflow-step">
                  <div>
                    <Badge tone={profile?.collegeName || profile?.degree ? 'success' : 'neutral'}>
                      Step 1
                    </Badge>
                    <h4>Complete Your Academic Profile</h4>
                    <p>Keep your degree, branch, and graduation year up to date.</p>
                  </div>
                  <Button variant="secondary" size="sm" onClick={() => navigate('/profile')}>
                    Open Profile
                  </Button>
                </div>

                <div className="workflow-step">
                  <div>
                    <Badge tone={latestAnalysis ? 'success' : 'primary'}>Step 2</Badge>
                    <h4>Upload Resume &amp; Select Target Role</h4>
                    <p>Extract PDF/DOCX text via FastAPI and evaluate readiness with Gemini AI.</p>
                  </div>
                  <Button size="sm" onClick={() => navigate('/resume')}>
                    {latestAnalysis ? 'New Analysis' : 'Analyze Resume'}
                  </Button>
                </div>

                <div className="workflow-step">
                  <div>
                    <Badge tone={latestAnalysis ? 'primary' : 'neutral'}>Step 3</Badge>
                    <h4>Inspect Skill Gaps &amp; Build Roadmap</h4>
                    <p>Review matched vs missing skills and generate an actionable learning plan.</p>
                  </div>
                  <div className="inline-actions">
                    <Button variant="secondary" size="sm" onClick={() => navigate('/skills')}>
                      Skill Gap
                    </Button>
                    <Button variant="secondary" size="sm" onClick={() => navigate('/roadmap')}>
                      Roadmap
                    </Button>
                  </div>
                </div>

                <div className="workflow-step">
                  <div>
                    <Badge tone="neutral">Step 4</Badge>
                    <h4>Practice Interviews &amp; Consult AI Mentor</h4>
                    <p>Prepare role-specific questions and ask tailored career questions.</p>
                  </div>
                  <div className="inline-actions">
                    <Button variant="secondary" size="sm" onClick={() => navigate('/interview')}>
                      Interview Prep
                    </Button>
                    <Button variant="secondary" size="sm" onClick={() => navigate('/chat')}>
                      AI Mentor
                    </Button>
                  </div>
                </div>
              </div>
            </Card>

            <div className="stack-col">
              <Card
                title="Latest Career Snapshot"
                action={
                  latestAnalysis && (
                    <Button variant="secondary" size="sm" onClick={() => navigate('/skills')}>
                      Full Gap Report
                    </Button>
                  )
                }
              >
                {latestAnalysis ? (
                  <>
                    <div className="snapshot-header">
                      <Badge tone="primary">{latestAnalysis.targetRole}</Badge>
                      <Badge tone="success">{latestAnalysis.source || 'Gemini'}</Badge>
                    </div>
                    <p className="body-text">{latestAnalysis.resumeSummary}</p>
                    <ProgressBar
                      value={latestAnalysis.matchPercentage ?? 0}
                      label="Skill Coverage"
                      tone="primary"
                    />
                    <div className="subsection">
                      <h5>Top Missing Skills</h5>
                      <SkillChips
                        items={(latestAnalysis.missingSkills || []).slice(0, 6)}
                        tone="warning"
                        emptyText="No missing skills flagged."
                      />
                    </div>
                  </>
                ) : (
                  <p className="muted">
                    Upload a PDF or DOCX resume together with a target job role to unlock your skill match and personalized mentoring.
                  </p>
                )}
              </Card>

              <Card
                title="Active Learning Roadmap"
                action={
                  <Button variant="secondary" size="sm" onClick={() => navigate('/roadmap')}>
                    {latestRoadmap ? 'Continue Learning' : 'Create Roadmap'}
                  </Button>
                }
              >
                {latestRoadmap ? (
                  <>
                    <p className="strong-line">{latestRoadmap.title}</p>
                    <ProgressBar
                      value={roadmapProgress}
                      label={`${latestRoadmap.completedCount} / ${latestRoadmap.totalCount} completed`}
                      tone="success"
                    />
                    <ul className="compact-list">
                      {(latestRoadmap.items || [])
                        .filter((i) => !i.completed)
                        .slice(0, 3)
                        .map((item) => (
                          <li key={item.id}>
                            <strong>{item.topic}</strong>
                            <span>{item.phase} · {item.estimatedDuration || 'Self-paced'}</span>
                          </li>
                        ))}
                    </ul>
                  </>
                ) : (
                  <p className="muted">No saved learning roadmap yet.</p>
                )}
              </Card>
            </div>
          </div>
        </>
      )}
    </Shell>
  )
}
