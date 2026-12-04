import React, { useEffect, useState } from 'react';
import { api } from '../api/client';

export function AuditLogsPage({ onError }) {
  const [logs, setLogs] = useState([]);

  useEffect(() => {
    api.getAuditLogs(100).then(setLogs).catch((err) => onError(err.message));
  }, []);

  return (
    <div className="card">
      <div className="section-header">
        <h3 className="section-title">Immutable Audit Trail</h3>
      </div>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Timestamp</th>
              <th>Actor</th>
              <th>Action</th>
              <th>Entity</th>
              <th>Details</th>
            </tr>
          </thead>
          <tbody>
            {logs.map((l) => (
              <tr key={l.id}>
                <td className="muted tabular">{new Date(l.createdAt).toLocaleString()}</td>
                <td>{l.actor}</td>
                <td><strong>{l.action}</strong></td>
                <td>{l.entityType} <span className="muted">{l.entityId.slice(0, 8)}</span></td>
                <td><code>{l.detailsJson}</code></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
