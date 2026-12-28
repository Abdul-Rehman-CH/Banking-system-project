import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
    ArrowUpRight,
    Eye,
    EyeOff,
    Send,
    ShieldAlert,
    GitBranch,
    Link2,
    ArrowLeftRight,
    Users,
    PlusCircle
} from 'lucide-react';
import { Layout } from '../components/Layout';
import { SendMoneyModal } from '../components/SendMoneyModal';
import { DepositWithdrawModal } from '../components/DepositWithdrawModal';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';
import { formatPKR, maskAccountNumber } from '../utils/format';

export function HomePage() {
    const { user } = useAuth();
    const navigate = useNavigate();
    const [summary, setSummary] = useState(null);
    const [accounts, setAccounts] = useState([]);
    const [hideBalance, setHideBalance] = useState(false);
    const [sendOpen, setSendOpen] = useState(false);
    const [dwMode, setDwMode] = useState(null);

    const loadData = async () => {
        try {
            const s = await api.dashboardSummary();
            setSummary(s);
            if (user?.role === 'CUSTOMER' || user?.role === 'ADMIN' || user?.role === 'AUDITOR') {
                const accs = await api.listAccounts();
                setAccounts(accs);
            }
        } catch {
            // handled gracefully
        }
    };

    useEffect(() => {
        loadData();
    }, [user?.role]);

    const firstName = user?.fullName?.split(' ')[0] || 'User';
    const kameti = summary?.kametiSummary;
    const isCustomer = user?.role === 'CUSTOMER';

    return (
        <Layout title="Home" subtitle="Secure operations workspace">
            <div className="eyebrow">Your Banking Home</div>
            <h1 className="page-heading">Good day, {firstName}.</h1>
            <p className="page-subtitle">
                Everything important is visible here with clear contrast and real-time cryptographic accountability.
            </p>

            <div className="grid-2" style={{ marginBottom: 28 }}>
                {/* Primary Balance Card */}
                <div className="card-lime" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }}>
                    <div>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <span className="lime-label">
                {isCustomer ? 'Total Available Balance' : 'Total Simulated System Liquidity'}
              </span>
                            <button
                                type="button"
                                onClick={() => setHideBalance((v) => !v)}
                                style={{
                                    width: 38,
                                    height: 38,
                                    borderRadius: '50%',
                                    border: '1px solid rgba(7, 20, 14, 0.25)',
                                    background: 'rgba(7, 20, 14, 0.1)',
                                    color: 'var(--text-on-lime)',
                                    display: 'grid',
                                    placeItems: 'center',
                                    cursor: 'pointer'
                                }}
                                aria-label="Toggle balance visibility"
                            >
                                {hideBalance ? <EyeOff size={18} /> : <Eye size={18} />}
                            </button>
                        </div>

                        <div className="lime-balance mono">
                            {hideBalance ? 'PKR ••••••••' : formatPKR(summary?.totalAvailableBalance ?? 0)}
                        </div>
                    </div>

                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-end', gap: 12, flexWrap: 'wrap' }}>
                        <div>
                            <div className="mono" style={{ fontWeight: 700, fontSize: 14, color: 'var(--text-on-lime)' }}>
                                {maskAccountNumber(summary?.primaryAccountNumber)}
                            </div>
                            <div className="lime-label" style={{ marginTop: 2 }}>
                                {isCustomer ? 'Primary Checking Account' : `${user?.role} Scope`}
                            </div>
                        </div>

                        {isCustomer ? (
                            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                                <button type="button" className="btn btn-ghost" style={{ borderColor: 'rgba(7,20,14,0.35)', color: '#07140e', background: 'rgba(255,255,255,0.45)' }} onClick={() => setDwMode('deposit')}>
                                    <PlusCircle size={15} />
                                    Deposit
                                </button>
                                <button type="button" className="btn btn-dark" onClick={() => setSendOpen(true)}>
                                    <Send size={15} />
                                    Send money
                                </button>
                            </div>
                        ) : (
                            <button type="button" className="btn btn-dark" onClick={() => navigate(user?.role === 'REVIEWER' ? '/risk-review' : '/ledger')}>
                                {user?.role === 'REVIEWER' ? 'Open Risk Queue' : 'Inspect Ledger'}
                                <ArrowUpRight size={15} />
                            </button>
                        )}
                    </div>
                </div>

                {/* Kameti Circle Summary Card */}
                <div className="card" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }}>
                    <div>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
                            <div className="icon-btn" style={{ background: 'rgba(217, 255, 107, 0.14)', borderColor: 'var(--border-lime)', color: 'var(--accent-text)' }}>
                                <Users size={18} />
                            </div>
                            <span className="badge badge-lime">UNIQUE FEATURE</span>
                        </div>

                        <div style={{ fontSize: 13, fontWeight: 700, letterSpacing: '0.09em', color: 'var(--mint)', textTransform: 'uppercase' }}>
                            Community Savings
                        </div>
                        <h2 style={{ margin: '4px 0 8px', fontSize: 22, fontWeight: 800 }}>Your Kameti Circle</h2>
                        <p style={{ margin: '0 0 18px', fontSize: 14, color: 'var(--text-secondary)' }}>
                            {kameti
                                ? `${kameti.totalMembers} trusted members building a transparent ${formatPKR(kameti.targetAmount)} pool together.`
                                : 'Transparent rotating savings pool with ledger-verified contributions.'}
                        </p>
                    </div>

                    {kameti && (
                        <div>
                            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, marginBottom: 8 }}>
                <span className="mono" style={{ fontWeight: 600, color: 'var(--text-primary)' }}>
                  {formatPKR(kameti.collectedAmount)} collected
                </span>
                                <span className="mono" style={{ fontWeight: 700, color: 'var(--accent-text)' }}>
                  {kameti.fundedPercent}%
                </span>
                            </div>
                            <div className="progress-track-dark" style={{ marginBottom: 14 }}>
                                <div className="progress-fill-lime" style={{ width: `${Math.min(100, kameti.fundedPercent)}%` }} />
                            </div>
                            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ fontSize: 13, color: 'var(--text-muted)' }}>
                  Next due: {kameti.nextDueDate || 'once the group is full'}
                </span>
                                {user?.role !== 'REVIEWER' && (
                                    <button
                                        type="button"
                                        onClick={() => navigate('/kameti')}
                                        style={{ background: 'none', border: 'none', color: 'var(--accent-text)', fontWeight: 700, cursor: 'pointer', fontSize: 14 }}
                                    >
                                        Open circle →
                                    </button>
                                )}
                            </div>
                        </div>
                    )}
                </div>
            </div>

            {/* Explore NexusBank (Screen 3) */}
            <h2 style={{ margin: '0 0 14px', fontSize: 20, fontWeight: 700 }}>Explore NexusBank</h2>
            <div className="grid-4">
                <div className="card card-hover" onClick={() => navigate('/transactions')}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 18 }}>
                        <div className="icon-btn" style={{ color: 'var(--accent-text)' }}><ArrowLeftRight size={18} /></div>
                        <ArrowUpRight size={16} color="var(--text-muted)" />
                    </div>
                    <div style={{ fontWeight: 700, fontSize: 16, marginBottom: 4 }}>Transactions</div>
                    <div style={{ fontSize: 13, color: 'var(--text-secondary)', marginBottom: 14 }}>
                        Search, filter, and inspect every payment
                    </div>
                    <div className="mono" style={{ fontSize: 13, fontWeight: 700, color: 'var(--accent-text)' }}>
                        {summary?.totalTransactionsCount ?? 0} records
                    </div>
                </div>

                <div
                    className="card card-hover"
                    onClick={() => navigate(isCustomer ? '/transactions' : '/risk-review')}
                >
                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 18 }}>
                        <div className="icon-btn" style={{ color: 'var(--coral)' }}><ShieldAlert size={18} /></div>
                        <ArrowUpRight size={16} color="var(--text-muted)" />
                    </div>
                    <div style={{ fontWeight: 700, fontSize: 16, marginBottom: 4 }}>Risk review</div>
                    <div style={{ fontSize: 13, color: 'var(--text-secondary)', marginBottom: 14 }}>
                        Resolve explainable fraud holds
                    </div>
                    <div className="mono" style={{ fontSize: 13, fontWeight: 700, color: 'var(--coral)' }}>
                        {summary?.heldTransactionsCount ?? 0} need action
                    </div>
                </div>

                <div className="card card-hover" onClick={() => navigate('/trace')}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 18 }}>
                        <div className="icon-btn" style={{ color: 'var(--sky)' }}><GitBranch size={18} /></div>
                        <ArrowUpRight size={16} color="var(--text-muted)" />
                    </div>
                    <div style={{ fontWeight: 700, fontSize: 16, marginBottom: 4 }}>Trace explorer</div>
                    <div style={{ fontSize: 13, color: 'var(--text-secondary)', marginBottom: 14 }}>
                        Follow a payment through every stage
                    </div>
                    <div className="mono" style={{ fontSize: 13, fontWeight: 700, color: 'var(--mint)' }}>
                        Live tracing
                    </div>
                </div>

                <div
                    className="card card-hover"
                    onClick={() => navigate(user?.role === 'ADMIN' || user?.role === 'AUDITOR' ? '/ledger' : '/trace')}
                >
                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 18 }}>
                        <div className="icon-btn" style={{ color: 'var(--mint)' }}><Link2 size={18} /></div>
                        <ArrowUpRight size={16} color="var(--text-muted)" />
                    </div>
                    <div style={{ fontWeight: 700, fontSize: 16, marginBottom: 4 }}>Integrity ledger</div>
                    <div style={{ fontSize: 13, color: 'var(--text-secondary)', marginBottom: 14 }}>
                        Verify the linked SHA-256 hash chain
                    </div>
                    <div className="mono" style={{ fontSize: 13, fontWeight: 700, color: summary?.ledgerHealthy ? 'var(--mint)' : 'var(--coral)' }}>
                        {summary?.ledgerEntriesCount ?? 0} entries · {summary?.ledgerHealthy ? 'VALID' : 'ALERT'}
                    </div>
                </div>
            </div>

            <SendMoneyModal open={sendOpen} onClose={() => setSendOpen(false)} accounts={accounts} onSuccess={loadData} />
            <DepositWithdrawModal open={Boolean(dwMode)} mode={dwMode} onClose={() => setDwMode(null)} accounts={accounts} onSuccess={loadData} />
        </Layout>
    );
}