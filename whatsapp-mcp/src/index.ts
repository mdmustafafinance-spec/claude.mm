#!/usr/bin/env node
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";

import { DB_PATH } from "./config.js";
import { logger } from "./logger.js";
import { Store } from "./store.js";
import { WhatsAppClient } from "./whatsapp.js";
import { registerTools } from "./tools.js";

async function main() {
  const store = new Store(DB_PATH);
  const client = new WhatsAppClient(store);

  // Connect to WhatsApp in the background. The MCP server starts serving
  // immediately; tools that need the live socket check the connection state
  // and return a helpful message until it is open.
  client.start().catch((err) => logger.error(err, "failed to start WhatsApp client"));

  const server = new McpServer({ name: "whatsapp-mcp", version: "0.1.0" });
  registerTools(server, client, store);

  const transport = new StdioServerTransport();
  await server.connect(transport);
  logger.info("whatsapp-mcp server ready on stdio");
}

main().catch((err) => {
  logger.error(err, "fatal");
  process.exit(1);
});
