const LOGIN_PATH = '/api/login';
const RETURN_KEY = 'voltar-para';

export async function get<T>(path: string): Promise<T> {
  return readJson(path, await send(path));
}

/** Para quem precisa tratar cada resposta. Se só o resultado importa, use `create`. */
export function post(path: string, body?: URLSearchParams): Promise<Response> {
  return change('POST', path, body);
}

export async function create<T>(path: string, body?: URLSearchParams): Promise<T> {
  return readJson(path, await post(path, body));
}

export async function remove(path: string): Promise<void> {
  const response = await change('DELETE', path);
  // Se já tinha sido apagado, o resultado é o mesmo.
  if (response.status !== 404) {
    requireOk(path, response);
  }
}

async function change(method: string, path: string, body?: URLSearchParams): Promise<Response> {
  return send(path, { method, headers: { 'X-XSRF-TOKEN': await csrfToken() }, body });
}

async function readJson<T>(path: string, response: Response): Promise<T> {
  requireOk(path, response);
  return response.json();
}

function requireOk(path: string, response: Response) {
  if (!response.ok) {
    throw new ResponseError(path, response.status);
  }
}

export class ResponseError extends Error {
  constructor(
    path: string,
    readonly status: number,
  ) {
    super(`${path} respondeu ${status}`);
  }
}

/** Onde a pessoa estava quando o site pediu para entrar. Só vale uma vez. */
export function takeReturnPath(): string {
  const path = sessionStorage.getItem(RETURN_KEY) ?? '/';
  sessionStorage.removeItem(RETURN_KEY);
  return path;
}

async function send(path: string, options?: RequestInit): Promise<Response> {
  const response = await fetch(path, options);
  // No login, 401 é usuário ou senha errados, e quem avisa é a tela. Nas outras rotas, a pessoa não está conectada.
  if (response.status === 401 && path !== LOGIN_PATH) {
    // Guardado no navegador, e não no endereço, para ninguém montar um link do site que leve a outro.
    sessionStorage.setItem(RETURN_KEY, window.location.pathname);
    window.location.assign('/entrar');
    // A página está sendo trocada: quem chamou fica esperando, em vez de mostrar um erro.
    return new Promise(() => {});
  }
  return response;
}

/** O servidor só aceita uma mudança que devolva, no cabeçalho, o valor deste cookie. */
async function csrfToken(): Promise<string> {
  if (!readCsrfCookie()) {
    await fetch('/api/csrf');
  }
  return readCsrfCookie() ?? '';
}

function readCsrfCookie(): string | undefined {
  return document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1];
}
