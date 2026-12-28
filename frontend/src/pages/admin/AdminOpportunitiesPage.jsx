import React, { useEffect, useState } from 'react'
import api, { extractApiError } from '../../api'
import { Shell } from '../../components/Layout'
import { Badge, Button, Card, ConfirmDialog, EmptyState, LoadingState, Modal, Notice } from '../../components/UI'

const emptyForm = {
  title: '',
  company: '',
  location: '',
  typeName: 'Internship',
  description: '',
  active: true,
}

export default function AdminOpportunitiesPage() {
  const [rows, setRows] = useState([])
  const [query, setQuery] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  const [createForm, setCreateForm] = useState(emptyForm)
  const [editing, setEditing] = useState(null)
  const [editSaving, setEditSaving] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)

  async function load() {
    setLoading(true)
    try {
      const { data } = await api.get('/api/admin/opportunities')
      setRows(Array.isArray(data) ? data : [])
    } catch (err) {
      setError(extractApiError(err, 'Unable to load opportunities.'))
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load()
  }, [])

  async function create(e) {
    e.preventDefault()
    setError('')
    setSuccess('')
    if (!createForm.title.trim() || !createForm.company.trim()) {
      setError('Both Title and Company are required.')
      return
    }
    setSaving(true)
    try {
      await api.post('/api/admin/opportunities', createForm)
      setCreateForm(emptyForm)
      setSuccess('Opportunity created successfully.')
      await load()
    } catch (err) {
      setError(extractApiError(err, 'Unable to create opportunity.'))
    } finally {
      setSaving(false)
    }
  }

  async function saveEdit(e) {
    e.preventDefault()
    if (!editing) return
    setError('')
    setSuccess('')
    if (!editing.title?.trim() || !editing.company?.trim()) {
      setError('Both Title and Company are required.')
      return
    }
    setEditSaving(true)
    try {
      await api.put(`/api/admin/opportunities/${editing.id}`, {
        title: editing.title.trim(),
        company: editing.company.trim(),
        location: editing.location || '',
        typeName: editing.typeName || 'Job',
        description: editing.description || '',
        active: Boolean(editing.active),
      })
      setSuccess(`Updated "${editing.title.trim()}".`)
      setEditing(null)
      await load()
    } catch (err) {
      setError(extractApiError(err, 'Unable to update opportunity.'))
    } finally {
      setEditSaving(false)
    }
  }

  async function confirmDelete() {
    if (!deleteTarget) return
    setDeleting(true)
    setError('')
    setSuccess('')
    try {
      await api.delete(`/api/admin/opportunities/${deleteTarget.id}`)
      setSuccess(`Deleted "${deleteTarget.title}".`)
      setDeleteTarget(null)
      await load()
    } catch (err) {
      setError(extractApiError(err, 'Unable to delete opportunity.'))
    } finally {
      setDeleting(false)
    }
  }

  const q = query.trim().toLowerCase()
  const filtered = rows.filter((r) => {
    if (!q) return true
    return (
      (r.title || '').toLowerCase().includes(q) ||
      (r.company || '').toLowerCase().includes(q) ||
      (r.location || '').toLowerCase().includes(q) ||
      (r.typeName || '').toLowerCase().includes(q)
    )
  })

  return (
    <Shell title="Opportunity Management" subtitle="Create, edit, publish, and remove student job & internship listings" admin>
      <Card title="Add New Opportunity" subtitle="Required fields: Title and Company">
        <Notice message={success} tone="success" onClose={() => setSuccess('')} />
        <Notice message={error} tone="error" onClose={() => setError('')} />

        <form className="form-grid" onSubmit={create}>
          <label htmlFor="opp-title">
            Title *
            <input
              id="opp-title"
              required
              placeholder="e.g. Junior Java Developer Intern"
              value={createForm.title}
              onChange={(e) => setCreateForm({ ...createForm, title: e.target.value })}
            />
          </label>

          <label htmlFor="opp-company">
            Company *
            <input
              id="opp-company"
              required
              placeholder="e.g. Acme Cloud Labs"
              value={createForm.company}
              onChange={(e) => setCreateForm({ ...createForm, company: e.target.value })}
            />
          </label>

          <label htmlFor="opp-location">
            Location
            <input
              id="opp-location"
              placeholder="e.g. Remote / Hyderabad"
              value={createForm.location}
              onChange={(e) => setCreateForm({ ...createForm, location: e.target.value })}
            />
          </label>

          <label htmlFor="opp-type">
            Category
            <select
              id="opp-type"
              value={createForm.typeName}
              onChange={(e) => setCreateForm({ ...createForm, typeName: e.target.value })}
            >
              <option value="Internship">Internship</option>
              <option value="Job">Job</option>
              <option value="General">General</option>
            </select>
          </label>

          <label htmlFor="opp-desc" className="span-2">
            Description &amp; Requirements
            <textarea
              id="opp-desc"
              rows={3}
              placeholder="Summarize responsibilities, required skills, and how students should prepare or apply…"
              value={createForm.description}
              onChange={(e) => setCreateForm({ ...createForm, description: e.target.value })}
            />
          </label>

          <label className="inline-checkbox span-2">
            <input
              type="checkbox"
              checked={createForm.active}
              onChange={(e) => setCreateForm({ ...createForm, active: e.target.checked })}
            />
            <span>Active (visible to students immediately)</span>
          </label>

          <div className="span-2">
            <Button type="submit" disabled={saving}>
              {saving ? 'Creating…' : 'Create Opportunity'}
            </Button>
          </div>
        </form>
      </Card>

      <Card
        title="Managed Opportunities"
        subtitle={`${filtered.length} listing${filtered.length === 1 ? '' : 's'}`}
        action={
          <input
            aria-label="Filter managed opportunities"
            className="inline-search"
            placeholder="Search listings…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        }
      >
        {loading ? (
          <LoadingState message="Loading opportunities…" />
        ) : filtered.length === 0 ? (
          <EmptyState
            title="No Opportunities Found"
            description="Use the form above to add a job or internship listing."
          />
        ) : (
          <div className="table">
            {filtered.map((r) => (
              <div className="table-row" key={r.id}>
                <div>
                  <div className="row-title-line">
                    <strong>{r.title}</strong>
                    <Badge tone={r.typeName === 'Internship' ? 'info' : 'primary'}>{r.typeName || 'Job'}</Badge>
                    <Badge tone={r.active ? 'success' : 'neutral'}>{r.active ? 'Active' : 'Hidden'}</Badge>
                  </div>
                  <small>
                    {r.company || 'Company'} · {r.location || 'Location flexible'}
                  </small>
                  {r.description && <p className="row-desc">{r.description}</p>}
                </div>
                <div className="inline-actions">
                  <Button variant="secondary" size="sm" onClick={() => setEditing({ ...r })}>
                    Edit
                  </Button>
                  <Button variant="danger" size="sm" onClick={() => setDeleteTarget(r)}>
                    Delete
                  </Button>
                </div>
              </div>
            ))}
          </div>
        )}
      </Card>

      <Modal
        open={Boolean(editing)}
        title="Edit Opportunity"
        onClose={() => setEditing(null)}
      >
        {editing && (
          <form className="form-grid" onSubmit={saveEdit}>
            <label htmlFor="edit-title">
              Title *
              <input
                id="edit-title"
                required
                value={editing.title ?? ''}
                onChange={(e) => setEditing({ ...editing, title: e.target.value })}
              />
            </label>

            <label htmlFor="edit-company">
              Company *
              <input
                id="edit-company"
                required
                value={editing.company ?? ''}
                onChange={(e) => setEditing({ ...editing, company: e.target.value })}
              />
            </label>

            <label htmlFor="edit-location">
              Location
              <input
                id="edit-location"
                value={editing.location ?? ''}
                onChange={(e) => setEditing({ ...editing, location: e.target.value })}
              />
            </label>

            <label htmlFor="edit-type">
              Category
              <select
                id="edit-type"
                value={editing.typeName || 'Job'}
                onChange={(e) => setEditing({ ...editing, typeName: e.target.value })}
              >
                <option value="Internship">Internship</option>
                <option value="Job">Job</option>
                <option value="General">General</option>
              </select>
            </label>

            <label htmlFor="edit-desc" className="span-2">
              Description
              <textarea
                id="edit-desc"
                rows={4}
                value={editing.description ?? ''}
                onChange={(e) => setEditing({ ...editing, description: e.target.value })}
              />
            </label>

            <label className="inline-checkbox span-2">
              <input
                type="checkbox"
                checked={Boolean(editing.active)}
                onChange={(e) => setEditing({ ...editing, active: e.target.checked })}
              />
              <span>Active (visible to students)</span>
            </label>

            <div className="span-2 inline-actions end-actions">
              <Button type="button" variant="secondary" onClick={() => setEditing(null)} disabled={editSaving}>
                Cancel
              </Button>
              <Button type="submit" disabled={editSaving}>
                {editSaving ? 'Saving…' : 'Save Changes'}
              </Button>
            </div>
          </form>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete Opportunity?"
        message={`Are you sure you want to permanently delete "${deleteTarget?.title || ''}"? Any student bookmarks for this listing will also be cleared.`}
        confirmLabel="Delete Opportunity"
        busy={deleting}
        onConfirm={confirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />
    </Shell>
  )
}
