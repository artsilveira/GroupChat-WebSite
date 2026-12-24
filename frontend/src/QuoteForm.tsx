import { type SubmitEvent, useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { create, get } from './api';
import { checkText, Field } from './Field';
import { Choice } from './Choice';
import { LOAD_FAILED } from './Layout';
import type { Person } from './PeoplePage';
import { useAction } from './useAction';

const FAILED = 'Não deu para salvar agora. Tente de novo.';
const FIRST_YEAR = 1900;

/** O dia de São Paulo, que é o que o servidor usa, como "2026-12-24". */
const isoDay = new Intl.DateTimeFormat('sv', { timeZone: 'America/Sao_Paulo' });

type When = 'today' | 'day' | 'year';

export function QuoteForm() {
  const navigate = useNavigate();
  // Quem escolhe "Quem disse isso?" em Nova enquete já chega com a pergunta marcada.
  const [asking, setAsking] = useState(useLocation().state?.asking === true);
  const [people, setPeople] = useState<Person[]>([]);
  const [saidBy, setSaidBy] = useState('');
  const [others, setOthers] = useState<string[]>([]);
  const [showDetails, setShowDetails] = useState(false);
  const [when, setWhen] = useState<When>('today');
  const [loadError, setLoadError] = useState('');
  /** O que faltou escolher na última tentativa de enviar. */
  const [missing, setMissing] = useState<'saidBy' | 'others'>();
  const { running, error, run } = useAction();

  useEffect(() => {
    get<Person[]>('/api/members')
      .then(setPeople)
      .catch(() => setLoadError(LOAD_FAILED));
  }, []);

  function chooseSaidBy(id: string) {
    setSaidBy(id);
    setOthers(others.filter((other) => other !== id));
    setMissing(undefined);
  }

  function toggleOther(id: string) {
    setOthers(others.includes(id) ? others.filter((other) => other !== id) : [...others, id]);
    setMissing(undefined);
  }

  async function save(body: URLSearchParams) {
    const { id } = await create<{ id: string }>('/api/quotes', body);
    navigate(asking ? `/enquetes/${id}` : `/frases/${id}`, { replace: true });
  }

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const nowMissing = !saidBy ? 'saidBy' : asking && others.length < 2 ? 'others' : undefined;
    setMissing(nowMissing);
    if (nowMissing) {
      form.querySelector<HTMLInputElement>(`[name=${nowMissing}]`)?.focus();
      return;
    }
    const data = new FormData(form);
    const body = new URLSearchParams({ text: String(data.get('text')).trim(), saidBy });
    for (const name of ['context', 'day', 'year']) {
      const value = String(data.get(name) ?? '').trim();
      if (value) {
        body.set(name, value);
      }
    }
    if (asking) {
      others.forEach((other) => body.append('other', other));
    }
    run(() => save(body), FAILED);
  }

  const answer = people.find((person) => person.id === saidBy);

  return (
    <>
      <h1 className="text-2xl font-bold">Nova frase</h1>
      <p role="alert" className="mt-4 empty:hidden">
        {loadError}
      </p>
      <form onSubmit={submit} className="mt-6 grid gap-6">
        <Field
          label="Frase"
          name="text"
          multiline
          check={(value) =>
            checkText(value, 300, 'Frase') || (value.trim() ? '' : 'Escreva a frase.')
          }
          autoCapitalize="sentences"
          autoComplete="off"
          className="font-voice text-xl"
        />
        <PeopleChoice
          legend="Quem disse"
          name="saidBy"
          type="radio"
          people={people}
          chosen={[saidBy]}
          onChoose={chooseSaidBy}
          problem={missing === 'saidBy' ? 'Escolha quem disse.' : ''}
        />
        <fieldset className="grid gap-2">
          <legend className="mb-1.5 font-medium">O que fazer com ela</legend>
          <Choice name="asking" checked={!asking} onChoose={() => setAsking(false)} title="Guardar">
            Vai para a História com o nome de quem disse.
          </Choice>
          <Choice
            name="asking"
            checked={asking}
            onChoose={() => setAsking(true)}
            title="Perguntar ao grupo"
          >
            Vira “Quem disse isso?”. O nome só aparece quando a votação encerrar.
          </Choice>
        </fieldset>
        {asking &&
          (people.length >= 3 ? (
            <PeopleChoice
              legend="Escolha outras duas pessoas"
              name="others"
              type="checkbox"
              people={people.filter((person) => person.id !== saidBy)}
              chosen={others}
              onChoose={toggleOther}
              full={others.length === 2}
              problem={missing === 'others' ? 'Faltam pessoas para completar três.' : ''}
            />
          ) : (
            <p className="text-muted">
              Para perguntar, o grupo precisa ter pelo menos três pessoas.
            </p>
          ))}
        {showDetails ? (
          <>
            <Field
              label="Contexto"
              name="context"
              multiline
              required={false}
              hint={
                asking ? 'Só aparece depois da resposta.' : 'Onde foi, o que estava acontecendo.'
              }
              check={(value) => checkText(value, 200, 'Contexto')}
              autoCapitalize="sentences"
              autoComplete="off"
            />
            <WhenChoice when={when} onChoose={setWhen} asking={asking} />
          </>
        ) : (
          <button
            type="button"
            onClick={() => setShowDetails(true)}
            className="button-link justify-self-start"
          >
            Contexto e data
          </button>
        )}
        {asking && answer && (
          <p>
            A resposta certa é <b className="font-semibold">{answer.displayName}</b>. Depois de
            criar, ninguém mais vê, nem você.
          </p>
        )}
        <p role="alert" className="font-medium empty:hidden">
          {error}
        </p>
        <button disabled={running || (asking && people.length < 3)} className="button-main">
          {running ? 'Salvando…' : asking ? 'Perguntar ao grupo' : 'Guardar'}
        </button>
      </form>
    </>
  );
}

type PeopleProps = {
  legend: string;
  name: string;
  type: 'radio' | 'checkbox';
  people: Person[];
  chosen: string[];
  onChoose: (id: string) => void;
  /** Já escolheu todas as que podia. Ainda dá para desmarcar. */
  full?: boolean;
  problem: string;
};

function PeopleChoice({
  legend,
  name,
  type,
  people,
  chosen,
  onChoose,
  full,
  problem,
}: PeopleProps) {
  return (
    <fieldset>
      <legend className="mb-1.5 font-medium">{legend}</legend>
      <div className="flex flex-wrap gap-2">
        {people.map((person) => (
          <label
            key={person.id}
            className="cursor-pointer rounded-xl border-2 border-line bg-surface px-3.5 py-2.5 font-medium wrap-anywhere outline-offset-2 outline-ink has-checked:border-accent has-checked:bg-bar has-focus-visible:outline-3 has-disabled:cursor-default has-disabled:text-muted"
          >
            <input
              type={type}
              name={name}
              checked={chosen.includes(person.id)}
              disabled={full && !chosen.includes(person.id)}
              onChange={() => onChoose(person.id)}
              className="sr-only"
            />
            {person.displayName}
          </label>
        ))}
      </div>
      <p role="alert" className="mt-1.5 text-sm font-medium text-danger empty:hidden">
        {problem}
      </p>
    </fieldset>
  );
}

type WhenProps = { when: When; onChoose: (when: When) => void; asking: boolean };

function WhenChoice({ when, onChoose, asking }: WhenProps) {
  const today = isoDay.format();
  const thisYear = Number(today.slice(0, 4));
  const options: [When, string][] = [
    ['today', 'Hoje'],
    ['day', 'Outro dia'],
    ['year', 'Só sei o ano'],
  ];

  function checkYear(value: string) {
    if (!/^\d{4}$/.test(value.trim()) || Number(value) < FIRST_YEAR) {
      return 'Escreva o ano com quatro números, como 2024.';
    }
    return Number(value) > thisYear ? 'Esse ano ainda não chegou.' : '';
  }

  function checkDay(value: string) {
    if (value > today) {
      return 'Esse dia ainda não chegou.';
    }
    return value && Number(value.slice(0, 4)) < FIRST_YEAR ? 'Confira o ano.' : '';
  }

  return (
    <div className="grid gap-3">
      <fieldset>
        <legend className="mb-1.5 font-medium">Quando foi</legend>
        <div className="flex flex-wrap gap-2">
          {options.map(([option, label]) => (
            <label
              key={option}
              className="cursor-pointer rounded-xl border-2 border-line bg-surface px-3.5 py-2.5 font-medium outline-offset-2 outline-ink has-checked:border-accent has-checked:bg-bar has-focus-visible:outline-3"
            >
              <input
                type="radio"
                name="when"
                checked={option === when}
                onChange={() => onChoose(option)}
                className="sr-only"
              />
              {label}
            </label>
          ))}
        </div>
        {asking && <p className="mt-1.5 text-sm text-muted">Só aparece depois da resposta.</p>}
      </fieldset>
      {when === 'day' && <Field label="Dia" name="day" type="date" max={today} check={checkDay} />}
      {when === 'year' && (
        <Field label="Ano" name="year" inputMode="numeric" autoComplete="off" check={checkYear} />
      )}
    </div>
  );
}
