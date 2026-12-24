import { useEffect, useState } from 'react';
import { get } from './api';
import { LOAD_FAILED } from './Layout';
import { Line, Lines } from './Lines';
import { describeResult, type PollData } from './Poll';
import { describeDay, describeHits, type QuoteData, yearOf } from './Quote';

/** Uma frase ou uma enquete, nunca as duas. */
export type Item =
  { date: string; quote: QuoteData; poll: null } | { date: string; quote: null; poll: PollData };

export function HistoryPage() {
  const [items, setItems] = useState<Item[]>();
  const [error, setError] = useState('');

  useEffect(() => {
    get<Item[]>('/api/history')
      .then(setItems)
      .catch(() => setError(LOAD_FAILED));
  }, []);

  // O servidor já manda na ordem certa.
  const years = [...new Set(items?.map(yearOf))];

  return (
    <>
      <h1 className="text-2xl font-bold">História</h1>
      <p role="alert" className="mt-4 empty:hidden">
        {error}
      </p>
      {items?.length === 0 && (
        <p className="mt-4 text-muted">
          As frases guardadas e os resultados das enquetes ficam aqui.
        </p>
      )}
      {years.map((year) => (
        <section key={year} className="mt-8">
          <h2 className="mb-1 text-lg font-semibold">{year}</h2>
          <Lines>
            {items!
              .filter((item) => yearOf(item) === year)
              .map(({ quote, poll }) =>
                quote ? (
                  <Line key={quote.id} to={`/frases/${quote.id}`} quote={quote.text}>
                    {quote.saidBy}, {describeDay(quote)}
                    {quote.result && quote.result.total > 0 && `. ${describeHits(quote.result)}`}
                  </Line>
                ) : (
                  <Line key={poll.id} to={`/enquetes/${poll.id}`} title={poll.question}>
                    {describeResult(poll)}
                  </Line>
                ),
              )}
          </Lines>
        </section>
      ))}
    </>
  );
}
