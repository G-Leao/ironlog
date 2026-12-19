export const notify = (context: string) =>
  window.dispatchEvent(new CustomEvent('ironlog:message', { detail: context }))
