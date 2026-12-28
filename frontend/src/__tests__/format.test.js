import { describe, expect, it } from 'vitest';
import { formatPKR, maskAccountNumber, newUuid } from '../utils/format';

describe('format utilities', () => {
    it('formats money with two decimals', () => {
        expect(formatPKR(148290.8)).toBe('PKR 148,290.80');
        expect(formatPKR(null)).toBe('PKR 0.00');
    });

    it('shows only the last four digits of an account number', () => {
        expect(maskAccountNumber('NX-1001-4281')).toBe('•••• 4281');
    });

    it('creates unique request IDs', () => {
        expect(newUuid()).not.toBe(newUuid());
    });
});
