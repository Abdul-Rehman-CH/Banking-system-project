import React, { useEffect, useState } from 'react';
import { RefreshCw, Send, ShieldCheck, X } from 'lucide-react';
import { api } from '../api/client';
import { formatPKR, newUuid } from '../utils/format';
import { StatusBadge } from './StatusBadge';

export function SendMoneyModal({ open, onClose, accounts, onSuccess }) {
    const [recipients, setRecipients] = useState([]);
    const [senderAccountId, setSenderAccountId] = useState('');
    const [receiverAccountNumber, setReceiverAccountNumber] = useState('');
    const [amount, setAmount] = useState('5000');
    const [note, setNote] = useState('Invoice settlement');
    const [requestId, setRequestId] = useState(newUuid());
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [result, setResult] = useState(null);

    useEffect(() => {
        if (!open) return;
        setError('');
        setResult(null);
        setRequestId(newUuid());
        if (accounts?.length > 0) {
            setSenderAccountId(accounts[0].accountId);
        }
        api
            .listRecipients()
            .then((list) => {
                setRecipients(list);
                if (list.length > 0 && !receiverAccountNumber) {
                    setReceiverAccountNumber(list[0].accountNumber);
                }
            })
            .catch(() => {});
    }, [open]);

    if (!open) return null;

    const submitTransfer = async (e) => {
        if (e) e.preventDefault();
        setLoading(true);
        setError('');
        try {
            const tx = await api.submitTransfer({
                requestId,
                senderAccountId,
                receiverAccountNumber: receiverAccountNumber.trim(),
                amount: Number(amount),
                note
            });
            setResult(tx);
            if (onSuccess) onSuccess(tx);
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label="Send Money">
            <div className="modal-card">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 18 }}>
                    <div>
                        <div className="eyebrow" style={{ marginBottom: 2 }}>Atomic Transfer · PKR</div>
                        <h2 style={{ margin: 0, fontSize: 22, color: 'var(--text-primary)' }}>Send money</h2>
                    </div>
                    <button type="button" className="icon-btn" onClick={onClose} aria-label="Close modal">
                        <X size={18} />
                    </button>
                </div>

                {error && <div className="alert alert-coral">{error}</div>}

                {result && (
                    <div className={`alert ${result.status === 'HELD' ? 'alert-amber' : 'alert-mint'}`} style={{ flexDirection: 'column', gap: 8 }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', width: '100%', alignItems: 'center' }}>
                            <strong>
                                {result.idempotentReplay
                                    ? 'Idempotent Replay — Original Outcome Returned'
                                    : result.status === 'HELD'
                                        ? 'Transfer Placed on Explainable Hold'
                                        : 'Transfer Recorded on Hash-Chain Ledger'}
                            </strong>
                            <StatusBadge status={result.status} />
                        </div>
                        <div className="mono" style={{ fontSize: 13 }}>
                            TX: {result.txCode} · Trace: {result.traceId}
                        </div>
                        {result.riskFlags?.length > 0 && (
                            <div style={{ fontSize: 13 }}>
                                {result.riskFlags.map((f) => (
                                    <div key={f.flagId}>• {f.reason}</div>
                                ))}
                            </div>
                        )}
                        <div style={{ display: 'flex', gap: 10, marginTop: 4, flexWrap: 'wrap' }}>
                            <button
                                type="button"
                                className="btn btn-ghost"
                                style={{ padding: '7px 12px', fontSize: 13 }}
                                onClick={() => submitTransfer()}
                                disabled={loading}
                            >
                                <RefreshCw size={14} />
                                Simulate Duplicate Retry (Same Request ID)
                            </button>
                        </div>
                    </div>
                )}

                <form onSubmit={submitTransfer}>
                    <div className="field-group">
                        <label className="field-label">From account</label>
                        <select className="select" value={senderAccountId} onChange={(e) => setSenderAccountId(e.target.value)} required>
                            {accounts.map((a) => (
                                <option key={a.accountId} value={a.accountId}>
                                    {a.accountLabel} ({a.accountNumber}) — {formatPKR(a.balance)}
                                </option>
                            ))}
                        </select>
                    </div>

                    <div className="field-group">
                        <label className="field-label">Recipient account</label>
                        <select
                            className="select"
                            value={receiverAccountNumber}
                            onChange={(e) => setReceiverAccountNumber(e.target.value)}
                        >
                            {recipients.map((r) => (
                                <option key={r.accountId} value={r.accountNumber}>
                                    {r.ownerName} ({r.accountNumber})
                                </option>
                            ))}
                        </select>
                    </div>

                    <div className="field-group">
                        <label className="field-label">Or enter recipient account number</label>
                        <input
                            className="input mono"
                            value={receiverAccountNumber}
                            onChange={(e) => setReceiverAccountNumber(e.target.value)}
                            placeholder="NX-1003-8820"
                            required
                        />
                    </div>

                    <div className="grid-2" style={{ gap: 12 }}>
                        <div className="field-group">
                            <label className="field-label">Amount (PKR)</label>
                            <input
                                type="number"
                                step="0.01"
                                min="1"
                                className="input mono"
                                value={amount}
                                onChange={(e) => setAmount(e.target.value)}
                                required
                            />
                        </div>
                        <div className="field-group">
                            <label className="field-label">Reference note</label>
                            <input
                                type="text"
                                maxLength={240}
                                className="input"
                                value={note}
                                onChange={(e) => setNote(e.target.value)}
                            />
                        </div>
                    </div>

                    <div className="field-group">
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                            <label className="field-label">Idempotency Request ID (UUID)</label>
                            <button
                                type="button"
                                onClick={() => {
                                    setRequestId(newUuid());
                                    setResult(null);
                                }}
                                style={{
                                    background: 'none',
                                    border: 'none',
                                    color: 'var(--accent-text)',
                                    cursor: 'pointer',
                                    fontSize: 13,
                                    fontWeight: 700
                                }}
                            >
                                Generate New ID
                            </button>
                        </div>
                        <input className="input mono" style={{ fontSize: 13 }} value={requestId} readOnly />
                    </div>

                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 18 }}>
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: 13, color: 'var(--text-muted)' }}>
              <ShieldCheck size={15} color="var(--mint)" />
              Checked against risk rules &amp; SHA-256 ledger
            </span>
                        <button type="submit" className="btn btn-lime" disabled={loading}>
                            <Send size={15} />
                            {loading ? 'Processing...' : 'Submit Transfer'}
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}