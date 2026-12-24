import { useEffect, useState } from 'react';
import { Link, useNavigate, useOutletContext } from 'react-router';
import { get, post } from './api';
import { GONE, LOAD_FAILED, type Me } from './Layout';
import { describeResult, Poll, type PollData } from './Poll';
import { useAction } from './useAction';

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
      <Polls />
    </>
  );
}

function Polls() {
  const [polls, setPolls] = useState<PollData[]>([]);
  /** Escolhida ao abrir a página. Depois do voto ela continua no lugar, para a tela não mudar debaixo do dedo. */
  const [featuredId, setFeaturedId] = useState<string>();
  const [error, setError] = useState('');

  async function load() {
    const recent = await get<PollData[]>('/api/polls');
    setPolls(recent);
    return recent;
  }

  useEffect(() => {
    load()
      .then((recent) => setFeaturedId(recent.find((poll) => poll.open && !poll.myOption)?.id))
      .catch(() => setError(LOAD_FAILED));
  }, []);

  async function reload() {
    try {
      const recent = await load();
      setError(recent.some((poll) => poll.id === featuredId) ? '' : GONE);
    } catch {
      // O voto já foi guardado, então o aviso não pode ser o de voto que falhou.
      setError(LOAD_FAILED);
    }
  }

  const featured = polls.find((poll) => poll.id === featuredId);
  const others = polls.filter((poll) => poll !== featured);
  const open = others.filter((poll) => poll.open);
  const closed = others.filter((poll) => !poll.open);

  return (
    <>
      <p role="alert" className="mt-4 empty:hidden">
        {error}
      </p>
      {(featured || open.length > 0) && (
        <section className="mt-8">
          <h2 className="mb-3 text-lg font-semibold">Aberto agora</h2>
          {featured && <Poll poll={featured} heading="h3" onChange={reload} />}
          <PollLines polls={open} describe={describeVote} />
        </section>
      )}
      {closed.length > 0 && (
        <section className="mt-8">
          <h2 className="mb-1 text-lg font-semibold">Novidades</h2>
          <PollLines polls={closed} describe={describeResult} />
        </section>
      )}
    </>
  );
}

type LinesProps = { polls: PollData[]; describe: (poll: PollData) => string | undefined };

function PollLines({ polls, describe }: LinesProps) {
  return (
    <ul>
      {polls.map((poll) => (
        <li key={poll.id} className="border-b border-line last:border-0">
          <Link to={`/enquetes/${poll.id}`} className="block py-3 wrap-anywhere">
            <span className="block font-medium">{poll.question}</span>
            <span className="text-sm text-muted">{describe(poll)}</span>
          </Link>
        </li>
      ))}
    </ul>
  );
}

function describeVote(poll: PollData) {
  const mine = poll.options.find((option) => option.id === poll.myOption);
  return mine ? `Seu voto: ${mine.label}` : `${poll.author} perguntou`;
}
