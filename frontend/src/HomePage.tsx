import { useNavigate, useOutletContext } from 'react-router';
import { post } from './api';
import type { Me } from './Layout';
import { useAction } from './useAction';

const LOGOUT_FAILED = 'Não deu para sair agora. Tente de novo.';

export function HomePage() {
  const navigate = useNavigate();
  const me = useOutletContext<Me>();
  const { error, run } = useAction();

  async function logout() {
    const response = await post('/api/logout');
    if (!response.ok) {
      return LOGOUT_FAILED;
    }
    navigate('/entrar', { replace: true });
  }

  return (
    <>
      <div className="flex items-center justify-between gap-4">
        <h1 className="min-w-0 text-2xl font-bold break-words">Oi, {me.displayName}</h1>
        <button onClick={() => run(logout, LOGOUT_FAILED)} className="button-link">
          Sair
        </button>
      </div>
      <p role="alert" className="mt-4 empty:hidden">
        {error}
      </p>
    </>
  );
}
