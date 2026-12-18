import React, { createContext, useContext, useEffect, useState } from 'react';
import { api, getStoredToken, setStoredToken } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
    const [user, setUser] = useState(null);
    const [loading, setLoading] = useState(true);

    useEffect(() => {
        const token = getStoredToken();
        if (!token) {
            setLoading(false);
            return;
        }
        api
            .me()
            .then((profile) => setUser(profile))
            .catch(() => {
                setStoredToken(null);
                setUser(null);
            })
            .finally(() => setLoading(false));
    }, []);

    const login = async (email, password) => {
        const res = await api.login({ email, password });
        setStoredToken(res.token);
        setUser(res.user);
        return res.user;
    };

    const register = async (fullName, email, password) => {
        const res = await api.register({ fullName, email, password });
        setStoredToken(res.token);
        setUser(res.user);
        return res.user;
    };

    const logout = () => {
        setStoredToken(null);
        setUser(null);
    };

    const refreshProfile = async () => {
        const profile = await api.me();
        setUser(profile);
        return profile;
    };

    return (
        <AuthContext.Provider value={{ user, loading, login, register, logout, refreshProfile }}>
            {children}
        </AuthContext.Provider>
    );
}

export function useAuth() {
    return useContext(AuthContext);
}