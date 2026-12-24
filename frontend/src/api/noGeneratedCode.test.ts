import { test } from 'node:test';
import assert from 'node:assert/strict';

test('reading replies never generates code, which the security policy blocks', async () => {
  const original = globalThis.Function;
  let generated = 0;
  globalThis.Function = new Proxy(original, {
    construct: (target, args) => {
      generated++;
      return Reflect.construct(target, args);
    }
  });
  try {
    const { AuthResponseSchema } = await import('./schemas.ts');
    AuthResponseSchema.safeParse({});
  } finally {
    globalThis.Function = original;
  }
  assert.equal(generated, 0);
});
