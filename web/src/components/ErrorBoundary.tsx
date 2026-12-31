import React, { Component, ErrorInfo, ReactNode } from 'react';
import { AlertCircle, Check, Copy, Home, RefreshCw } from 'lucide-react';
import { M3AmbientShape, M3ShapeBadge } from './m3/Shapes.js';
import { M3Button } from './m3/Primitives.js';
import { copyToClipboard } from '../utils/clipboard.js';

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
  error: Error | null;
  copied: boolean;
}

export class ErrorBoundary extends Component<Props, State> {
  public override state: State = {
    hasError: false,
    error: null,
    copied: false,
  };

  private copyResetTimer: ReturnType<typeof setTimeout> | null = null;

  public static getDerivedStateFromError(error: Error): Partial<State> {
    return { hasError: true, error };
  }

  public override componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.error('Uncaught error in LazyVault UI:', error, errorInfo);
  }

  public override componentWillUnmount() {
    if (this.copyResetTimer) {
      clearTimeout(this.copyResetTimer);
    }
  }

  private handleReload = () => {
    window.location.reload();
  };

  private handleGoHome = () => {
    window.location.href = '/';
  };

  private handleCopyError = async () => {
    const details = [
      'LazyVault UI Error',
      this.state.error?.name ? `Type: ${this.state.error.name}` : null,
      this.state.error?.message ? `Message: ${this.state.error.message}` : null,
      this.state.error?.stack ? `\n${this.state.error.stack}` : null,
    ]
      .filter(Boolean)
      .join('\n');

    const ok = await copyToClipboard(details);
    if (ok) {
      this.setState({ copied: true });
      if (this.copyResetTimer) clearTimeout(this.copyResetTimer);
      this.copyResetTimer = setTimeout(() => {
        this.setState({ copied: false });
      }, 2200);
    }
  };

  public override render() {
    if (this.state.hasError) {
      return (
        <div className="relative min-h-screen bg-surface text-on-surface flex items-center justify-center p-4 sm:p-6 overflow-hidden m3-surface-ambient">
          {/* Subtle ambient organic shapes */}
          <M3AmbientShape
            shape="cookie-12"
            tone="tertiary"
            size={280}
            opacity={0.22}
            animate="drift"
            className="absolute -top-20 -right-16"
          />
          <M3AmbientShape
            shape="clover"
            tone="primary"
            size={240}
            opacity={0.18}
            animate="spin-slow"
            className="absolute -bottom-24 -left-16"
          />

          <div
            role="alert"
            className="relative z-10 w-full max-w-lg rounded-[32px] bg-surface-container border border-outline-variant/50 shadow-m3-modal p-7 sm:p-9 text-center space-y-6 animate-m3-spring-in"
          >
            <div className="flex justify-center">
              <M3ShapeBadge
                shape="cookie-12"
                morphTo="flower"
                size="xl"
                tone="error"
                interactive
                animate="pulse"
              >
                <AlertCircle className="h-8 w-8" aria-hidden="true" />
              </M3ShapeBadge>
            </div>

            <div className="space-y-2.5">
              <span className="inline-flex items-center px-3 py-1 rounded-full bg-error-container text-on-error-container m3-label-medium">
                Unexpected UI Exception
              </span>
              <h2 className="m3-headline-small text-on-surface">Something went wrong</h2>
              <p className="m3-body-medium text-on-surface-variant leading-relaxed">
                An unexpected interface error interrupted this session. Reload the application or return to the connect screen to continue safely.
              </p>
            </div>

            {this.state.error?.message && (
              <div className="p-4 rounded-[20px] bg-surface-lowest border border-outline-variant/45 text-left space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <span className="m3-label-small uppercase tracking-wider text-on-surface-variant">
                    Error summary
                  </span>
                  <button
                    type="button"
                    onClick={this.handleCopyError}
                    className="m3-state-layer inline-flex items-center gap-1.5 min-h-[44px] px-4 rounded-full bg-surface-container text-on-surface-variant hover:text-on-surface m3-label-medium cursor-pointer transition-colors"
                    aria-label="Copy error details"
                  >
                    {this.state.copied ? (
                      <>
                        <Check className="h-3.5 w-3.5 text-success" aria-hidden="true" />
                        <span className="text-success">Copied</span>
                      </>
                    ) : (
                      <>
                        <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                        <span>Copy</span>
                      </>
                    )}
                  </button>
                </div>
                <pre className="text-xs font-mono text-error break-words whitespace-pre-wrap max-h-36 overflow-y-auto">
                  {this.state.error.message}
                </pre>
              </div>
            )}

            <div className="flex flex-col sm:flex-row gap-3 pt-1">
              <M3Button
                variant="filled"
                size="md"
                leadingIcon={<RefreshCw className="h-4 w-4" aria-hidden="true" />}
                onClick={this.handleReload}
                className="flex-1"
              >
                Reload Application
              </M3Button>
              <M3Button
                variant="tonal"
                size="md"
                leadingIcon={<Home className="h-4 w-4" aria-hidden="true" />}
                onClick={this.handleGoHome}
                className="sm:w-auto"
              >
                Back to Home
              </M3Button>
            </div>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}
