import React, { useEffect, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  FileText,
  LogOut,
  MessageSquare,
  Mic,
  Play,
  RefreshCw,
  Sliders
} from 'lucide-react';
import { api, setToken } from './api/client';
import { AuthScreen } from './components/AuthScreen';
import { MicLogo } from './components/MicLogo';
import { LiveTesterModal } from './components/LiveTesterModal';
import { OverviewPage } from './pages/OverviewPage';
import { ConversationsPage } from './pages/ConversationsPage';
import { ViolationsPage } from './pages/ViolationsPage';
import { AgentsAndRulesPage } from './pages/AgentsAndRulesPage';
import { AuditLogsPage } from './pages/AuditLogsPage';

const NAV_ITEMS = [
  { id: 'overview', label: 'Overview', icon: Activity },
  { id: 'conversations', label: 'Conversations', icon: MessageSquare },
  { id: 'violations', label: 'Violations', icon: AlertTriangle },
  { id: 'agents', label: 'Agents & Rules', icon: Sliders },
  { id: 'audit', label: 'Audit Trail', icon: FileText }
];

export default function App() {
  const [user, setUser] = useState(null);
  const [checkingAuth, setCheckingAuth] = useState(true);
  const [tab, setTab] = useState('overview');
  const [summary, setSummary] = useState(null);
  const [agents, setAgents] = useState([]);
  const [rules, setRules] = useState([]);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [simulating, setSimulating] = useState(false);
  const [showLiveTester, setShowLiveTester] = useState(false);

  async function refreshAll() {
    try {
      const [sumData, agentData, ruleData] = await Promise.all([
        api.getDashboardSummary(),
        api.listAgents(),
        api.listRules()
      ]);
      setSummary(sumData);
      setAgents(agentData);
      setRules(ruleData);
    } catch (err) {
      setError(err.message);
    }
  }

  useEffect(() => {
    const token = localStorage.getItem('safevoice_token');
    if (!token) {
      setCheckingAuth(false);
      return;
    }
    api.me()
      .then((u) => {
        setUser(u);
        return refreshAll();
      })
      .catch(() => setToken(null))
      .finally(() => setCheckingAuth(false));
  }, []);

  function handleAuthenticated(authData) {
    setUser(authData);
    refreshAll();
  }

  function handleLogout() {
    setToken(null);
    setUser(null);
    setSummary(null);
  }

  async function handleSimulate() {
    setError('');
    setNotice('');
    setSimulating(true);
    try {
      const res = await api.runSimulation();
      setNotice(`Simulated dataset processed: ${res.newlyIngested} new, ${res.duplicatesSkipped} idempotently skipped.`);
      await refreshAll();
    } catch (err) {
      setError(err.message);
    } finally {
      setSimulating(false);
    }
  }

  if (checkingAuth) {
    return <div className="auth-page"><div className="card">Verifying session...</div></div>;
  }

  if (!user) {
    return <AuthScreen onAuthenticated={handleAuthenticated} />;
  }

  const isAdmin = user.role === 'ADMIN';

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <MicLogo size={30} />
          <div>
            <div className="brand-title">SafeVoice</div>
            <div className="brand-sub">Voice Safety Monitor</div>
          </div>
        </div>

        <nav className="nav-list">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.id}
                className={`nav-item ${tab === item.id ? 'active' : ''}`}
                onClick={() => {
                  setTab(item.id);
                  setError('');
                  setNotice('');
                }}
              >
                <Icon size={16} />
                {item.label}
              </button>
            );
          })}
        </nav>

        <div className="sidebar-footer">
          <div>
            Signed in as <strong style={{ color: '#064e3b' }}>{user.username}</strong> ({user.role})
          </div>
          <button className="nav-item" onClick={handleLogout} style={{ paddingLeft: 6 }}>
            <LogOut size={15} /> Sign Out
          </button>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <h1>{NAV_ITEMS.find((n) => n.id === tab)?.label}</h1>
          <div className="topbar-actions">
            <button className="btn btn-sm" onClick={() => setShowLiveTester(true)}>
              <Mic size={14} color="#16a34a" /> Test Voice / Text
            </button>
            {isAdmin && (
              <button className="btn btn-primary btn-sm" onClick={handleSimulate} disabled={simulating}>
                <Play size={14} /> {simulating ? 'Running Simulation...' : 'Run Sample Simulation'}
              </button>
            )}
            <button className="btn btn-sm" onClick={refreshAll}>
              <RefreshCw size={14} /> Refresh
            </button>
          </div>
        </header>

        <div className="content">
          {error && <div className="alert-banner alert-error">{error}</div>}
          {notice && <div className="alert-banner alert-success">{notice}</div>}

          {tab === 'overview' && (
            <OverviewPage summary={summary} onRefresh={refreshAll} onError={setError} />
          )}
          {tab === 'conversations' && (
            <ConversationsPage
              agents={agents}
              isAdmin={isAdmin}
              onError={setError}
              onSuccess={(msg) => {
                setNotice(msg);
                refreshAll();
              }}
            />
          )}
          {tab === 'violations' && (
            <ViolationsPage
              agents={agents}
              onError={setError}
              onSuccess={(msg) => {
                setNotice(msg);
                refreshAll();
              }}
            />
          )}
          {tab === 'agents' && (
            <AgentsAndRulesPage
              agents={agents}
              rules={rules}
              isAdmin={isAdmin}
              onRefresh={refreshAll}
              onError={setError}
              onSuccess={setNotice}
            />
          )}
          {tab === 'audit' && <AuditLogsPage onError={setError} />}
        </div>
      </main>

      {showLiveTester && (
        <LiveTesterModal
          agents={agents}
          onClose={() => setShowLiveTester(false)}
          onError={setError}
          onIngested={(res) => {
            setNotice(
              res.duplicate
                ? 'Duplicate conversation returned idempotently.'
                : `Verified ${res.externalConversationId}: ${res.verificationOutcome}`
            );
            refreshAll();
          }}
        />
      )}
    </div>
  );
}
