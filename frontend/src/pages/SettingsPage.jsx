import React, { useState } from 'react';
import { Shield, KeyRound } from 'lucide-react';
import { Layout } from '../components/Layout';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';

export function SettingsPage() {
    const { user, refreshProfile } = useAuth();

    const [currentPassword, setCurrentPassword] = useState('');
    const [newPassword, setNewPassword] = useState('');
    const [feedback, setFeedback] = useState(null);

    const handleChangePassword = async (e) => {
        e.preventDefault();
        setFeedback(null);
        try {
            await api.changePassword({ currentPassword, newPassword });
            setCurrentPassword('');
            setNewPassword('');
            setFeedback({ type: 'mint', text: 'Password updated with BCrypt strength 12.' });
        } catch (err) {
            setFeedback({ type: 'coral', text: err.message });
        }
    };

    const handleToggle2FA = async () => {
        setFeedback(null);
        try {
            await api.toggleTwoFactor(!user.twoFactorEnabled);
            await refreshProfile();
            setFeedback({ type: 'mint', text: 'Two-step verification preference updated.' });
        } catch (err) {
            setFeedback({ type: 'coral', text: err.message });
        }
    };

    return (
        <Layout title="Settings" subtitle="Your password and account security">
            <div className="eyebrow">Account security</div>
            <h1 className="page-heading">Settings</h1>
            <p className="page-subtitle">Manage your password and see how your account is protected.</p>

            {feedback && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}

            <div className="grid-2">
                <div className="card">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 16 }}>
                        <KeyRound size={19} color="var(--accent-text)" />
                        <h2 style={{ margin: 0, fontSize: 19, fontWeight: 700 }}>Change password</h2>
                    </div>
                    <form onSubmit={handleChangePassword}>
                        <div className="field-group">
                            <label className="field-label">Current password</label>
                            <input
                                type="password"
                                className="input"
                                value={currentPassword}
                                onChange={(e) => setCurrentPassword(e.target.value)}
                                required
                            />
                        </div>
                        <div className="field-group">
                            <label className="field-label">New password</label>
                            <input
                                type="password"
                                className="input"
                                value={newPassword}
                                onChange={(e) => setNewPassword(e.target.value)}
                                placeholder="8+ chars, upper, lower, digit, symbol"
                                required
                            />
                        </div>
                        <button type="submit" className="btn btn-lime">Update Password</button>
                    </form>
                </div>

                <div className="card">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 16 }}>
                        <Shield size={19} color="var(--mint)" />
                        <h2 style={{ margin: 0, fontSize: 19, fontWeight: 700 }}>Account security posture</h2>
                    </div>

                    <div style={{ display: 'grid', gap: 12, fontSize: 14 }}>
                        <div><span style={{ color: 'var(--text-muted)' }}>Signed in as: </span><strong>{user?.fullName}</strong> ({user?.email})</div>
                        <div><span style={{ color: 'var(--text-muted)' }}>Assigned Role: </span><span className="badge badge-lime">{user?.role}</span></div>
                        <div><span style={{ color: 'var(--text-muted)' }}>Password Hash: </span>BCrypt (cost 12) + Login Rate Limiter</div>
                        <div><span style={{ color: 'var(--text-muted)' }}>Session Transport: </span>Stateless HS256 JWT + CSP + Anti-IDOR</div>

                        <div style={{ marginTop: 10, paddingTop: 14, borderTop: '1px solid var(--border-subtle)', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                            <div>
                                <div style={{ fontWeight: 700 }}>Two-step verification (Prototype flag)</div>
                                <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>
                                    Status: {user?.twoFactorEnabled ? 'Enabled' : 'Disabled'}
                                </div>
                            </div>
                            <button type="button" className="btn btn-ghost" onClick={handleToggle2FA}>
                                {user?.twoFactorEnabled ? 'Disable 2FA' : 'Enable 2FA'}
                            </button>
                        </div>
                    </div>
                </div>
            </div>
        </Layout>
    );
}