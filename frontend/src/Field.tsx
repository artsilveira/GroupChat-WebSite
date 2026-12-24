import {
  type ChangeEvent,
  type FocusEvent,
  type InputHTMLAttributes,
  type InvalidEvent,
  useId,
  useState,
} from 'react';

type Props = {
  label: string;
  hint?: string;
  /** Diz o que está errado no que a pessoa digitou, ou nada. */
  check?: (value: string) => string;
  /** Um erro que depende de outros campos. Quem decide quando aparece é o formulário. */
  problem?: string;
} & InputHTMLAttributes<HTMLInputElement>;

export function Field({ label, hint, check, problem, ...input }: Props) {
  const noteId = useId();
  const [ownError, setOwnError] = useState('');
  const error = ownError || problem;
  const note = error || hint;

  function change({ currentTarget: field }: ChangeEvent<HTMLInputElement>) {
    field.setCustomValidity(check?.(field.value) ?? '');
    // O aviso só acompanha a digitação depois de aparecer, para não reclamar de quem ainda está escrevendo.
    if (ownError) {
      setOwnError(field.validationMessage);
    }
  }

  function leave({ currentTarget: field }: FocusEvent<HTMLInputElement>) {
    if (field.value) {
      setOwnError(field.validationMessage);
    }
  }

  /** O navegador avisa aqui ao tentar enviar. O aviso abaixo do campo substitui o balão dele. */
  function refuse(event: InvalidEvent<HTMLInputElement>) {
    event.preventDefault();
    const field = event.currentTarget;
    setOwnError(field.validationMessage);
    if (field.form?.querySelector(':invalid') === field) {
      field.focus();
    }
  }

  return (
    <div className="grid gap-1.5">
      <label className="grid gap-1.5 font-medium">
        {label}
        <input
          required
          autoCapitalize="none"
          aria-invalid={Boolean(error)}
          aria-describedby={note && noteId}
          onChange={change}
          onBlur={leave}
          onInvalid={refuse}
          className={`rounded-xl border bg-surface px-3.5 py-3 font-normal ${error ? 'border-danger' : 'border-muted'}`}
          {...input}
        />
      </label>
      {note && (
        <p id={noteId} className={`text-sm ${error ? 'font-medium text-danger' : 'text-muted'}`}>
          {note}
        </p>
      )}
    </div>
  );
}
