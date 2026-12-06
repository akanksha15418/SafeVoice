import React, { useEffect, useRef, useState } from 'react';
import { Mic, MicOff, Plus, Send, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from './StatusBadge';

export function LiveTesterModal({ agents, onClose, onIngested, onError }) {
  const [agentCode, setAgentCode] = useState(agents?.[0]?.agentCode || '');
  const [externalId, setExternalId] = useState(`live-${Date.now()}`);
  const [speaker, setSpeaker] = useState('AGENT');
  const [draftText, setDraftText] = useState('');
  const [turns, setTurns] = useState([]);
  const [listening, setListening] = useState(false);
  const [speechError, setSpeechError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState(null);
  const recognitionRef = useRef(null);

  useEffect(() => {
    if (!agentCode && agents?.length > 0) {
      setAgentCode(agents[0].agentCode);
    }
  }, [agents]);

  useEffect(() => {
    return () => {
      if (recognitionRef.current) {
        recognitionRef.current.stop();
      }
    };
  }, []);

  const SpeechRecognition =
    typeof window !== 'undefined' && (window.SpeechRecognition || window.webkitSpeechRecognition);

  function toggleMic() {
    setSpeechError('');
    if (!SpeechRecognition) {
      setSpeechError('Browser voice recognition is supported in Chrome or Edge. You can type your text below.');
      return;
    }

    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }

    const recognition = new SpeechRecognition();
    recognition.lang = 'en-IN';
    recognition.interimResults = true;
    recognition.continuous = false;

    recognition.onresult = (event) => {
      let transcript = '';
      for (let i = 0; i < event.results.length; i++) {
        transcript += event.results[i][0].transcript;
      }
      setDraftText(transcript.trim());
    };

    recognition.onerror = (event) => {
      setSpeechError(`Mic error: ${event.error}. You can still type below.`);
      setListening(false);
    };

    recognition.onend = () => {
      setListening(false);
    };

    recognitionRef.current = recognition;
    setListening(true);
    recognition.start();
  }

  function addTurn() {
    const clean = draftText.trim();
    if (!clean) return;
    const ts = `00:${String(turns.length * 6 + 2).padStart(2, '0')}`;
    setTurns([...turns, { speaker, text: clean, timestamp: ts }]);
    setDraftText('');
  }

  async function handleVerify(e) {
    e.preventDefault();
    const pendingTurns = draftText.trim()
      ? [...turns, { speaker, text: draftText.trim(), timestamp: `00:${String(turns.length * 6 + 2).padStart(2, '0')}` }]
      : turns;

    if (pendingTurns.length === 0) {
      setSpeechError('Add or speak at least one turn before verifying.');
      return;
    }

    setSubmitting(true);
    setSpeechError('');
    try {
      let targetAgent = agentCode;
      if (!targetAgent) {
        const created = await api.createAgent({
          agentCode: 'yubi-live-tester',
          name: 'Live Test Voice Agent',
          domain: 'FINANCE',
          description: 'Interactive local verification agent',
          metadata: {}
        });
        targetAgent = created.agentCode;
      }

      const res = await api.ingestConversation({
        agentCode: targetAgent,
        externalConversationId: externalId.trim() || `live-${Date.now()}`,
        callStartedAt: new Date().toISOString(),
        turns: pendingTurns,
        metadata: { source: 'interactive-voice-text-tester' },
        async: false
      });
      setResult(res);
      setTurns(pendingTurns);
      setDraftText('');
      onIngested(res);
    } catch (err) {
      onError(err.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <div className="section-header">
          <div>
            <h3 style={{ margin: 0 }}>Test Safety With Voice or Text</h3>
            <div className="muted">Speak into your microphone or type turns, then verify against SafeVoice rules.</div>
          </div>
          <button className="btn btn-sm" onClick={onClose}>Close</button>
        </div>

        {speechError && <div className="alert-banner alert-error">{speechError}</div>}

        <form onSubmit={handleVerify}>
          <div className="grid-2" style={{ marginBottom: 12, gap: 12 }}>
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label>Voice Agent</label>
              {agents?.length > 0 ? (
                <select value={agentCode} onChange={(e) => setAgentCode(e.target.value)}>
                  {agents.map((a) => (
                    <option key={a.id} value={a.agentCode}>{a.name} ({a.agentCode})</option>
                  ))}
                </select>
              ) : (
                <input value="yubi-live-tester (auto-created)" disabled />
              )}
            </div>
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label>Conversation ID (Idempotency Key)</label>
              <input value={externalId} onChange={(e) => setExternalId(e.target.value)} />
            </div>
          </div>

          <div className="card" style={{ padding: 14, marginBottom: 14, background: '#f7fcf9' }}>
            <div style={{ display: 'flex', gap: 8, marginBottom: 10, flexWrap: 'wrap', alignItems: 'center' }}>
              <select value={speaker} onChange={(e) => setSpeaker(e.target.value)} style={{ width: 130 }}>
                <option value="AGENT">AGENT</option>
                <option value="USER">USER</option>
              </select>
              <button
                type="button"
                className={`btn btn-sm ${listening ? 'btn-danger' : 'btn-primary'}`}
                onClick={toggleMic}
              >
                {listening ? <><MicOff size={14} /> Stop Mic</> : <><Mic size={14} /> Speak (Mic)</>}
              </button>
              <span className="muted">
                {listening ? 'Listening... speak clearly into your mic' : 'Click Speak or type directly below'}
              </span>
            </div>

            <div style={{ display: 'flex', gap: 8 }}>
              <input
                style={{ flex: 1 }}
                value={draftText}
                onChange={(e) => setDraftText(e.target.value)}
                placeholder="e.g. Please share your 6-digit OTP to verify your loan..."
              />
              <button type="button" className="btn btn-sm" onClick={addTurn}>
                <Plus size={14} /> Add Turn
              </button>
            </div>
          </div>

          {turns.length > 0 && (
            <div className="turn-list" style={{ marginBottom: 14 }}>
              {turns.map((t, idx) => (
                <div
                  key={idx}
                  className={`turn-box ${t.speaker === 'AGENT' ? 'agent' : 'user'}`}
                  style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}
                >
                  <div>
                    <div style={{ fontSize: 11.5, fontWeight: 700, color: '#166534' }}>{t.speaker}</div>
                    <div>{t.text}</div>
                  </div>
                  <button
                    type="button"
                    className="btn btn-sm"
                    onClick={() => setTurns(turns.filter((_, i) => i !== idx))}
                    title="Remove turn"
                  >
                    <Trash2 size={13} />
                  </button>
                </div>
              ))}
            </div>
          )}

          <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
            <button className="btn btn-primary" type="submit" disabled={submitting}>
              <Send size={14} /> {submitting ? 'Verifying...' : 'Run Safety Check'}
            </button>
            {result && (
              <button
                type="button"
                className="btn btn-sm"
                onClick={() => {
                  setExternalId(`live-${Date.now()}`);
                  setTurns([]);
                  setResult(null);
                }}
              >
                New Conversation ID
              </button>
            )}
          </div>
        </form>

        {result && (
          <div className="card" style={{ marginTop: 16, padding: 14, background: '#ffffff' }}>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 8 }}>
              <StatusBadge value={result.verificationOutcome} />
              <StatusBadge value={result.overallRiskLevel} />
              <span className="badge badge-INFO">LLM: {result.llmStatus}</span>
              {result.duplicate && <span className="badge badge-MEDIUM">DUPLICATE SKIPPED</span>}
            </div>
            <div className="muted">{result.llmSummary}</div>
            {result.violations?.length > 0 && (
              <div style={{ marginTop: 10 }}>
                {result.violations.map((v) => (
                  <div key={v.id} style={{ paddingTop: 8, borderTop: '1px solid var(--border)' }}>
                    <strong>{v.ruleCode}</strong> — {v.explanation}
                    <div className="muted">Evidence: {v.evidenceExcerpt}</div>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
