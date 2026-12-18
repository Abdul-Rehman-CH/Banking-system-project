import React, { useEffect, useState } from 'react';
import { AlertTriangle, CheckCircle2, XCircle, ChevronRight } from 'lucide-react';
import { Layout } from '../components/Layout';
import { StatusBadge } from '../components/StatusBadge';
import { TransferParties } from '../components/TransferParties';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';
import { formatDateTime, formatPKR } from '../utils/format';

export function RiskReviewPage() {
    const { user } = useAuth();
    const [queue, setQueue] = useState([]);
    const [selectedId, setSelectedId] = useState(null);
    const [notes, setNotes] = useState('');
    const [loading, setLoading] = useState(false);
    const [feedback, setFeedback] = useState(null);

    const loadQueue = async () => {
        const items = await api.listReviewQueue();
        setQueue(items);
        if (items.length > 0 && !items.some((i) => i.transactionId === selectedId)) {
            setSelectedId(items[0].transactionId);
        } else if (items.length === 0) {
            setSelectedId(null);
        }
    };

    useEffect(() => {
        loadQueue().catch(() => {});
    }, []);

    const selected = queue.find((item) => item.transactionId === selectedId) || null;
    const canDecide = user?.role === 'REVIEWER';

    const submitDecision = async (decision) => {
        if (!selected) return;
        if (notes.trim().length < 5) {
            setFeedback({ type: 'coral', text: 'Please enter at least 5 characters of review notes for the audit trail.' });
            return;
        }
        setLoading(true);
        setFeedback(null);
        try {
            const updated = await api.submitReviewDecision(selected.transactionId, { decision, notes: notes.trim() });
            setNotes('');
            setFeedback({
                type: 'mint',
                text: `${updated.txCode} marked ${updated.status} and appended to the tamper-evident ledger.`
            });
            await loadQueue();
        } catch (err) {
            setFeedback({ type: 'coral', text: err.message });
        } finally {
            setLoading(false);
        }
    };

    return (
        <Layout title="Risk review" subtitle="Explainable fraud controls · Reviewer workbench">
            <div className="eyebrow">Explainable Fraud Controls</div>
            <h1 className="page-heading">Risk review</h1>
            <p className="page-subtitle">
                Every hold shows the exact rule that fired. A flag indicates a need for review, not proof of fraud.
            </p>

            {feedback && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}

            <div style={{ display: 'grid', gridTemplateColumns: '360px 1fr', gap: 20, alignItems: 'start' }}>
                {/* Review Queue */}
                <div className="card" style={{ padding: 18 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
                        <h2 style={{ margin: 0, fontSize: 17, fontWeight: 700 }}>Review queue</h2>
                        <span className="badge badge-coral">{queue.length} held</span>
                    </div>

                    {queue.length === 0 ? (
                        <div style={{ padding: '28px 12px', textAlign: 'center', color: 'var(--text-muted)', fontSize: 14 }}>
                            No held transactions awaiting review.
                        </div>
                    ) : (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                            {queue.map((tx) => {
                                const active = tx.transactionId === selectedId;
                                return (
                                    <button
                                        key={tx.transactionId}
                                        type="button"
                                        onClick={() => { setSelectedId(tx.transactionId); setFeedback(null); }}
                                        style={{
                                            textAlign: 'left',
                                            background: active ? 'var(--bg-surface-elevated)' : 'var(--bg-input)',
                                            border: `1px solid ${active ? 'var(--bg-lime)' : 'var(--border-subtle)'}`,
                                            borderRadius: 14,
                                            padding: 14,
                                            color: 'var(--text-primary)',
                                            cursor: 'pointer',
                                            display: 'flex',
                                            alignItems: 'center',
                                            justifyContent: 'space-between',
                                            gap: 10
                                        }}
                                    >
                                        <div style={{ minWidth: 0 }}>
                                            <div className="mono" style={{ fontWeight: 700, fontSize: 14, color: active ? 'var(--accent-text)' : 'var(--text-primary)' }}>
                                                {tx.txCode}
                                            </div>
                                            <div style={{ fontSize: 14, color: 'var(--text-secondary)', marginTop: 2 }}>
                                                From <strong>{tx.senderOwnerName}</strong>
                                            </div>
                                            <div style={{ fontSize: 14, color: 'var(--text-secondary)' }}>
                                                To <strong>{tx.receiverOwnerName}</strong>
                                            </div>
                                            <div className="mono" style={{ fontSize: 14, fontWeight: 700, marginTop: 2 }}>{formatPKR(tx.amount)}</div>
                                        </div>
                                        <ChevronRight size={16} color="var(--text-muted)" />
                                    </button>
                                );
                            })}
                        </div>
                    )}
                </div>

                {/* Selected Case Detail (Screen 4) */}
                <div className="card">
                    {!selected ? (
                        <div style={{ padding: 48, textAlign: 'center', color: 'var(--text-muted)' }}>
                            Select a held transaction from the queue to inspect rule explanations and record a decision.
                        </div>
                    ) : (
                        <div>
                            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12, marginBottom: 20 }}>
                                <div>
                                    <div className="mono" style={{ fontSize: 13, color: 'var(--text-muted)', marginBottom: 4 }}>
                                        {selected.txCode} · Trace {selected.traceId}
                                    </div>
                                    <h2 style={{ margin: 0, fontSize: 24, fontWeight: 800 }}>
                                        Transfer to {selected.receiverOwnerName}
                                    </h2>
                                    <div style={{ fontSize: 14, color: 'var(--text-secondary)', marginTop: 4, marginBottom: 12 }}>
                                        {formatDateTime(selected.createdAt)} · {formatPKR(selected.amount)}
                                    </div>
                                    <TransferParties tx={selected} inline />
                                </div>
                                <StatusBadge status={selected.status} />
                            </div>

                            <div className="grid-2" style={{ gridTemplateColumns: 'repeat(3, minmax(0, 1fr))', gap: 12, marginBottom: 20 }}>
                                <div style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', borderRadius: 14, padding: 14 }}>
                                    <div style={{ fontSize: 13, fontWeight: 700, color: 'var(--text-muted)', textTransform: 'uppercase' }}>Amount</div>
                                    <div className="mono" style={{ fontSize: 18, fontWeight: 800, marginTop: 6 }}>{formatPKR(selected.amount)}</div>
                                </div>
                                <div style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', borderRadius: 14, padding: 14 }}>
                                    <div style={{ fontSize: 13, fontWeight: 700, color: 'var(--text-muted)', textTransform: 'uppercase' }}>Recipient Account</div>
                                    <div className="mono" style={{ fontSize: 15, fontWeight: 700, marginTop: 6 }}>{selected.receiverAccountNumber}</div>
                                </div>
                                <div style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', borderRadius: 14, padding: 14 }}>
                                    <div style={{ fontSize: 13, fontWeight: 700, color: 'var(--text-muted)', textTransform: 'uppercase' }}>Risk Score</div>
                                    <div className="mono" style={{ fontSize: 18, fontWeight: 800, marginTop: 6, color: 'var(--coral)' }}>
                                        {selected.riskScore} / 100
                                    </div>
                                </div>
                            </div>

                            <div
                                style={{
                                    background: 'var(--amber-bg)',
                                    border: '1px solid var(--amber-border)',
                                    borderRadius: 16,
                                    padding: 18,
                                    marginBottom: 22
                                }}
                            >
                                <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, color: 'var(--amber)', marginBottom: 10 }}>
                                    <AlertTriangle size={18} />
                                    Explainable Rule Triggered ({selected.riskFlags.length})
                                </div>
                                {selected.riskFlags.map((flag) => (
                                    <div key={flag.flagId} style={{ marginBottom: 8, color: 'var(--alert-amber-text)', fontSize: 14 }}>
                                        <strong className="mono">[{flag.ruleCode} +{flag.scoreImpact}pts]</strong> {flag.reason}
                                    </div>
                                ))}
                                <div style={{ fontSize: 13, color: 'var(--text-secondary)', marginTop: 8 }}>
                                    Policy note: A risk flag is an automated request for human review, not proof of fraud.
                                </div>
                            </div>

                            {canDecide ? (
                                <div>
                                    <div className="field-group">
                                        <label className="field-label">Reviewer audit notes (mandatory)</label>
                                        <textarea
                                            className="textarea"
                                            rows={3}
                                            value={notes}
                                            onChange={(e) => setNotes(e.target.value)}
                                            placeholder="Document verification steps, customer confirmation, or reason for rejection..."
                                        />
                                    </div>
                                    <div style={{ display: 'flex', gap: 12, justifyContent: 'flex-end' }}>
                                        <button
                                            type="button"
                                            className="btn btn-coral"
                                            disabled={loading}
                                            onClick={() => submitDecision('REJECTED')}
                                        >
                                            <XCircle size={16} />
                                            Reject Transfer
                                        </button>
                                        <button
                                            type="button"
                                            className="btn btn-lime"
                                            disabled={loading}
                                            onClick={() => submitDecision('APPROVED')}
                                        >
                                            <CheckCircle2 size={16} />
                                            Approve &amp; Settle Atomically
                                        </button>
                                    </div>
                                </div>
                            ) : (
                                <div className="alert alert-amber" style={{ marginBottom: 0 }}>
                                    Separation of Duties: Only users with the <strong>REVIEWER</strong> role can approve or reject held transactions.
                                </div>
                            )}
                        </div>
                    )}
                </div>
            </div>
        </Layout>
    );
}