import { Component, type ErrorInfo, type ReactNode } from 'react';
import { AlertTriangle, ArrowLeft, Home, RefreshCw } from 'lucide-react';
import { Link } from 'react-router-dom';

interface RouteErrorBoundaryProps {
  children: ReactNode;
  resetKey?: string;
}

interface RouteErrorBoundaryState {
  hasError: boolean;
  errorMessage: string;
}

/**
 * Route-level React Error Boundary so an unexpected component render error
 * never produces a completely blank page and allows immediate recovery.
 */
export class RouteErrorBoundary extends Component<
  RouteErrorBoundaryProps,
  RouteErrorBoundaryState
> {
  state: RouteErrorBoundaryState = {
    hasError: false,
    errorMessage: '',
  };

  static getDerivedStateFromError(error: Error): RouteErrorBoundaryState {
    return {
      hasError: true,
      errorMessage: error.message || 'An unexpected rendering error occurred.',
    };
  }

  componentDidCatch(error: Error, info: ErrorInfo): void {
    console.error('RouteErrorBoundary caught a render error:', error, info.componentStack);
  }

  componentDidUpdate(prevProps: RouteErrorBoundaryProps): void {
    if (this.state.hasError && prevProps.resetKey !== this.props.resetKey) {
      this.setState({ hasError: false, errorMessage: '' });
    }
  }

  private handleRetry = (): void => {
    this.setState({ hasError: false, errorMessage: '' });
  };

  render(): ReactNode {
    if (!this.state.hasError) {
      return this.props.children;
    }

    return (
      <div
        className="min-h-screen flex items-center justify-center p-4 sm:p-6"
        style={{ backgroundColor: 'var(--bg-main)', color: 'var(--text-primary)' }}
      >
        <div
          role="alert"
          className="bento-card w-full max-w-lg p-6 sm:p-8 space-y-5 text-center"
        >
          <div
            className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl border"
            style={{
              borderColor: 'var(--border-subtle)',
              color: 'var(--status-error)',
            }}
          >
            <AlertTriangle className="h-6 w-6" />
          </div>

          <div className="space-y-2">
            <h1 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>
              Unable to display this page
            </h1>
            <p className="text-sm" style={{ color: 'var(--text-secondary)' }}>
              A component error interrupted rendering. Your session and data remain safe.
            </p>
            {this.state.errorMessage && (
              <p
                className="rounded-xl border px-3 py-2 text-xs break-words"
                style={{
                  borderColor: 'var(--border-subtle)',
                  color: 'var(--status-error)',
                }}
              >
                {this.state.errorMessage}
              </p>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1">
            <button
              type="button"
              onClick={this.handleRetry}
              className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              <RefreshCw className="h-3.5 w-3.5" />
              Try Again
            </button>
            <button
              type="button"
              onClick={() => window.history.back()}
              className="inline-flex items-center gap-1.5 rounded-xl border px-4 py-2 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Go Back
            </button>
            <Link
              to="/"
              className="inline-flex items-center gap-1.5 rounded-xl border px-4 py-2 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Home className="h-3.5 w-3.5" />
              Home
            </Link>
          </div>
        </div>
      </div>
    );
  }
}
