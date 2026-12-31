import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, Award } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { useAuth } from '../../context/authContextValue';
import { todayLocalIsoDate } from '../../utils/calendarDate';
import { apiRequest } from '../../services/apiClient';
import type { AssessmentDetailDto, AssessmentPolicyDto } from '../../types/examination';

interface AssignmentItem {
  assignmentId: string;
  subjectCode: string;
  subjectName: string;
  departmentCode: string;
  academicYearLabel: string;
  semesterNumber: number;
  sectionName: string;
}

export function TeacherMarksCreatePage() {
  const { user } = useAuth();
  const navigate = useNavigate();

  const [assignments, setAssignments] = useState<AssignmentItem[]>([]);
  const [facultyAssignmentId, setFacultyAssignmentId] = useState('');
  const [policy, setPolicy] = useState<AssessmentPolicyDto | null>(null);
  const [componentId, setComponentId] = useState('');
  const [assessmentTitle, setAssessmentTitle] = useState('');
  const [assessmentDate, setAssessmentDate] = useState(() => todayLocalIsoDate());
  const [maxMarks, setMaxMarks] = useState('30');
  const [description, setDescription] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadAssignments = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await apiRequest<AssignmentItem[]>('/teacher/assignments');
      setAssignments(list);
      if (list.length > 0) {
        setFacultyAssignmentId(list[0].assignmentId);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load faculty assignments.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadAssignments();
  }, [loadAssignments]);

  useEffect(() => {
    if (!facultyAssignmentId) {
      setPolicy(null);
      setComponentId('');
      return;
    }
    apiRequest<AssessmentPolicyDto | null>(
      `/teacher/assessments/applicable-policy?facultyAssignmentId=${facultyAssignmentId}`,
    )
      .then((pol) => {
        setPolicy(pol);
        if (pol && pol.components.length > 0) {
          setComponentId(pol.components[0].id);
          setMaxMarks(String(pol.components[0].maxRawMarks));
          setAssessmentTitle(pol.components[0].componentName);
        } else {
          setComponentId('');
        }
      })
      .catch(() => {
        setPolicy(null);
        setComponentId('');
      });
  }, [facultyAssignmentId]);

  const handleComponentChange = (id: string) => {
    setComponentId(id);
    const comp = policy?.components.find((c) => c.id === id);
    if (comp) {
      setMaxMarks(String(comp.maxRawMarks));
      setAssessmentTitle(comp.componentName);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const created = await apiRequest<AssessmentDetailDto>('/teacher/assessments', {
        method: 'POST',
        body: JSON.stringify({
          facultyAssignmentId,
          componentId: componentId || null,
          assessmentTitle: assessmentTitle.trim(),
          assessmentDate,
          maxMarks: Number(maxMarks),
          description: description.trim() || null,
        }),
      });
      navigate(`/teacher/marks/assessment/${created.assessment.id}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create assessment.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Create Assessment"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        <Link to="/teacher/marks" className="inline-flex items-center gap-1.5 text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
          <ArrowLeft className="h-3.5 w-3.5" /> Back to My Assessments
        </Link>

        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        {loading ? (
          <div className="bento-card h-40 animate-pulse" />
        ) : assignments.length === 0 ? (
          <div className="bento-card p-6 text-sm" style={{ color: 'var(--text-secondary)' }}>
            No active faculty assignments found for your account. Ask an administrator to assign you to a subject and section first.
          </div>
        ) : (
          <form onSubmit={(e) => void handleSubmit(e)} className="bento-card p-6 space-y-4">
            <div className="flex items-center gap-2">
              <Award className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
              <h2 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
                New Internal Assessment
              </h2>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 text-xs">
              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Assigned Subject & Section</span>
                <select
                  required
                  value={facultyAssignmentId}
                  onChange={(e) => setFacultyAssignmentId(e.target.value)}
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  {assignments.map((a) => (
                    <option key={a.assignmentId} value={a.assignmentId}>
                      {a.subjectCode} — {a.subjectName} ({a.departmentCode} Sem {a.semesterNumber} Sec {a.sectionName} · {a.academicYearLabel})
                    </option>
                  ))}
                </select>
              </label>

              {policy ? (
                <label className="space-y-1">
                  <span style={{ color: 'var(--text-secondary)' }}>
                    Policy Component ({policy.policyName})
                  </span>
                  <select
                    value={componentId}
                    onChange={(e) => handleComponentChange(e.target.value)}
                    className="w-full rounded-xl border px-3 py-2 text-sm"
                    style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  >
                    <option value="">Standalone / Unlinked Assessment</option>
                    {policy.components.map((c) => (
                      <option key={c.id} value={c.id}>
                        {c.componentCode} — {c.componentName} (Max {c.maxRawMarks})
                      </option>
                    ))}
                  </select>
                </label>
              ) : (
                <div className="rounded-xl border p-3 flex items-center text-xs" style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-warning)' }}>
                  Assessment Policy Not Configured for this context. You can still record raw marks.
                </div>
              )}

              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Assessment Title</span>
                <input
                  required
                  value={assessmentTitle}
                  onChange={(e) => setAssessmentTitle(e.target.value)}
                  placeholder="e.g. Internal Assessment 1"
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
              </label>

              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Assessment Date</span>
                <input
                  type="date"
                  required
                  value={assessmentDate}
                  onChange={(e) => setAssessmentDate(e.target.value)}
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
              </label>

              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Maximum Marks</span>
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  required
                  value={maxMarks}
                  onChange={(e) => setMaxMarks(e.target.value)}
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
              </label>

              <label className="space-y-1">
                <span style={{ color: 'var(--text-secondary)' }}>Description (Optional)</span>
                <input
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Syllabus / notes"
                  className="w-full rounded-xl border px-3 py-2 text-sm"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
              </label>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="rounded-xl px-5 py-2.5 text-xs font-semibold text-white disabled:opacity-40"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              {submitting ? 'Creating Gradebook...' : 'Create Draft Assessment'}
            </button>
          </form>
        )}
      </div>
    </AuthenticatedShell>
  );
}
