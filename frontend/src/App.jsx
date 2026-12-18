import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { ProtectedRoute } from './components/ProtectedRoute';
import { LoginPage } from './pages/LoginPage';
import { HomePage } from './pages/HomePage';
import { TransactionsPage } from './pages/TransactionsPage';
import { RiskReviewPage } from './pages/RiskReviewPage';
import { TraceExplorerPage } from './pages/TraceExplorerPage';
import { LedgerPage } from './pages/LedgerPage';
import { AccountsPage } from './pages/AccountsPage';
import { KametiPage } from './pages/KametiPage';
import { KametiMembersPage } from './pages/KametiMembersPage';
import { SettingsPage } from './pages/SettingsPage';
import { RiskRulesPage } from './pages/RiskRulesPage';
import { UsersPage } from './pages/UsersPage';

export default function App() {
    return (
        <AuthProvider>
            <BrowserRouter>
                <Routes>
                    <Route path="/login" element={<LoginPage />} />
                    <Route
                        path="/"
                        element={
                            <ProtectedRoute>
                                <HomePage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/transactions"
                        element={
                            <ProtectedRoute>
                                <TransactionsPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/risk-review"
                        element={
                            <ProtectedRoute roles={['REVIEWER', 'ADMIN', 'AUDITOR']}>
                                <RiskReviewPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/trace"
                        element={
                            <ProtectedRoute>
                                <TraceExplorerPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/ledger"
                        element={
                            <ProtectedRoute roles={['ADMIN', 'AUDITOR']}>
                                <LedgerPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/accounts"
                        element={
                            <ProtectedRoute roles={['CUSTOMER', 'ADMIN', 'AUDITOR']}>
                                <AccountsPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/kameti"
                        element={
                            <ProtectedRoute roles={['CUSTOMER', 'ADMIN', 'AUDITOR']}>
                                <KametiPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/kameti/members"
                        element={
                            <ProtectedRoute roles={['CUSTOMER', 'ADMIN', 'AUDITOR']}>
                                <KametiMembersPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/risk-rules"
                        element={
                            <ProtectedRoute roles={['REVIEWER', 'ADMIN', 'AUDITOR']}>
                                <RiskRulesPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/users"
                        element={
                            <ProtectedRoute roles={['ADMIN']}>
                                <UsersPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/settings"
                        element={
                            <ProtectedRoute>
                                <SettingsPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route path="*" element={<Navigate to="/" replace />} />
                </Routes>
            </BrowserRouter>
        </AuthProvider>
    );
}