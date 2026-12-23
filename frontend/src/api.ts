const LOGIN_PATH = '/api/login';

export async function get<T>(path: string): Promise<T> {
  const response = await send(path);
  if (!response.ok) {
    throw new Error(`${path} respondeu ${response.status}`);
  }
  return response.json();
}

export async function post(path: string, body?: URLSearchParams): Promise<Response> {
  return send(path, {
    method: 'POST',
    headers: { 'X-XSRF-TOKEN': await csrfToken() },
    body,
  });
}

async function send(path: string, options?: RequestInit): Promise<Response> {
  const response = await fetch(path, options);
  if (response.status === 401 && path !== LOGIN_PATH) {
    window.location.assign('/entrar');
    // A página está sendo trocada: quem chamou fica esperando, em vez de mostrar um erro.
    return new Promise(() => {});
  }
  return response;
}

/** O servidor só aceita um POST que devolva, no cabeçalho, o valor deste cookie. */
async function csrfToken(): Promise<string> {
  if (!readCsrfCookie()) {
    await fetch('/api/csrf');
  }
  return readCsrfCookie() ?? '';
}

function readCsrfCookie(): string | undefined {
  return document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1];
}
