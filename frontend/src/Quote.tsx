import { type ReactionKind, Reactions } from './Reactions';

export type QuoteData = {
  id: string;
  text: string;
  saidBy: string;
  keptBy: string;
  keptAt: string;
  context: string | null;
  /** Quando foi dita, como "2024-03-09". Com `yearOnly`, só o ano vale. */
  date: string;
  yearOnly: boolean;
  /** Só existe se a frase veio de "Quem disse isso?". */
  result: Result | null;
  mine: boolean;
  withYou: boolean;
  canDelete: boolean;
  reactions: { kind: ReactionKind; people: string[] }[];
  myReaction: ReactionKind | null;
};

type Result = {
  right: number;
  total: number;
  options: { label: string; answer: boolean; voters: string[] }[];
  apart: ApartVote[];
};

/** O voto de quem perguntou ou de quem disse, que servia só para disfarçar. */
type ApartVote = { person: string; asked: boolean; said: boolean; vote: string };

// A data não tem hora: em outro fuso, ela cairia no dia anterior.
const dayAndMonth = new Intl.DateTimeFormat('pt-BR', {
  day: 'numeric',
  month: 'long',
  timeZone: 'UTC',
});
const today = new Intl.DateTimeFormat('pt-BR', { day: 'numeric', month: 'long', year: 'numeric' });
const names = new Intl.ListFormat('pt-BR');

export function Quote({ quote, onChange }: { quote: QuoteData; onChange: () => Promise<void> }) {
  const { result } = quote;
  return (
    <article className="rounded-[20px] bg-surface p-5">
      {result && <p className="mb-1 text-muted">{quote.keptBy} perguntou quem disse isso</p>}
      <h1 className="font-voice text-[1.7rem] leading-[1.18] font-medium text-balance wrap-anywhere whitespace-pre-line">
        “{quote.text}”
      </h1>
      <p className="mt-3">
        <b className="font-semibold">{quote.saidBy}</b>, {describeDay(quote)} de {yearOf(quote)}
      </p>
      {quote.context && (
        <p className="mt-1 text-muted wrap-anywhere whitespace-pre-line">{quote.context}</p>
      )}
      {result && <QuestionResult result={result} />}
      <div className="mt-5 border-t border-line pt-4">
        <Reactions
          path={`/api/quotes/${quote.id}`}
          reactions={quote.reactions}
          mine={quote.myReaction}
          onChange={onChange}
        />
      </div>
      <p className="mt-4 text-sm text-muted">
        {result ? 'Revelada' : `Guardada por ${quote.keptBy}`} em{' '}
        {today.format(new Date(quote.keptAt))}
      </p>
    </article>
  );
}

function QuestionResult({ result }: { result: Result }) {
  return (
    <div className="mt-5">
      {result.total > 0 && (
        <>
          <h2 className="mb-2 text-lg font-semibold">{describeHits(result)}</h2>
          <ul className="grid gap-2">
            {result.options
              .toSorted(
                (a, b) => Number(b.answer) - Number(a.answer) || b.voters.length - a.voters.length,
              )
              .map(({ label, answer, voters }) => (
                <li
                  key={label}
                  className={`rounded-xl border-2 px-3.5 py-2.5 ${answer ? 'border-accent' : 'border-line'}`}
                >
                  <span className="flex items-center gap-3">
                    <span className="grow font-semibold wrap-anywhere">{label}</span>
                    {answer && (
                      <span className="shrink-0 rounded-lg bg-accent px-2 py-0.5 text-sm font-semibold text-on-accent">
                        Resposta
                      </span>
                    )}
                  </span>
                  <span className="text-sm wrap-anywhere">
                    {voters.length > 0 ? names.format(voters) : 'Ninguém'}
                  </span>
                </li>
              ))}
          </ul>
        </>
      )}
      {result.apart.length > 0 && (
        <p className="mt-3 text-sm text-muted">
          Fora da conta: {result.apart.map(describeApart).join(' ')}
        </p>
      )}
    </div>
  );
}

function describeApart({ person, asked, said, vote }: ApartVote) {
  const role = asked && said ? 'perguntou e disse a frase' : asked ? 'perguntou' : 'disse a frase';
  return `${person}, que ${role}, votou em ${vote}.`;
}

/** Sem o ano, para quem já o mostra em outro lugar. */
export function describeDay({ date, yearOnly }: QuoteData) {
  return yearOnly ? 'em algum momento' : dayAndMonth.format(new Date(date));
}

export function yearOf({ date }: { date: string }) {
  return Number(date.slice(0, 4));
}

/** Como "2 de 3 acertaram", ou nada se ninguém tentou. */
export function describeHits({ right, total }: Result) {
  if (total === 0) {
    return '';
  }
  if (right === 0) {
    return 'Ninguém acertou';
  }
  return `${right} de ${total} ${right === 1 ? 'acertou' : 'acertaram'}`;
}
