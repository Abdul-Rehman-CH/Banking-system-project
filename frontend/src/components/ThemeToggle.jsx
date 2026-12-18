import React from 'react';
import { Moon, Sun } from 'lucide-react';
import { useTheme } from '../context/ThemeContext';

export function ThemeToggle({ className = '' }) {
    const { theme, toggleTheme } = useTheme();
    const goingLight = theme === 'dark';
    const label = goingLight ? 'Light mode' : 'Dark mode';

    return (
        <button
            type="button"
            className={`theme-toggle ${className}`.trim()}
            onClick={toggleTheme}
            aria-label={`Switch to ${label.toLowerCase()}`}
            title={`Switch to ${label.toLowerCase()}`}
        >
            {goingLight ? <Sun size={17} /> : <Moon size={17} />}
            <span className="theme-toggle-label">{label}</span>
        </button>
    );
}