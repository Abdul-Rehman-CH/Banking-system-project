import React, { useEffect, useState } from 'react';
import { Sliders } from 'lucide-react';
import { Layout } from '../components/Layout';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';

export function RiskRulesPage() {
    const { user } = useAuth();
    const isAdmin = user?.role === 'ADMIN';

    const [rules, setRules] = useState([]);
    const [feedback, setFeedback] = useState(null);

    const loadRules = async () => {
        const r = await api.listRiskRules();
        setRules(r);
    };

    useEffect(() => {
        loadRules().catch(() => {});
    }, []);

    const handleSaveRule = async (rule) => {
        setFeedback(null);
        try {
            await api.updateRiskRule(rule.ruleId, {
                enabled: rule.enabled,
                thresholdAmount: rule.thresholdAmount,
                velocityCount: rule.velocityCount,
                velocityWindowMinutes: rule.velocityWindowMinutes,
                riskPoints: Number(rule.riskPoints)
            });
            setFeedback({ type: 'mint', text: `Rule ${rule.ruleCode} updated.` });
            await loadRules();
        } catch (err) {
            setFeedback({ type: 'coral', text: err.message });
        }
    };

    return (
        <Layout title="Risk rules" subtitle="Fraud rules that hold a transfer for review">
            <div className="eyebrow">Fraud controls</div>
            <h1 className="page-heading">Risk rules</h1>
            <p className="page-subtitle">
                {isAdmin
                    ? 'Choose when a transfer is held for human review. Changes apply to new transfers straight away.'
                    : 'These rules decide when a transfer is held for human review. Only an administrator can change them.'}
            </p>

            {feedback && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}

            {rules.length === 0 ? (
                <div className="card" style={{ color: 'var(--text-muted)' }}>No risk rules found.</div>
            ) : (
                <div className="card">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 16 }}>
                        <Sliders size={19} color="var(--accent-text)" />
                        <h2 style={{ margin: 0, fontSize: 20, fontWeight: 700 }}>Explainable risk rules</h2>
                    </div>

                    <div style={{ display: 'grid', gap: 14 }}>
                        {rules.map((r, idx) => (
                            <div
                                key={r.ruleId}
                                style={{
                                    background: 'var(--bg-input)',
                                    border: '1px solid var(--border-subtle)',
                                    borderRadius: 16,
                                    padding: 16,
                                    display: 'flex',
                                    flexWrap: 'wrap',
                                    justifyContent: 'space-between',
                                    alignItems: 'center',
                                    gap: 14
                                }}
                            >
                                <div style={{ flex: '1 1 280px' }}>
                                    <div className="mono" style={{ fontWeight: 700, color: 'var(--accent-text)' }}>{r.ruleCode}</div>
                                    <div style={{ fontWeight: 700, marginTop: 2 }}>{r.name}</div>
                                    <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>{r.description}</div>
                                </div>

                                <div style={{ display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap' }}>
                                    {r.thresholdAmount !== null && (
                                        <div>
                                            <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>Threshold (PKR)</div>
                                            <input
                                                type="number"
                                                className="input mono"
                                                style={{ width: 140, padding: '7px 10px' }}
                                                disabled={!isAdmin}
                                                value={r.thresholdAmount}
                                                onChange={(e) => {
                                                    const next = [...rules];
                                                    next[idx] = { ...r, thresholdAmount: e.target.value };
                                                    setRules(next);
                                                }}
                                            />
                                        </div>
                                    )}
                                    {r.velocityCount !== null && (
                                        <div>
                                            <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>Max Tx / {r.velocityWindowMinutes}m</div>
                                            <input
                                                type="number"
                                                className="input mono"
                                                style={{ width: 90, padding: '7px 10px' }}
                                                disabled={!isAdmin}
                                                value={r.velocityCount}
                                                onChange={(e) => {
                                                    const next = [...rules];
                                                    next[idx] = { ...r, velocityCount: Number(e.target.value) };
                                                    setRules(next);
                                                }}
                                            />
                                        </div>
                                    )}
                                    {isAdmin && (
                                        <>
                                            <label style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: 13 }}>
                                                <input
                                                    type="checkbox"
                                                    checked={r.enabled}
                                                    onChange={(e) => {
                                                        const next = [...rules];
                                                        next[idx] = { ...r, enabled: e.target.checked };
                                                        setRules(next);
                                                    }}
                                                />
                                                Enabled
                                            </label>
                                            <button type="button" className="btn btn-lime" style={{ padding: '8px 14px' }} onClick={() => handleSaveRule(r)}>
                                                Save
                                            </button>
                                        </>
                                    )}
                                </div>
                            </div>
                        ))}
                    </div>
                </div>
            )}
        </Layout>
    );
}