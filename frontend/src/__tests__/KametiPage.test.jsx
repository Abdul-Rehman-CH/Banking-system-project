// @vitest-environment jsdom
import React from 'react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '../api/client';
import { KametiPage } from '../pages/KametiPage';

vi.mock('../api/client', () => ({
    api: { getKameti: vi.fn(), listAccounts: vi.fn(), contributeKameti: vi.fn(), joinKameti: vi.fn(), createKameti: vi.fn() }
}));
vi.mock('../context/AuthContext', () => ({ useAuth: () => ({ user: { role: 'CUSTOMER' } }) }));
vi.mock('../components/Layout', () => ({ Layout: ({ children }) => <div>{children}</div> }));

const overview = (changes = {}) => ({
    myGroups: [],
    openGroups: [],
    pendingApprovals: [],
    canCreate: true,
    activeGroupCount: 0,
    maxGroups: 8,
    autoPayThreshold: 0,
    ...changes
});

const openGroup = {
    circleId: 'g1', circleCode: 'KMT-1', name: 'Office group', monthlyAmount: 5000,
    totalMembers: 5, joinedMembers: 2, status: 'FORMING', creatorName: 'Sara'
};

const show = () => render(<MemoryRouter><KametiPage /></MemoryRouter>);

describe('KametiPage', () => {
    beforeEach(() => vi.resetAllMocks());
    afterEach(cleanup);

    it('lets the user approve a pending payment from an active account', async () => {
        api.getKameti.mockResolvedValue(overview({
            pendingApprovals: [{ circleId: 'g1', name: 'Office group', amount: 5000, cycleLabel: 'Cycle 1' }]
        }));
        api.listAccounts.mockResolvedValue([{ accountId: 'a1', status: 'ACTIVE' }]);
        api.contributeKameti.mockResolvedValue({});
        show();

        fireEvent.click(await screen.findByRole('button', { name: 'Approve payment' }));

        await waitFor(() => expect(api.contributeKameti).toHaveBeenCalledWith(
            'g1', expect.objectContaining({ sourceAccountId: 'a1' })
        ));
    });

    it('joins an open group', async () => {
        api.getKameti.mockResolvedValue(overview({ openGroups: [openGroup] }));
        api.joinKameti.mockResolvedValue({ circleId: 'g1' });
        show();

        fireEvent.click(await screen.findByRole('button', { name: 'Join' }));

        expect(api.joinKameti).toHaveBeenCalledWith('g1');
    });

    it('disables joining at the group limit', async () => {
        api.getKameti.mockResolvedValue(overview({ openGroups: [openGroup], activeGroupCount: 8, canCreate: false }));
        show();

        expect((await screen.findByRole('button', { name: 'Join' })).disabled).toBe(true);
    });

    it('hides the create form once the user has created a group', async () => {
        api.getKameti.mockResolvedValue(overview({ canCreate: false }));
        show();

        expect(await screen.findByText(/already created a group/)).toBeTruthy();
        expect(screen.queryByRole('button', { name: 'Create group' })).toBeNull();
    });
});
