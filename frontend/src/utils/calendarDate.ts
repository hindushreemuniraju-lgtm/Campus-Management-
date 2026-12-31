/**
 * Timezone-safe calendar date helpers operating strictly on ISO YYYY-MM-DD strings.
 * Avoids converting calendar dates through UTC timestamps or Date#toISOString(),
 * which shifts dates backward by 1 day in positive offsets (e.g., Asia/Kolkata 00:00-05:29).
 */

const ISO_DATE_RE = /^(\d{4})-(\d{2})-(\d{2})$/;

function pad2(n: number): string {
  return String(n).padStart(2, '0');
}

export function isIsoCalendarDate(value: string | null | undefined): value is string {
  if (!value) return false;
  const m = ISO_DATE_RE.exec(value);
  if (!m) return false;
  const y = Number(m[1]);
  const mo = Number(m[2]);
  const d = Number(m[3]);
  const probe = new Date(Date.UTC(y, mo - 1, d));
  return probe.getUTCFullYear() === y && probe.getUTCMonth() === mo - 1 && probe.getUTCDate() === d;
}

export function todayLocalIsoDate(now: Date = new Date()): string {
  return `${now.getFullYear()}-${pad2(now.getMonth() + 1)}-${pad2(now.getDate())}`;
}

export function shiftIsoDate(iso: string, days: number): string {
  const m = ISO_DATE_RE.exec(iso);
  if (!m) return iso;
  const y = Number(m[1]);
  const mo = Number(m[2]);
  const d = Number(m[3]);
  const stepped = new Date(Date.UTC(y, mo - 1, d + days));
  return `${stepped.getUTCFullYear()}-${pad2(stepped.getUTCMonth() + 1)}-${pad2(stepped.getUTCDate())}`;
}
