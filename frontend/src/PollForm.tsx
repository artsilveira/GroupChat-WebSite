import { type SubmitEvent, useState } from 'react';
import { Link, Navigate, useNavigate, useParams } from 'react-router';
import { create, get, post } from './api';
import { Choice } from './Choice';
import { checkText, Field } from './Field';
import { GONE } from './Layout';
import type { PollData } from './Poll';
import { usePoll } from './PollPage';
import { useAction } from './useAction';

type Kind = PollData['kind'];

const MAX_OPTIONS = 10;
const FAILED = 'Não deu para salvar agora. Tente de novo.';

export function NewPollPage() {
  const navigate = useNavigate();

  async function save(body: URLSearchParams) {
    const { id } = await create<{ id: string }>('/api/polls', body);
    navigate(`/enquetes/${id}`, { replace: true });
  }

  return <PollForm title="Nova enquete" submitLabel="Criar enquete" onSave={save} />;
}

export function EditPollPage() {
  const { id = '' } = useParams();
  // Outro endereço é outra enquete, para o formulário de uma nunca ser salvo na outra.
  return <EditPoll key={id} id={id} />;
}

function EditPoll({ id }: { id: string }) {
  const { poll, problem } = usePoll(id);
  const navigate = useNavigate();

  async function save(body: URLSearchParams) {
    const response = await post(`/api/polls/${id}/edit`, body);
    if (response.status === 409) {
      const { open } = await get<PollData>(`/api/polls/${id}`);
      return open ? 'Alguém já votou, então não dá mais para editar.' : 'A enquete já encerrou.';
    }
    if (response.status === 404) {
      return GONE;
    }
    if (!response.ok) {
      return FAILED;
    }
    navigate(`/enquetes/${id}`, { replace: true });
  }

  if (!poll) {
    return <p role="alert">{problem}</p>;
  }
  if (!poll.mine || !poll.open || poll.votes > 0 || poll.kind === 'WHO_SAID') {
    return <Navigate to={`/enquetes/${id}`} replace />;
  }
  return <PollForm title="Editar enquete" submitLabel="Salvar" poll={poll} onSave={save} />;
}

type Props = {
  title: string;
  submitLabel: string;
  /** Ao editar, a enquete como está. O tipo não muda. */
  poll?: PollData;
  onSave: (body: URLSearchParams) => Promise<string | void>;
};

function PollForm({ title, submitLabel, poll, onSave }: Props) {
  const [kind, setKind] = useState<Kind>(poll?.kind ?? 'COMMON');
  const [optionCount, setOptionCount] = useState(poll?.options.length ?? 2);
  const [optionProblems, setOptionProblems] = useState<string[]>([]);
  const { running, error, run } = useAction();

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const body = new URLSearchParams({ kind, question: String(data.get('question')).trim() });
    if (kind === 'COMMON') {
      const options = data.getAll('option').map((option) => String(option).trim());
      const problems = findProblems(options);
      setOptionProblems(problems);
      const first = problems.findIndex((problem) => problem);
      if (first >= 0) {
        form.querySelectorAll<HTMLInputElement>('[name=option]')[first].focus();
        return;
      }
      options.forEach((option) => body.append('option', option));
    }
    run(() => onSave(body), FAILED);
  }

  return (
    <>
      <h1 className="text-2xl font-bold">{title}</h1>
      <form onSubmit={submit} className="mt-6 grid gap-6">
        {!poll && (
          <fieldset className="grid gap-2">
            <legend className="mb-1.5 font-medium">Tipo</legend>
            <Choice
              name="kind"
              checked={kind === 'COMMON'}
              onChoose={() => setKind('COMMON')}
              title="Comum"
            >
              Todos veem quem votou em quê.
            </Choice>
            <Choice
              name="kind"
              checked={kind === 'WHO_DESERVES'}
              onChoose={() => setKind('WHO_DESERVES')}
              title="Quem do grupo?"
            >
              Voto secreto entre as pessoas do grupo.
            </Choice>
            <Link to="/frases/nova" state={{ asking: true }} className="py-2">
              <span className="font-semibold underline decoration-muted underline-offset-4">
                Quem disse isso?
              </span>{' '}
              <span className="text-sm text-muted">
                Para o grupo adivinhar de quem é uma frase.
              </span>
            </Link>
          </fieldset>
        )}
        <Field
          label="Pergunta"
          name="question"
          defaultValue={poll?.question}
          check={(value) =>
            checkText(value, 140, 'Pergunta') || (value.trim() ? '' : 'Escreva a pergunta.')
          }
          autoCapitalize="sentences"
          autoComplete="off"
        />
        {kind === 'COMMON' ? (
          <div className="grid gap-4" onChange={() => setOptionProblems([])}>
            {Array.from({ length: optionCount }, (_, index) => (
              <Field
                key={index}
                label={`Opção ${index + 1}`}
                name="option"
                required={false}
                defaultValue={poll?.options[index]?.label}
                check={(value) => checkText(value, 80, 'Opção')}
                problem={optionProblems[index]}
                autoCapitalize="sentences"
                autoComplete="off"
              />
            ))}
            {optionCount < MAX_OPTIONS && (
              <button
                type="button"
                onClick={() => setOptionCount(optionCount + 1)}
                className="button-link justify-self-start"
              >
                Mais uma opção
              </button>
            )}
          </div>
        ) : (
          <p className="text-muted">
            As opções são todas as pessoas do grupo, inclusive você. O resultado aparece quando a
            enquete encerrar, se houver três votos ou mais.
          </p>
        )}
        <p role="alert" className="font-medium empty:hidden">
          {error}
        </p>
        <button disabled={running} className="button-main">
          {running ? 'Salvando…' : submitLabel}
        </button>
      </form>
    </>
  );
}

/** Um aviso por opção, ou nada. As vazias não contam. */
function findProblems(options: string[]) {
  if (options.filter((option) => option).length < 2) {
    const firstEmpty = options.indexOf('');
    return options.map((_, index) =>
      index === firstEmpty ? 'Escreva pelo menos duas opções.' : '',
    );
  }
  const lower = options.map((option) => option.toLowerCase());
  return lower.map((option, index) =>
    option && lower.indexOf(option) < index ? 'Essa opção está repetida.' : '',
  );
}
