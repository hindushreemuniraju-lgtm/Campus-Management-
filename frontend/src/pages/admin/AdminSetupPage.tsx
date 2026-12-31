import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Building2, CheckCircle2, Circle, RefreshCw, ShieldCheck } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';

interface InstitutionProfileDto {
  institutionName: string;
  institutionCode: string | null;
  address: string | null;
  contactEmail: string | null;
  contactPhone: string | null;
  campusTimezone: string;
  updatedBy: string | null;
  updatedAt: string;
}

interface SetupStatusDto {
  institutionProfile: InstitutionProfileDto | null;
  academicYearCount: number;
  departmentCount: number;
  semesterCount: number;
  sectionCount: number;
  subjectCount: number;
  teacherCount: number;
  studentCount: number;
  publishedTimetableCount: number;
  adminCount: number;
  primaryAdminConfigured: boolean;
  institutionConfigured: boolean;
  academicsConfigured: boolean;
  facultyConfigured: boolean;
  studentsConfigured: boolean;
  timetablePublished: boolean;
}

export function AdminSetupPage() {
  const { user } = useAuth();
  const [status, setStatus] = useState<SetupStatusDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [institutionName, setInstitutionName] = useState('');
  const [institutionCode, setInstitutionCode] = useState('');
  const [address, setAddress] = useState('');
  const [contactEmail, setContactEmail] = useState('');
  const [contactPhone, setContactPhone] = useState('');
  const [campusTimezone, setCampusTimezone] = useState('Asia/Kolkata');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await apiRequest<SetupStatusDto>('/admin/setup/status');
      setStatus(res);
      if (res.institutionProfile) {
        setInstitutionName(res.institutionProfile.institutionName);
        setInstitutionCode(res.institutionProfile.institutionCode ?? '');
        setAddress(res.institutionProfile.address ?? '');
        setContactEmail(res.institutionProfile.contactEmail ?? '');
        setContactPhone(res.institutionProfile.contactPhone ?? '');
        setCampusTimezone(res.institutionProfile.campusTimezone || 'Asia/Kolkata');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load setup checklist.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function saveInstitutionProfile(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setFeedback(null);
    try {
      await apiRequest<InstitutionProfileDto>('/admin/setup/institution-profile', {
        method: 'PUT',
        body: JSON.stringify({
          institutionName: institutionName.trim(),
          institutionCode: institutionCode.trim() || null,
          address: address.trim() || null,
          contactEmail: contactEmail.trim() || null,
          contactPhone: contactPhone.trim() || null,
          campusTimezone: campusTimezone.trim() || 'Asia/Kolkata',
        }),
      });
      setFeedback('Institution profile saved.');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save institution profile.');
    } finally {
      setSaving(false);
    }
  }

  const steps = status
    ? [
        {
          title: '1. Institution Information',
          done: status.institutionConfigured,
          detail: status.institutionProfile
            ? `${status.institutionProfile.institutionName} (${status.institutionProfile.campusTimezone})`
            : 'Complete the institution profile form below.',
          to: '#institution-form',
          cta: 'Edit below',
        },
        {
          title: '2. Academic Years, Departments, Semesters & Sections',
          done: status.academicsConfigured,
          detail: `${status.academicYearCount} year(s), ${status.departmentCount} dept(s), ${status.semesterCount} semester(s), ${status.sectionCount} section(s), ${status.subjectCount} subject(s)`,
          to: '/admin/academics',
          cta: 'Open Academic Structure',
        },
        {
          title: '3. Bulk Register Faculty',
          done: status.facultyConfigured,
          detail: `${status.teacherCount} faculty record(s) registered`,
          to: '/admin/import?mode=faculty',
          cta: 'Import Faculty',
        },
        {
          title: '4. Bulk Register Students',
          done: status.studentsConfigured,
          detail: `${status.studentCount} student record(s) registered`,
          to: '/admin/import?mode=students',
          cta: 'Import Students',
        },
        {
          title: '5. Import, Auto-Resolve & Publish Timetable',
          done: status.timetablePublished,
          detail: `${status.publishedTimetableCount} published timetable version(s)`,
          to: '/admin/timetable/upload',
          cta: 'Upload Timetable',
        },
      ]
    : [];

  const completedCount = steps.filter((s) => s.done).length;

  return (
    <AuthenticatedShell
      roleTitle="First-Time Setup"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6 max-w-5xl">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
              College Setup Checklist
            </h1>
            <p className="text-sm mt-1" style={{ color: 'var(--text-secondary)' }}>
              Complete each milestone in order using the existing SmartCampus modules. No demonstration records are preloaded on clean production databases.
            </p>
          </div>
          <button
            type="button"
            onClick={() => void load()}
            className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </button>
        </div>

        {loading && (
          <div className="bento-card p-6 text-sm" style={{ color: 'var(--text-secondary)' }}>
            Loading setup status...
          </div>
        )}

        {error && (
          <div role="alert" className="rounded-xl p-3.5 text-xs font-semibold" style={{ backgroundColor: 'var(--status-error-soft)', color: 'var(--status-error)' }}>
            {error}
          </div>
        )}

        {feedback && (
          <div role="status" className="rounded-xl p-3.5 text-xs font-semibold" style={{ backgroundColor: 'var(--status-success-soft)', color: 'var(--status-success)' }}>
            {feedback}
          </div>
        )}

        {status && (
          <>
            <div className="bento-card p-5 flex flex-wrap items-center justify-between gap-4">
              <div className="space-y-1">
                <p className="text-xs font-semibold uppercase tracking-wide" style={{ color: 'var(--text-secondary)' }}>
                  Setup Progress
                </p>
                <p className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
                  {completedCount} / {steps.length} Milestones Complete
                </p>
              </div>
              <div className="flex flex-wrap items-center gap-3 text-xs">
                <span className="inline-flex items-center gap-1.5 rounded-full px-3 py-1 font-semibold" style={{ backgroundColor: 'var(--brand-soft)', color: 'var(--brand-primary)' }}>
                  <ShieldCheck className="h-3.5 w-3.5" />
                  Admins: {status.adminCount} / 2 ({status.primaryAdminConfigured ? 'Primary Active' : 'Primary Needed'})
                </span>
                <Link to="/admin/accounts" className="font-semibold hover:underline" style={{ color: 'var(--brand-primary)' }}>
                  Manage Admins
                </Link>
              </div>
            </div>

            <div className="grid grid-cols-1 gap-3">
              {steps.map((step) => (
                <div key={step.title} className="bento-card p-4 flex flex-wrap items-center justify-between gap-3">
                  <div className="flex items-start gap-3">
                    {step.done ? (
                      <CheckCircle2 className="h-5 w-5 mt-0.5 shrink-0" style={{ color: 'var(--status-success)' }} />
                    ) : (
                      <Circle className="h-5 w-5 mt-0.5 shrink-0" style={{ color: 'var(--text-secondary)' }} />
                    )}
                    <div>
                      <p className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>{step.title}</p>
                      <p className="text-xs mt-0.5" style={{ color: 'var(--text-secondary)' }}>{step.detail}</p>
                    </div>
                  </div>
                  {step.to.startsWith('#') ? (
                    <a
                      href={step.to}
                      className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-semibold"
                      style={{ borderColor: 'var(--brand-primary)', color: 'var(--brand-primary)' }}
                    >
                      {step.cta}
                    </a>
                  ) : (
                    <Link
                      to={step.to}
                      className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-semibold"
                      style={{ borderColor: 'var(--brand-primary)', color: 'var(--brand-primary)' }}
                    >
                      {step.cta} <ArrowRight className="h-3.5 w-3.5" />
                    </Link>
                  )}
                </div>
              ))}
            </div>

            <form id="institution-form" onSubmit={(e) => void saveInstitutionProfile(e)} className="bento-card p-6 space-y-4">
              <div className="flex items-center gap-2">
                <Building2 className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                <h2 className="text-base font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Institution Information
                </h2>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                <label className="space-y-1">
                  <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>Institution Name *</span>
                  <input
                    required
                    value={institutionName}
                    onChange={(e) => setInstitutionName(e.target.value)}
                    placeholder="Enter official college name"
                    className="w-full rounded-xl px-3 py-2 border text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                <label className="space-y-1">
                  <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>Institution Code</span>
                  <input
                    value={institutionCode}
                    onChange={(e) => setInstitutionCode(e.target.value)}
                    placeholder="Optional short code"
                    className="w-full rounded-xl px-3 py-2 border text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                <label className="space-y-1">
                  <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>Official Contact Email</span>
                  <input
                    type="email"
                    value={contactEmail}
                    onChange={(e) => setContactEmail(e.target.value)}
                    placeholder="office@college.edu"
                    className="w-full rounded-xl px-3 py-2 border text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                <label className="space-y-1">
                  <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>Contact Phone</span>
                  <input
                    value={contactPhone}
                    onChange={(e) => setContactPhone(e.target.value)}
                    placeholder="Optional office number"
                    className="w-full rounded-xl px-3 py-2 border text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                <label className="space-y-1 sm:col-span-2">
                  <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>Address</span>
                  <input
                    value={address}
                    onChange={(e) => setAddress(e.target.value)}
                    placeholder="Campus address"
                    className="w-full rounded-xl px-3 py-2 border text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                <label className="space-y-1">
                  <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>Campus Timezone</span>
                  <input
                    value={campusTimezone}
                    onChange={(e) => setCampusTimezone(e.target.value)}
                    placeholder="Asia/Kolkata"
                    className="w-full rounded-xl px-3 py-2 border text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
              </div>
              <button
                type="submit"
                disabled={saving}
                className="rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-50"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                {saving ? 'Saving...' : 'Save Institution Profile'}
              </button>
            </form>
          </>
        )}
      </div>
    </AuthenticatedShell>
  );
}
