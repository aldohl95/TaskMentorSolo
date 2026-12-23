import { QueryClientContext } from '@tanstack/react-query';
import { Component, type ContextType, type ReactNode } from 'react';
import { report } from '../errorReports/errorReports.ts';
import { BAD_NOTICE, MAIN_BUTTON } from '../utils/styles';

const LONGEST_WAIT_MS = 5000;

interface CrashCatcherProps {
  page?: string;
  children: ReactNode;
}

interface CrashCatcherState {
  crashed: boolean;
  retrying: boolean;
}

class CrashCatcher extends Component<CrashCatcherProps, CrashCatcherState> {
  static contextType = QueryClientContext;
  declare context: ContextType<typeof QueryClientContext>;

  state: CrashCatcherState = { crashed: false, retrying: false };

  static getDerivedStateFromError(): CrashCatcherState {
    return { crashed: true, retrying: false };
  }

  componentDidCatch(error: unknown) {
    report(error, { kind: 'crash', page: this.props.page });
  }

  tryAgain = async () => {
    this.setState({ retrying: true });
    await Promise.race([
      this.context?.refetchQueries(),
      new Promise((resolve) => setTimeout(resolve, LONGEST_WAIT_MS))
    ]);
    this.setState({ crashed: false, retrying: false });
  };

  render() {
    if (!this.state.crashed) return this.props.children;
    const keepsMenu = this.props.page !== undefined;
    return (
      <div role="alert" className={`m-4 ${BAD_NOTICE}`}>
        <p className="mb-3">Something went wrong on this page. Try again, or reload if it keeps happening.</p>
        <button
          type="button"
          onClick={keepsMenu ? this.tryAgain : () => window.location.reload()}
          disabled={this.state.retrying}
          className={MAIN_BUTTON}
        >
          {keepsMenu ? 'Try again' : 'Reload'}
        </button>
      </div>
    );
  }
}

export default CrashCatcher;
