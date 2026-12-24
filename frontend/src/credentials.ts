/*
 * As mesmas regras do servidor (PasswordRule e AccessLinkService), para dizer o que falta antes de enviar.
 * Quem decide é o servidor. Sem erro, o resultado é vazio.
 */

export function checkPassword(password: string) {
  const missing = 12 - password.length;
  if (missing > 0) {
    const amount = missing === 1 ? 'Falta 1 caractere' : `Faltam ${missing} caracteres`;
    return `Senha curta demais. ${amount} para o mínimo de 12.`;
  }
  // O limite é em bytes, e uma letra com acento ocupa dois.
  if (new TextEncoder().encode(password).length > 72) {
    return 'Senha longa demais. O máximo é 72 caracteres, e letra com acento conta como duas.';
  }
  return '';
}

export function checkUsername(typed: string) {
  const username = typed.trim();
  const refused = username.match(/[^A-Za-z0-9._-]/u)?.[0];
  if (refused) {
    return refused.trim()
      ? `O usuário não pode ter “${refused}”. Use letras sem acento, números, ponto, hífen ou sublinhado.`
      : 'O usuário não pode ter espaço. Use ponto, hífen ou sublinhado no lugar.';
  }
  if (username.length < 2) {
    return 'Usuário curto demais. Use pelo menos 2 caracteres.';
  }
  if (username.length > 30) {
    return `Usuário longo demais. O máximo é 30 caracteres, e esse tem ${username.length}.`;
  }
  return '';
}
