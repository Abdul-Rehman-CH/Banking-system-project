import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { GitBranch, Send } from 'lucide-react';
import { Layout } from '../components/Layout';
import { StatusBadge } from '../components/StatusBadge';
import { SendMoneyModal } from '../components/SendMoneyModal';
import { TransferParties, getDirection } from '../components/TransferParties';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';
import { formatDateTime, formatPKR } from '../utils/format';

export function TransactionsPage() {
    const { user } = useAuth();
    const navigate = useNavigate();
    const [transactions, setTransactions] = useState([]);
    const [accounts, setAccounts] = useState([]);
    const [statusFilter, setStatusFilter] = useState('ALL');
    const [query, setQuery] = useState('');
    const [sendOpen, setSendOpen] = useState(false);

    const load = async () => {
        const txs = await api.listTransactions();
        setTransactions(txs);
        if (user?.role === 'CUSTOMER') {
            const accs = await api.listAccounts();
            setAccounts(accs);
        }
    };

    useEffect(() => {
        load().catch(() => {});
    }, [user?.role]);

    const mine = new Set(accounts.map((a) => a.accountNumber));

    const filtered = transactions.filter((tx) => {
        const matchesStatus = statusFilter === 'ALL' || tx.status === statusFilter;
        const q = query.trim().toLowerCase();
        const matchesQuery =
            !q ||
            tx.txCode.toLowerCase().includes(q) ||
            tx.traceId.toLowerCase().includes(q) ||
            (tx.senderOwnerName || '').toLowerCase().includes(q) ||
            (tx.receiverOwnerName || '').toLowerCase().includes(q) ||
            (tx.note || '').toLowerCase().includes(q);
        return matchesStatus && matchesQuery;
    });

    return (
        <Layout title="Transactions" subtitle="Complete traceable payment history · PKR">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-end', flexWrap: 'wrap', gap: 16, marginBottom: 20 }}>
                <div>
                    <div className="eyebrow">Ledger &amp; Payments</div>
                    <h1 className="page-heading" style={{ marginBottom: 4 }}>Transactions</h1>
                    <p className="page-subtitle" style={{ marginBottom: 0 }}>
                        Every transaction carries a unique request ID (duplicate protection) and trace ID.
                    </p>
                </div>

                {user?.role === 'CUSTOMER' && (
                    <button type="button" className="btn btn-lime" onClick={() => setSendOpen(true)}>
                        <Send size={15} />
                        Send money
                    </button>
                )}
            </div>

            <div className="card" style={{ marginBottom: 20, padding: 16 }}>
                <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between' }}>
                    <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                        {['ALL', 'RECORDED', 'HELD', 'REJECTED'].map((st) => (
                            <button
                                key={st}
                                type="button"
                                className={`btn ${statusFilter === st ? 'btn-lime' : 'btn-ghost'}`}
                                style={{ padding: '7px 14px', fontSize: 13 }}
                                onClick={() => setStatusFilter(st)}
                            >
                                {st}
                            </button>
                        ))}
                    </div>

                    <input
                        className="input"
                        style={{ width: 280 }}
                        value={query}
                        onChange={(e) => setQuery(e.target.value)}
                        placeholder="Filter by TX code, recipient, note..."
                    />
                </div>
            </div>

            <div className="card" style={{ padding: 0 }}>
                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>TX Code / Type</th>
                            <th>From / To (who paid whom)</th>
                            <th>Amount</th>
                            <th>Status</th>
                            <th>Reason / Notes</th>
                            <th>Date</th>
                            <th>Trace</th>
                        </tr>
                        </thead>
                        <tbody>
                        {filtered.length === 0 ? (
                            <tr>
                                <td colSpan={7} style={{ textAlign: 'center', padding: 36, color: 'var(--text-muted)' }}>
                                    No matching transactions found.
                                </td>
                            </tr>
                        ) : (
                            filtered.map((tx) => {
                                const dir = getDirection(tx, mine);
                                const moved = tx.status === 'RECORDED' || tx.status === 'APPROVED';
                                const amountCls = moved && dir?.kind === 'in' ? 'amount-in' : moved && dir?.kind === 'out' ? 'amount-out' : '';
                                const sign = moved && dir?.kind === 'in' ? '+ ' : moved && dir?.kind === 'out' ? '− ' : '';
                                const when = formatDateTime(tx.createdAt);
                                const cut = when.lastIndexOf(', ');
                                const dateText = cut > 0 ? when.slice(0, cut) : when;
                                const timeText = cut > 0 ? when.slice(cut + 2) : '';
                                return (
                                    <tr key={tx.transactionId}>
                                        <td>
                                            <div className="mono" style={{ fontWeight: 700, color: 'var(--accent-text)', whiteSpace: 'nowrap' }}>{tx.txCode}</div>
                                            <div style={{ fontWeight: 600, fontSize: 14, marginTop: 4 }}>{tx.transactionType.replace('_', ' ')}</div>
                                            {dir && (
                                                <span className={`dir-pill dir-${dir.kind}`} style={{ marginTop: 6 }}>
                            {dir.label}
                          </span>
                                            )}
                                        </td>
                                        <td>
                                            <TransferParties tx={tx} mine={mine} />
                                        </td>
                                        <td className={`mono ${amountCls}`} style={{ fontWeight: 700, whiteSpace: 'nowrap' }}>
                                            {sign}{formatPKR(tx.amount)}
                                        </td>
                                        <td><StatusBadge status={tx.status} /></td>
                                        <td className="cell-notes">
                                            {tx.riskFlags?.length > 0 ? (
                                                <div style={{ fontSize: 14, color: 'var(--amber)' }}>{tx.riskFlags[0].reason}</div>
                                            ) : (
                                                <div style={{ fontSize: 14, color: 'var(--text-secondary)' }}>{tx.note || '—'}</div>
                                            )}
                                        </td>
                                        <td className="cell-date" style={{ fontSize: 14, color: 'var(--text-secondary)' }}>
                                            <div>{dateText}</div>
                                            {timeText && <div style={{ color: 'var(--text-muted)' }}>{timeText}</div>}
                                        </td>
                                        <td>
                                            <button
                                                type="button"
                                                className="btn btn-ghost"
                                                style={{ padding: '6px 12px', fontSize: 13 }}
                                                onClick={() => navigate(`/trace?q=${tx.traceId}`)}
                                            >
                                                <GitBranch size={14} />
                                                Trace
                                            </button>
                                        </td>
                                    </tr>
                                );
                            })
                        )}
                        </tbody>
                    </table>
                </div>
            </div>

            <SendMoneyModal open={sendOpen} onClose={() => setSendOpen(false)} accounts={accounts} onSuccess={load} />
        </Layout>
    );
}