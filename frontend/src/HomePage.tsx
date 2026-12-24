import { useEffect, useState } from 'react';
import { useNavigate, useOutletContext } from 'react-router';
import { get, post } from './api';
import type { Item } from './HistoryPage';
import { GONE, LOAD_FAILED, type Me } from './Layout';
import { Line, Lines } from './Lines';
import { describeResult, Poll, type PollData } from './Poll';
import { describeHits, type QuoteData, yearOf } from './Quote';
import { useAction } from './useAction';

/** O que o servidor põe em cada bloco. Um item nunca vem em dois. */
export type Home = { withYou: QuoteData[]; open: PollData[]; news: Item[] };

const LOGOUT_FAILED = 'Não deu para sair agora. Tente de novo.';

export function HomePage() {
  const navigate = useNavigate();
  const me = useOutletContext<Me>();
  const { error, run } = useAction();

  async function logout() {
    const response = await post('/api/logout');
    if (!response.ok) {
      return LOGOUT_FAILED;
    }
    navigate('/entrar', { replace: true });
  }

  return (
    <>
      <div className="flex items-center justify-between gap-4">
        <h1 className="min-w-0 text-2xl font-bold break-words">Oi, {me.displayName}</h1>
        <button onClick={() => run(logout, LOGOUT_FAILED)} className="button-link">
          Sair
        </button>
      </div>
      <p role="alert" className="mt-4 empty:hidden">
        {error}
      </p>
      <Blocks />
    </>
  );
}

function Blocks() {
  const [home, setHome] = useState<Home>({ withYou: [], open: [], news: [] });
  /** Escolhida ao abrir a página. Depois do voto ela continua no lugar, para a tela não mudar debaixo do dedo. */
  const [featuredId, setFeaturedId] = useState<string>();
  const [error, setError] = useState('');

  async function load() {
    const latest = await get<Home>('/api/home');
    setHome(latest);
    return latest;
  }

  useEffect(() => {
    load()
      .then(({ open }) => setFeaturedId(open.find((poll) => !poll.myOption)?.id))
      .catch(() => setError(LOAD_FAILED));
  }, []);

  const { withYou, open, news } = home;
  const featured = findPoll(home, featuredId);

  async function reload() {
    try {
      const latest = await load();
      const { quote } = featured ?? {};
      // Encerrada, "Quem disse isso?" some daqui e aparece como frase.
      const revealed = [...latest.withYou, ...latest.news.map((item) => item.quote)].some(
        (other) => other && other.text === quote,
      );
      const missing = revealed ? 'A enquete já encerrou.' : GONE;
      setError(findPoll(latest, featuredId) ? '' : missing);
    } catch {
      // O voto já foi guardado, então o aviso não pode ser o de voto que falhou.
      setError(LOAD_FAILED);
    }
  }

  const otherOpen = open.filter((poll) => poll !== featured);
  const otherNews = news.filter(({ poll }) => !poll || poll !== featured);

  return (
    <>
      <p role="alert" className="mt-4 empty:hidden">
        {error}
      </p>
      {withYou.length > 0 && (
        <section className="mt-8">
          <h2 className="mb-1 text-lg font-semibold">Com você</h2>
          <Lines>
            {withYou.map((quote) => (
              <Line key={quote.id} to={`/frases/${quote.id}`} quote={quote.text}>
                {quote.result
                  ? `${quote.keptBy} perguntou quem disse, e era você`
                  : `${quote.keptBy} guardou uma frase sua`}
              </Line>
            ))}
          </Lines>
        </section>
      )}
      {(featured || otherOpen.length > 0) && (
        <section className="mt-8">
          <h2 className="mb-3 text-lg font-semibold">Aberto agora</h2>
          {featured && <Poll poll={featured} heading="h3" onChange={reload} />}
          <Lines>
            {otherOpen.map((poll) => (
              <Line
                key={poll.id}
                to={`/enquetes/${poll.id}`}
                title={poll.question}
                quote={poll.quote}
              >
                {describeVote(poll)}
              </Line>
            ))}
          </Lines>
        </section>
      )}
      {otherNews.length > 0 && (
        <section className="mt-8">
          <h2 className="mb-1 text-lg font-semibold">Novidades</h2>
          <Lines>
            {otherNews.map(({ quote, poll }) =>
              quote ? (
                <Line key={quote.id} to={`/frases/${quote.id}`} quote={quote.text}>
                  {describeNews(quote)}
                </Line>
              ) : (
                <Line key={poll!.id} to={`/enquetes/${poll!.id}`} title={poll!.question}>
                  {describeResult(poll!)}
                  {poll!.keptBy && `. ${poll!.keptBy} guardou na História`}
                </Line>
              ),
            )}
          </Lines>
        </section>
      )}
    </>
  );
}

function findPoll({ open, news }: Home, id: string | undefined) {
  return [...open, ...news.flatMap(({ poll }) => poll ?? [])].find((poll) => poll.id === id);
}

function describeVote(poll: PollData) {
  const mine = poll.options.find((option) => option.id === poll.myOption);
  return mine ? `Seu voto: ${mine.label}` : `${poll.author} perguntou`;
}

/** Como "Caio, em 2024. Davi guardou". Uma frase antiga guardada hoje é novidade, mas não é de hoje. */
function describeNews(quote: QuoteData) {
  const year = yearOf(quote);
  const who = year === new Date().getFullYear() ? quote.saidBy : `${quote.saidBy}, em ${year}`;
  if (!quote.result) {
    return `${who}. ${quote.keptBy} guardou`;
  }
  const hits = describeHits(quote.result);
  return hits ? `${who}. ${hits}` : who;
}
