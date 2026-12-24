import {
  type ChangeEvent,
  type FocusEvent,
  type InputHTMLAttributes,
  type InvalidEvent,
  type TextareaHTMLAttributes,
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
  /** Para textos com mais de uma linha. */
  multiline?: boolean;
} & InputHTMLAttributes<Control>;

type Control = HTMLInputElement | HTMLTextAreaElement;

export function Field({ label, hint, check, problem, multiline, className = '', ...input }: Props) {
  const noteId = useId();
  const [ownError, setOwnError] = useState('');
  const error = ownError || problem;
  const note = error || hint;

  function change({ currentTarget: field }: ChangeEvent<Control>) {
    field.setCustomValidity(check?.(field.value) ?? '');
    // O aviso só acompanha a digitação depois de aparecer, para não reclamar de quem ainda está escrevendo.
    if (ownError) {
      setOwnError(field.validationMessage);
    }
  }

  function leave({ currentTarget: field }: FocusEvent<Control>) {
    if (field.value) {
      setOwnError(field.validationMessage);
    }
  }

  /** O navegador avisa aqui ao tentar enviar. O aviso abaixo do campo substitui o balão dele. */
  function refuse(event: InvalidEvent<Control>) {
    event.preventDefault();
    const field = event.currentTarget;
    setOwnError(field.validationMessage);
    if (field.form?.querySelector(':invalid') === field) {
      field.focus();
    }
  }

  const attributes = {
    required: true,
    autoCapitalize: 'none',
    'aria-invalid': Boolean(error),
    'aria-describedby': note && noteId,
    onChange: change,
    onBlur: leave,
    onInvalid: refuse,
    className: `rounded-xl border bg-surface px-3.5 py-3 font-normal ${error ? 'border-danger' : 'border-muted'} ${className}`,
    ...input,
  };

  return (
    <div className="grid gap-1.5">
      <label className="grid gap-1.5 font-medium">
        {label}
        {multiline ? (
          <textarea rows={3} {...(attributes as TextareaHTMLAttributes<HTMLTextAreaElement>)} />
        ) : (
          <input {...attributes} />
        )}
      </label>
      {note && (
        <p id={noteId} className={`text-sm ${error ? 'font-medium text-danger' : 'text-muted'}`}>
          {note}
        </p>
      )}
    </div>
  );
}

/** Para usar em `check`: avisa quando o texto passa do limite, sem contar os espaços das pontas. */
export function checkText(value: string, max: number, name: string) {
  const { length } = value.trim();
  return length > max ? `${name}: o máximo é ${max} caracteres, e aqui tem ${length}.` : '';
}
