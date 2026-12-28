import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Layout } from '../components/Layout';
import { StatusBadge } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';
import { formatPKR } from '../utils/format';
import { useContribute } from '../utils/useContribute';

const EMPTY_FORM = { name: '', monthlyAmount: '5000', totalMembers: '5' };

export function KametiPage() {
    const { user } = useAuth();
    const navigate = useNavigate();
    const [data, setData] = useState(null);
    const [form, setForm] = useState(EMPTY_FORM);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState(null);
    const isCustomer = user?.role === 'CUSTOMER';

    const load = async () => setData(await api.getKameti());
    const { contribute, busyId, feedback } = useContribute(load);

    useEffect(() => {
        load().catch((err) => setError(err.message));
    }, []);

    const run = async (action) => {
        setBusy(true);
        setError(null);
        try {
            const circle = await action();
            navigate(`/kameti/${circle.circleId}`);
        } catch (err) {
            const fields = Object.entries(err.fieldErrors || {}).map(([k, v]) => `${k}: ${v}`);
            setError(fields.length ? fields.join('; ') : err.message);
            setBusy(false);
        }
    };

    const create = (e) => {
        e.preventDefault();
        run(() =>
            api.createKameti({
                name: form.name,
                monthlyAmount: Number(form.monthlyAmount),
                totalMembers: Number(form.totalMembers)
            })
        );
    };

    const field = (key) => ({
        id: `kameti-${key}`,
        className: 'input',
        required: true,
        value: form[key],
        onChange: (e) => setForm({ ...form, [key]: e.target.value })
    });

    const atLimit = data && data.activeGroupCount >= data.maxGroups;

    const groupTable = (groups, action) => (
        <div className="table-wrap">
            <table className="members-table">
                <thead>
                <tr>
                    <th>Group</th>
                    <th>Monthly</th>
                    <th>Members</th>
                    <th>Status</th>
                    <th />
                </tr>
                </thead>
                <tbody>
                {groups.map((g) => (
                    <tr key={g.circleId}>
                        <td>
                            <strong>{g.name}</strong>
                            <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>{g.circleCode} · by {g.creatorName}</div>
                        </td>
                        <td className="mono">{formatPKR(g.monthlyAmount)}</td>
                        <td>{g.joinedMembers} / {g.totalMembers}</td>
                        <td><StatusBadge status={g.myStatus || g.status} /></td>
                        <td>{action(g)}</td>
                    </tr>
                ))}
                </tbody>
            </table>
        </div>
    );

    return (
        <Layout title="Kameti Circle" subtitle="Rotating savings groups">
            {error && <div className="alert alert-coral">{error}</div>}
            {feedback && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}

            {data?.pendingApprovals.map((due) => (
                <div key={due.circleId} className="alert alert-amber">
                    <strong>{due.name}</strong>: {formatPKR(due.amount)} for the {due.cycleLabel} was not paid automatically.{' '}
                    <button
                        type="button"
                        className="btn btn-lime"
                        disabled={busyId !== null}
                        onClick={() => contribute(due.circleId, due.amount)}
                    >
                        {busyId === due.circleId ? 'Paying...' : 'Approve payment'}
                    </button>
                </div>
            ))}

            {data && isCustomer && (
                <p className="page-subtitle">
                    You are in {data.activeGroupCount} of {data.maxGroups} groups.
                    {data.activeGroupCount > 0 &&
                        ` Dues are paid automatically while your primary account holds at least ${formatPKR(data.autoPayThreshold)}.`}
                </p>
            )}

            {data && (
                <div className="card members-card">
                    <h2 style={{ marginTop: 0, fontSize: 20 }}>{isCustomer ? 'My groups' : 'All groups'}</h2>
                    {data.myGroups.length
                        ? groupTable(data.myGroups, (g) => <Link to={`/kameti/${g.circleId}`}>Open →</Link>)
                        : <p>No groups yet.</p>}
                </div>
            )}

            {data && isCustomer && (
                <>
                    <div className="card members-card" style={{ marginTop: 20 }}>
                        <h2 style={{ marginTop: 0, fontSize: 20 }}>Groups you can join</h2>
                        {data.openGroups.length
                            ? groupTable(data.openGroups, (g) => (
                                <button
                                    type="button"
                                    className="btn btn-lime"
                                    disabled={busy || atLimit}
                                    onClick={() => run(() => api.joinKameti(g.circleId))}
                                >
                                    Join
                                </button>
                            ))
                            : <p>No groups are waiting for members.</p>}
                    </div>

                    <div className="card" style={{ marginTop: 20, maxWidth: 480 }}>
                        <h2 style={{ marginTop: 0, fontSize: 20 }}>Create a group</h2>
                        {data.canCreate ? (
                            <form onSubmit={create}>
                                <div className="field-group">
                                    <label className="field-label" htmlFor="kameti-name">Group name</label>
                                    <input {...field('name')} maxLength={120} />
                                </div>
                                <div className="field-group">
                                    <label className="field-label" htmlFor="kameti-monthlyAmount">Monthly amount (PKR)</label>
                                    <input {...field('monthlyAmount')} type="number" min="1000" max="100000" step="0.01" />
                                </div>
                                <div className="field-group">
                                    <label className="field-label" htmlFor="kameti-totalMembers">Members, including you</label>
                                    <input {...field('totalMembers')} type="number" min="2" max="12" />
                                </div>
                                <button type="submit" className="btn btn-lime" disabled={busy}>Create group</button>
                            </form>
                        ) : (
                            <p>
                                {atLimit
                                    ? `You have reached the limit of ${data.maxGroups} groups.`
                                    : 'You have already created a group. Each user can create only one.'}
                            </p>
                        )}
                    </div>
                </>
            )}
        </Layout>
    );
}
