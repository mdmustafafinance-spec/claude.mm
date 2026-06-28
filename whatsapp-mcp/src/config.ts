import os from "node:os";
import path from "node:path";
import fs from "node:fs";

/** Root directory for all persistent runtime data. */
export const DATA_DIR =
  process.env.WHATSAPP_MCP_DATA_DIR || path.join(os.homedir(), ".whatsapp-mcp");

/** Baileys multi-file auth state (the linked-device credentials). */
export const AUTH_DIR = path.join(DATA_DIR, "auth");

/** SQLite database of chats, contacts, and message history. */
export const DB_PATH = path.join(DATA_DIR, "store.db");

/** Where downloaded media is written. */
export const MEDIA_DIR = path.join(DATA_DIR, "media");

export const LOG_LEVEL = process.env.LOG_LEVEL || "error";

// Make sure the directories exist before anything tries to use them.
for (const dir of [DATA_DIR, AUTH_DIR, MEDIA_DIR]) {
  fs.mkdirSync(dir, { recursive: true });
}
