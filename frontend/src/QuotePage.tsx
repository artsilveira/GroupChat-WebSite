import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router';
import { get, post, remove, ResponseError } from './api';
import { GONE, LOAD_FAILED } from './Layout';
import { Quote, type QuoteData } from './Quote';
import { ShareLink } from './ShareLink';
import { useAction } from './useAction';

const FAILED = 'Não deu certo agora. Tente de novo.';

export function QuotePage() {
  const { id = '' } = useParams();
  // Outro endereço é outra frase, que começa do zero.
  return <QuoteDetails key={id} id={id} />;
}

function QuoteDetails({ id }: { id: string }) {
  const [quote, setQuote] = useState<QuoteData>();
  const [problem, setProblem] = useState('');
  const { running, error, run } = useAction();
  const navigate = useNavigate();

  async function load() {
    try {
      const found = await get<QuoteData>(`/api/quotes/${id}`);
      setQuote(found);
      if (found.withYou) {
        // Se falhar, a frase só continua em "Com você" até a próxima visita.
        post(`/api/quotes/${id}/seen`).catch(() => {});
      }
    } catch (failure) {
      // 400 é um link cortado, que não leva a frase nenhuma.
      const gone = failure instanceof ResponseError && [400, 404].includes(failure.status);
      setProblem(gone ? GONE : LOAD_FAILED);
    }
  }

  useEffect(() => {
    load();
  }, []);

  if (!quote || problem) {
    return <p role="alert">{problem}</p>;
  }

  async function removeQuote() {
    const lost = quote?.result ? 'as reações e a votação' : 'as reações';
    if (window.confirm(`Apagar de vez? A frase some do site inteiro, com ${lost}.`)) {
      await remove(`/api/quotes/${id}`);
      navigate('/', { replace: true });
    }
  }

  return (
    <div className="grid gap-6">
      <Quote quote={quote} onChange={load} />
      <ShareLink
        url={`${window.location.origin}/frases/${id}`}
        label={quote.mine && quote.result ? 'Enviar resultado' : 'Enviar'}
        main={quote.mine}
      />
      {quote.canDelete && (
        <div>
          <button
            disabled={running}
            onClick={() => run(removeQuote, FAILED)}
            className="button-link"
          >
            Apagar de vez
          </button>
          <p role="alert" className="font-medium empty:hidden">
            {error}
          </p>
        </div>
      )}
    </div>
  );
}
