import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { extractApiError } from '../../api'
import { Shell } from '../../components/Layout'
import { Badge, Button, Card, ConfirmDialog, LoadingState, Notice } from '../../components/UI'

export default function AdminDashboardPage() {
  const navigate = useNavigate()
  const [stats, setStats] = useState(null)
  const [roles, setRoles] = useState([])
  const [skills, setSkills] = useState([])
  const [resources, setResources] = useState([])
  const [tab, setTab] = useState('roles')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  const [roleForm, setRoleForm] = useState({ name: '', description: '' })
  const [skillName, setSkillName] = useState('')
  const [resourceForm, setResourceForm] = useState({ title: '', provider: '', url: '', skill: '' })
  const [deleteConfirm, setDeleteConfirm] = useState(null)

  async function loadAll() {
    setLoading(true)
    try {
      const [dRes, rRes, sRes, lrRes] = await Promise.all([
        api.get('/api/admin/dashboard'),
        api.get('/api/admin/roles'),
        api.get('/api/admin/skills'),
        api.get('/api/admin/resources'),
      ])
      setStats(dRes.data)
      setRoles(Array.isArray(rRes.data) ? rRes.data : [])
      setSkills(Array.isArray(sRes.data) ? sRes.data : [])
      setResources(Array.isArray(lrRes.data) ? lrRes.data : [])
    } catch (err) {
      setError(extractApiError(err, 'Unable to load admin dashboard.'))
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadAll()
  }, [])

  async function createRole(e) {
    e.preventDefault()
    setError('')
    setSuccess('')
    try {
      await api.post('/api/admin/roles', { ...roleForm, active: true })
      setRoleForm({ name: '', description: '' })
      setSuccess('Job role created.')
      await loadAll()
    } catch (err) {
      setError(extractApiError(err, 'Unable to create job role.'))
    }
  }

  async function toggleRole(role) {
    try {
      await api.put(`/api/admin/roles/${role.id}`, { active: !role.active })
      await loadAll()
    } catch (err) {
      setError(extractApiError(err, 'Unable to update job role.'))
    }
  }

  async function createSkill(e) {
    e.preventDefault()
    setError('')
    setSuccess('')
    try {
      await api.post('/api/admin/skills', { name: skillName })
      setSkillName('')
      setSuccess('Skill added.')
      await loadAll()
    } catch (err) {
      setError(extractApiError(err, 'Unable to add skill.'))
    }
  }

  async function createResource(e) {
    e.preventDefault()
    setError('')
    setSuccess('')
    try {
      await api.post('/api/admin/resources', resourceForm)
      setResourceForm({ title: '', provider: '', url: '', skill: '' })
      setSuccess('Learning resource added.')
      await loadAll()
    } catch (err) {
      setError(extractApiError(err, 'Unable to add learning resource.'))
    }
  }

  async function executeDelete() {
    if (!deleteConfirm) return
    const { kind, item } = deleteConfirm
    try {
      await api.delete(`/api/admin/${kind}/${item.id}`)
      setDeleteConfirm(null)
      setSuccess('Item deleted.')
      await loadAll()
    } catch (err) {
      setError(extractApiError(err, 'Unable to delete item.'))
    }
  }

  return (
    <Shell title="Admin Dashboard" subtitle="Platform metrics, student engagement, and career catalog management" admin>
      <Notice message={error} tone="error" onClose={() => setError('')} />
      <Notice message={success} tone="success" onClose={() => setSuccess('')} />

      {loading && !stats ? (
        <LoadingState message="Loading administration metrics…" />
      ) : (
        <>
          <div className="metrics metrics-4">
            <Card title="Registered Students">
              <strong className="metric-value">{stats?.students ?? 0}</strong>
              <p className="muted small-text">Active student accounts</p>
            </Card>
            <Card title="Job Opportunities">
              <strong className="metric-value">{stats?.activeOpportunities ?? 0}</strong>
              <p className="muted small-text">
                {stats?.opportunities ?? 0} total listing{stats?.opportunities === 1 ? '' : 's'}
              </p>
            </Card>
            <Card title="Resumes & Analyses">
              <strong className="metric-value">{stats?.analyses ?? 0}</strong>
              <p className="muted small-text">{stats?.resumes ?? 0} uploaded resumes</p>
            </Card>
            <Card title="Learning Roadmaps">
              <strong className="metric-value">{stats?.roadmaps ?? 0}</strong>
              <p className="muted small-text">{stats?.activeRoles ?? 0} active target roles</p>
            </Card>
          </div>

          <div className="two-col-grid">
            <Card
              title="Student Overview"
              subtitle="Inspect registered student profiles, target roles, and analysis activity"
              action={
                <Button size="sm" onClick={() => navigate('/admin/students')}>
                  Open Student Overview
                </Button>
              }
            >
              <p className="body-text">
                Currently tracking <strong>{stats?.students ?? 0}</strong> student accounts with{' '}
                <strong>{stats?.analyses ?? 0}</strong> saved resume analyses and{' '}
                <strong>{stats?.roadmaps ?? 0}</strong> learning roadmaps.
              </p>
            </Card>

            <Card
              title="Opportunity Management"
              subtitle="Publish, edit, toggle active status, or remove job & internship listings"
              action={
                <Button size="sm" onClick={() => navigate('/admin/opportunities')}>
                  Manage Opportunities
                </Button>
              }
            >
              <p className="body-text">
                <strong>{stats?.activeOpportunities ?? 0}</strong> active listings visible to students out of{' '}
                <strong>{stats?.opportunities ?? 0}</strong> total records.
              </p>
            </Card>
          </div>

          <Card
            title="Reference Catalogs"
            subtitle="Manage job roles, standardized skills, and learning resources stored in MySQL"
          >
            <div className="filter-pills">
              <button type="button" className={tab === 'roles' ? 'active' : ''} onClick={() => setTab('roles')}>
                Job Roles ({roles.length})
              </button>
              <button type="button" className={tab === 'skills' ? 'active' : ''} onClick={() => setTab('skills')}>
                Skills ({skills.length})
              </button>
              <button type="button" className={tab === 'resources' ? 'active' : ''} onClick={() => setTab('resources')}>
                Learning Resources ({resources.length})
              </button>
            </div>

            {tab === 'roles' && (
              <div className="catalog-pane">
                <form className="toolbar wrap-toolbar" onSubmit={createRole}>
                  <input
                    required
                    placeholder="New job role name"
                    value={roleForm.name}
                    onChange={(e) => setRoleForm({ ...roleForm, name: e.target.value })}
                  />
                  <input
                    placeholder="Short role description"
                    value={roleForm.description}
                    onChange={(e) => setRoleForm({ ...roleForm, description: e.target.value })}
                  />
                  <Button type="submit">Add Job Role</Button>
                </form>
                <div className="table">
                  {roles.map((r) => (
                    <div className="table-row" key={r.id}>
                      <div>
                        <strong>{r.name}</strong>
                        <small>{r.description || 'No description'}</small>
                      </div>
                      <div className="inline-actions">
                        <Badge tone={r.active ? 'success' : 'neutral'}>{r.active ? 'Active' : 'Inactive'}</Badge>
                        <Button variant="secondary" size="sm" onClick={() => toggleRole(r)}>
                          {r.active ? 'Disable' : 'Enable'}
                        </Button>
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() => setDeleteConfirm({ kind: 'roles', item: r, label: r.name })}
                        >
                          Delete
                        </Button>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {tab === 'skills' && (
              <div className="catalog-pane">
                <form className="toolbar wrap-toolbar" onSubmit={createSkill}>
                  <input
                    required
                    placeholder="Skill name (e.g. Docker, PostgreSQL)"
                    value={skillName}
                    onChange={(e) => setSkillName(e.target.value)}
                  />
                  <Button type="submit">Add Skill</Button>
                </form>
                {skills.length === 0 ? (
                  <p className="muted">No custom catalog skills added yet.</p>
                ) : (
                  <div className="table">
                    {skills.map((s) => (
                      <div className="table-row" key={s.id}>
                        <div>
                          <strong>{s.name}</strong>
                        </div>
                        <div className="inline-actions">
                          <Badge tone={s.active ? 'success' : 'neutral'}>{s.active ? 'Active' : 'Inactive'}</Badge>
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => setDeleteConfirm({ kind: 'skills', item: s, label: s.name })}
                          >
                            Delete
                          </Button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

            {tab === 'resources' && (
              <div className="catalog-pane">
                <form className="form-grid" onSubmit={createResource}>
                  <input
                    required
                    placeholder="Resource title"
                    value={resourceForm.title}
                    onChange={(e) => setResourceForm({ ...resourceForm, title: e.target.value })}
                  />
                  <input
                    placeholder="Provider (e.g. Spring Docs, Coursera)"
                    value={resourceForm.provider}
                    onChange={(e) => setResourceForm({ ...resourceForm, provider: e.target.value })}
                  />
                  <input
                    placeholder="Skill (e.g. Java, React)"
                    value={resourceForm.skill}
                    onChange={(e) => setResourceForm({ ...resourceForm, skill: e.target.value })}
                  />
                  <input
                    placeholder="URL (https://...)"
                    value={resourceForm.url}
                    onChange={(e) => setResourceForm({ ...resourceForm, url: e.target.value })}
                  />
                  <div className="span-2">
                    <Button type="submit">Add Resource</Button>
                  </div>
                </form>
                {resources.length === 0 ? (
                  <p className="muted">No admin-curated learning resources added yet.</p>
                ) : (
                  <div className="table">
                    {resources.map((lr) => (
                      <div className="table-row" key={lr.id}>
                        <div>
                          <strong>{lr.title}</strong>
                          <small>
                            {lr.provider || 'Provider'} · Skill: {lr.skill || 'General'}
                            {lr.url ? ` · ${lr.url}` : ''}
                          </small>
                        </div>
                        <Button
                          variant="ghost"
                          size="sm"
                          onClick={() => setDeleteConfirm({ kind: 'resources', item: lr, label: lr.title })}
                        >
                          Delete
                        </Button>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}
          </Card>
        </>
      )}

      <ConfirmDialog
        open={Boolean(deleteConfirm)}
        title="Confirm Removal"
        message={`Delete "${deleteConfirm?.label || ''}" from the catalog?`}
        confirmLabel="Delete"
        onConfirm={executeDelete}
        onCancel={() => setDeleteConfirm(null)}
      />
    </Shell>
  )
}
