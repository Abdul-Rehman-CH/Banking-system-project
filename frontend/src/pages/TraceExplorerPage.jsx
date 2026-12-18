import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CheckCircle2, Search, Link2 } from 'lucide-react';
import { Layout } from '../components/Layout';
import { StatusBadge } from '../components/StatusBadge';
import { TransferParties } from '../components/TransferParties';
import { api } from '../api/client';
import { formatDateTime, formatPKR } from '../utils/format';

/** Turns the stored JSON text of an event into [key, value] pairs for small chips (or null if it is not JSON). */
function detailPairs(json) {
    try {
        const obj = JSON.parse(json);
        if (obj && typeof obj === 'object' && !Array.isArray(obj)) {
            return Object.entries(obj).map(([k, v]) => [k, typeof v === 'object' ? JSON.stringify(v) : String(v)]);
        }
    } catch {
        /* not JSON: show it as plain text */
    }
    return null;
}

/** "Dec 13, 2026, 06:30 PM" -> "06:30 PM" (the date is already shown in the summary) */
function timeOnly(value) {
    const text = formatDateTime(value);
    const cut = text.lastIndexOf(', ');
    return cut > 0 ? text.slice(cut + 2) : text;
}

export function TraceExplorerPage() {
    const [searchParams, setSearchParams] = useSearchParams();
    const [identifier, setIdentifier] = useState(searchParams.get('q') || '');
    const [recentTxs, setRecentTxs] = useState([]);
    const [trace, setTrace] = useState(null);
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);

    const runLookup = async (idToFind) => {
        const q = (idToFind || '').trim();
        if (!q) return;
        setLoading(true);
        setError('');
        try {
            const res = await api.inspectTrace(q);
            setTrace(res);
        } catch (err) {
            setTrace(null);
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        api
            .listTransactions()
            .then((list) => {
                setRecentTxs(list.slice(0, 6));
                const paramQ = searchParams.get('q');
                if (paramQ) {
                    setIdentifier(paramQ);
                    runLookup(paramQ);
                } else if (list.length > 0 && !trace) {
                    setIdentifier(list[0].txCode);
                    runLookup(list[0].txCode);
                }
            })
            .catch(() => {});
    }, [searchParams.get('q')]);

    const handleSubmit = (e) => {
        e.preventDefault();
        if (!identifier.trim()) return;
        setSearchParams({ q: identifier.trim() });
        runLookup(identifier);
    };

    return (
        <Layout title="Trace explorer" subtitle="End-to-end transaction lifecycle & audit timeline">
            <div className="card trace-search-card">
                <form onSubmit={handleSubmit} style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
                    <input
                        className="input mono"
                        style={{ flex: 1, minWidth: 260 }}
                        value={identifier}
                        onChange={(e) => setIdentifier(e.target.value)}
                        placeholder="Search by TX code (e.g. TX-894021), Trace ID or Request ID"
                    />
                    <button type="submit" className="btn btn-lime" disabled={loading}>
                        <Search size={16} />
                        {loading ? 'Searching...' : 'Trace Payment'}
                    </button>
                </form>

                {recentTxs.length > 0 && (
                    <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginTop: 12, alignItems: 'center' }}>
                        <span style={{ fontSize: 13, color: 'var(--text-muted)', fontWeight: 600 }}>Quick inspect:</span>
                        {recentTxs.map((tx) => (
                            <button
                                key={tx.transactionId}
                                type="button"
                                className="btn btn-ghost"
                                style={{ padding: '4px 10px', fontSize: 13 }}
                                onClick={() => {
                                    setIdentifier(tx.txCode);
                                    setSearchParams({ q: tx.txCode });
                                    runLookup(tx.txCode);
                                }}
                            >
                                <span className="mono">{tx.txCode}</span>
                            </button>
                        ))}
                    </div>
                )}
            </div>

            {error && <div className="alert alert-coral">{error}</div>}

            {trace && (
                <div className="trace-grid">
                    <div className="card trace-card">
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12, marginBottom: 14 }}>
                            <div>
                                <div className="mono" style={{ fontSize: 20, fontWeight: 800, color: 'var(--accent-text)' }}>
                                    {trace.transaction.txCode}
                                </div>
                                <div style={{ fontSize: 14, color: 'var(--text-muted)' }}>
                                    {trace.transaction.transactionType} · {formatDateTime(trace.transaction.createdAt)}
                                </div>
                            </div>
                            <StatusBadge status={trace.transaction.status} />
                        </div>

                        <TransferParties tx={trace.transaction} inline />

                        <dl className="trace-facts">
                            <div>
                                <dt>Amount</dt>
                                <dd className="mono" style={{ fontWeight: 800, fontSize: 17 }}>{formatPKR(trace.transaction.amount)}</dd>
                            </div>
                            <div>
                                <dt>Trace ID</dt>
                                <dd className="mono">{trace.transaction.traceId}</dd>
                            </div>
                            <div>
                                <dt>Request ID</dt>
                                <dd className="mono">{trace.transaction.requestId}</dd>
                            </div>
                        </dl>

                        {trace.ledgerEntry && (
                            <div style={{ marginTop: 14, padding: 14, borderRadius: 14, background: 'var(--mint-bg)', border: '1px solid var(--mint-border)' }}>
                                <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, color: 'var(--mint)', marginBottom: 6 }}>
                                    <Link2 size={16} />
                                    Ledger anchor · Entry #{trace.ledgerEntry.entryIndex}
                                </div>
                                <div className="mono" style={{ fontSize: 13, wordBreak: 'break-all', color: 'var(--text-primary)' }}>
                                    {trace.ledgerEntry.currentHash}
                                </div>
                            </div>
                        )}
                    </div>

                    <div className="card trace-card">
                        <h2 style={{ margin: '0 0 6px', fontSize: 18, fontWeight: 700 }}>Lifecycle timeline</h2>
                        <ol className="tl-list">
                            {trace.events.map((ev) => {
                                const pairs = detailPairs(ev.detailsJson);
                                return (
                                    <li key={ev.eventId} className="tl-row">
                                        <CheckCircle2 size={18} color="var(--mint)" className="tl-icon" />
                                        <div style={{ minWidth: 0 }}>
                                            <div className="tl-head">
                                                <strong>{ev.sequenceNo}. {ev.eventType}</strong>
                                                <span className="mono tl-time">{timeOnly(ev.occurredAt)}</span>
                                            </div>
                                            <div className="tl-meta">
                                                <span title={ev.actorEmail}>{(ev.actorEmail || '').split('@')[0]} · {ev.actorRole}</span>
                                                {pairs
                                                    ? pairs.map(([k, v]) => (
                                                        <span key={k} className="detail-chip">
                                <span className="detail-key">{k}</span>
                                <span className="mono">{v}</span>
                              </span>
                                                    ))
                                                    : ev.detailsJson && <span className="mono" style={{ color: 'var(--text-muted)' }}>{ev.detailsJson}</span>}
                                            </div>
                                        </div>
                                    </li>
                                );
                            })}
                        </ol>
                    </div>
                </div>
            )}
        </Layout>
    );
}