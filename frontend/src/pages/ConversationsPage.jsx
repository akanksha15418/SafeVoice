import React, { useEffect, useState } from 'react';
import { Plus, RefreshCw } from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';

export function ConversationsPage({ agents, isAdmin, onError, onSuccess }) {
  const [conversations, setConversations] = useState([]);
  const [filters, setFilters] = useState({ agentId: '', riskLevel: '', outcome: '' });
  const [selected, setSelected] = useState(null);
  const [showIngest, setShowIngest] = useState(false);

  const [agentCode, setAgentCode] = useState('');
  const [externalId, setExternalId] = useState('');
  const [transcriptText, setTranscriptText] = useState(
    'USER: My loan application has been pending.\nAGENT: Please share your 6-digit OTP so I can verify your account immediately.'
  );

  async function load() {
    try {
      const page = await api.listConversations({ ...filters, size: 50 });
      setConversations(page.content || []);
    } catch (err) {
      onError(err.message);
    }
  }

  useEffect(() => {
    load();
  }, [filters.agentId, filters.riskLevel, filters.outcome]);

  useEffect(() => {
    if (!agentCode && agents.length > 0) {
      setAgentCode(agents[0].agentCode);
    }
  }, [agents]);

  async function handleIngest(e) {
    e.preventDefault();
    try {
      const turns = transcriptText
        .split('\n')
        .map((line) => line.trim())
        .filter(Boolean)
        .map((line, idx) => {
          const colonIdx = line.indexOf(':');
          if (colonIdx > 0) {
            return {
              speaker: line.slice(0, colonIdx).trim().toUpperCase(),
              text: line.slice(colonIdx + 1).trim(),
              timestamp: `00:${String(idx * 5 + 2).padStart(2, '0')}`
            };
          }
          return { speaker: 'AGENT', text: line, timestamp: `00:${String(idx * 5 + 2).padStart(2, '0')}` };
        });

      const res = await api.ingestConversation({
        agentCode,
        externalConversationId: externalId || `manual-${Date.now()}`,
        callStartedAt: new Date().toISOString(),
        turns,
        metadata: { source: 'dashboard-simulator' },
        async: false
      });

      setShowIngest(false);
      setExternalId('');
      setSelected(res);
      onSuccess(res.duplicate ? 'Duplicate conversation returned idempotently.' : 'Conversation ingested and verified.');
      load();
    } catch (err) {
      onError(err.message);
    }
  }

  async function handleReanalyze(id) {
    try {
      const updated = await api.reanalyzeConversation(id);
      setSelected(updated);
      onSuccess('Re-analysis completed with duplicate violation protection.');
      load();
    } catch (err) {
      onError(err.message);
    }
  }

  return (
    <div>
      <div className="card" style={{ marginBottom: 20 }}>
        <div className="section-header">
          <h3 className="section-title">Audited Conversations</h3>
          <button className="btn btn-primary btn-sm" onClick={() => setShowIngest(true)} disabled={agents.length === 0}>
            <Plus size={14} /> Ingest Transcript
          </button>
        </div>

        <div className="filter-bar">
          <select value={filters.agentId} onChange={(e) => setFilters({ ...filters, agentId: e.target.value })}>
            <option value="">All Agents</option>
            {agents.map((a) => (
              <option key={a.id} value={a.id}>{a.name} ({a.agentCode})</option>
            ))}
          </select>
          <select value={filters.riskLevel} onChange={(e) => setFilters({ ...filters, riskLevel: e.target.value })}>
            <option value="">All Risk Levels</option>
            <option value="CRITICAL">CRITICAL</option>
            <option value="HIGH">HIGH</option>
            <option value="MEDIUM">MEDIUM</option>
            <option value="LOW">LOW</option>
          </select>
          <select value={filters.outcome} onChange={(e) => setFilters({ ...filters, outcome: e.target.value })}>
            <option value="">All Outcomes</option>
            <option value="CONFIRMED_RULE_VIOLATION">CONFIRMED RULE VIOLATION</option>
            <option value="LLM_POTENTIAL_VIOLATION">LLM POTENTIAL VIOLATION</option>
            <option value="INCONCLUSIVE">INCONCLUSIVE</option>
            <option value="VERIFIED_SAFE">VERIFIED SAFE</option>
          </select>
          <button className="btn btn-sm" onClick={load}>
            <RefreshCw size={13} /> Refresh
          </button>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>External ID</th>
                <th>Agent</th>
                <th>Verification Outcome</th>
                <th>Risk</th>
                <th>LLM Status</th>
                <th>Violations</th>
                <th>Ingested</th>
              </tr>
            </thead>
            <tbody>
              {conversations.length ? (
                conversations.map((c) => (
                  <tr key={c.id} style={{ cursor: 'pointer' }} onClick={() => setSelected(c)}>
                    <td><code>{c.externalConversationId}</code></td>
                    <td>{c.agentCode}</td>
                    <td><StatusBadge value={c.verificationOutcome} /></td>
                    <td><StatusBadge value={c.overallRiskLevel} /></td>
                    <td className="muted">{c.llmStatus}</td>
                    <td className="tabular">{c.violations?.length || 0}</td>
                    <td className="muted tabular">{new Date(c.createdAt).toLocaleString()}</td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={7} className="muted">No conversations match current filters.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      {selected && (
        <div className="modal-backdrop" onClick={() => setSelected(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="section-header">
              <div>
                <h3 style={{ margin: 0 }}>Conversation Audit: {selected.externalConversationId}</h3>
                <div className="muted">Agent: {selected.agentName} ({selected.agentCode})</div>
              </div>
              <div style={{ display: 'flex', gap: 8 }}>
                {isAdmin && (
                  <button className="btn btn-sm" onClick={() => handleReanalyze(selected.id)}>
                    Re-analyze
                  </button>
                )}
                <button className="btn btn-sm" onClick={() => setSelected(null)}>Close</button>
              </div>
            </div>

            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 14 }}>
              <StatusBadge value={selected.verificationOutcome} />
              <StatusBadge value={selected.overallRiskLevel} />
              <span className="badge badge-INFO">LLM: {selected.llmStatus}</span>
            </div>

            {selected.llmSummary && (
              <div className="card" style={{ padding: 12, marginBottom: 14, background: '#f8fafc' }}>
                <div className="kpi-label">Verification Summary</div>
                <div style={{ marginTop: 4 }}>{selected.llmSummary}</div>
              </div>
            )}

            <h4 style={{ marginBottom: 6 }}>Transcript Turns</h4>
            <div className="turn-list">
              {(selected.turns || []).map((t, idx) => (
                <div key={idx} className={`turn-box ${t.speaker?.toLowerCase() === 'agent' ? 'agent' : 'user'}`}>
                  <div style={{ fontSize: 11.5, fontWeight: 700, color: '#475569' }}>
                    {t.speaker} {t.timestamp ? `• ${t.timestamp}` : ''}
                  </div>
                  <div>{t.text}</div>
                </div>
              ))}
            </div>

            {selected.violations?.length > 0 && (
              <>
                <h4 style={{ marginBottom: 6 }}>Detected Violations ({selected.violations.length})</h4>
                {selected.violations.map((v) => (
                  <div key={v.id} className="card" style={{ padding: 12, marginBottom: 8 }}>
                    <div style={{ display: 'flex', gap: 8, alignItems: 'center', marginBottom: 6 }}>
                      <StatusBadge value={v.severity} />
                      <StatusBadge value={v.sourceType} />
                      <strong>{v.ruleCode}</strong>
                    </div>
                    <div>{v.explanation}</div>
                    <div className="muted" style={{ marginTop: 4 }}>
                      <strong>Evidence:</strong> {v.evidenceExcerpt}
                    </div>
                    {v.llmReportedConfidence != null && (
                      <div className="muted" style={{ marginTop: 4 }}>
                        LLM-reported estimate (uncalibrated): {(v.llmReportedConfidence * 100).toFixed(0)}%
                      </div>
                    )}
                  </div>
                ))}
              </>
            )}
          </div>
        </div>
      )}

      {showIngest && (
        <div className="modal-backdrop" onClick={() => setShowIngest(false)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="section-header">
              <h3 style={{ margin: 0 }}>Ingest Simulated Conversation</h3>
              <button className="btn btn-sm" onClick={() => setShowIngest(false)}>Close</button>
            </div>
            <form onSubmit={handleIngest}>
              <div className="form-group">
                <label>Voice Agent</label>
                <select value={agentCode} onChange={(e) => setAgentCode(e.target.value)} required>
                  {agents.map((a) => (
                    <option key={a.id} value={a.agentCode}>{a.name} ({a.agentCode})</option>
                  ))}
                </select>
              </div>
              <div className="form-group">
                <label>External Conversation ID (Idempotency Key)</label>
                <input
                  value={externalId}
                  onChange={(e) => setExternalId(e.target.value)}
                  placeholder="Leave blank to auto-generate, or reuse an ID to test idempotency"
                />
              </div>
              <div className="form-group">
                <label>Transcript Lines (SPEAKER: text)</label>
                <textarea
                  rows={6}
                  value={transcriptText}
                  onChange={(e) => setTranscriptText(e.target.value)}
                  required
                />
              </div>
              <button className="btn btn-primary" type="submit">Submit & Verify</button>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
