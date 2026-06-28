import pino from "pino";
import { LOG_LEVEL } from "./config.js";

// IMPORTANT: an MCP stdio server speaks JSON-RPC over stdout. Anything written
// to stdout that isn't a protocol message corrupts the stream, so every log
// line MUST go to stderr (file descriptor 2). Baileys also expects a
// pino-compatible logger with a `.child()` method, which this provides.
export const logger = pino(
  { level: LOG_LEVEL },
  pino.destination(2),
);
