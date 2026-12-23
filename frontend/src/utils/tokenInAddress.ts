export const tokenInAddress = (hash = window.location.hash) =>
  new URLSearchParams(hash.slice(1)).get('token') ?? '';

export const removeTokenFromAddress = () => {
  if (window.location.hash) {
    window.history.replaceState(window.history.state, '', window.location.pathname + window.location.search);
  }
};
