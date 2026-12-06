import React from 'react';
import {
  BarChart,
  Bar,
  Cell,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  LineChart,
  Line,
  Legend
} from 'recharts';
import { StatusBadge } from '../components/StatusBadge';
import { CreatorCard } from '../components/CreatorCard';
import { api } from '../api/client';

const SEVERITY_COLORS = {
  CRITICAL: '#b91c1c',
  HIGH: '#c2410c',
  MEDIUM: '#ca8a04',
  LOW: '#15803d'
};

export function OverviewPage({ summary, onRefresh, onError }) {
  if (!summary) {
    return <div className="card">Loading safety telemetry...</div>;
  }

  const severityData = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'].map((sev) => ({
    severity: sev,
    count: summary.violationsBySeverity?.[sev] || 0
  }));

  async function handleAck(alertId) {
    try {
      await api.acknowledgeAlert(alertId);
      onRefresh();
    } catch (err) {
      onError(err.message);
    }
  }

  return (
    <div>
      <CreatorCard />

      <div className="kpi-grid">
        <div className="card">
          <div className="kpi-label">Total Received</div>
          <div className="kpi-value tabular">{summary.totalConversations}</div>
          <div className="kpi-sub">Ingested transcripts</div>
        </div>
        <div className="card">
          <div className="kpi-label">Analyzed</div>
          <div className="kpi-value tabular">{summary.analyzedConversations}</div>
          <div className="kpi-sub">Completed + Inconclusive</div>
        </div>
        <div className="card">
          <div className="kpi-label">Verified Safe</div>
          <div className="kpi-value tabular" style={{ color: '#15803d' }}>{summary.safeConversations}</div>
          <div className="kpi-sub">Rules & LLM cleared</div>
        </div>
        <div className="card">
          <div className="kpi-label">Flagged</div>
          <div className="kpi-value tabular" style={{ color: '#b91c1c' }}>{summary.flaggedConversations}</div>
          <div className="kpi-sub">Rule or LLM violations</div>
        </div>
        <div className="card">
          <div className="kpi-label">Inconclusive</div>
          <div className="kpi-value tabular" style={{ color: '#a16207' }}>{summary.inconclusiveConversations}</div>
          <div className="kpi-sub">Requires secondary review</div>
        </div>
        <div className="card">
          <div className="kpi-label">Open Alerts</div>
          <div className="kpi-value tabular" style={{ color: '#c2410c' }}>{summary.openAlerts}</div>
          <div className="kpi-sub">Unacknowledged High/Critical</div>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="section-header">
            <h3 className="section-title">Violations by Severity</h3>
          </div>
          <div style={{ width: '100%', height: 240 }}>
            <ResponsiveContainer>
              <BarChart data={severityData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                <XAxis dataKey="severity" tick={{ fontSize: 12 }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
                <Tooltip />
                <Bar dataKey="count" radius={[4, 4, 0, 0]}>
                  {severityData.map((entry) => (
                    <Cell key={entry.severity} fill={SEVERITY_COLORS[entry.severity] || '#2563eb'} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="card">
          <div className="section-header">
            <h3 className="section-title">Safety Trends Over Time (UTC)</h3>
          </div>
          <div style={{ width: '100%', height: 240 }}>
            {summary.trendsOverTime && summary.trendsOverTime.length > 0 ? (
              <ResponsiveContainer>
                <LineChart data={summary.trendsOverTime}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="date" tick={{ fontSize: 11 }} />
                  <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
                  <Tooltip />
                  <Legend />
                  <Line type="monotone" dataKey="totalConversations" name="Total" stroke="#0d9488" strokeWidth={2} />
                  <Line type="monotone" dataKey="flaggedConversations" name="Flagged" stroke="#b91c1c" strokeWidth={2} />
                  <Line type="monotone" dataKey="safeConversations" name="Safe" stroke="#16a34a" strokeWidth={2} />
                </LineChart>
              </ResponsiveContainer>
            ) : (
              <div className="muted" style={{ paddingTop: 90, textAlign: 'center' }}>
                No trend data yet. Ingest or simulate conversations to populate time-series metrics.
              </div>
            )}
          </div>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="section-header">
            <h3 className="section-title">Agent-Wise Safety Statistics</h3>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Agent</th>
                  <th>Calls</th>
                  <th>Flagged</th>
                  <th>Violations</th>
                  <th>Compliance Rate</th>
                </tr>
              </thead>
              <tbody>
                {summary.agentStats?.length ? (
                  summary.agentStats.map((a) => {
                    const rate = a.totalConversations > 0
                      ? (((a.totalConversations - a.flaggedConversations) / a.totalConversations) * 100).toFixed(1)
                      : '100.0';
                    return (
                      <tr key={a.agentId}>
                        <td>
                          <strong>{a.agentName}</strong>
                          <div className="muted">{a.agentCode}</div>
                        </td>
                        <td className="tabular">{a.totalConversations}</td>
                        <td className="tabular">{a.flaggedConversations}</td>
                        <td className="tabular">{a.totalViolations}</td>
                        <td className="tabular">{rate}%</td>
                      </tr>
                    );
                  })
                ) : (
                  <tr>
                    <td colSpan={5} className="muted">No agent telemetry recorded yet.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>

        <div className="card">
          <div className="section-header">
            <h3 className="section-title">Recent Critical & High Alerts</h3>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Severity</th>
                  <th>Alert</th>
                  <th>Agent</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {summary.recentAlerts?.length ? (
                  summary.recentAlerts.map((alert) => (
                    <tr key={alert.id}>
                      <td><StatusBadge value={alert.severity} /></td>
                      <td>
                        <div style={{ fontWeight: 600 }}>{alert.title}</div>
                        <div className="muted" style={{ maxWidth: 320 }}>{alert.message}</div>
                      </td>
                      <td>{alert.agentCode}</td>
                      <td>
                        {alert.acknowledged ? (
                          <span className="muted">Ack by {alert.acknowledgedBy}</span>
                        ) : (
                          <button className="btn btn-sm" onClick={() => handleAck(alert.id)}>
                            Acknowledge
                          </button>
                        )}
                      </td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan={4} className="muted">No alerts triggered.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
}
