import { describe, expect, it } from 'vitest';
import { isIsoCalendarDate, shiftIsoDate, todayLocalIsoDate } from '../utils/calendarDate';

describe('calendarDate helpers (timezone-safe YYYY-MM-DD)', () => {
  it('shifts ISO calendar dates without UTC timestamp drift', () => {
    expect(shiftIsoDate('2026-08-01', 0)).toBe('2026-08-01');
    expect(shiftIsoDate('2026-08-01', -1)).toBe('2026-07-31');
    expect(shiftIsoDate('2026-08-01', 7)).toBe('2026-08-08');
    expect(shiftIsoDate('2027-05-31', 0)).toBe('2027-05-31');
    expect(shiftIsoDate('2027-05-31', 1)).toBe('2027-06-01');
    expect(shiftIsoDate('2028-02-28', 1)).toBe('2028-02-29'); // leap year
  });

  it('formats local calendar date without calling toISOString()', () => {
    const sample = new Date(2026, 7, 1, 0, 15, 0); // 2026-08-01 00:15 local time (would be 2026-07-31 UTC in IST!)
    expect(todayLocalIsoDate(sample)).toBe('2026-08-01');
  });

  it('validates strict calendar dates', () => {
    expect(isIsoCalendarDate('2026-08-01')).toBe(true);
    expect(isIsoCalendarDate('2027-05-31')).toBe(true);
    expect(isIsoCalendarDate('2026-02-29')).toBe(false);
    expect(isIsoCalendarDate('08/01/2026')).toBe(false);
  });
});
