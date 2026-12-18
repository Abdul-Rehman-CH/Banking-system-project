import React, { useEffect, useState } from 'react';
import { X } from 'lucide-react';
import { api } from '../api/client';
import { formatPKR, newUuid } from '../utils/format';

export function DepositWithdrawModal({ open, mode, onClose, accounts, onSuccess }) {
    const [accountId, setAccountId] = useState('');
    const [amount, setAmount] = useState('10000');
    const [note, setNote] = useState('');
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    useEffect(() => {
        if (!open) return;
        setError('');
        if (accounts?.length > 0) setAccountId(accounts[0].accountId);
        setNote(mode === 'deposit' ? 'Simulated cash deposit' : 'Simulated ATM withdrawal');
    }, [open, mode]);

    if (!open) return null;

    const submit = async (e) => {
        e.preventDefault();
        setLoading(true);
        setError('');
        try {
            const payload = { requestId: newUuid(), amount: Number(amount), note };
            const tx = mode === 'deposit'
                ? await api.deposit(accountId, payload)
                : await api.withdraw(accountId, payload);
            if (onSuccess) onSuccess(tx);
            onClose();
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
            <div className="modal-card">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
                    <div>
                        <div className="eyebrow" style={{ marginBottom: 2 }}>Simulated Funds</div>
                        <h2 style={{ margin: 0, fontSize: 22 }}>
                            {mode === 'deposit' ? 'Simulated Deposit' : 'Simulated Withdrawal'}
                        </h2>
                    </div>
                    <button type="button" className="icon-btn" onClick={onClose}>
                        <X size={18} />
                    </button>
                </div>

                {error && <div className="alert alert-coral">{error}</div>}

                <form onSubmit={submit}>
                    <div className="field-group">
                        <label className="field-label">Account</label>
                        <select className="select" value={accountId} onChange={(e) => setAccountId(e.target.value)} required>
                            {accounts.map((a) => (
                                <option key={a.accountId} value={a.accountId}>
                                    {a.accountLabel} ({a.accountNumber}) — {formatPKR(a.balance)}
                                </option>
                            ))}
                        </select>
                    </div>
                    <div className="field-group">
                        <label className="field-label">Amount (PKR)</label>
                        <input
                            type="number"
                            min="1"
                            step="0.01"
                            className="input mono"
                            value={amount}
                            onChange={(e) => setAmount(e.target.value)}
                            required
                        />
                    </div>
                    <div className="field-group">
                        <label className="field-label">Note</label>
                        <input type="text" className="input" value={note} onChange={(e) => setNote(e.target.value)} />
                    </div>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
                        <button type="button" className="btn btn-ghost" onClick={onClose}>Cancel</button>
                        <button type="submit" className="btn btn-lime" disabled={loading}>
                            {loading ? 'Processing...' : mode === 'deposit' ? 'Confirm Deposit' : 'Confirm Withdrawal'}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}