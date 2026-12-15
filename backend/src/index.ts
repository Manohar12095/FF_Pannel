import { loadConfig, loadDotEnvIfPresent } from './config.js';
import { systemClock } from './clock.js';
import { createApp } from './app.js';
import { openDatabase } from './db/database.js';
import { SqliteRepository } from './db/repository.js';

loadDotEnvIfPresent();

let config;
try {
  config = loadConfig();
} catch (error) {
  console.error(`[startup] ${error instanceof Error ? error.message : 'invalid configuration'}`);
  process.exit(1);
}

const db = openDatabase(config.databasePath);
const repo = new SqliteRepository(db);
const app = createApp({ config, repo, clock: systemClock });

const server = app.listen(config.port, () => {
  console.log(`[drip] license API listening on :${config.port} (${config.nodeEnv})`);
  console.log(`[drip] admin dashboard: http://localhost:${config.port}/admin`);
});

function shutdown(signal: string): void {
  console.log(`[drip] ${signal} received, shutting down`);
  server.close(() => {
    try {
      db.close();
    } catch {
      // ignore
    }
    process.exit(0);
  });
  setTimeout(() => process.exit(1), 5000).unref();
}

process.on('SIGINT', () => shutdown('SIGINT'));
process.on('SIGTERM', () => shutdown('SIGTERM'));
