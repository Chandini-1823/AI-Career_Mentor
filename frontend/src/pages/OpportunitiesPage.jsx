import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { extractApiError } from '../api'
import { Shell } from '../components/Layout'
import { Badge, Button, Card, EmptyState, LoadingState, Modal, Notice, ProgressBar } from '../components/UI'

export default function OpportunitiesPage({ savedOnly = false }) {
  const navigate = useNavigate()
  const [tab, setTab] = useState('recommended')
  const [items, setItems] = useState([])
  const [savedIds, setSavedIds] = useState(new Set())
  const [recommendationMeta, setRecommendationMeta] = useState({
    hasAnalysis: false,
    hasPersonalization: false,
    targetRole: '',
    studentSkills: [],
    targetRoleLinks: {},
  })
  const [search, setSearch] = useState('')
  const [type, setType] = useState('')
  const [location, setLocation] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [detailItem, setDetailItem] = useState(null)

  async function load(overrides = {}) {
    setLoading(true)
    setError('')
    const activeTab = overrides.tab !== undefined ? overrides.tab : tab
    const activeType = overrides.type !== undefined ? overrides.type : type
    const activeLocation = overrides.location !== undefined ? overrides.location : location
    const activeSearch = overrides.search !== undefined ? overrides.search : search

    try {
      const params = new URLSearchParams()
      if (activeType) params.set('type', activeType)
      if (activeLocation.trim()) params.set('location', activeLocation.trim())
      if (activeSearch.trim()) params.set('search', activeSearch.trim())
      const query = params.toString() ? `?${params.toString()}` : ''

      const savedRes = await api.get('/api/opportunities/saved')
      const savedList = Array.isArray(savedRes.data) ? savedRes.data : []
      setSavedIds(new Set(savedList.map((s) => s.id)))

      if (savedOnly) {
        const sFilter = activeSearch.trim().toLowerCase()
        const tFilter = activeType.toLowerCase()
        const lFilter = activeLocation.trim().toLowerCase()
        setItems(
          savedList.filter((o) => {
            const matchType = !tFilter || (o.typeName || '').toLowerCase().includes(tFilter)
            const matchLoc = !lFilter || (o.location || '').toLowerCase().includes(lFilter)
            const matchSearch =
              !sFilter ||
              (o.title || '').toLowerCase().includes(sFilter) ||
              (o.company || '').toLowerCase().includes(sFilter) ||
              (o.description || '').toLowerCase().includes(sFilter)
            return matchType && matchLoc && matchSearch
          })
        )
      } else if (activeTab === 'recommended') {
        const recRes = await api.get(`/api/opportunities/recommended${query}`)
        const payload = recRes.data || {}
        setRecommendationMeta({
          hasAnalysis: Boolean(payload.hasAnalysis),
          hasPersonalization: Boolean(payload.hasPersonalization),
          targetRole: payload.targetRole || '',
          studentSkills: Array.isArray(payload.studentSkills) ? payload.studentSkills : [],
          targetRoleLinks: payload.targetRoleLinks || {},
        })
        setItems(Array.isArray(payload.opportunities) ? payload.opportunities : [])
      } else {
        const allRes = await api.get(`/api/opportunities${query}`)
        setItems(Array.isArray(allRes.data) ? allRes.data : [])
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to load opportunities.'))
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load()
  }, [type, savedOnly, tab])

  function handleSearchSubmit(e) {
    e.preventDefault()
    load()
  }

  async function toggleSave(opp) {
    setError('')
    setNotice('')
    const isSaved = savedIds.has(opp.id)
    try {
      await api({
        method: isSaved ? 'delete' : 'post',
        url: `/api/opportunities/${opp.id}/save`,
      })
      setNotice(isSaved ? `Removed "${opp.title}" from saved opportunities.` : `Saved "${opp.title}".`)
      await load()
      if (detailItem?.id === opp.id) {
        setDetailItem({ ...detailItem, saved: !isSaved })
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to update saved opportunities.'))
    }
  }

  async function openDetails(opp) {
    try {
      const { data } = await api.get(`/api/opportunities/${opp.id}`)
      setDetailItem({
        ...opp,
        ...data,
        saved: data.saved ?? savedIds.has(opp.id),
      })
    } catch {
      setDetailItem({ ...opp, saved: savedIds.has(opp.id) })
    }
  }

  const showingRecommended = !savedOnly && tab === 'recommended'
  const roleLinks = recommendationMeta.targetRoleLinks || {}

  return (
    <Shell
      title={savedOnly ? 'Saved Opportunities' : 'Job & Internship Opportunities'}
      subtitle={
        savedOnly
          ? 'Manage jobs and internships you have bookmarked'
          : showingRecommended
          ? 'Personalized matches ranked by your target job role and extracted resume skills'
          : 'Browse all active admin-curated job and internship openings'
      }
    >
      {!savedOnly && (
        <div className="opportunity-tabs-bar">
          <div className="filter-pills" role="tablist" aria-label="Opportunities view">
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'recommended'}
              className={tab === 'recommended' ? 'active' : ''}
              onClick={() => setTab('recommended')}
            >
              Recommended for You
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'all'}
              className={tab === 'all' ? 'active' : ''}
              onClick={() => setTab('all')}
            >
              All Opportunities
            </button>
          </div>
          {showingRecommended && recommendationMeta.hasPersonalization && (
            <div className="inline-actions">
              <Badge tone="primary">
                Target Role: {recommendationMeta.targetRole || 'From Profile'}
              </Badge>
              <Badge tone="info">
                {recommendationMeta.studentSkills.length} resume skill
                {recommendationMeta.studentSkills.length === 1 ? '' : 's'} matched
              </Badge>
            </div>
          )}
        </div>
      )}

      {showingRecommended && recommendationMeta.hasPersonalization && recommendationMeta.targetRole && (
        <Card
          title={`Find Live Jobs for My Target Role: ${recommendationMeta.targetRole}`}
          subtitle="Search live openings directly on external job boards tailored to your analyzed target role"
          className="live-jobs-banner"
        >
          <div className="inline-actions">
            {roleLinks.linkedin && (
              <a
                className="btn btn-primary btn-sm external-link-btn"
                href={roleLinks.linkedin}
                target="_blank"
                rel="noopener noreferrer"
              >
                LinkedIn Jobs ↗
              </a>
            )}
            {roleLinks.internshala && (
              <a
                className="btn btn-secondary btn-sm external-link-btn"
                href={roleLinks.internshala}
                target="_blank"
                rel="noopener noreferrer"
              >
                Internshala ↗
              </a>
            )}
            {roleLinks.naukri && (
              <a
                className="btn btn-secondary btn-sm external-link-btn"
                href={roleLinks.naukri}
                target="_blank"
                rel="noopener noreferrer"
              >
                Naukri ↗
              </a>
            )}
          </div>
        </Card>
      )}

      <Card>
        <form className="toolbar wrap-toolbar" onSubmit={handleSearchSubmit}>
          <input
            aria-label="Search opportunities"
            placeholder="Search by title, company, or skill…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <select aria-label="Filter by category" value={type} onChange={(e) => setType(e.target.value)}>
            <option value="">All categories</option>
            <option value="Internship">Internship</option>
            <option value="Job">Job</option>
            <option value="General">General</option>
          </select>
          <input
            aria-label="Filter by location"
            placeholder="Location (e.g. Remote, Bengaluru)"
            value={location}
            onChange={(e) => setLocation(e.target.value)}
          />
          <Button type="submit">Apply Filters</Button>
          {(search || type || location) && (
            <Button
              type="button"
              variant="secondary"
              onClick={() => {
                setSearch('')
                setType('')
                setLocation('')
                load({ search: '', type: '', location: '' })
              }}
            >
              Reset
            </Button>
          )}
        </form>
        <Notice message={notice} tone="success" onClose={() => setNotice('')} />
        <Notice message={error} tone="error" onClose={() => setError('')} />
      </Card>

      {loading ? (
        <LoadingState message="Loading opportunities…" />
      ) : showingRecommended && !recommendationMeta.hasPersonalization ? (
        <Card>
          <EmptyState
            title="Analyze Your Resume for Personalized Matches"
            description="Upload your resume and select a target job role in Resume & Career Analysis first so we can match opportunities to your extracted skills and career goal."
            action={
              <div className="inline-actions">
                <Button onClick={() => navigate('/resume')}>
                  Go to Resume &amp; Career Analysis
                </Button>
                <Button variant="secondary" onClick={() => setTab('all')}>
                  Browse All Opportunities
                </Button>
              </div>
            }
          />
        </Card>
      ) : items.length === 0 ? (
        <Card>
          <EmptyState
            title={
              savedOnly
                ? 'No Saved Opportunities'
                : showingRecommended
                ? 'No Personalized Matches Found'
                : 'No Opportunities Found'
            }
            description={
              savedOnly
                ? 'Bookmark jobs or internships from Job Opportunities to track them here.'
                : showingRecommended
                ? `None of the current filtered listings matched your target role (${recommendationMeta.targetRole || 'selected'}) or resume skills yet. Switch to All Opportunities to browse every opening.`
                : search || type || location
                ? 'Try clearing your search filters to view all active opportunities.'
                : 'No opportunities have been published by administrators yet.'
            }
            action={
              showingRecommended ? (
                <Button variant="secondary" onClick={() => setTab('all')}>
                  View All Opportunities
                </Button>
              ) : null
            }
          />
        </Card>
      ) : (
        <div className="cards-grid">
          {items.map((o) => {
            const isSaved = savedIds.has(o.id) || Boolean(o.saved)
            const hasScore = typeof o.matchScore === 'number'
            const applyHref = o.applyUrl || o.applyLinks?.linkedin
            return (
              <Card
                key={o.id}
                title={o.title}
                subtitle={`${o.company || 'Employer'} · ${o.location || 'Location flexible'}`}
                action={
                  <div className="inline-actions">
                    {hasScore && (
                      <Badge tone={o.matchScore >= 60 ? 'success' : o.matchScore >= 30 ? 'primary' : 'neutral'}>
                        {o.matchScore}% match
                      </Badge>
                    )}
                    <Badge tone={o.typeName === 'Internship' ? 'info' : 'primary'}>
                      {o.typeName || 'Opportunity'}
                    </Badge>
                  </div>
                }
              >
                {hasScore && <ProgressBar value={o.matchScore} tone={o.matchScore >= 60 ? 'success' : 'primary'} />}

                {o.matchReason && <p className="match-reason">{o.matchReason}</p>}

                {Array.isArray(o.matchedSkills) && o.matchedSkills.length > 0 && (
                  <div className="chips opp-matched-chips">
                    {o.matchedSkills.map((sk) => (
                      <span key={sk} className="chip chip-success">
                        {sk}
                      </span>
                    ))}
                  </div>
                )}

                <p className="body-text">
                  {o.description
                    ? o.description.length > 160
                      ? `${o.description.slice(0, 160)}…`
                      : o.description
                    : 'No detailed description provided.'}
                </p>

                {o.applyLinks && (
                  <div className="portal-quick-links">
                    <span>Search on:</span>
                    {o.applyLinks.linkedin && (
                      <a href={o.applyLinks.linkedin} target="_blank" rel="noopener noreferrer">
                        LinkedIn ↗
                      </a>
                    )}
                    {o.applyLinks.internshala && (
                      <a href={o.applyLinks.internshala} target="_blank" rel="noopener noreferrer">
                        Internshala ↗
                      </a>
                    )}
                    {o.applyLinks.naukri && (
                      <a href={o.applyLinks.naukri} target="_blank" rel="noopener noreferrer">
                        Naukri ↗
                      </a>
                    )}
                  </div>
                )}

                <div className="card-footer-actions">
                  {applyHref && (
                    <a
                      className="btn btn-primary btn-sm external-link-btn"
                      href={applyHref}
                      target="_blank"
                      rel="noopener noreferrer"
                    >
                      Apply Now ↗
                    </a>
                  )}
                  <Button
                    variant={isSaved ? 'ghost' : 'secondary'}
                    size="sm"
                    onClick={() => toggleSave(o)}
                  >
                    {isSaved ? 'Unsave' : 'Save Opportunity'}
                  </Button>
                  <Button variant="ghost" size="sm" onClick={() => openDetails(o)}>
                    Details
                  </Button>
                </div>
              </Card>
            )
          })}
        </div>
      )}

      <Modal
        open={Boolean(detailItem)}
        title={detailItem?.title || 'Opportunity Details'}
        onClose={() => setDetailItem(null)}
        footer={
          detailItem && (
            <>
              <Button variant="secondary" onClick={() => setDetailItem(null)}>
                Close
              </Button>
              <Button variant="secondary" onClick={() => toggleSave(detailItem)}>
                {savedIds.has(detailItem.id) ? 'Unsave Opportunity' : 'Save Opportunity'}
              </Button>
              {(detailItem.applyUrl || detailItem.applyLinks?.linkedin) && (
                <a
                  className="btn btn-primary btn-md external-link-btn"
                  href={detailItem.applyUrl || detailItem.applyLinks?.linkedin}
                  target="_blank"
                  rel="noopener noreferrer"
                >
                  Apply Now ↗
                </a>
              )}
            </>
          )
        }
      >
        {detailItem && (
          <div className="detail-modal-body">
            <div className="detail-badges">
              {typeof detailItem.matchScore === 'number' && (
                <Badge tone="success">{detailItem.matchScore}% match</Badge>
              )}
              <Badge tone="primary">{detailItem.typeName || 'Opportunity'}</Badge>
              <Badge tone="neutral">{detailItem.company || 'Company not specified'}</Badge>
              <Badge tone="info">{detailItem.location || 'Location not specified'}</Badge>
            </div>
            {detailItem.matchReason && <p className="match-reason">{detailItem.matchReason}</p>}
            <p className="body-text">
              {detailItem.description || 'No additional description was provided for this opportunity.'}
            </p>
            {detailItem.applyLinks && (
              <div className="portal-quick-links modal-apply-links">
                <span>Apply via job portals:</span>
                {detailItem.applyLinks.linkedin && (
                  <a href={detailItem.applyLinks.linkedin} target="_blank" rel="noopener noreferrer">
                    LinkedIn Jobs ↗
                  </a>
                )}
                {detailItem.applyLinks.internshala && (
                  <a href={detailItem.applyLinks.internshala} target="_blank" rel="noopener noreferrer">
                    Internshala ↗
                  </a>
                )}
                {detailItem.applyLinks.naukri && (
                  <a href={detailItem.applyLinks.naukri} target="_blank" rel="noopener noreferrer">
                    Naukri ↗
                  </a>
                )}
              </div>
            )}
          </div>
        )}
      </Modal>
    </Shell>
  )
}
