import { copyFileSync, mkdirSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';

const root = resolve(import.meta.dirname, '..');
const target = join(root, 'dist', 'db');
mkdirSync(target, { recursive: true });
copyFileSync(join(root, 'src', 'db', 'schema.sql'), join(target, 'schema.sql'));
console.log(`copied schema.sql -> ${dirname(join(target, 'schema.sql'))}`);
