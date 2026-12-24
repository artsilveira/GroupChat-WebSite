import { post, remove } from './api';
import { useAction } from './useAction';

const REACTIONS = {
  LIKE: ['👍', 'Curtir'],
  LOVE: ['❤️', 'Amei'],
  CARE: ['🥰', 'Força'],
  HAHA: ['😂', 'Haha'],
  WOW: ['😮', 'Uau'],
  SAD: ['😢', 'Triste'],
  ANGRY: ['😡', 'Grr'],
} as const;

export type ReactionKind = keyof typeof REACTIONS;

type Props = {
  /** O endereço do que recebe as reações, como `/api/quotes/ID`. */
  path: string;
  reactions: { kind: ReactionKind; people: string[] }[];
  mine: ReactionKind | null;
  /** Busca as reações de novo. */
  onChange: () => Promise<void>;
};

const FAILED = 'Não deu para reagir agora. Tente de novo.';

const names = new Intl.ListFormat('pt-BR');

export function Reactions({ path, reactions, mine, onChange }: Props) {
  const { running, error, run } = useAction();

  /** Tocar na própria reação tira. O pedido diz como deve ficar, então um toque repetido não desfaz o primeiro. */
  async function react(kind: ReactionKind) {
    if (kind === mine) {
      await remove(`${path}/reaction`);
    } else {
      const response = await post(`${path}/reaction`, new URLSearchParams({ kind }));
      // Se o conteúdo já foi apagado, buscar de novo mostra isso.
      if (!response.ok && response.status !== 404) {
        return FAILED;
      }
    }
    await onChange();
  }

  return (
    <div>
      <div role="group" aria-label="Reagir" className="grid grid-cols-7 gap-1">
        {(Object.keys(REACTIONS) as ReactionKind[]).map((kind) => {
          const [emoji, name] = REACTIONS[kind];
          return (
            <button
              key={kind}
              aria-label={name}
              aria-pressed={kind === mine}
              disabled={running}
              onClick={() => run(() => react(kind), FAILED)}
              className="grid h-11 cursor-pointer place-items-center rounded-xl border-2 border-transparent text-2xl leading-none aria-pressed:border-accent aria-pressed:bg-bar"
            >
              {emoji}
            </button>
          );
        })}
      </div>
      <p role="alert" className="mt-2 font-medium empty:hidden">
        {error}
      </p>
      {reactions.length > 0 && (
        <ul className="mt-3 grid gap-1 text-sm">
          {reactions.map(({ kind, people }) => {
            const [emoji, name] = REACTIONS[kind];
            return (
              <li key={kind} className="flex gap-2 wrap-anywhere">
                <span role="img" aria-label={name}>
                  {emoji}
                </span>
                <span className="min-w-0">{names.format(people)}</span>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}
