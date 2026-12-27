export const standalone = import.meta.env.VITE_STANDALONE === 'true';

export async function request(path, options) {
  if (standalone) {
    const { demoRequest } = await import('./demo-api.js');
    return demoRequest(path, options);
  }
  return fetch(path, options);
}
