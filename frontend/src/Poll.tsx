import { post } from './api';
import { useAction } from './useAction';

export type PollData = {
  id: string;
  kind: 'COMMON' | 'WHO_DESERVES' | 'WHO_SAID';
  question: string;
  /** A frase de "Quem disse isso?". */
  quote: string | null;
  /** A página da frase, que só existe depois de encerrada. */
  quoteId: string | null;
  author: string;
  mine: boolean;
  open: boolean;
  closesAt: string;
  votes: number;
  myOption: string | null;
  options: Option[];
  /** Quem guardou uma enquete comum na História. */
  keptBy: string | null;
  canUnkeep: boolean;
};

/** `votes` e `voters` são nulos quando a pessoa não pode ver. Quem decide é o servidor. */
type Option = { id: string; label: string; votes: number | null; voters: string[] | null };

type Props = {
  poll: PollData;
  /** Busca a enquete de novo. */
  onChange: () => Promise<void>;
  heading?: 'h1' | 'h3';
};

const VOTE_FAILED = 'Não deu para votar agora. Tente de novo.';

const day = new Intl.DateTimeFormat('pt-BR', { day: 'numeric', month: 'long' });
const names = new Intl.ListFormat('pt-BR');

/** A enquete, igual no Início e na página dela. */
export function Poll({ poll, onChange, heading: Heading = 'h1' }: Props) {
  const { running, error, run } = useAction();

  async function vote(option: string) {
    const response = await post(`/api/polls/${poll.id}/vote`, new URLSearchParams({ option }));
    if (![204, 400, 404, 409].includes(response.status)) {
      return VOTE_FAILED;
    }
    // Um voto recusado quer dizer que a enquete mudou. A tela mostra como ela está agora.
    await onChange();
    if (response.status === 409) {
      return 'A enquete já encerrou.';
    }
    if (response.status === 400) {
      return 'A enquete foi editada. Escolha de novo.';
    }
  }

  return (
    <article className="rounded-[20px] bg-surface p-5">
      <p className="text-muted">{poll.mine ? 'Você perguntou' : `${poll.author} perguntou`}</p>
      <Heading className="mt-1 mb-5 text-2xl leading-tight font-bold wrap-anywhere">
        {poll.question}
      </Heading>
      {poll.quote && (
        <blockquote className="-mt-2 mb-5 font-voice text-[1.7rem] leading-[1.18] font-medium text-balance wrap-anywhere whitespace-pre-line">
          “{poll.quote}”
        </blockquote>
      )}
      {poll.open ? (
        <div className="grid gap-2">
          {poll.options.map((option) => (
            <button
              key={option.id}
              aria-pressed={option.id === poll.myOption}
              disabled={running}
              onClick={() => run(() => vote(option.id), VOTE_FAILED)}
              className={`cursor-pointer text-left ${optionStyle(poll, option)}`}
              style={{ backgroundSize: share(poll, option) }}
            >
              <OptionContent poll={poll} option={option} />
            </button>
          ))}
        </div>
      ) : (
        <Result poll={poll} />
      )}
      <p role="alert" className="mt-4 font-medium empty:hidden">
        {error}
      </p>
      <p className="mt-4 text-sm text-muted">{describeState(poll)}</p>
    </article>
  );
}

function Result({ poll }: { poll: PollData }) {
  if (poll.options.some((option) => option.votes === null)) {
    const mine = poll.options.find((option) => option.id === poll.myOption);
    return (
      <>
        <p className="font-medium">Encerrada sem votos suficientes.</p>
        {mine && <p className="mt-1">Seu voto: {mine.label}</p>}
      </>
    );
  }
  return (
    <ul className="grid gap-2">
      {poll.options
        .toSorted((a, b) => b.votes! - a.votes!)
        // Em "Quem do grupo?", ninguém aparece com um zero ao lado do nome.
        .filter((option) => poll.kind === 'COMMON' || option.votes! > 0)
        .map((option) => (
          <li
            key={option.id}
            className={optionStyle(poll, option)}
            style={{ backgroundSize: share(poll, option) }}
          >
            <OptionContent poll={poll} option={option} />
          </li>
        ))}
    </ul>
  );
}

function OptionContent({ poll, option }: { poll: PollData; option: Option }) {
  const mark = option.id === poll.myOption && (
    <span className="shrink-0 rounded-lg bg-accent px-2 py-0.5 text-sm font-semibold text-on-accent">
      Seu voto
    </span>
  );
  // Vazio se ninguém votou nela ou se o voto é secreto.
  const voters = names.format(option.voters ?? []);
  return (
    <>
      <span className="flex items-center gap-3">
        <span className="grow font-semibold wrap-anywhere">{option.label}</span>
        {!voters && mark}
        {option.votes !== null && (
          <span className="shrink-0 text-sm">{countVotes(option.votes)}</span>
        )}
      </span>
      {/* O selo fica com os nomes para não quebrar o texto da opção, o que moveria a tela no toque. */}
      {voters && (
        <span className="mt-0.5 flex items-center gap-3 text-sm">
          <span className="grow py-0.5 wrap-anywhere">{voters}</span>
          {mark}
        </span>
      )}
    </>
  );
}

function optionStyle(poll: PollData, option: Option) {
  const chosen = option.id === poll.myOption;
  return `vote-bar rounded-xl border-2 px-3.5 py-2.5 ${chosen ? 'border-accent' : 'border-line'}`;
}

/** Quanto da opção a barra preenche. */
function share(poll: PollData, option: Option) {
  return `${option.votes ? (100 * option.votes) / poll.votes : 0}% 100%`;
}

function describeState(poll: PollData) {
  if (!poll.open) {
    return `${countVotes(poll.votes)}, encerrada em ${day.format(new Date(poll.closesAt))}`;
  }
  const state = `${countVotes(poll.votes)}, ${describeDeadline(poll.closesAt)}`;
  const notice = {
    COMMON: '',
    WHO_DESERVES: 'Voto secreto. ',
    WHO_SAID: 'Os votos aparecem no fim. ',
  };
  return notice[poll.kind] + state;
}

function describeDeadline(closesAt: string) {
  const hours = Math.ceil((Date.parse(closesAt) - Date.now()) / 3_600_000);
  if (hours <= 1) {
    return 'fecha em menos de 1 hora';
  }
  return hours <= 24 ? `fecha em ${hours} horas` : `fecha em ${Math.ceil(hours / 24)} dias`;
}

/** O resultado em uma linha, como "Duna, 4 votos". */
export function describeResult({ options }: PollData) {
  if (options.some((option) => option.votes === null)) {
    return 'Encerrada sem votos suficientes';
  }
  const most = Math.max(...options.map((option) => option.votes!));
  if (most === 0) {
    return 'Encerrada sem votos';
  }
  const winners = options.filter((option) => option.votes === most).map((option) => option.label);
  return `${names.format(winners)}, ${countVotes(most)}${winners.length > 1 ? ' cada' : ''}`;
}

function countVotes(votes: number) {
  return votes === 1 ? '1 voto' : `${votes} votos`;
}
