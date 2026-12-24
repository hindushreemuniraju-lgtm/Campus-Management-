import type { AttendancePolicyBand } from '../types/attendance';

export const VTU_MIN_ATTENDANCE_PERCENTAGE = 85;
export const SAFE_BAND_PERCENTAGE = 90;

export interface AttendanceBandMeta {
  band: AttendancePolicyBand;
  label: string;
  colorVar: string;
}

export function getBandMeta(band?: AttendancePolicyBand): AttendanceBandMeta {
  switch (band) {
    case 'SAFE':
      return { band: 'SAFE', label: 'Safe', colorVar: 'var(--status-success)' };
    case 'ELIGIBLE_CLOSE_TO_MINIMUM':
      return {
        band: 'ELIGIBLE_CLOSE_TO_MINIMUM',
        label: 'Eligible (Close to Minimum)',
        colorVar: 'var(--status-warning)',
      };
    case 'ATTENDANCE_SHORTAGE':
      return {
        band: 'ATTENDANCE_SHORTAGE',
        label: 'Attendance Shortage',
        colorVar: 'var(--status-error)',
      };
    default:
      return {
        band: 'NO_ATTENDANCE_RECORDED',
        label: 'No Attendance Recorded',
        colorVar: 'var(--text-secondary)',
      };
  }
}

export function classifyAttendanceExact(
  present: number,
  total: number,
  minThreshold = VTU_MIN_ATTENDANCE_PERCENTAGE,
): AttendanceBandMeta {
  if (total <= 0) {
    return getBandMeta('NO_ATTENDANCE_RECORDED');
  }
  if (present * 100 < minThreshold * total) {
    return getBandMeta('ATTENDANCE_SHORTAGE');
  }
  if (present * 100 >= SAFE_BAND_PERCENTAGE * total) {
    return getBandMeta('SAFE');
  }
  return getBandMeta('ELIGIBLE_CLOSE_TO_MINIMUM');
}

export function calculateAdditionalClassesNeeded(
  present: number,
  total: number,
  minThreshold = VTU_MIN_ATTENDANCE_PERCENTAGE,
): number | null {
  if (total <= 0 || minThreshold >= 100) return null;
  if (present * 100 >= minThreshold * total) return 0;
  return Math.ceil((minThreshold * total - 100 * present) / (100 - minThreshold));
}

export function calculateSkippableClasses(
  present: number,
  total: number,
  minThreshold = VTU_MIN_ATTENDANCE_PERCENTAGE,
): number | null {
  if (total <= 0 || minThreshold <= 0) return null;
  if (present * 100 < minThreshold * total) return 0;
  return Math.floor((100 * present - minThreshold * total) / minThreshold);
}
