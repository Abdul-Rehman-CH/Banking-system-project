import React from 'react';
import { ArrowDown, ArrowRight } from 'lucide-react';

/**
 * Shows who sent the money and who received it, with clear FROM / TO labels.
 *  - tx:      a transaction object from the API
 *  - mine:    Set of the logged-in customer's account numbers (adds a "YOU" tag)
 *  - inline:  true = side by side (FROM -> TO), false = stacked (FROM above TO)
 */
export function getParties(tx) {
    const type = tx.transactionType;
    return {
        from: {
            name: tx.senderOwnerName || (type === 'DEPOSIT' ? 'Cash deposit' : 'System'),
            account: tx.senderAccountNumber || null
        },
        to: {
            name: tx.receiverOwnerName || (type === 'WITHDRAWAL' ? 'Cash withdrawal' : 'External'),
            account: tx.receiverAccountNumber || null
        }
    };
}

/** For a customer: did this money leave my account, arrive in it, or move between my own accounts? */
export function getDirection(tx, mine) {
    if (!mine || mine.size === 0) return null;
    const fromMine = tx.senderAccountNumber && mine.has(tx.senderAccountNumber);
    const toMine = tx.receiverAccountNumber && mine.has(tx.receiverAccountNumber);
    if (fromMine && toMine) return { kind: 'self', label: 'OWN TRANSFER' };
    if (toMine) {
        return { kind: 'in', label: tx.transactionType === 'DEPOSIT' ? 'DEPOSIT' : 'RECEIVED' };
    }
    if (fromMine) {
        if (tx.transactionType === 'WITHDRAWAL') return { kind: 'out', label: 'WITHDRAWAL' };
        if (tx.transactionType === 'KAMETI_CONTRIBUTION') return { kind: 'out', label: 'KAMETI' };
        return { kind: 'out', label: 'SENT' };
    }
    return null;
}

function Party({ role, party, mine }) {
    const isYou = party.account && mine && mine.has(party.account);
    return (
        <div className={`party party-${role}`}>
            <span className="party-tag">{role === 'from' ? 'FROM' : 'TO'}</span>
            <div style={{ minWidth: 0 }}>
        <span className="party-name">
          {party.name}
            {isYou && <span className="you-chip">YOU</span>}
        </span>
                <span className="party-acct mono">{party.account || 'No account (cash)'}</span>
            </div>
        </div>
    );
}

export function TransferParties({ tx, mine, inline = false }) {
    const { from, to } = getParties(tx);
    const Arrow = inline ? ArrowRight : ArrowDown;
    return (
        <div className={`parties ${inline ? 'parties-inline' : ''}`}>
            <Party role="from" party={from} mine={mine} />
            <div className="party-arrow" aria-hidden="true">
                <Arrow size={18} />
            </div>
            <Party role="to" party={to} mine={mine} />
        </div>
    );
}