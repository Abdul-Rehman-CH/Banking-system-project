import React from 'react';
import { Layout } from '../components/Layout';
import { KametiHeader } from '../components/KametiHeader';
import { StatusBadge } from '../components/StatusBadge';
import { useKameti } from '../utils/useKameti';
import { formatPKR } from '../utils/format';

export function KametiMembersPage() {
    const { circle, loading, feedback, contribute, canContribute } = useKameti();

    return (
        <Layout title="Kameti Circle" subtitle="Transparent community savings · Members & payouts">
            <KametiHeader
                compact
                circle={circle}
                canContribute={canContribute}
                loading={loading}
                onContribute={contribute}
                feedback={feedback}
            />

            {circle && (
                <div className="card members-card">
                    <div className="members-card-head">
                        <div>
                            <div className="eyebrow" style={{ marginBottom: 2 }}>{circle.currentCycleLabel}</div>
                            <h2 style={{ margin: 0, fontSize: 20, fontWeight: 700 }}>Members &amp; payouts</h2>
                        </div>
                        <span className="mono" style={{ fontSize: 14, fontWeight: 700, color: 'var(--accent-text)' }}>
              {circle.paidMembersCount} of {circle.totalMembers} paid
            </span>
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
                                        <span style={{ color: 'var(--text-muted)', fontWeight: 600 }}>#{m.payoutOrder}</span> · {m.payoutMonthLabel}
                                        {m.nextPayout && <span className="next-chip">NEXT PAYOUT</span>}
                                    </td>
                                    <td className="mono" style={{ fontWeight: 700 }}>{formatPKR(circle.targetAmount)}</td>
                                    <td><StatusBadge status={m.contributionStatus} /></td>
                                </tr>
                            ))}
                            </tbody>
                        </table>
                    </div>
                </div>
            )}
        </Layout>
    );
}