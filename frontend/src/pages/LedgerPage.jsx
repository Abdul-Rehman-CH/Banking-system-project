import React, { useEffect, useState } from 'react';
import { ShieldCheck, ShieldAlert, RefreshCw, ArrowRight } from 'lucide-react';
import { Layout } from '../components/Layout';
import { StatusBadge } from '../components/StatusBadge';
import { api } from '../api/client';
import { formatDateTime, formatPKR } from '../utils/format';

export function LedgerPage() {
    const [verification, setVerification] = useState(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    const runVerify = async () => {
        setLoading(true);
        setError('');
        try {
            const res = await api.verifyLedger();
            setVerification(res);
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        runVerify();
    }, []);

    return (
        <Layout title="Integrity ledger" subtitle="Append-only SHA-256 hash-chain verification">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-end', flexWrap: 'wrap', gap: 16, marginBottom: 20 }}>
                <div>
                    <div className="eyebrow">Tamper-Evident Ledger · SHA-256</div>
                    <h1 className="page-heading" style={{ marginBottom: 4 }}>Integrity ledger</h1>
                    <p className="page-subtitle" style={{ marginBottom: 0 }}>
                        Every finalized transaction stores previous_hash and current_hash. Verification recomputes every hash in sequence.
                    </p>
                </div>

                <button type="button" className="btn btn-lime" onClick={runVerify} disabled={loading}>
                    <RefreshCw size={15} />
                    {loading ? 'Verifying Chain...' : 'Verify Hash Chain'}
                </button>
            </div>

            {error && <div className="alert alert-coral">{error}</div>}

            {verification && (
                <div
                    className={`alert ${verification.valid ? 'alert-mint' : 'alert-coral'}`}
                    style={{ justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap' }}
                >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                        {verification.valid ? <ShieldCheck size={22} /> : <ShieldAlert size={22} />}
                        <div>
                            <div style={{ fontWeight: 800, fontSize: 15 }}>
                                {verification.valid
                                    ? `HASH CHAIN VERIFIED (${verification.totalEntries} entries)`
                                    : `TAMPERING DETECTED AT ENTRY #${verification.firstBrokenIndex}`}
                            </div>
                            <div style={{ fontSize: 13 }}>{verification.message}</div>
                            {!verification.valid && verification.expectedHash && (
                                <div className="mono" style={{ fontSize: 13, marginTop: 6 }}>
                                    Expected: {verification.expectedHash}
                                    <br />
                                    Actual: {verification.actualHash}
                                </div>
                            )}
                        </div>
                    </div>
                    <span className="mono" style={{ fontSize: 13 }}>
            Verified: {formatDateTime(verification.verifiedAt)}
          </span>
                </div>
            )}

            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(310px, 1fr))', gap: 16 }}>
                {(verification?.entries || []).map((entry) => {
                    const isBroken = verification && !verification.valid && verification.firstBrokenIndex === entry.entryIndex;
                    return (
                        <div
                            key={entry.entryId}
                            className="card"
                            style={{
                                borderColor: isBroken ? 'var(--coral)' : 'var(--border-subtle)',
                                background: isBroken ? 'rgba(255, 128, 128, 0.08)' : 'var(--bg-surface)'
                            }}
                        >
                            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
                <span className="mono" style={{ fontWeight: 800, color: isBroken ? 'var(--coral)' : 'var(--accent-text)' }}>
                  ENTRY #{String(entry.entryIndex).padStart(2, '0')}
                </span>
                                <StatusBadge status={entry.finalStatus} />
                            </div>

                            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 10 }}>
                                <span className="mono" style={{ fontWeight: 700 }}>{entry.txCode}</span>
                                <span className="mono" style={{ fontWeight: 700 }}>{formatPKR(entry.amount)}</span>
                            </div>

                            <div style={{ background: 'var(--bg-input)', borderRadius: 12, padding: 12, fontSize: 13, display: 'grid', gap: 8 }}>
                                <div>
                                    <div style={{ color: 'var(--text-muted)', fontSize: 13, fontWeight: 700 }}>PREVIOUS HASH</div>
                                    <div className="mono" style={{ wordBreak: 'break-all', color: 'var(--text-secondary)' }}>
                                        {entry.previousHash}
                                    </div>
                                </div>
                                <div style={{ display: 'flex', alignItems: 'center', gap: 6, color: 'var(--text-muted)' }}>
                                    <ArrowRight size={13} />
                                    <span>SHA-256 Chained</span>
                                </div>
                                <div>
                                    <div style={{ color: 'var(--text-muted)', fontSize: 13, fontWeight: 700 }}>CURRENT HASH</div>
                                    <div
                                        className="mono"
                                        style={{ wordBreak: 'break-all', color: isBroken ? 'var(--coral)' : 'var(--mint)', fontWeight: 600 }}
                                    >
                                        {isBroken ? `MISMATCH! ${entry.currentHash}` : entry.currentHash}
                                    </div>
                                </div>
                            </div>

                            <div style={{ fontSize: 13, color: 'var(--text-muted)', marginTop: 10 }}>
                                Recorded: {formatDateTime(entry.recordedAt)}
                            </div>
                        </div>
                    );
                })}
            </div>
        </Layout>
    );
}