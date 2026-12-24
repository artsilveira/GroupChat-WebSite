import { ShareLink } from './ShareLink';

/** Um link recém-criado. O servidor não guarda o código, então esta é a única chance de enviar. */
export function NewLink({ name, token }: { name: string; token: string }) {
  const url = `${window.location.origin}/acesso#${token}`;

  return (
    <section aria-label={`Link de ${name}`} className="grid gap-3 rounded-[20px] bg-surface p-4">
      <h3 className="font-semibold break-words">Link de {name}</h3>
      <p className="text-sm break-all text-muted">{url}</p>
      <ShareLink url={url} />
      <p className="text-sm">Vale por 7 dias e uma vez só. Este link não aparece de novo.</p>
    </section>
  );
}
