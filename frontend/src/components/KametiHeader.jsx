import React from 'react';
import { Coins } from 'lucide-react';
import { PageTabs } from './PageTabs';
import { formatPKR } from '../utils/format';

const TABS = [
    { to: '/kameti', label: 'Overview', end: true },
    { to: '/kameti/members', label: 'Members & payouts' }
];

export function KametiHeader({ title, subtitle, circle, canContribute, loading, onContribute, feedback, compact = false }) {
    const contributeButton = canContribute && (
        <button type="button" className="btn btn-lime" onClick={onContribute} disabled={loading}>
            <Coins size={16} />
            {loading ? 'Contributing...' : `Make contribution (${formatPKR(circle.monthlyAmount)})`}
        </button>
    );

    // Compact: just the tabs and the contribute button on one line (the top bar already shows the page name)
    if (compact) {
        return (
            <>
                <div className="kameti-compact-bar">
                    <PageTabs tabs={TABS} />
                    {contributeButton}
                </div>
                {feedback && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}
            </>
        );
    }

    return (
        <>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-end', flexWrap: 'wrap', gap: 16, marginBottom: 20 }}>
                <div>
                    <div className="eyebrow">Transparent Community Savings</div>
                    <h1 className="page-heading" style={{ marginBottom: 4 }}>{title}</h1>
                    <p className="page-subtitle" style={{ marginBottom: 0 }}>{subtitle}</p>
                </div>

                {contributeButton}
            </div>

            <PageTabs tabs={TABS} />

            {feedback && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}
        </>
    );
}