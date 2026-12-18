import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ShieldCheck, GitBranch, Users, ArrowRight, Eye, EyeOff, Sparkles } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ThemeToggle } from '../components/ThemeToggle';

const DEMO_ACCOUNTS = [
    { label: 'Customer (Abdul)', email: 'abdul@nexusbank.demo', desc: 'Send money, Kameti, duplicates' },
    { label: 'Fraud Reviewer', email: 'reviewer@nexusbank.demo', desc: 'Approve/reject held transfers' },
    { label: 'Administrator', email: 'admin@nexusbank.demo', desc: 'Risk rules & user RBAC' },
    { label: 'Auditor (Read-Only)', email: 'auditor@nexusbank.demo', desc: 'Verify SHA-256 hash chain' }
];

export function LoginPage() {
    const { login, register } = useAuth();
    const navigate = useNavigate();

    const [mode, setMode] = useState('login');
    const [fullName, setFullName] = useState('');
    const [email, setEmail] = useState('abdul@nexusbank.demo');
    const [password, setPassword] = useState('Nexus@2026!');
    const [showPass, setShowPass] = useState(false);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    const handleSubmit = async (e) => {
        e.preventDefault();
        setError('');
        setLoading(true);
        try {
            if (mode === 'login') {
                await login(email, password);
            } else {
                await register(fullName, email, password);
            }
            navigate('/');
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    const quickDemoLogin = async (demoEmail) => {
        setError('');
        setLoading(true);
        try {
            await login(demoEmail, 'Nexus@2026!');
            navigate('/');
        } catch (err) {
            setError(err.message);
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="login-shell">
            <ThemeToggle className="theme-toggle-floating" />
            <section className="login-hero">
                <div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 12, marginBottom: 32 }}>
                        <div className="brand-mark">✦</div>
                        <div>
                            <div className="brand-title">NexusBank</div>
                            <div className="brand-sub">Trust, Made Traceable</div>
                        </div>
                    </div>

                    <span className="badge badge-mint" style={{ marginBottom: 22 }}>
            <ShieldCheck size={14} />
            SECURE ACADEMIC PROTOTYPE · SIMULATED FUNDS ONLY
          </span>

                    <h1 style={{ fontSize: 'clamp(36px, 4.5vw, 56px)', lineHeight: 1.04, margin: '0 0 18px', fontWeight: 800, letterSpacing: '-0.03em' }}>
                        Every payment.
                        <br />
                        <span style={{ color: 'var(--accent-text)' }}>Accounted for.</span>
                    </h1>

                    <p style={{ color: 'var(--text-secondary)', fontSize: 16, maxWidth: 520, margin: 0 }}>
                        A secure transaction processing and accountability platform featuring duplicate-request protection,
                        explainable fraud holds, end-to-end trace timelines, and a tamper-evident SHA-256 hash-chain ledger.
                    </p>
                </div>

                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, minmax(0, 1fr))', gap: 14, marginTop: 36 }}>
                    <div style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', borderRadius: 16, padding: 16 }}>
                        <ShieldCheck size={20} color="var(--accent-text)" style={{ marginBottom: 10 }} />
                        <div style={{ fontSize: 13, fontWeight: 700, color: 'var(--text-primary)' }}>ROLE SECURED</div>
                        <div style={{ fontSize: 13, color: 'var(--text-muted)', marginTop: 4 }}>
                            RBAC + BCrypt + JWT + IDOR guards
                        </div>
                    </div>
                    <div style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', borderRadius: 16, padding: 16 }}>
                        <GitBranch size={20} color="var(--accent-text)" style={{ marginBottom: 10 }} />
                        <div style={{ fontSize: 13, fontWeight: 700, color: 'var(--text-primary)' }}>FULLY TRACEABLE</div>
                        <div style={{ fontSize: 13, color: 'var(--text-muted)', marginTop: 4 }}>
                            Every stage logged &amp; hash-chained
                        </div>
                    </div>
                    <div style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', borderRadius: 16, padding: 16 }}>
                        <Users size={20} color="var(--accent-text)" style={{ marginBottom: 10 }} />
                        <div style={{ fontSize: 13, fontWeight: 700, color: 'var(--text-primary)' }}>DIGITAL KAMETI</div>
                        <div style={{ fontSize: 13, color: 'var(--text-muted)', marginTop: 4 }}>
                            Transparent community savings pool
                        </div>
                    </div>
                </div>
            </section>

            <section className="login-panel">
                <div style={{ display: 'flex', gap: 8, marginBottom: 22 }}>
                    <button
                        type="button"
                        className={`btn ${mode === 'login' ? 'btn-lime' : 'btn-ghost'}`}
                        style={{ flex: 1 }}
                        onClick={() => { setMode('login'); setError(''); }}
                    >
                        Sign In
                    </button>
                    <button
                        type="button"
                        className={`btn ${mode === 'register' ? 'btn-lime' : 'btn-ghost'}`}
                        style={{ flex: 1 }}
                        onClick={() => { setMode('register'); setError(''); setEmail(''); setPassword(''); }}
                    >
                        Create Account
                    </button>
                </div>

                <h2 style={{ margin: '0 0 6px', fontSize: 26, fontWeight: 800 }}>
                    {mode === 'login' ? 'Sign in to Nexus' : 'Open a simulated account'}
                </h2>
                <p style={{ margin: '0 0 22px', color: 'var(--text-secondary)', fontSize: 14 }}>
                    {mode === 'login'
                        ? 'Authenticate with your NexusBank credentials or use a prepared demo role below.'
                        : 'New accounts receive simulated PKR 50,000.00 to explore transfers and traceability.'}
                </p>

                {error && <div className="alert alert-coral">{error}</div>}

                <form onSubmit={handleSubmit}>
                    {mode === 'register' && (
                        <div className="field-group">
                            <label className="field-label">Full name</label>
                            <input
                                className="input"
                                type="text"
                                value={fullName}
                                onChange={(e) => setFullName(e.target.value)}
                                placeholder="e.g., Ayesha Siddiqui"
                                required
                            />
                        </div>
                    )}

                    <div className="field-group">
                        <label className="field-label">Email address</label>
                        <input
                            className="input"
                            type="email"
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            placeholder="name@nexusbank.demo"
                            required
                        />
                    </div>

                    <div className="field-group">
                        <label className="field-label">Password</label>
                        <div style={{ position: 'relative' }}>
                            <input
                                className="input"
                                type={showPass ? 'text' : 'password'}
                                value={password}
                                onChange={(e) => setPassword(e.target.value)}
                                placeholder="••••••••"
                                style={{ paddingRight: 44 }}
                                required
                            />
                            <button
                                type="button"
                                onClick={() => setShowPass((v) => !v)}
                                style={{
                                    position: 'absolute',
                                    right: 10,
                                    top: '50%',
                                    transform: 'translateY(-50%)',
                                    background: 'none',
                                    border: 'none',
                                    color: 'var(--text-secondary)',
                                    cursor: 'pointer'
                                }}
                                aria-label="Toggle password visibility"
                            >
                                {showPass ? <EyeOff size={18} /> : <Eye size={18} />}
                            </button>
                        </div>
                        {mode === 'register' && (
                            <span style={{ fontSize: 13, color: 'var(--text-muted)' }}>
                Must be 8+ characters with uppercase, lowercase, digit, and special character.
              </span>
                        )}
                    </div>

                    <button type="submit" className="btn btn-lime" style={{ width: '100%', padding: 13 }} disabled={loading}>
                        {loading ? 'Authenticating...' : mode === 'login' ? 'Sign in to dashboard' : 'Register & Create Account'}
                        <ArrowRight size={16} />
                    </button>
                </form>

                <div style={{ marginTop: 24, paddingTop: 20, borderTop: '1px solid var(--border-subtle)' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 13, fontWeight: 700, color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.08em' }}>
                        <Sparkles size={14} color="var(--accent-text)" />
                        Instant Role Demo (Academic Evaluation)
                    </div>
                    <div className="demo-grid">
                        {DEMO_ACCOUNTS.map((d) => (
                            <button
                                key={d.email}
                                type="button"
                                className="demo-role-btn"
                                onClick={() => quickDemoLogin(d.email)}
                                disabled={loading}
                            >
                                <div style={{ fontSize: 13, fontWeight: 700, color: 'var(--accent-text)' }}>{d.label}</div>
                                <div style={{ fontSize: 13, color: 'var(--text-secondary)', marginTop: 2 }}>{d.desc}</div>
                            </button>
                        ))}
                    </div>
                </div>
            </section>
        </div>
    );
}