import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { extractApiError } from '../api'
import { Shell } from '../components/Layout'
import { Badge, Button, Card, EmptyState, LoadingState, Notice, ProgressBar, SkillChips } from '../components/UI'

export default function SkillGapPage() {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [analyses, setAnalyses] = useState([])
  const [selectedId, setSelectedId] = useState('')

  useEffect(() => {
    let active = true
    async function load() {
      setLoading(true)
      try {
        const { data } = await api.get('/api/analysis')
        if (!active) return
        const list = Array.isArray(data) ? data : []
        setAnalyses(list)
        if (list.length > 0) setSelectedId(String(list[0].id))
      } catch (err) {
        if (active) setError(extractApiError(err, 'Unable to load skill-gap analysis.'))
      } finally {
        if (active) setLoading(false)
      }
    }
    load()
    return () => { active = false }
  }, [])

  const current = analyses.find((a) => String(a.id) === selectedId) || analyses[0] || null
  const report = current?.analysis || null
  const matchedCount = report?.matchingSkills?.length ?? 0
  const requiredCount = report?.requiredSkills?.length ?? 0

  return (
    <Shell
      title="Skill Gap Analysis"
      subtitle="Compare your evidenced resume skills against your target job role requirements"
      headerAction={
        analyses.length > 0 && (
          <select
            className="header-select"
            aria-label="Select saved analysis"
            value={selectedId}
            onChange={(e) => setSelectedId(e.target.value)}
          >
            {analyses.map((a) => (
              <option key={a.id} value={a.id}>
                {a.targetRole} — {a.resumeFilename || `Analysis #${a.id}`} ({a.matchPercentage ?? 0}%)
              </option>
            ))}
          </select>
        )
      }
    >
      <Notice message={error} tone="error" />

      {loading ? (
        <LoadingState message="Loading your skill-gap report…" />
      ) : !current || !report ? (
        <Card>
          <EmptyState
            title="No Resume Analysis Found"
            description="Upload your PDF or DOCX resume and choose a target job role to generate your skill-gap analysis."
            action={
              <Button onClick={() => navigate('/resume')}>
                Go to Resume &amp; Career Analysis
              </Button>
            }
          />
        </Card>
      ) : (
        <>
          <Card
            title={`Target Role: ${current.targetRole}`}
            subtitle={`Based on ${current.resumeFilename || 'your uploaded resume'}`}
            action={
              <div className="inline-actions">
                <Badge tone="success">{report.source || 'Gemini'}</Badge>
                <Button
                  size="sm"
                  onClick={() =>
                    navigate(`/roadmap?role=${encodeURIComponent(current.targetRole)}&analysisId=${current.id}`)
                  }
                >
                  Build Learning Roadmap
                </Button>
              </div>
            }
          >
            <div className="gap-overview">
              <div className="gap-stats">
                <div>
                  <span>Skill Coverage</span>
                  <strong>{report.matchPercentage ?? 0}%</strong>
                </div>
                <div>
                  <span>Matched / Required</span>
                  <strong>{matchedCount} / {requiredCount}</strong>
                </div>
                <div>
                  <span>Missing Skills</span>
                  <strong>{report.missingSkills?.length ?? 0}</strong>
                </div>
              </div>
              <ProgressBar
                value={report.matchPercentage ?? 0}
                label="Role Skill Coverage"
                tone={(report.matchPercentage ?? 0) >= 70 ? 'success' : 'primary'}
              />
              {report.careerReadinessSummary && (
                <p className="body-text">{report.careerReadinessSummary}</p>
              )}
            </div>
          </Card>

          <div className="analysis-grid">
            <Card title="Matched Skills" subtitle="Required role skills evidenced in your resume">
              <SkillChips items={report.matchingSkills} tone="success" emptyText="No matching skills detected yet." />
            </Card>

            <Card title="Missing Skills" subtitle="Priority skills needed to reach target role readiness">
              <SkillChips items={report.missingSkills} tone="warning" emptyText="No skill gaps identified!" />
            </Card>

            <Card title="All Candidate Skills" subtitle="Extracted from your uploaded resume">
              <SkillChips items={report.candidateSkills} tone="primary" />
            </Card>

            <Card title="Required Role Skills" subtitle={`Core competencies expected for ${current.targetRole}`}>
              <SkillChips items={report.requiredSkills} tone="neutral" />
            </Card>
          </div>

          <Card title="Skill Improvement Recommendations" subtitle="Actionable next steps to close identified gaps">
            {Array.isArray(report.improvementRecommendations) && report.improvementRecommendations.length > 0 ? (
              <ul className="bullet-list">
                {report.improvementRecommendations.map((rec, i) => (
                  <li key={i}>{rec}</li>
                ))}
              </ul>
            ) : (
              <SkillChips
                items={report.improvementSkills}
                tone="info"
                emptyText="Follow your personalized learning roadmap to practice missing skills."
              />
            )}
          </Card>
        </>
      )}
    </Shell>
  )
}
