function handler(event) {
  const request = event.request;
  const host = request.headers.host.value;
  if (host.startsWith('www.')) {
    return {
      statusCode: 301,
      statusDescription: 'Moved Permanently',
      headers: { location: { value: 'https://' + host.slice(4) + request.uri } }
    };
  }
  if (!request.uri.includes('.')) {
    request.uri = '/index.html';
  }
  return request;
}
