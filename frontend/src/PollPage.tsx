import { useEffect, useState } from 'react';
import { Link, useNavigate, useOutletContext, useParams } from 'react-router';
import { get, post, remove, ResponseError } from './api';
import { GONE, LOAD_FAILED, type Me } from './Layout';
import { Poll, type PollData } from './Poll';
import { ShareLink } from './ShareLink';
import { useAction } from './useAction';

const FAILED = 'Não deu certo agora. Tente de novo.';

export function PollPage() {
  const { id = '' } = useParams();
  // Outro endereço é outra enquete, que começa do zero.
  return <PollDetails key={id} id={id} />;
}

function PollDetails({ id }: { id: string }) {
  const { poll, problem, load } = usePoll(id);
  if (!poll || problem) {
    return <p role="alert">{problem}</p>;
  }
  const url = `${window.location.origin}/enquetes/${id}`;
  return (
    <div className="grid gap-6">
      <Poll poll={poll} onChange={load} />
      {poll.open && poll.myOption && <AnotherPoll />}
      {/* Ao encerrar, ele começa do zero, para o "Link copiado." de antes sumir. */}
      <ShareLink
        key={String(poll.open)}
        url={url}
        label={poll.mine && !poll.open ? 'Enviar resultado' : 'Enviar'}
        main={poll.mine}
      />
      <PollActions poll={poll} onChange={load} />
    </div>
  );
}

/** Depois do voto, outra enquete aberta aparece como um convite. A pessoa vai se quiser. */
function AnotherPoll() {
  const [poll, setPoll] = useState<PollData>();

  useEffect(() => {
    get<PollData[]>('/api/polls')
      .then((polls) => setPoll(polls.find((other) => other.open && !other.myOption)))
      // Sem a sugestão, a página continua completa.
      .catch(() => {});
  }, []);

  return (
    poll && (
      <p>
        Também está aberta:{' '}
        <Link
          to={`/enquetes/${poll.id}`}
          className="font-semibold wrap-anywhere underline decoration-muted underline-offset-4"
        >
          {poll.question}
        </Link>
      </p>
    )
  );
}

function PollActions({ poll, onChange }: { poll: PollData; onChange: () => Promise<void> }) {
  const me = useOutletContext<Me>();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const { running, error, run } = useAction();

  if (!poll.mine && !me.admin) {
    return null;
  }

  async function close() {
    let question = 'Encerrar agora? Ninguém mais vota, e não dá para reabrir.';
    if (poll.kind === 'WHO_DESERVES' && poll.votes < 3) {
      question += ' Com menos de três votos, o resultado não aparece.';
    }
    if (window.confirm(question)) {
      const response = await post(`/api/polls/${poll.id}/close`);
      // Se ela já foi apagada, buscar de novo mostra isso.
      if (!response.ok && response.status !== 404) {
        return FAILED;
      }
      await onChange();
    }
  }

  async function removePoll() {
    if (window.confirm('Apagar esta enquete? Ela some do site com todos os votos.')) {
      await remove(`/api/polls/${poll.id}`);
      navigate('/', { replace: true });
    }
  }

  return (
    <div>
      <button aria-expanded={open} onClick={() => setOpen(!open)} className="button-link">
        Opções
      </button>
      {open && (
        <div className="flex flex-wrap gap-x-6">
          {poll.mine && poll.open && poll.votes === 0 && (
            <Link to={`/enquetes/${poll.id}/editar`} className="button-link">
              Editar
            </Link>
          )}
          {poll.mine && poll.open && (
            <button disabled={running} onClick={() => run(close, FAILED)} className="button-link">
              Encerrar agora
            </button>
          )}
          <button
            disabled={running}
            onClick={() => run(removePoll, FAILED)}
            className="button-link"
          >
            Apagar
          </button>
        </div>
      )}
      <p role="alert" className="font-medium empty:hidden">
        {error}
      </p>
    </div>
  );
}

export function usePoll(id: string) {
  const [poll, setPoll] = useState<PollData>();
  const [problem, setProblem] = useState('');

  async function load() {
    try {
      setPoll(await get<PollData>(`/api/polls/${id}`));
    } catch (failure) {
      // 400 é um link cortado, que não leva a enquete nenhuma.
      const gone = failure instanceof ResponseError && [400, 404].includes(failure.status);
      setProblem(gone ? GONE : LOAD_FAILED);
    }
  }

  useEffect(() => {
    load();
  }, []);

  return { poll, problem, load };
}
