import React, { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Coins } from 'lucide-react';
import { Layout } from '../components/Layout';
import { StatusBadge } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';
import { formatPKR } from '../utils/format';
import { useContribute } from '../utils/useContribute';

export function KametiGroupPage() {
    const { circleId } = useParams();
    const { user } = useAuth();
    const [circle, setCircle] = useState(null);
    const [error, setError] = useState(null);

    const load = async () => setCircle(await api.getKametiGroup(circleId));
    const { contribute, busyId, feedback } = useContribute(load);

    useEffect(() => {
        load().catch((err) => setError(err.message));
    }, [circleId]);

    const me = circle?.members.find((m) => m.currentUser);
    const active = circle?.status === 'ACTIVE';
    const canPay = user?.role === 'CUSTOMER' && active && me && me.contributionStatus !== 'PAID';

    return (
        <Layout title="Kameti Circle" subtitle="Members & payouts">
            <p><Link to="/kameti">← All Kameti groups</Link></p>
            {error && <div className="alert alert-coral">{error}</div>}
            {feedback && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}

            {circle && (
                <>
                    <div className="card-lime" style={{ marginBottom: 20 }}>
                        <div className="lime-label">{circle.name} · {circle.circleCode} · {circle.currentCycleLabel}</div>
                        <div className="lime-balance mono">{formatPKR(circle.targetAmount)}</div>
                        <div style={{ fontWeight: 600 }}>
                            {circle.totalMembers} members · {formatPKR(circle.monthlyAmount)} monthly each
                            {active && ` · due ${circle.nextDueDate}`}
                        </div>
                        <div className="progress-track" style={{ margin: '16px 0 10px' }}>
                            <div className="progress-fill-dark" style={{ width: `${Math.min(100, circle.fundedPercent)}%` }} />
                        </div>
                        <div className="mono" style={{ fontSize: 13, fontWeight: 700 }}>
                            {formatPKR(circle.collectedAmount)} collected · {formatPKR(circle.remainingAmount)} remaining
                        </div>
                        {canPay && (
                            <button
                                type="button"
                                className="btn btn-dark"
                                style={{ marginTop: 14 }}
                                disabled={busyId !== null}
                                onClick={() => contribute(circle.circleId, circle.monthlyAmount)}
                            >
                                <Coins size={16} />
                                {busyId ? 'Paying...' : `${me.contributionStatus === 'PENDING_APPROVAL' ? 'Approve' : 'Pay'} ${formatPKR(circle.monthlyAmount)}`}
                            </button>
                        )}
                    </div>

                    <div className="card members-card">
                        <div className="members-card-head">
                            <h2 style={{ margin: 0, fontSize: 20 }}>Members &amp; payouts</h2>
                            <StatusBadge status={circle.status} />
                        </div>
                        <div className="table-wrap">
                            <table className="members-table">
                                <thead>
                                <tr>
                                    <th>Member</th>
                                    <th>Payout turn</th>
                                    <th>Payout amount</th>
                                    <th>This cycle</th>
                                </tr>
                                </thead>
                                <tbody>
                                {circle.members.map((m) => (
                                    <tr key={m.memberId} className={m.nextPayout ? 'row-next' : ''}>
                                        <td>
                                            <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                                                <div className="avatar-circle">{m.initials}</div>
                                                <strong>{m.displayName}</strong>
                                                {m.currentUser && <span className="you-chip">YOU</span>}
                                            </div>
                                        </td>
                                        <td>
                                            #{m.payoutOrder} · {m.payoutMonthLabel}
                                            {m.nextPayout && <span className="next-chip">NEXT PAYOUT</span>}
                                        </td>
                                        <td className="mono">{formatPKR(circle.targetAmount)}</td>
                                        <td>{circle.status === 'FORMING' ? '—' : <StatusBadge status={m.contributionStatus} />}</td>
                                    </tr>
                                ))}
                                </tbody>
                            </table>
                        </div>
                    </div>
                </>
            )}
        </Layout>
    );
}
