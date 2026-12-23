import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router';
import { get, post } from './api';

type Me = { displayName: string; admin: boolean };

export function HomePage() {
  const navigate = useNavigate();
  const [me, setMe] = useState<Me>();
  const [error, setError] = useState('');

  useEffect(() => {
    get<Me>('/api/me')
      .then(setMe)
      .catch(() => setError('Não deu para carregar a página. Recarregue para tentar de novo.'));
  }, []);

  async function logout() {
    setError('');
    const loggedOut = await post('/api/logout').then(
      (response) => response.ok,
      () => false,
    );
    if (loggedOut) {
      navigate('/entrar', { replace: true });
    } else {
      setError('Não deu para sair agora. Tente de novo.');
    }
  }

  return (
    <main className="mx-auto max-w-sm px-5 pt-7 pb-10">
      {me && (
        <div className="flex items-center justify-between gap-4">
          <h1 className="text-2xl font-bold">Oi, {me.displayName}</h1>
          <button
            onClick={logout}
            className="cursor-pointer py-2 font-semibold underline decoration-muted underline-offset-4"
          >
            Sair
          </button>
        </div>
      )}
      <p role="alert" className="mt-4 empty:hidden">
        {error}
      </p>
    </main>
  );
}
