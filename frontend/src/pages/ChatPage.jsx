import React, { useEffect, useRef, useState } from 'react'
import api, { extractApiError, userStorageKey } from '../api'
import { Shell } from '../components/Layout'
import { Badge, Button, Card, ConfirmDialog, Notice } from '../components/UI'

const STARTER_PROMPTS = [
  'How should I prioritize my missing skills for my target role?',
  'What portfolio project would strengthen my resume the most?',
  'How should I explain my academic projects in an interview?',
  'Review my current roadmap and suggest next-week goals.',
]

export default function ChatPage() {
  const [message, setMessage] = useState('')
  const [messages, setMessages] = useState([])
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [contextInfo, setContextInfo] = useState(null)
  const [aiStatus, setAiStatus] = useState(null)
  const [confirmClear, setConfirmClear] = useState(false)
  const bottomRef = useRef(null)

  useEffect(() => {
    try {
      const saved = JSON.parse(localStorage.getItem(userStorageKey('chat_history')) || '[]')
      if (Array.isArray(saved)) setMessages(saved)
    } catch {
      // ignore
    }

    Promise.all([
      api.get('/api/profile').catch(() => null),
      api.get('/api/ai/status').catch(() => null),
    ]).then(([profRes, aiRes]) => {
      if (profRes?.data) {
        setContextInfo({
          targetRole: profRes.data.latestTargetRole || '',
          hasAnalysis: (profRes.data.analysisCount || 0) > 0,
          hasRoadmap: (profRes.data.roadmapCount || 0) > 0,
        })
      }
      if (aiRes?.data) setAiStatus(aiRes.data)
    })
  }, [])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages, busy])

  function persist(next) {
    setMessages(next)
    localStorage.setItem(userStorageKey('chat_history'), JSON.stringify(next))
  }

  async function sendText(text) {
    const trimmed = text.trim()
    if (!trimmed || busy) return
    setError('')
    setMessage('')
    setBusy(true)

    try {
      const { data } = await api.post('/api/chat', {
        message: trimmed,
        history: messages.slice(-6).map((m) => ({ question: m.question, response: m.response })),
      })
      const next = [
        ...messages,
        {
          id: Date.now(),
          question: trimmed,
          response: data.response,
          source: data.source || 'Gemini',
          createdAt: new Date().toISOString(),
        },
      ]
      persist(next)
      if (data.contextUsed) setContextInfo(data.contextUsed)
    } catch (err) {
      setMessage(trimmed)
      setError(
        extractApiError(
          err,
          'AI Career Chatbot is unavailable right now. Please verify Gemini API configuration.'
        )
      )
    } finally {
      setBusy(false)
    }
  }

  function handleSubmit(e) {
    e.preventDefault()
    sendText(message)
  }

  function clearConversation() {
    persist([])
    setError('')
    setConfirmClear(false)
  }

  return (
    <Shell
      title="AI Career Chatbot"
      subtitle="Ask questions about career paths, skill gaps, roadmaps, resumes, and interviews"
      headerAction={
        <div className="inline-actions">
          {aiStatus && (
            <Badge tone={aiStatus.configured ? 'success' : 'warning'}>
              {aiStatus.configured ? 'Gemini Live' : 'Gemini Unavailable'}
            </Badge>
          )}
          {messages.length > 0 && (
            <Button variant="secondary" size="sm" onClick={() => setConfirmClear(true)}>
              Clear Conversation
            </Button>
          )}
        </div>
      }
    >
      <Card>
        <div className="chat-context-bar">
          <span>
            Active context:{' '}
            <strong>
              {contextInfo?.targetRole
                ? `Target Role (${contextInfo.targetRole})`
                : 'General Student Career Guidance'}
            </strong>
            {contextInfo?.hasAnalysis ? ' · Resume Analysis Linked' : ''}
            {contextInfo?.hasRoadmap ? ' · Learning Roadmap Linked' : ''}
          </span>
        </div>

        {messages.length === 0 && (
          <div className="starter-prompts">
            <p className="muted small-text">Try asking:</p>
            <div className="starter-chips">
              {STARTER_PROMPTS.map((prompt) => (
                <button key={prompt} type="button" onClick={() => sendText(prompt)} disabled={busy}>
                  {prompt}
                </button>
              ))}
            </div>
          </div>
        )}

        <div className="chat-log" aria-live="polite">
          {messages.map((m) => (
            <div className="chat-turn" key={m.id}>
              <div className="user-message">
                <span className="chat-role">You</span>
                <p>{m.question}</p>
              </div>
              <div className="assistant-message">
                <div className="chat-assistant-head">
                  <span className="chat-role">AI Career Mentor</span>
                  <Badge tone="success">{m.source || 'Gemini'}</Badge>
                </div>
                <div className="chat-reply-text">{m.response}</div>
              </div>
            </div>
          ))}
          {busy && (
            <div className="assistant-message thinking-bubble">
              <span className="spinner inline-spinner" aria-hidden="true" /> Gemini AI Mentor is preparing your guidance…
            </div>
          )}
          <div ref={bottomRef} />
        </div>

        <Notice message={error} tone="error" onClose={() => setError('')} />

        <form className="chat-form" onSubmit={handleSubmit}>
          <input
            aria-label="Ask a career question"
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            placeholder="Ask about target roles, skill gaps, resume wording, or interview strategy…"
            disabled={busy}
          />
          <Button type="submit" disabled={busy || !message.trim()}>
            {busy ? 'Sending…' : 'Send'}
          </Button>
        </form>
      </Card>

      <ConfirmDialog
        open={confirmClear}
        title="Clear Chat History?"
        message="This will remove all saved messages in this conversation."
        confirmLabel="Clear History"
        onConfirm={clearConversation}
        onCancel={() => setConfirmClear(false)}
      />
    </Shell>
  )
}
