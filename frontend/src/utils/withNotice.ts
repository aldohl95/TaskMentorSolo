import getErrorMessage from './errorMessage';
import type { Notify } from './notice';

export default async function withNotice(onNotice: Notify, failureText: string, action: () => Promise<string>) {
  onNotice(null);
  try {
    onNotice({ kind: 'success', text: await action() });
  } catch (error) {
    onNotice({ kind: 'error', text: getErrorMessage(error, failureText) });
  }
}
