import React, { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import {
    Home,
    ArrowLeftRight,
    Users,
    ShieldAlert,
    GitBranch,
    Link2,
    Wallet,
    Settings,
    Sliders,
    UserCog,
    Search,
    LogOut
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { api } from '../api/client';
import { ThemeToggle } from './ThemeToggle';

export function Layout({ title, subtitle, children }) {
    const { user, logout } = useAuth();
    const navigate = useNavigate();
    const location = useLocation();
    const [searchQuery, setSearchQuery] = useState('');
    const [heldCount, setHeldCount] = useState(0);
    const [pendingDues, setPendingDues] = useState([]);

    useEffect(() => {
        api
            .dashboardSummary()
            .then((s) => setHeldCount(s.heldTransactionsCount || 0))
            .catch(() => {});
    }, [location.pathname]);

    // Refetched on navigation, and when a Kameti payment is approved on the current page
    useEffect(() => {
        if (user?.role !== 'CUSTOMER') return undefined;
        const loadDues = () =>
            api
                .getKameti()
                .then((k) => setPendingDues(k.pendingApprovals || []))
                .catch(() => {});
        loadDues();
        window.addEventListener('kameti-changed', loadDues);
        return () => window.removeEventListener('kameti-changed', loadDues);
    }, [location.pathname, user?.role]);

    const handleSearch = (e) => {
        e.preventDefault();
        if (!searchQuery.trim()) return;
        navigate(`/trace?q=${encodeURIComponent(searchQuery.trim())}`);
    };

    const initials = (user?.fullName || 'NB')
        .split(' ')
        .map((p) => p[0])
        .join('')
        .slice(0, 2)
        .toUpperCase();

    const role = user?.role;
    const isStaff = role === 'REVIEWER' || role === 'ADMIN' || role === 'AUDITOR';
    const navGroups = [
        {
            label: 'Banking',
            items: [
                { to: '/', label: 'Home', icon: Home, show: true },
                { to: '/transactions', label: 'Transactions', icon: ArrowLeftRight, show: true },
                { to: '/accounts', label: 'Accounts', icon: Wallet, show: role !== 'REVIEWER' },
                { to: '/kameti', label: 'Kameti Circle', icon: Users, pill: pendingDues.length > 0 ? String(pendingDues.length) : null, pillCls: 'nav-pill-coral', show: role !== 'REVIEWER' }
            ]
        },
        {
            label: 'Risk & audit',
            items: [
                {
                    to: '/risk-review',
                    label: 'Risk review',
                    icon: ShieldAlert,
                    pill: heldCount > 0 ? String(heldCount) : null,
                    pillCls: 'nav-pill-coral',
                    show: isStaff
                },
                { to: '/trace', label: 'Trace explorer', icon: GitBranch, show: true },
                { to: '/ledger', label: 'Integrity ledger', icon: Link2, show: role === 'ADMIN' || role === 'AUDITOR' },
                { to: '/risk-rules', label: 'Risk rules', icon: Sliders, show: isStaff }
            ]
        },
        {
            label: 'Manage',
            items: [
                { to: '/users', label: 'Users & roles', icon: UserCog, show: role === 'ADMIN' },
                { to: '/settings', label: 'Settings', icon: Settings, show: true }
            ]
        }
    ]
        .map((g) => ({ ...g, items: g.items.filter((item) => item.show) }))
        .filter((g) => g.items.length > 0);

    return (
        <div className="app-shell">
            <aside className="sidebar">
                <div>
                    <div className="brand-lockup">
                        <div className="brand-mark" aria-hidden="true">✦</div>
                        <div>
                            <div className="brand-title">NexusBank</div>
                            <div className="brand-sub">Trust, Made Traceable</div>
                        </div>
                    </div>

                    {navGroups.map((group) => (
                        <div className="nav-group" key={group.label}>
                            <div className="nav-section-label">{group.label}</div>
                            <nav className="nav-list" aria-label={group.label}>
                                {group.items.map((item) => {
                                    const Icon = item.icon;
                                    return (
                                        <NavLink
                                            key={item.to}
                                            to={item.to}
                                            end={item.to === '/'}
                                            className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
                                        >
                      <span className="nav-item-left">
                        <Icon size={17} />
                        <span>{item.label}</span>
                      </span>
                                            {item.pill && <span className={`nav-pill ${item.pillCls}`}>{item.pill}</span>}
                                        </NavLink>
                                    );
                                })}
                            </nav>
                        </div>
                    ))}
                </div>

                <div className="sidebar-user">
                    <div className="user-chip">
                        <div className="avatar-circle">{initials}</div>
                        <div style={{ minWidth: 0 }}>
                            <div className="user-name">{user?.fullName}</div>
                            <div className="user-role">{user?.role}</div>
                        </div>
                    </div>
                    <button
                        type="button"
                        className="icon-btn"
                        title="Sign out"
                        onClick={() => {
                            logout();
                            navigate('/login');
                        }}
                    >
                        <LogOut size={16} />
                    </button>
                </div>
            </aside>

            <div className="main-area">
                <header className="topbar">
                    <div className="topbar-left">
                        <div>
                            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                                <span className="topbar-title">{title}</span>
                                <span className="system-live-pill">
                  <span className="live-dot" />
                  SYSTEM LIVE
                </span>
                            </div>
                            <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>
                                {subtitle || 'Secure transaction & accountability workspace · PKR'}
                            </div>
                        </div>
                    </div>

                    <div className="topbar-right">
                        <form className="trace-search-form" onSubmit={handleSearch}>
                            <Search size={15} color="var(--text-muted)" />
                            <input
                                type="text"
                                value={searchQuery}
                                onChange={(e) => setSearchQuery(e.target.value)}
                                placeholder="Search TX code, Trace ID, or Request ID..."
                                aria-label="Search transaction or trace ID"
                            />
                        </form>
                        <ThemeToggle />
                    </div>
                </header>

                <main className="page-content">
                    {pendingDues.length > 0 && location.pathname !== '/kameti' && (
                        <div className="alert alert-amber" role="status">
                            {pendingDues.length} Kameti payment{pendingDues.length > 1 ? 's are' : ' is'} waiting for your
                            approval. <Link to="/kameti">Review</Link>
                        </div>
                    )}
                    {children}
                </main>
            </div>
        </div>
    );
}