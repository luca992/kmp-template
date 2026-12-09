// SQLite (https://sqlite.org/wasm) for SQLDelight's WebWorkerDriver. The database lives in the origin private file
// system, so it persists across reloads. Answers the driver's message protocol:
// https://github.com/sqldelight/sqldelight/tree/master/drivers/web-worker-driver
// sqlite3.mjs and sqlite3.wasm are the npm package @sqlite.org/sqlite-wasm 3.54.1-build1, dist/index.mjs and dist/sqlite3.wasm.
import sqlite3InitModule from "./sqlite3.mjs";

const databaseFileName = new URL(self.location.href).searchParams.get("database");

// Only one worker at a time can hold a storage pool's file handles. Each database gets its own pool, so apps served
// from one origin never contend, and the newest tab of an app takes its database over: it asks the holder to let go
// through a broadcast, then waits for the holder's lock. The older tab's requests fail from then on.
const poolName = `sqlite-${databaseFileName}`;
const otherTabs = new BroadcastChannel(poolName);
let releaseLock;
let released = false;

const database = sqlite3InitModule().then(async (sqlite3) => {
  otherTabs.postMessage("release");
  await new Promise((acquired) => {
    navigator.locks.request(poolName, () => {
      acquired();
      return new Promise((resolve) => (releaseLock = resolve));
    });
  });
  const pool = await sqlite3.installOpfsSAHPoolVfs({ name: poolName });
  return { pool, db: new pool.OpfsSAHPoolDb(`/${databaseFileName}`) };
});

otherTabs.onmessage = async ({ data }) => {
  if (data !== "release") return;
  const { pool, db } = await database;
  if (released) return;
  released = true;
  db.close();
  pool.pauseVfs();
  releaseLock();
};

const transactionStatements = {
  begin_transaction: "BEGIN TRANSACTION;",
  end_transaction: "END TRANSACTION;",
  rollback_transaction: "ROLLBACK TRANSACTION;",
};

self.onmessage = async ({ data: { id, action, sql, params } }) => {
  const statement = action === "exec" ? sql : transactionStatements[action];
  if (!statement) {
    postMessage({ id, error: `Unsupported action: ${action}` });
    return;
  }
  try {
    const { db } = await database;
    if (released) {
      postMessage({ id, error: "This app is open in a newer tab, which now holds its database. Reload to use it here." });
      return;
    }
    const values = db.exec({
      sql: statement,
      bind: params?.length ? params : undefined,
      rowMode: "array",
      returnValue: "resultRows",
    });
    postMessage({ id, results: { values } });
  } catch (error) {
    postMessage({ id, error: String(error?.message ?? error) });
  }
};
