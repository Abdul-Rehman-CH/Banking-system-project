import React from 'react';

export function StatusBadge({ status }) {
    const map = {
        RECORDED: { cls: 'badge-mint', label: 'RECORDED' },
        APPROVED: { cls: 'badge-mint', label: 'APPROVED' },
        PAID: { cls: 'badge-mint', label: 'PAID' },
        ACTIVE: { cls: 'badge-mint', label: 'ACTIVE' },
        HELD: { cls: 'badge-coral', label: 'HELD · REVIEW' },
        REJECTED: { cls: 'badge-coral', label: 'REJECTED' },
        FAILED: { cls: 'badge-coral', label: 'FAILED' },
        SUSPENDED: { cls: 'badge-coral', label: 'SUSPENDED' },
        FROZEN: { cls: 'badge-coral', label: 'FROZEN' },
        DUE: { cls: 'badge-amber', label: 'DUE' },
        PENDING_APPROVAL: { cls: 'badge-coral', label: 'AWAITING APPROVAL' },
        FORMING: { cls: 'badge-sky', label: 'WAITING FOR MEMBERS' },
        COMPLETED: { cls: 'badge-mint', label: 'COMPLETED' },
        RISK_CHECKED: { cls: 'badge-sky', label: 'RISK CHECKED' },
        VALIDATED: { cls: 'badge-sky', label: 'VALIDATED' },
        RECEIVED: { cls: 'badge-sky', label: 'RECEIVED' }
    };

    const cfg = map[status] || { cls: 'badge-sky', label: status };
    return <span className={`badge ${cfg.cls}`}>{cfg.label}</span>;
}