import { useEffect, useState } from 'react';
import { api } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { formatPKR, newUuid } from './format';

/** Loads the Kameti circle and handles the monthly contribution. Used by both Kameti pages. */
export function useKameti() {
    const { user } = useAuth();
    const [circle, setCircle] = useState(null);
    const [accounts, setAccounts] = useState([]);
    const [loading, setLoading] = useState(false);
    const [feedback, setFeedback] = useState(null);

    const load = async () => {
        const data = await api.getKameti();
        setCircle(data);
        if (user?.role === 'CUSTOMER') {
            const accs = await api.listAccounts();
            setAccounts(accs);
        }
    };

    useEffect(() => {
        load().catch(() => {});
    }, [user?.role]);

    const contribute = async () => {
        if (!circle || accounts.length === 0) return;
        setLoading(true);
        setFeedback(null);
        try {
            const updated = await api.contributeKameti(circle.circleId, {
                requestId: newUuid(),
                sourceAccountId: accounts[0].accountId
            });
            setCircle(updated);
            setFeedback({
                type: 'mint',
                text: `Contribution of ${formatPKR(circle.monthlyAmount)} recorded atomically on the NexusBank hash-chain ledger.`
            });
        } catch (err) {
            setFeedback({ type: 'coral', text: err.message });
        } finally {
            setLoading(false);
        }
    };

    const currentUserMember = circle?.members?.find((m) => m.currentUser);
    const canContribute = user?.role === 'CUSTOMER' && !!currentUserMember && currentUserMember.contributionStatus === 'DUE';

    return { circle, loading, feedback, contribute, canContribute };
}