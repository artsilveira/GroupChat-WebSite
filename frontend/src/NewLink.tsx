import { useState } from 'react';

/** Um link recém-criado. O servidor não guarda o código, então esta é a única chance de enviar. */
export function NewLink({ name, token }: { name: string; token: string }) {
  const [status, setStatus] = useState('');
  const url = `${window.location.origin}/acesso#${token}`;

  function copy() {
    navigator.clipboard.writeText(url).then(
      () => setStatus('Link copiado.'),
      () => setStatus('Não deu para copiar. Selecione o link acima.'),
    );
  }

  return (
    <section aria-label={`Link de ${name}`} className="grid gap-3 rounded-[20px] bg-surface p-4">
      <h3 className="font-semibold break-words">Link de {name}</h3>
      <p className="text-sm break-all text-muted">{url}</p>
      {'share' in navigator && (
        // Fechar a janela de compartilhar sem escolher ninguém não é um erro.
        <button onClick={() => navigator.share({ url }).catch(() => {})} className="button-main">
          Enviar
        </button>
      )}
      <button onClick={copy} className="button-plain">
        Copiar link
      </button>
      <p role="status" className="font-medium empty:hidden">
        {status}
      </p>
      <p className="text-sm">Vale por 7 dias e uma vez só. Este link não aparece de novo.</p>
    </section>
  );
}
