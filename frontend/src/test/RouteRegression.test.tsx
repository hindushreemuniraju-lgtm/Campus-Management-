import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ThemeProvider } from '../context/ThemeContext';
import { AuthProvider } from '../context/AuthContext';
import { RouteErrorBoundary } from '../components/common/RouteErrorBoundary';
import { AdminAssessmentPoliciesPage } from '../pages/admin/AdminAssessmentPoliciesPage';

function makeAuthFetch(overrides?: {
  policies?: unknown;
  years?: unknown;
  departments?: unknown;
  failPolicies?: boolean;
}) {
  return vi.fn().mockImplementation((input: RequestInfo | URL) => {
    const url = String(input);
    if (url.includes('/auth/me')) {
      return Promise.resolve({
        ok: true,
        status: 200,
        json: async () => ({
          success: true,
          data: {
            userId: 'u-admin',
            loginIdentifier: 'ADMIN02',
            roles: ['ADMIN'],
            accountStatus: 'ACTIVE',
            mustChangePassword: false,
          },
        }),
      });
    }
    if (url.includes('/admin/assessment-policies')) {
      if (overrides?.failPolicies) {
        return Promise.resolve({
          ok: false,
          status: 500,
          json: async () => ({ message: 'Database unavailable' }),
        });
      }
      return Promise.resolve({
        ok: true,
        status: 200,
        json: async () => ({
          success: true,
          data: overrides?.policies ?? [],
        }),
      });
    }
    if (url.includes('/admin/academic-years')) {
      return Promise.resolve({
        ok: true,
        status: 200,
        json: async () => ({
          success: true,
          data: overrides?.years ?? [],
        }),
      });
    }
    if (url.includes('/admin/departments')) {
      return Promise.resolve({
        ok: true,
        status: 200,
        json: async () => ({
          success: true,
          data: overrides?.departments ?? { content: [], totalElements: 0, totalPages: 0, number: 0, size: 100 },
        }),
      });
    }
    return Promise.resolve({
      ok: true,
      status: 200,
      json: async () => ({ success: true, data: {} }),
    });
  });
}

describe('Route Regression & Error Boundary', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('renders AdminAssessmentPoliciesPage with paginated departments without crashing', async () => {
    vi.stubGlobal(
      'fetch',
      makeAuthFetch({
        years: [{ id: 'y-1', yearLabel: '2026-27' }],
        departments: {
          content: [{ id: 'd-1', code: 'CSE', name: 'Computer Science & Engineering' }],
          totalElements: 1,
          totalPages: 1,
          number: 0,
          size: 100,
        },
        policies: [
          {
            id: 'p-1',
            policyName: 'VTU 2025 Theory IA',
            schemeCode: 'VTU-2025',
            academicYearId: 'y-1',
            academicYearLabel: '2026-27',
            departmentId: 'd-1',
            departmentCode: 'CSE',
            subjectType: 'THEORY',
            calculationStrategy: 'AVERAGE_OF_COMPONENTS',
            bestNCount: null,
            maxInternalMarks: 50,
            minimumPassMarks: 20,
            decimalScale: 2,
            absentHandling: 'TREAT_AS_ZERO_IN_AGGREGATE',
            effectiveFrom: '2026-08-01',
            effectiveTo: null,
            policyStatus: 'ACTIVE',
            versionNumber: 1,
            components: [
              {
                id: 'c-1',
                componentCode: 'IA1',
                componentName: 'Internal Assessment 1',
                componentType: 'INTERNAL_TEST',
                maxRawMarks: 30,
                weightPercentage: 50,
                convertedMaxMarks: 25,
                requiredComponent: true,
                displayOrder: 1,
              },
            ],
          },
        ],
      })
    );

    render(
      <MemoryRouter initialEntries={['/admin/assessment-policies']}>
        <ThemeProvider>
          <AuthProvider>
            <AdminAssessmentPoliciesPage />
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText('Configurable Assessment Policies')).toBeInTheDocument();
    expect(await screen.findByText('VTU 2025 Theory IA')).toBeInTheDocument();
    expect(await screen.findByText('CSE — Computer Science & Engineering')).toBeInTheDocument();
  });

  it('handles empty academic years and empty policies gracefully', async () => {
    vi.stubGlobal('fetch', makeAuthFetch());

    render(
      <MemoryRouter initialEntries={['/admin/assessment-policies']}>
        <ThemeProvider>
          <AuthProvider>
            <AdminAssessmentPoliciesPage />
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>
    );

    expect(
      await screen.findByText(/No assessment policies configured yet/i)
    ).toBeInTheDocument();
    expect(
      await screen.findByText(/No academic years exist yet/i)
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Save Draft Policy/i })).toBeDisabled();
  });

  it('shows error state with retry button when backend fails and recovers on retry', async () => {
    let fail = true;
    const baseFetch = vi.fn().mockImplementation((input: RequestInfo | URL) =>
      makeAuthFetch({ failPolicies: fail })(input)
    );
    vi.stubGlobal('fetch', baseFetch);

    render(
      <MemoryRouter initialEntries={['/admin/assessment-policies']}>
        <ThemeProvider>
          <AuthProvider>
            <AdminAssessmentPoliciesPage />
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>
    );

    expect(await screen.findByRole('alert')).toHaveTextContent('Database unavailable');
    fail = false;
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));

    await waitFor(() => {
      expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    });
    expect(screen.getByText(/No assessment policies configured yet/i)).toBeInTheDocument();
  });

  it('RouteErrorBoundary catches render errors and resets on route change', () => {
    const consoleSpy = vi.spyOn(console, 'error').mockImplementation(() => {});

    function Crashy({ shouldCrash }: { shouldCrash: boolean }) {
      if (shouldCrash) {
        throw new Error('Simulated render crash');
      }
      return <div>Recovered Route Content</div>;
    }

    const { rerender } = render(
      <MemoryRouter>
        <RouteErrorBoundary resetKey="/broken">
          <Crashy shouldCrash={true} />
        </RouteErrorBoundary>
      </MemoryRouter>
    );

    expect(screen.getByRole('alert')).toHaveTextContent('Unable to display this page');
    expect(screen.getByRole('alert')).toHaveTextContent('Simulated render crash');

    rerender(
      <MemoryRouter>
        <RouteErrorBoundary resetKey="/healthy">
          <Crashy shouldCrash={false} />
        </RouteErrorBoundary>
      </MemoryRouter>
    );

    expect(screen.getByText('Recovered Route Content')).toBeInTheDocument();
    consoleSpy.mockRestore();
  });
});
