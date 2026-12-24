import { Line, Lines } from './Lines';

export function CreatePage() {
  return (
    <>
      <h1 className="mb-4 text-2xl font-bold">Criar</h1>
      <Lines>
        <Line to="/frases/nova" title="Frase">
          Algo que alguém do grupo disse.
        </Line>
        <Line to="/enquetes/nova" title="Enquete">
          Uma pergunta para o grupo votar.
        </Line>
      </Lines>
    </>
  );
}
