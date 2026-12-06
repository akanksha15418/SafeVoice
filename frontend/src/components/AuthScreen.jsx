import React, { useState } from 'react';
import { api, setToken } from '../api/client';
import { MicLogo } from './MicLogo';
import { CreatorCard } from './CreatorCard';

export function AuthScreen({ onAuthenticated }) {
  const [mode, setMode] = useState('login');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState('ADMIN');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const data =
        mode === 'login'
          ? await api.login({ username, password })
          : await api.register({ username, email, password, role });
      setToken(data.token);
      onAuthenticated(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 8 }}>
          <MicLogo size={32} />
          <h2 style={{ margin: 0, fontSize: 19, color: '#064e3b' }}>SafeVoice Monitor</h2>
        </div>
        <p className="muted" style={{ marginTop: 0, marginBottom: 20 }}>
          Voice Agent Safety & Invariant Verification Console
        </p>

        {error && <div className="alert-banner alert-error">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label>Username</label>
            <input
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="e.g. security_admin"
              required
            />
          </div>

          {mode === 'register' && (
            <>
              <div className="form-group">
                <label>Work Email</label>
                <input
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="admin@company.com"
                  required
                />
              </div>
              <div className="form-group">
                <label>Role</label>
                <select value={role} onChange={(e) => setRole(e.target.value)}>
                  <option value="ADMIN">ADMIN (Full Management & Rules)</option>
                  <option value="REVIEWER">REVIEWER (Audit & Violation Triage)</option>
                </select>
              </div>
            </>
          )}

          <div className="form-group">
            <label>Password</label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Minimum 8 characters"
              required
            />
          </div>

          <button className="btn btn-primary" style={{ width: '100%', justifyContent: 'center' }} disabled={loading}>
            {loading ? 'Authenticating...' : mode === 'login' ? 'Sign In' : 'Create Account'}
          </button>
        </form>

        <div style={{ marginTop: 16, textAlign: 'center' }}>
          <button
            type="button"
            className="btn btn-sm"
            onClick={() => {
              setMode(mode === 'login' ? 'register' : 'login');
              setError('');
            }}
          >
            {mode === 'login' ? 'Need an account? Register' : 'Already registered? Sign In'}
          </button>
        </div>

        <CreatorCard compact />
      </div>
    </div>
  );
}
