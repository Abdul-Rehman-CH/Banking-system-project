import React from 'react';
import { NavLink } from 'react-router-dom';

/** A row of tab links that switch between related pages. tabs = [{ to, label, end }] */
export function PageTabs({ tabs }) {
    return (
        <nav className="page-tabs" aria-label="Page sections">
            {tabs.map((t) => (
                <NavLink key={t.to} to={t.to} end={t.end} className={({ isActive }) => `page-tab ${isActive ? 'active' : ''}`}>
                    {t.label}
                </NavLink>
            ))}
        </nav>
    );
}