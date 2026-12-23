import { useState } from 'react';

/** Uma ação que depende do servidor: se está em andamento e o que dizer quando não dá certo. */
export function useAction() {
  const [running, setRunning] = useState(false);
  const [error, setError] = useState('');

  /** A ação pode devolver um aviso. Se ela falhar, o aviso é `failure`. */
  async function run(action: () => Promise<string | void>, failure: string) {
    setRunning(true);
    setError('');
    try {
      setError((await action()) || '');
    } catch {
      setError(failure);
    }
    setRunning(false);
  }

  return { running, error, run };
}
