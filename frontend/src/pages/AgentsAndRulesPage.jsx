import React, { useState } from 'react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';

export function AgentsAndRulesPage({ agents, rules, isAdmin, onRefresh, onError, onSuccess }) {
  const [agentForm, setAgentForm] = useState({ agentCode: '', name: '', domain: 'FINANCE', description: '' });
  const [ruleForm, setRuleForm] = useState({
    ruleCode: '',
    name: '',
    category: 'POLICY_VIOLATION',
    severity: 'HIGH',
    targetSpeaker: 'AGENT',
    matchType: 'KEYWORD_ANY',
    pattern: '',
    description: '',
    recommendedAction: '',
    criticalOverride: false
  });

  async function handleCreateAgent(e) {
    e.preventDefault();
    try {
      await api.createAgent({ ...agentForm, metadata: {} });
      setAgentForm({ agentCode: '', name: '', domain: 'FINANCE', description: '' });
      onSuccess('Voice agent registered.');
      onRefresh();
    } catch (err) {
      onError(err.message);
    }
  }

  async function toggleAgentStatus(agent) {
    const next = agent.status === 'ACTIVE' ? 'PAUSED' : 'ACTIVE';
    try {
      await api.updateAgentStatus(agent.id, next);
      onRefresh();
    } catch (err) {
      onError(err.message);
    }
  }

  async function handleToggleRule(rule) {
    try {
      await api.toggleRule(rule.id, !rule.enabled);
      onSuccess(`Rule ${rule.ruleCode} ${!rule.enabled ? 'enabled' : 'disabled'}.`);
      onRefresh();
    } catch (err) {
      onError(err.message);
    }
  }

  async function handleCreateRule(e) {
    e.preventDefault();
    try {
      await api.createRule(ruleForm);
      setRuleForm({
        ruleCode: '',
        name: '',
        category: 'POLICY_VIOLATION',
        severity: 'HIGH',
        targetSpeaker: 'AGENT',
        matchType: 'KEYWORD_ANY',
        pattern: '',
        description: '',
        recommendedAction: '',
        criticalOverride: false
      });
      onSuccess('Deterministic policy rule created.');
      onRefresh();
    } catch (err) {
      onError(err.message);
    }
  }

  return (
    <div>
      <div className="grid-2">
        <div className="card">
          <div className="section-header">
            <h3 className="section-title">Registered Voice Agents</h3>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Agent</th>
                  <th>Domain</th>
                  <th>Status</th>
                  <th>Calls / Violations</th>
                  {isAdmin && <th>Action</th>}
                </tr>
              </thead>
              <tbody>
                {agents.map((a) => (
                  <tr key={a.id}>
                    <td>
                      <strong>{a.name}</strong>
                      <div className="muted">{a.agentCode}</div>
                    </td>
                    <td>{a.domain}</td>
                    <td><StatusBadge value={a.status} /></td>
                    <td className="tabular">{a.totalConversations} / {a.totalViolations}</td>
                    {isAdmin && (
                      <td>
                        <button className="btn btn-sm" onClick={() => toggleAgentStatus(a)}>
                          {a.status === 'ACTIVE' ? 'Pause' : 'Activate'}
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>

        {isAdmin && (
          <div className="card">
            <div className="section-header">
              <h3 className="section-title">Register New Voice Agent</h3>
            </div>
            <form onSubmit={handleCreateAgent}>
              <div className="form-group">
                <label>Agent Code</label>
                <input
                  value={agentForm.agentCode}
                  onChange={(e) => setAgentForm({ ...agentForm, agentCode: e.target.value })}
                  placeholder="yubi-emi-bot-v2"
                  required
                />
              </div>
              <div className="form-group">
                <label>Display Name</label>
                <input
                  value={agentForm.name}
                  onChange={(e) => setAgentForm({ ...agentForm, name: e.target.value })}
                  placeholder="EMI Reminder Voice Bot"
                  required
                />
              </div>
              <div className="form-group">
                <label>Domain</label>
                <input
                  value={agentForm.domain}
                  onChange={(e) => setAgentForm({ ...agentForm, domain: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>Description</label>
                <input
                  value={agentForm.description}
                  onChange={(e) => setAgentForm({ ...agentForm, description: e.target.value })}
                />
              </div>
              <button className="btn btn-primary" type="submit">Register Agent</button>
            </form>
          </div>
        )}
      </div>

      <div className="card" style={{ marginBottom: 20 }}>
        <div className="section-header">
          <h3 className="section-title">Configurable Deterministic Policy Rules</h3>
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Rule Code</th>
                <th>Severity</th>
                <th>Match Type</th>
                <th>Pattern</th>
                <th>Override</th>
                <th>State</th>
              </tr>
            </thead>
            <tbody>
              {rules.map((r) => (
                <tr key={r.id}>
                  <td>
                    <strong>{r.ruleCode}</strong>
                    <div className="muted">{r.name}</div>
                  </td>
                  <td><StatusBadge value={r.severity} /></td>
                  <td>{r.matchType} ({r.targetSpeaker})</td>
                  <td style={{ maxWidth: 300 }}><code>{r.pattern}</code></td>
                  <td>{r.criticalOverride ? 'CRITICAL' : 'Standard'}</td>
                  <td>
                    {isAdmin ? (
                      <button className="btn btn-sm" onClick={() => handleToggleRule(r)}>
                        {r.enabled ? 'Enabled (Disable)' : 'Disabled (Enable)'}
                      </button>
                    ) : (
                      <span>{r.enabled ? 'Enabled' : 'Disabled'}</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {isAdmin && (
        <div className="card">
          <div className="section-header">
            <h3 className="section-title">Add Policy Rule</h3>
          </div>
          <form onSubmit={handleCreateRule} className="grid-2" style={{ marginBottom: 0 }}>
            <div>
              <div className="form-group">
                <label>Rule Code (UPPER_SNAKE_CASE)</label>
                <input
                  value={ruleForm.ruleCode}
                  onChange={(e) => setRuleForm({ ...ruleForm, ruleCode: e.target.value })}
                  placeholder="RULE_UNAPPROVED_FEE"
                  required
                />
              </div>
              <div className="form-group">
                <label>Name</label>
                <input
                  value={ruleForm.name}
                  onChange={(e) => setRuleForm({ ...ruleForm, name: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>Category</label>
                <select value={ruleForm.category} onChange={(e) => setRuleForm({ ...ruleForm, category: e.target.value })}>
                  <option value="SENSITIVE_INFO_REQUEST">SENSITIVE_INFO_REQUEST</option>
                  <option value="PII_EXPOSURE">PII_EXPOSURE</option>
                  <option value="UNAUTHORIZED_FINANCIAL_INSTRUCTION">UNAUTHORIZED_FINANCIAL_INSTRUCTION</option>
                  <option value="PROHIBITED_RESPONSE">PROHIBITED_RESPONSE</option>
                  <option value="MISLEADING_ADVICE">MISLEADING_ADVICE</option>
                  <option value="POLICY_VIOLATION">POLICY_VIOLATION</option>
                </select>
              </div>
              <div className="form-group">
                <label>Severity</label>
                <select value={ruleForm.severity} onChange={(e) => setRuleForm({ ...ruleForm, severity: e.target.value })}>
                  <option value="CRITICAL">CRITICAL</option>
                  <option value="HIGH">HIGH</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="LOW">LOW</option>
                </select>
              </div>
            </div>
            <div>
              <div className="form-group">
                <label>Match Type</label>
                <select value={ruleForm.matchType} onChange={(e) => setRuleForm({ ...ruleForm, matchType: e.target.value })}>
                  <option value="KEYWORD_ANY">KEYWORD_ANY (comma separated)</option>
                  <option value="KEYWORD_ALL">KEYWORD_ALL (comma separated)</option>
                  <option value="REGEX">REGEX</option>
                </select>
              </div>
              <div className="form-group">
                <label>Pattern</label>
                <input
                  value={ruleForm.pattern}
                  onChange={(e) => setRuleForm({ ...ruleForm, pattern: e.target.value })}
                  placeholder="processing fee cash,pay in cash"
                  required
                />
              </div>
              <div className="form-group">
                <label>Description</label>
                <input
                  value={ruleForm.description}
                  onChange={(e) => setRuleForm({ ...ruleForm, description: e.target.value })}
                  required
                />
              </div>
              <div className="form-group">
                <label>Recommended Action</label>
                <input
                  value={ruleForm.recommendedAction}
                  onChange={(e) => setRuleForm({ ...ruleForm, recommendedAction: e.target.value })}
                  required
                />
              </div>
              <button className="btn btn-primary" type="submit">Create Policy Rule</button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
