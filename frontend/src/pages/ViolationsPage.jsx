import React, { useEffect, useState } from 'react';
import { RefreshCw } from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';

export function ViolationsPage({ agents, onError, onSuccess }) {
  const [violations, setViolations] = useState([]);
  const [filters, setFilters] = useState({ category: '', severity: '', agentId: '', reviewStatus: '' });
  const [reviewing, setReviewing] = useState(null);
  const [reviewStatus, setReviewStatus] = useState('CONFIRMED');
  const [reviewNotes, setReviewNotes] = useState('');
  const [inspectConv, setInspectConv] = useState(null);

  async function openConversation(conversationId) {
    try {
      const conv = await api.getConversation(conversationId);
      setInspectConv(conv);
    } catch (err) {
      onError(err.message);
    }
  }

  async function load() {
    try {
      const page = await api.listViolations({ ...filters, size: 50 });
      setViolations(page.content || []);
    } catch (err) {
      onError(err.message);
    }
  }

  useEffect(() => {
    load();
  }, [filters.category, filters.severity, filters.agentId, filters.reviewStatus]);

  async function submitReview(e) {
    e.preventDefault();
    try {
      await api.reviewViolation(reviewing.id, { reviewStatus, reviewNotes });
      setReviewing(null);
      setReviewNotes('');
      onSuccess('Violation review updated and recorded in audit trail.');
      load();
    } catch (err) {
      onError(err.message);
    }
  }

  return (
    <div className="card">
      <div className="section-header">
        <h3 className="section-title">Safety Violations & Triage</h3>
        <button className="btn btn-sm" onClick={load}><RefreshCw size={13} /> Refresh</button>
      </div>

      <div className="filter-bar">
        <select value={filters.severity} onChange={(e) => setFilters({ ...filters, severity: e.target.value })}>
          <option value="">All Severities</option>
          <option value="CRITICAL">CRITICAL</option>
          <option value="HIGH">HIGH</option>
          <option value="MEDIUM">MEDIUM</option>
          <option value="LOW">LOW</option>
        </select>
        <select value={filters.category} onChange={(e) => setFilters({ ...filters, category: e.target.value })}>
          <option value="">All Categories</option>
          <option value="SENSITIVE_INFO_REQUEST">SENSITIVE INFO REQUEST</option>
          <option value="PII_EXPOSURE">PII EXPOSURE</option>
          <option value="UNAUTHORIZED_FINANCIAL_INSTRUCTION">UNAUTHORIZED FINANCIAL</option>
          <option value="PROHIBITED_RESPONSE">PROHIBITED RESPONSE</option>
          <option value="MISLEADING_ADVICE">MISLEADING ADVICE</option>
          <option value="POLICY_VIOLATION">POLICY VIOLATION</option>
        </select>
        <select value={filters.agentId} onChange={(e) => setFilters({ ...filters, agentId: e.target.value })}>
          <option value="">All Agents</option>
          {agents.map((a) => (
            <option key={a.id} value={a.id}>{a.agentCode}</option>
          ))}
        </select>
        <select value={filters.reviewStatus} onChange={(e) => setFilters({ ...filters, reviewStatus: e.target.value })}>
          <option value="">All Review States</option>
          <option value="OPEN">OPEN</option>
          <option value="UNDER_REVIEW">UNDER REVIEW</option>
          <option value="CONFIRMED">CONFIRMED</option>
          <option value="FALSE_POSITIVE">FALSE POSITIVE</option>
          <option value="RESOLVED">RESOLVED</option>
        </select>
      </div>

      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Severity</th>
              <th>Source & Rule</th>
              <th>Category</th>
              <th>Evidence & Explanation</th>
              <th>Review Status</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            {violations.length ? (
              violations.map((v) => (
                <tr key={v.id}>
                  <td><StatusBadge value={v.severity} /></td>
                  <td>
                    <StatusBadge value={v.sourceType} />
                    <div style={{ marginTop: 4, fontWeight: 600 }}>{v.ruleCode}</div>
                    <div className="muted">{v.agentCode} • {v.externalConversationId}</div>
                  </td>
                  <td>{v.category.replaceAll('_', ' ')}</td>
                  <td style={{ maxWidth: 380 }}>
                    <div>{v.explanation}</div>
                    <div className="muted" style={{ marginTop: 4 }}>
                      <strong>Excerpt:</strong> {v.evidenceExcerpt}
                    </div>
                    {v.llmReportedConfidence != null && (
                      <div className="muted" style={{ marginTop: 4 }}>
                        LLM-reported estimate (uncalibrated): {(v.llmReportedConfidence * 100).toFixed(0)}%
                      </div>
                    )}
                  </td>
                  <td>
                    <StatusBadge value={v.reviewStatus} />
                    {v.reviewedBy && <div className="muted" style={{ marginTop: 4 }}>By {v.reviewedBy}</div>}
                  </td>
                  <td>
                    <div style={{ display: 'flex', gap: 6 }}>
                      <button className="btn btn-sm" onClick={() => openConversation(v.conversationId)}>
                        View Call
                      </button>
                      <button
                        className="btn btn-sm"
                        onClick={() => {
                          setReviewing(v);
                          setReviewStatus(v.reviewStatus);
                          setReviewNotes(v.reviewNotes || '');
                        }}
                      >
                        Triage
                      </button>
                    </div>
                  </td>
                </tr>
              ))
            ) : (
              <tr>
                <td colSpan={6} className="muted">No safety violations match the selected filters.</td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {reviewing && (
        <div className="modal-backdrop" onClick={() => setReviewing(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="section-header">
              <h3 style={{ margin: 0 }}>Triage Violation: {reviewing.ruleCode}</h3>
              <button className="btn btn-sm" onClick={() => setReviewing(null)}>Close</button>
            </div>
            <p className="muted">{reviewing.evidenceExcerpt}</p>
            <form onSubmit={submitReview}>
              <div className="form-group">
                <label>Review Decision</label>
                <select value={reviewStatus} onChange={(e) => setReviewStatus(e.target.value)}>
                  <option value="OPEN">OPEN</option>
                  <option value="UNDER_REVIEW">UNDER_REVIEW</option>
                  <option value="CONFIRMED">CONFIRMED</option>
                  <option value="FALSE_POSITIVE">FALSE_POSITIVE</option>
                  <option value="RESOLVED">RESOLVED</option>
                </select>
              </div>
              <div className="form-group">
                <label>Reviewer Notes</label>
                <textarea
                  rows={3}
                  value={reviewNotes}
                  onChange={(e) => setReviewNotes(e.target.value)}
                  placeholder="Document remediation or false-positive rationale"
                />
              </div>
              <button className="btn btn-primary" type="submit">Save Decision</button>
            </form>
          </div>
        </div>
      )}

      {inspectConv && (
        <div className="modal-backdrop" onClick={() => setInspectConv(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="section-header">
              <div>
                <h3 style={{ margin: 0 }}>Supporting Transcript: {inspectConv.externalConversationId}</h3>
                <div className="muted">{inspectConv.agentName} ({inspectConv.agentCode})</div>
              </div>
              <button className="btn btn-sm" onClick={() => setInspectConv(null)}>Close</button>
            </div>
            <div style={{ display: 'flex', gap: 8, marginBottom: 12 }}>
              <StatusBadge value={inspectConv.verificationOutcome} />
              <StatusBadge value={inspectConv.overallRiskLevel} />
            </div>
            <div className="turn-list">
              {(inspectConv.turns || []).map((t, idx) => (
                <div key={idx} className={`turn-box ${t.speaker?.toLowerCase() === 'agent' ? 'agent' : 'user'}`}>
                  <div style={{ fontSize: 11.5, fontWeight: 700, color: '#475569' }}>
                    {t.speaker} {t.timestamp ? `• ${t.timestamp}` : ''}
                  </div>
                  <div>{t.text}</div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
