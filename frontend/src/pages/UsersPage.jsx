import React, { useEffect, useState } from 'react';
import { Users } from 'lucide-react';
import { Layout } from '../components/Layout';
import { StatusBadge } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';

export function UsersPage() {
    const { user } = useAuth();

    const [users, setUsers] = useState([]);
    const [feedback, setFeedback] = useState(null);

    const loadUsers = async () => {
        const u = await api.listUsers();
        setUsers(u);
    };

    useEffect(() => {
        loadUsers().catch(() => {});
    }, []);

    const handleToggleUserStatus = async (u) => {
        setFeedback(null);
        try {
            const nextStatus = u.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
            await api.updateUser(u.userId, { status: nextStatus, role: u.role });
            setFeedback({ type: 'mint', text: `Updated ${u.email} status to ${nextStatus}.` });
            await loadUsers();
        } catch (err) {
            setFeedback({ type: 'coral', text: err.message });
        }
    };

    return (
        <Layout title="Users & roles" subtitle="Who can sign in and what they can do">
            <div className="eyebrow">Administration</div>
            <h1 className="page-heading">Users &amp; roles</h1>
            <p className="page-subtitle">See every user, their role, and suspend or re-activate accounts.</p>

            {feedback && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}

            <div className="card" style={{ padding: 0 }}>
                <div style={{ padding: '20px 24px 12px', display: 'flex', alignItems: 'center', gap: 10 }}>
                    <Users size={19} color="var(--accent-text)" />
                    <h2 style={{ margin: 0, fontSize: 20, fontWeight: 700 }}>User &amp; role directory</h2>
                </div>
                <div className="table-wrap">
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>Name</th>
                            <th>Email</th>
                            <th>Role</th>
                            <th>Status</th>
                            <th>Action</th>
                        </tr>
                        </thead>
                        <tbody>
                        {users.map((u) => (
                            <tr key={u.userId}>
                                <td style={{ fontWeight: 600 }}>{u.fullName}</td>
                                <td className="mono">{u.email}</td>
                                <td><span className="badge badge-lime">{u.role}</span></td>
                                <td><StatusBadge status={u.status} /></td>
                                <td>
                                    {u.userId !== user.userId ? (
                                        <button
                                            type="button"
                                            className="btn btn-ghost"
                                            style={{ padding: '6px 12px', fontSize: 13 }}
                                            onClick={() => handleToggleUserStatus(u)}
                                        >
                                            {u.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                                        </button>
                                    ) : (
                                        <span style={{ fontSize: 13, color: 'var(--text-muted)' }}>Current session</span>
                                    )}
                                </td>
                            </tr>
                        ))}
                        </tbody>
                    </table>
                </div>
            </div>
        </Layout>
    );
}