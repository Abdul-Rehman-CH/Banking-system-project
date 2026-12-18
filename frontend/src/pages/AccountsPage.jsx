import React, { useEffect, useState } from 'react';
import { PlusCircle, MinusCircle, Wallet } from 'lucide-react';
import { Layout } from '../components/Layout';
import { StatusBadge } from '../components/StatusBadge';
import { DepositWithdrawModal } from '../components/DepositWithdrawModal';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';
import { formatPKR } from '../utils/format';

export function AccountsPage() {
    const { user } = useAuth();
    const [accounts, setAccounts] = useState([]);
    const [dwMode, setDwMode] = useState(null);

    const load = async () => {
        const list = await api.listAccounts();
        setAccounts(list);
    };

    useEffect(() => {
        load().catch(() => {});
    }, []);

    return (
        <Layout title="Accounts" subtitle="Simulated accounts with versioned optimistic & pessimistic locks">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-end', flexWrap: 'wrap', gap: 16, marginBottom: 20 }}>
                <div>
                    <div className="eyebrow">Account Registry</div>
                    <h1 className="page-heading" style={{ marginBottom: 4 }}>Accounts</h1>
                    <p className="page-subtitle" style={{ marginBottom: 0 }}>
                        All monetary balances use exact DECIMAL(19,4) PKR precision and row-version protection.
                    </p>
                </div>

                {user?.role === 'CUSTOMER' && (
                    <div style={{ display: 'flex', gap: 10 }}>
                        <button type="button" className="btn btn-lime" onClick={() => setDwMode('deposit')}>
                            <PlusCircle size={15} />
                            Simulated Deposit
                        </button>
                        <button type="button" className="btn btn-ghost" onClick={() => setDwMode('withdraw')}>
                            <MinusCircle size={15} />
                            Simulated Withdrawal
                        </button>
                    </div>
                )}
            </div>

            <div className="grid-2">
                {accounts.map((acc) => (
                    <div key={acc.accountId} className="card">
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
                            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                                <div className="icon-btn" style={{ color: 'var(--accent-text)' }}>
                                    <Wallet size={17} />
                                </div>
                                <div>
                                    <div style={{ fontWeight: 700, fontSize: 16 }}>{acc.accountLabel}</div>
                                    <div className="mono" style={{ fontSize: 13, color: 'var(--text-muted)' }}>
                                        {acc.accountNumber} · {acc.ownerName}
                                    </div>
                                </div>
                            </div>
                            <StatusBadge status={acc.status} />
                        </div>

                        <div className="mono" style={{ fontSize: 30, fontWeight: 800, color: 'var(--accent-text)', margin: '10px 0 14px' }}>
                            {formatPKR(acc.balance)}
                        </div>

                        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, color: 'var(--text-muted)' }}>
                            <span>Currency: {acc.currency}</span>
                            <span className="mono">Optimistic Lock Version: v{acc.version}</span>
                        </div>
                    </div>
                ))}
            </div>

            <DepositWithdrawModal
                open={Boolean(dwMode)}
                mode={dwMode}
                onClose={() => setDwMode(null)}
                accounts={accounts}
                onSuccess={load}
            />
        </Layout>
    );
}