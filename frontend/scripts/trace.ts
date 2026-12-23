import { existsSync, mkdtempSync, readdirSync, readFileSync, realpathSync, rmSync } from 'node:fs';
import { SourceMap } from 'node:module';
import { tmpdir } from 'node:os';
import { join, relative, resolve } from 'node:path';

const frontend = resolve(import.meta.dirname, '..');

const positions = process.argv.slice(2).map((text) => {
  const [, file, line, column] = /^([\w-]+\.js):(\d+):(\d+)$/.exec(text) ?? [];
  return { text, file, line: Number(line), column: Number(column) };
});

const trace = async () => {
  if (positions.length === 0 || positions.some(({ file }) => file === undefined)) {
    throw new Error('Usage: npm run trace -- index-AbCd1234.js:78:48668');
  }
  process.env.NODE_ENV = 'production';
  const { build } = await import('vite');
  const folder = realpathSync(mkdtempSync(join(tmpdir(), 'taskmentor-trace-')));
  try {
    await build({ root: frontend, logLevel: 'error', build: { outDir: folder, emptyOutDir: true, sourcemap: 'hidden' } });
    const assets = join(folder, 'assets');
    return positions.map(({ text, file, line, column }) => {
      const map = join(assets, `${file}.map`);
      if (!existsSync(map)) {
        const built = readdirSync(assets).filter((name) => name.endsWith('.js')).join(', ');
        throw new Error(`This code builds ${built}, not ${file}.\n`
          + 'Check out the version named in the report, run npm ci, and try again.');
      }
      const entry = new SourceMap(JSON.parse(readFileSync(map, 'utf8'))).findEntry(line - 1, column - 1);
      if (!('originalSource' in entry)) return `${text}  (no matching line)`;
      return `${text}  ${relative(frontend, resolve(assets, entry.originalSource))}:${entry.originalLine + 1}`;
    });
  } finally {
    rmSync(folder, { recursive: true, force: true });
  }
};

try {
  console.log((await trace()).join('\n'));
} catch (error) {
  console.error(error instanceof Error ? error.message : error);
  process.exitCode = 1;
}
