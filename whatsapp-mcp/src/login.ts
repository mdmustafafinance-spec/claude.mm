// Standalone login helper. Run `npm run login`, scan the QR code with WhatsApp
// (Settings → Linked Devices → Link a Device), and the credentials are saved to
// the auth folder. After that the MCP server connects silently using them.
//
// This is a normal terminal program (not the MCP stdio server), so printing the
// QR code and status to the console is fine here.
import { DB_PATH } from "./config.js";
import { Store } from "./store.js";
import { WhatsAppClient } from "./whatsapp.js";

async function main() {
  const store = new Store(DB_PATH);
  const client = new WhatsAppClient(store, { printQr: true });
  await client.start();

  console.error("Waiting for you to scan the QR code...");
  await client.ready;
  console.error(`\n✅ Linked successfully as ${client.selfJid}. You can press Ctrl+C now.`);

  // Give Baileys a moment to flush the latest credentials, then exit.
  setTimeout(() => process.exit(0), 3000);
}

main().catch((err) => {
  console.error("Login failed:", err);
  process.exit(1);
});
