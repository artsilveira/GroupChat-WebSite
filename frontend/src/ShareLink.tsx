import { useState } from 'react';

type Props = {
  url: string;
  label?: string;
  /** Se enviar é a ação principal da tela. */
  main?: boolean;
};

export function ShareLink({ url, label = 'Enviar', main = true }: Props) {
  const [status, setStatus] = useState('');

  function copy() {
    navigator.clipboard.writeText(url).then(
      () => setStatus('Link copiado.'),
      () => setStatus(`Não deu para copiar. O link é ${url}`),
    );
  }

  return (
    <div className="grid gap-3">
      {'share' in navigator && (
        // Fechar a janela de compartilhar sem escolher ninguém não é um erro.
        <button
          onClick={() => navigator.share({ url }).catch(() => {})}
          className={main ? 'button-main' : 'button-plain'}
        >
          {label}
        </button>
      )}
      <button onClick={copy} className="button-plain">
        Copiar link
      </button>
      <p role="status" className="font-medium wrap-anywhere empty:hidden">
        {status}
      </p>
    </div>
  );
}
