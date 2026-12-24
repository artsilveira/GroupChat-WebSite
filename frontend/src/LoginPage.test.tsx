// @vitest-environment jsdom
import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { afterEach, beforeEach, expect, type Mock, test, vi } from 'vitest';
import { App } from './App';

const POLL = '/enquetes/0b5a0f0e-3f43-4c7e-9d0b-6a1f8f0c2d11';

let root: Root;
/** As respostas de `/api/login`, em ordem. */
let logins: number[];
let loggedIn: boolean;
let requests: string[];
/** Trocar de página, que o jsdom não faz. */
let assign: Mock;

beforeEach(() => {
  vi.stubGlobal('IS_REACT_ACT_ENVIRONMENT', true);
  document.cookie = 'XSRF-TOKEN=teste';
  document.body.innerHTML = '<div id="root"></div>';
  sessionStorage.clear();
  root = createRoot(document.getElementById('root')!);
  logins = [];
  loggedIn = false;
  requests = [];
  assign = vi.fn();
  vi.stubGlobal('location', {
    origin: document.location.origin,
    get pathname() {
      return document.location.pathname;
    },
    assign,
  });
  vi.stubGlobal('fetch', async (path: string) => {
    requests.push(path);
    if (path === '/api/login') {
      const status = logins.shift();
      loggedIn = status === 204;
      return new Response(null, { status });
    }
    // Conectada, a pessoa recebe qualquer coisa que não seja 401. O conteúdo da página não importa aqui.
    return new Response(null, { status: loggedIn ? 500 : 401 });
  });
});

afterEach(async () => {
  await act(() => root.unmount());
  vi.unstubAllGlobals();
});

test('withoutASessionThePollIsRemembered', async () => {
  await open(POLL);

  expect(assign.mock.calls).toEqual([['/entrar']]);
  expect(sessionStorage.length).toBe(1);

  // O navegador troca de página, e a pessoa entra.
  logins = [204];
  await open('/entrar');
  await login();
  expect(currentPath()).toBe(POLL);
  expect(sessionStorage.length).toBe(0);
});

test('wrongPasswordStaysOnTheLoginPage', async () => {
  await open(POLL);
  await open('/entrar');
  assign.mockClear();
  requests = [];
  logins = [401, 204];

  await login();

  expect(currentPath()).toBe('/entrar');
  expect(document.body.textContent).toContain('Usuário ou senha incorretos.');
  expect(requests).toEqual(['/api/login']);
  expect(assign).not.toHaveBeenCalled();
  expect(sessionStorage.length).toBe(1);

  await login();

  expect(currentPath()).toBe(POLL);
});

/** Abre um endereço do zero, como o navegador. */
async function open(path: string) {
  await act(() => root.unmount());
  history.replaceState(null, '', path);
  root = createRoot(document.getElementById('root')!);
  await act(async () => root.render(<App />));
}

async function login() {
  const form = document.querySelector('form')!;
  form.querySelector<HTMLInputElement>('[name=username]')!.value = 'bia';
  form.querySelector<HTMLInputElement>('[name=password]')!.value = 'uma frase qualquer';
  await act(async () => form.querySelector('button')!.click());
}

function currentPath() {
  return document.location.pathname;
}
