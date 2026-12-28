import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { extractApiError, userStorageKey } from '../api'
import { Shell } from '../components/Layout'
import { Badge, Button, Card, EmptyState, Notice, ProgressBar, SkillChips } from '../components/UI'

export default function CareerAnalysisPage() {
  const navigate = useNavigate()
  const [roles, setRoles] = useState([])
  const [role, setRole] = useState('')
  const [file, setFile] = useState(null)
  const [stage, setStage] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [history, setHistory] = useState([])
  const [selected, setSelected] = useState(null)
  const [uploadedResumes, setUploadedResumes] = useState([])
  const [reanalyzeResumeId, setReanalyzeResumeId] = useState('')

  async function loadInitial() {
    try {
      const [rolesRes, histRes, resRes] = await Promise.all([
        api.get('/api/job-roles'),
        api.get('/api/analysis'),
        api.get('/api/resumes'),
      ])
      const roleList = Array.isArray(rolesRes.data) ? rolesRes.data : []
      const histList = Array.isArray(histRes.data) ? histRes.data : []
      const resumeList = Array.isArray(resRes.data) ? resRes.data : []

      setRoles(roleList)
      setHistory(histList)
      setUploadedResumes(resumeList)

      if (histList.length > 0 && !selected) {
        setSelected(histList[0])
      }
      if (resumeList.length > 0) {
        setReanalyzeResumeId(String(resumeList[0].id))
      }

      // Pre-fill target role from workspace preference or latest analysis
      try {
        const prefs = JSON.parse(localStorage.getItem(userStorageKey('profile_prefs')) || '{}')
        if (prefs.preferredRole) {
          setRole(prefs.preferredRole)
        } else if (histList[0]?.targetRole) {
          setRole(histList[0].targetRole)
        }
      } catch {
        if (histList[0]?.targetRole) setRole(histList[0].targetRole)
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to load job roles or analysis history.'))
    }
  }

  useEffect(() => {
    loadInitial()
  }, [])

  function handleFileChange(e) {
    const picked = e.target.files?.[0] || null
    setError('')
    if (!picked) {
      setFile(null)
      return
    }
    const lower = picked.name.toLowerCase()
    if (!lower.endsWith('.pdf') && !lower.endsWith('.docx')) {
      setError('Unsupported file format. Please choose a PDF or DOCX resume.')
      setFile(null)
      return
    }
    if (picked.size > 5 * 1024 * 1024) {
      setError('File exceeds the 5 MB size limit.')
      setFile(null)
      return
    }
    if (picked.size === 0) {
      setError('The selected file is empty.')
      setFile(null)
      return
    }
    setFile(picked)
  }

  async function submitUploadAndAnalyze(e) {
    e.preventDefault()
    setError('')
    setSuccess('')
    if (!file) {
      setError('Please select a PDF or DOCX resume file.')
      return
    }
    if (!role) {
      setError('Please select a target job role.')
      return
    }

    setBusy(true)
    setStage('Uploading resume to FastAPI parser & running Gemini AI analysis…')
    try {
      const fd = new FormData()
      fd.append('file', file)
      fd.append('role', role)
      const { data } = await api.post('/api/analysis/upload-and-analyze', fd)
      const created = data.analysis
      setSelected(created)
      setSuccess(
        `Parsed "${data.resume.filename}" (${data.resume.characters} chars) and completed Gemini analysis for ${role}.`
      )
      setFile(null)
      const [histRes, resRes] = await Promise.all([api.get('/api/analysis'), api.get('/api/resumes')])
      setHistory(Array.isArray(histRes.data) ? histRes.data : [])
      setUploadedResumes(Array.isArray(resRes.data) ? resRes.data : [])
    } catch (err) {
      setError(extractApiError(err, 'Resume parsing or Gemini AI analysis failed.'))
    } finally {
      setBusy(false)
      setStage('')
    }
  }

  async function reanalyzeExisting(e) {
    e.preventDefault()
    if (!reanalyzeResumeId || !role) {
      setError('Choose a previously uploaded resume and a target role.')
      return
    }
    setError('')
    setSuccess('')
    setBusy(true)
    setStage('Running Gemini AI analysis on your previously uploaded resume…')
    try {
      const { data } = await api.post(`/api/analysis/${reanalyzeResumeId}?role=${encodeURIComponent(role)}`)
      setSelected(data)
      setSuccess(`Completed Gemini analysis for ${role} using "${data.resumeFilename}".`)
      const histRes = await api.get('/api/analysis')
      setHistory(Array.isArray(histRes.data) ? histRes.data : [])
    } catch (err) {
      setError(extractApiError(err, 'Gemini AI analysis failed.'))
    } finally {
      setBusy(false)
      setStage('')
    }
  }

  const parsed = selected?.analysis || null
  const profile = parsed?.extractedProfile || {}

  return (
    <Shell
      title="Resume & Career Analysis"
      subtitle="Upload your resume and select a target job role in one unified workflow"
    >
      <div className="two-col-grid analysis-top">
        <Card
          title="1. Upload Resume & Select Target Role"
          subtitle="Text is extracted by the FastAPI PDF/DOCX parser and evaluated by Gemini AI"
        >
          <form className="stack-form" onSubmit={submitUploadAndAnalyze}>
            <label htmlFor="resume-file">
              Resume file (PDF or DOCX, max 5 MB)
              <input
                id="resume-file"
                type="file"
                accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                onChange={handleFileChange}
                disabled={busy}
              />
            </label>
            {file && (
              <div className="file-pill">
                <span>Selected: <strong>{file.name}</strong></span>
                <small>{Math.max(1, Math.round(file.size / 1024))} KB</small>
              </div>
            )}

            <label htmlFor="target-role">
              Target job role
              <select
                id="target-role"
                value={role}
                onChange={(e) => setRole(e.target.value)}
                disabled={busy}
                required
              >
                <option value="">Select target job role…</option>
                {roles.map((r) => (
                  <option key={r.id} value={r.name}>
                    {r.name}
                  </option>
                ))}
              </select>
            </label>

            {stage && (
              <div className="notice notice-info">
                <span className="spinner inline-spinner" aria-hidden="true" /> {stage}
              </div>
            )}
            <Notice message={error} tone="error" onClose={() => setError('')} />
            <Notice message={success} tone="success" onClose={() => setSuccess('')} />

            <div className="inline-actions">
              <Button type="submit" disabled={busy}>
                {busy ? 'Analyzing…' : 'Upload & Analyze Career'}
              </Button>
              {uploadedResumes.length > 0 && (
                <div className="reanalyze-box">
                  <select
                    aria-label="Previously uploaded resume"
                    value={reanalyzeResumeId}
                    onChange={(e) => setReanalyzeResumeId(e.target.value)}
                    disabled={busy}
                  >
                    {uploadedResumes.map((r) => (
                      <option key={r.id} value={r.id}>
                        Reuse: {r.filename} ({r.characters} chars)
                      </option>
                    ))}
                  </select>
                  <Button type="button" variant="secondary" onClick={reanalyzeExisting} disabled={busy}>
                    Re-analyze Selected
                  </Button>
                </div>
              )}
            </div>
          </form>
        </Card>

        <Card title="Saved Analyses History" subtitle={`${history.length} saved analysis report${history.length === 1 ? '' : 's'}`}>
          {history.length === 0 ? (
            <EmptyState
              title="No analyses yet"
              description="Submit a resume and target role on the left to generate your first AI analysis."
            />
          ) : (
            <div className="history-list">
              {history.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  className={`history-item ${selected?.id === item.id ? 'active' : ''}`}
                  onClick={() => setSelected(item)}
                >
                  <div>
                    <strong>{item.targetRole}</strong>
                    <small>{item.resumeFilename || 'Uploaded resume'}</small>
                  </div>
                  <div className="history-badges">
                    <Badge tone={item.matchPercentage >= 70 ? 'success' : item.matchPercentage >= 40 ? 'warning' : 'danger'}>
                      {item.matchPercentage ?? 0}% match
                    </Badge>
                    <Badge tone="neutral">{item.source || 'Gemini'}</Badge>
                  </div>
                </button>
              ))}
            </div>
          )}
        </Card>
      </div>

      {parsed && (
        <div className="analysis-report">
          <Card
            title={`Analysis Report: ${selected.targetRole}`}
            subtitle={`Resume: ${selected.resumeFilename || 'Saved upload'}`}
            action={
              <div className="inline-actions">
                <Badge tone="success">Source: {parsed.source || selected.source || 'Gemini'}</Badge>
                <Button variant="secondary" size="sm" onClick={() => navigate('/skills')}>
                  Open Skill Gap View
                </Button>
                <Button
                  size="sm"
                  onClick={() =>
                    navigate(`/roadmap?role=${encodeURIComponent(selected.targetRole)}&analysisId=${selected.id}`)
                  }
                >
                  Generate Roadmap
                </Button>
              </div>
            }
          >
            <div className="report-hero">
              <div className="score-card">
                <span className="score-label">Role Readiness Match</span>
                <strong className="score-value">{parsed.matchPercentage ?? 0}%</strong>
                <ProgressBar value={parsed.matchPercentage ?? 0} tone="primary" />
              </div>
              <div className="summary-block">
                <h4>Candidate Summary</h4>
                <p>{parsed.resumeSummary || 'No summary returned.'}</p>
                {parsed.careerReadinessSummary && (
                  <>
                    <h4>Career Readiness Assessment</h4>
                    <p>{parsed.careerReadinessSummary}</p>
                  </>
                )}
              </div>
            </div>
          </Card>

          <div className="analysis-grid">
            <Card title="Candidate Information & Education">
              <div className="kv-list">
                {profile.name && <div><span>Name</span><strong>{profile.name}</strong></div>}
                {profile.email && <div><span>Email</span><strong>{profile.email}</strong></div>}
                {profile.phone && <div><span>Phone</span><strong>{profile.phone}</strong></div>}
                {profile.location && <div><span>Location</span><strong>{profile.location}</strong></div>}
              </div>
              <div className="subsection">
                <h4>Education</h4>
                <ListItems items={profile.education} emptyText="No education details extracted." />
              </div>
              <div className="subsection">
                <h4>Certifications</h4>
                <ListItems items={profile.certifications} emptyText="No certifications listed in resume." />
              </div>
            </Card>

            <Card title="Extracted Skills Breakdown">
              <div className="subsection">
                <h4>Technical Skills</h4>
                <SkillChips
                  items={profile.technicalSkills?.length ? profile.technicalSkills : parsed.candidateSkills}
                  tone="primary"
                />
              </div>
              <div className="subsection">
                <h4>Programming Languages</h4>
                <SkillChips items={profile.programmingLanguages} tone="info" emptyText="Not separated in this record." />
              </div>
              <div className="subsection">
                <h4>Tools &amp; Technologies</h4>
                <SkillChips items={profile.toolsAndTechnologies} tone="neutral" emptyText="Not separated in this record." />
              </div>
            </Card>

            <Card title="Experience & Projects">
              <div className="subsection">
                <h4>Work / Internship Experience</h4>
                <ListItems items={profile.experience} emptyText="No prior work experience listed in resume." />
              </div>
              <div className="subsection">
                <h4>Projects</h4>
                <ListItems items={profile.projects} emptyText="No project details extracted." />
              </div>
            </Card>

            <Card title="Strengths, Skill Gaps & Recommendations">
              <div className="subsection">
                <h4>Existing Strengths</h4>
                <SkillChips
                  items={parsed.strengths?.length ? parsed.strengths : parsed.matchingSkills}
                  tone="success"
                  emptyText="See matching skills."
                />
              </div>
              <div className="subsection">
                <h4>Missing Skills for {selected.targetRole}</h4>
                <SkillChips items={parsed.missingSkills} tone="warning" emptyText="No missing skills identified!" />
              </div>
              <div className="subsection">
                <h4>Recommended Improvements</h4>
                <ListItems
                  items={
                    parsed.improvementRecommendations?.length
                      ? parsed.improvementRecommendations
                      : parsed.improvementSkills
                  }
                  emptyText="No improvement notes provided."
                />
              </div>
            </Card>
          </div>
        </div>
      )}
    </Shell>
  )
}

function ListItems({ items, emptyText }) {
  if (!Array.isArray(items) || items.length === 0) {
    return <p className="muted small-text">{emptyText}</p>
  }
  return (
    <ul className="bullet-list">
      {items.map((item, idx) => (
        <li key={idx}>{typeof item === 'string' ? item : JSON.stringify(item)}</li>
      ))}
    </ul>
  )
}
