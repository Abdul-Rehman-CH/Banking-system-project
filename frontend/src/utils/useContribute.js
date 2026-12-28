import { useState } from 'react';
import { api } from '../api/client';
import { formatPKR, newUuid } from './format';

/** Pays or approves one Kameti contribution from the user's primary account. */
export function useContribute(onDone) {
    const [busyId, setBusyId] = useState(null);
    const [feedback, setFeedback] = useState(null);

    const contribute = async (circleId, amount) => {
        setBusyId(circleId);
        setFeedback(null);
        try {
            const accounts = await api.listAccounts();
            const source = accounts.find((a) => a.status === 'ACTIVE');
            if (!source) throw new Error('You have no active account to pay from.');
            await api.contributeKameti(circleId, { requestId: newUuid(), sourceAccountId: source.accountId });
            setFeedback({ type: 'mint', text: `Contribution of ${formatPKR(amount)} recorded on the NexusBank ledger.` });
            window.dispatchEvent(new Event('kameti-changed'));
            await onDone();
        } catch (err) {
            setFeedback({ type: 'coral', text: err.message });
        } finally {
            setBusyId(null);
        }
    };

    return { contribute, busyId, feedback };
}
