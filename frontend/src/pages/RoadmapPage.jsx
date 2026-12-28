import React, { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import api, { extractApiError } from '../api'
import { Shell } from '../components/Layout'
import { Badge, Button, Card, ConfirmDialog, EmptyState, LoadingState, Notice, ProgressBar } from '../components/UI'

function findMatchingRoadmap(list, targetRole) {
  if (!Array.isArray(list) || list.length === 0) return null
  const needle = String(targetRole || '').trim().toLowerCase()
  if (needle) {
    const matched = list.find((r) => String(r.targetRole || '').trim().toLowerCase() === needle)
    if (matched) return matched
  }
  return list[0]
}

export default function RoadmapPage() {
  const [searchParams] = useSearchParams()
  const initialRoleParam = searchParams.get('role') || ''
  const initialAnalysisId = searchParams.get('analysisId') || ''

  const [roadmaps, setRoadmaps] = useState([])
  const [roles, setRoles] = useState([])
  const [role, setRole] = useState(initialRoleParam || 'Full Stack Developer')
  const [latestTargetRole, setLatestTargetRole] = useState(initialRoleParam || '')
  const [selectedRoadmapId, setSelectedRoadmapId] = useState('')
  const [filter, setFilter] = useState('all')
  const [loading, setLoading] = useState(true)
  const [generating, setGenerating] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)

  useEffect(() => {
    let active = true
    async function init() {
      setLoading(true)
      try {
        const [rmRes, rolesRes, latestRes] = await Promise.all([
          api.get('/api/roadmaps'),
          api.get('/api/job-roles'),
          api.get('/api/analysis/latest').catch(() => null),
        ])
        if (!active) return
        const rmList = Array.isArray(rmRes.data) ? rmRes.data : []
        const roleList = Array.isArray(rolesRes.data) ? rolesRes.data : []
        const activeTarget = initialRoleParam || latestRes?.data?.targetRole || rmList[0]?.targetRole || ''

        setRoadmaps(rmList)
        setRoles(roleList)
        setLatestTargetRole(activeTarget)
        if (activeTarget) {
          setRole(activeTarget)
        }

        const defaultRm = findMatchingRoadmap(rmList, activeTarget)
        setSelectedRoadmapId(defaultRm ? String(defaultRm.id) : '')
      } catch (err) {
        if (active) setError(extractApiError(err, 'Unable to load learning roadmaps.'))
      } finally {
        if (active) setLoading(false)
      }
    }
    init()
    return () => { active = false }
  }, [initialRoleParam])

  async function generate(e) {
    e.preventDefault()
    const cleanRole = role.trim()
    if (!cleanRole) {
      setError('Select or enter a target role first.')
      return
    }
    setError('')
    setSuccess('')
    setGenerating(true)
    try {
      const params = new URLSearchParams({ role: cleanRole })
      if (initialAnalysisId) params.set('analysisId', initialAnalysisId)
      const { data: created } = await api.post(`/api/roadmaps/generate?${params.toString()}`)
      const { data: refreshed } = await api.get('/api/roadmaps')
      const nextList = Array.isArray(refreshed) ? refreshed : [created]
      setRoadmaps(nextList)
      setSelectedRoadmapId(String(created.id))
      setLatestTargetRole(cleanRole)
      setFilter('all')
      setSuccess(`Generated personalized roadmap for ${cleanRole} based on your skill profile.`)
    } catch (err) {
      setError(extractApiError(err, 'Unable to generate personalized roadmap.'))
    } finally {
      setGenerating(false)
    }
  }

  async function toggleItem(item) {
    setError('')
    const nextCompleted = !item.completed
    try {
      const { data } = await api.patch(`/api/roadmaps/items/${item.id}/status`, { completed: nextCompleted })
      setRoadmaps((prev) =>
        prev.map((rm) => {
          if (rm.id !== data.roadmapId) return rm
          const nextItems = rm.items.map((it) => (it.id === item.id ? { ...it, completed: data.completed } : it))
          return {
            ...rm,
            completedCount: data.completedCount,
            totalCount: data.totalCount,
            progressPercentage: data.progressPercentage,
            items: nextItems,
          }
        })
      )
    } catch (err) {
      setError(extractApiError(err, 'Unable to update milestone progress.'))
    }
  }

  async function confirmDelete() {
    if (!deleteTarget) return
    setDeleting(true)
    setError('')
    try {
      await api.delete(`/api/roadmaps/${deleteTarget.id}`)
      const remaining = roadmaps.filter((r) => r.id !== deleteTarget.id)
      setRoadmaps(remaining)
      const nextMatch = findMatchingRoadmap(remaining, role)
      setSelectedRoadmapId(nextMatch ? String(nextMatch.id) : '')
      setSuccess(`Removed roadmap "${deleteTarget.title}".`)
      setDeleteTarget(null)
    } catch (err) {
      setError(extractApiError(err, 'Unable to delete roadmap.'))
    } finally {
      setDeleting(false)
    }
  }

  function handleSelectRoadmap(nextId) {
    setSelectedRoadmapId(nextId)
    setFilter('all')
    const found = roadmaps.find((r) => String(r.id) === String(nextId))
    if (found?.targetRole) {
      setRole(found.targetRole)
    }
  }

  const activeRoadmap =
    roadmaps.find((r) => String(r.id) === String(selectedRoadmapId)) ||
    findMatchingRoadmap(roadmaps, latestTargetRole || role) ||
    null

  const visibleItems = (activeRoadmap?.items || []).filter((item) => {
    if (filter === 'pending') return !item.completed
    if (filter === 'completed') return item.completed
    return true
  })

  const showingDifferentRole =
    Boolean(activeRoadmap && latestTargetRole) &&
    String(activeRoadmap.targetRole || '').trim().toLowerCase() !==
      String(latestTargetRole).trim().toLowerCase()

  return (
    <Shell
      title="Learning Roadmap"
      subtitle="Focused step-by-step roadmap for your active target role"
      headerAction={
        roadmaps.length > 0 && (
          <div className="roadmap-history-select">
            <label htmlFor="roadmap-switcher" className="sr-label">
              Saved Roadmaps ({roadmaps.length})
            </label>
            <select
              id="roadmap-switcher"
              aria-label="Switch saved roadmap"
              className="header-select"
              value={activeRoadmap ? String(activeRoadmap.id) : ''}
              onChange={(e) => handleSelectRoadmap(e.target.value)}
            >
              {roadmaps.map((rm) => (
                <option key={rm.id} value={rm.id}>
                  {(rm.targetRole || 'Career Path')} — {rm.completedCount ?? 0}/{rm.totalCount ?? 0} done
                  {rm.createdAt ? ` (${new Date(rm.createdAt).toLocaleDateString()})` : ''}
                </option>
              ))}
            </select>
          </div>
        )
      }
    >
      <Card title="Generate Personalized Roadmap" subtitle="Uses your latest resume analysis and missing skills as context">
        <form className="toolbar wrap-toolbar" onSubmit={generate}>
          <select
            aria-label="Target job role"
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
            aria-label="Target role text"
            value={role}
            onChange={(e) => setRole(e.target.value)}
            placeholder="Target job role"
            disabled={generating}
          />

          <Button type="submit" disabled={generating}>
            {generating ? 'Generating with Gemini AI…' : 'Generate Roadmap'}
          </Button>
        </form>

        {generating && (
          <div className="notice notice-info">
            <span className="spinner inline-spinner" aria-hidden="true" /> Building stages, tasks, and mini-projects tailored to your gaps…
          </div>
        )}
        <Notice message={success} tone="success" onClose={() => setSuccess('')} />
        <Notice message={error} tone="error" onClose={() => setError('')} />
      </Card>

      {loading ? (
        <LoadingState message="Loading your active roadmap…" />
      ) : !activeRoadmap ? (
        <Card>
          <EmptyState
            title="No Learning Roadmaps Yet"
            description="Select your target role above and click Generate Roadmap to build a saved, step-by-step plan."
          />
        </Card>
      ) : (
        <>
          {showingDifferentRole && (
            <div className="notice notice-info">
              <span>
                No saved roadmap exists yet for your latest analyzed role (<strong>{latestTargetRole}</strong>).
                Showing your saved <strong>{activeRoadmap.targetRole}</strong> roadmap — or click <strong>Generate Roadmap</strong> above for <strong>{latestTargetRole}</strong>.
              </span>
            </div>
          )}

          <div className="roadmap-toolbar-row">
            <div className="filter-pills" role="group" aria-label="Filter roadmap items">
              <button type="button" className={filter === 'all' ? 'active' : ''} onClick={() => setFilter('all')}>
                All Items ({activeRoadmap.totalCount ?? activeRoadmap.items?.length ?? 0})
              </button>
              <button type="button" className={filter === 'pending' ? 'active' : ''} onClick={() => setFilter('pending')}>
                Pending
              </button>
              <button type="button" className={filter === 'completed' ? 'active' : ''} onClick={() => setFilter('completed')}>
                Completed ({activeRoadmap.completedCount ?? 0})
              </button>
            </div>
            {roadmaps.length > 1 && (
              <span className="muted small-text">
                Showing active roadmap (1 of {roadmaps.length} saved — switch anytime from the top-right selector)
              </span>
            )}
          </div>

          <Card
            key={activeRoadmap.id}
            title={activeRoadmap.title}
            subtitle={`Target Role: ${activeRoadmap.targetRole || 'Career Path'} · ${activeRoadmap.completedCount ?? 0} of ${activeRoadmap.totalCount ?? 0} completed`}
            action={
              <div className="inline-actions">
                <Badge tone="success">{activeRoadmap.source || 'Gemini'}</Badge>
                <Button variant="ghost" size="sm" onClick={() => setDeleteTarget(activeRoadmap)}>
                  Delete
                </Button>
              </div>
            }
          >
            <ProgressBar
              value={activeRoadmap.progressPercentage ?? 0}
              label="Overall Roadmap Progress"
              tone="success"
            />

            <div className="roadmap-list">
              {visibleItems.length === 0 ? (
                <p className="muted small-text">No items match the current filter.</p>
              ) : (
                visibleItems.map((item) => (
                  <div className={`roadmap-card ${item.completed ? 'is-done' : ''}`} key={item.id}>
                    <label className="roadmap-check">
                      <input
                        type="checkbox"
                        checked={Boolean(item.completed)}
                        onChange={() => toggleItem(item)}
                      />
                      <span className="roadmap-check-title">
                        <strong>{item.topic}</strong>
                        <span className="roadmap-meta">
                          {item.phase && <Badge tone="neutral">{item.phase}</Badge>}
                          {item.priority && (
                            <Badge
                              tone={
                                item.priority.toLowerCase() === 'high'
                                  ? 'danger'
                                  : item.priority.toLowerCase() === 'low'
                                  ? 'success'
                                  : 'warning'
                              }
                            >
                              {item.priority} Priority
                            </Badge>
                          )}
                          {item.estimatedDuration && <Badge tone="info">{item.estimatedDuration}</Badge>}
                          <Badge tone={item.completed ? 'success' : 'neutral'}>
                            {item.completed ? 'Completed' : 'Pending'}
                          </Badge>
                        </span>
                      </span>
                    </label>

                    {item.description && <p className="roadmap-desc">{item.description}</p>}

                    <div className="roadmap-details">
                      {item.learningResource && (
                        <div>
                          <strong>Recommended Resource:</strong> {item.learningResource}
                        </div>
                      )}
                      {item.practicalTask && (
                        <div>
                          <strong>Practical Task:</strong> {item.practicalTask}
                        </div>
                      )}
                      {item.miniProject && (
                        <div>
                          <strong>Mini Project:</strong> {item.miniProject}
                        </div>
                      )}
                    </div>
                  </div>
                ))
              )}
            </div>
          </Card>
        </>
      )}

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete Learning Roadmap?"
        message={`This will permanently delete "${deleteTarget?.title || ''}" and its milestone progress.`}
        confirmLabel="Delete Roadmap"
        busy={deleting}
        onConfirm={confirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />
    </Shell>
  )
}
