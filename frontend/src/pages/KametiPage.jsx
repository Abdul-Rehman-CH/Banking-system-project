import React from 'react';
import { CheckCircle2, ShieldCheck } from 'lucide-react';
import { Layout } from '../components/Layout';
import { KametiHeader } from '../components/KametiHeader';
import { useKameti } from '../utils/useKameti';
import { formatPKR } from '../utils/format';

export function KametiPage() {
    const { circle, loading, feedback, contribute, canContribute } = useKameti();

    return (
        <Layout title="Kameti Circle" subtitle="Transparent community savings · Overview">
            <KametiHeader
                title="Nexus Kameti Circle"
                subtitle="Digitize a trusted rotating savings group with visible contributions, fair payout scheduling, and a permanent audit record."
                circle={circle}
                canContribute={canContribute}
                loading={loading}
                onContribute={contribute}
                feedback={feedback}
            />

            {circle && (
                <div className="grid-2">
                    {/* Screen 5 Circle Overview */}
                    <div className="card-lime">
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12 }}>
                            <div>
                                <div className="lime-label">Circle Target</div>
                                <div className="lime-balance mono" style={{ marginBottom: 6 }}>
                                    {formatPKR(circle.targetAmount)}
                                </div>
                                <div style={{ fontSize: 14, fontWeight: 600, color: 'var(--text-on-lime-secondary)' }}>
                                    {circle.totalMembers} members · {formatPKR(circle.monthlyAmount)} monthly each
                                </div>
                            </div>
                            <div
                                style={{
                                    background: '#07140e',
                                    color: '#d9ff6b',
                                    borderRadius: 16,
                                    padding: '12px 16px',
                                    textAlign: 'center',
                                    minWidth: 96
                                }}
                            >
                                <div className="mono" style={{ fontSize: 22, fontWeight: 800 }}>{circle.fundedPercent}%</div>
                                <div style={{ fontSize: 13, fontWeight: 700, letterSpacing: '0.08em' }}>FUNDED</div>
                            </div>
                        </div>

                        <div className="progress-track" style={{ margin: '20px 0 10px' }}>
                            <div className="progress-fill-dark" style={{ width: `${Math.min(100, circle.fundedPercent)}%` }} />
                        </div>

                        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, fontWeight: 700, marginBottom: 18 }}>
                            <span className="mono">{formatPKR(circle.collectedAmount)} collected</span>
                            <span className="mono">{formatPKR(circle.remainingAmount)} remaining</span>
                        </div>

                        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, minmax(0, 1fr))', gap: 10, paddingTop: 14, borderTop: '1px solid rgba(7,20,14,0.2)' }}>
                            <div>
                                <div className="lime-label">Next Due</div>
                                <div className="mono" style={{ fontWeight: 800 }}>{circle.nextDueDate}</div>
                            </div>
                            <div>
                                <div className="lime-label">Your Turn</div>
                                <div style={{ fontWeight: 800 }}>{circle.userPayoutTurn}</div>
                            </div>
                            <div>
                                <div className="lime-label">Circle ID</div>
                                <div className="mono" style={{ fontWeight: 800 }}>{circle.circleCode}</div>
                            </div>
                        </div>
                    </div>

                    {/* Why Nexus Kameti */}
                    <div className="card">
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
                            <div className="icon-btn" style={{ color: 'var(--mint)' }}><ShieldCheck size={18} /></div>
                            <span className="badge badge-mint">VERIFIED CIRCLE</span>
                        </div>

                        <h2 style={{ margin: '0 0 18px', fontSize: 22, fontWeight: 800 }}>Why Nexus Kameti?</h2>

                        <div style={{ display: 'grid', gap: 16 }}>
                            <div style={{ display: 'flex', gap: 12 }}>
                                <CheckCircle2 size={19} color="var(--mint)" style={{ flexShrink: 0, marginTop: 2 }} />
                                <div>
                                    <div style={{ fontWeight: 700 }}>Transparent record</div>
                                    <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>
                                        Every contribution is visible to all members in real time.
                                    </div>
                                </div>
                            </div>
                            <div style={{ display: 'flex', gap: 12 }}>
                                <CheckCircle2 size={19} color="var(--mint)" style={{ flexShrink: 0, marginTop: 2 }} />
                                <div>
                                    <div style={{ fontWeight: 700 }}>Fair payout order</div>
                                    <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>
                                        The payout schedule is agreed upfront and permanently recorded.
                                    </div>
                                </div>
                            </div>
                            <div style={{ display: 'flex', gap: 12 }}>
                                <CheckCircle2 size={19} color="var(--mint)" style={{ flexShrink: 0, marginTop: 2 }} />
                                <div>
                                    <div style={{ fontWeight: 700 }}>Tamper-evident</div>
                                    <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>
                                        Contributions link directly to the verified SHA-256 Nexus ledger.
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            )}
        </Layout>
    );
}