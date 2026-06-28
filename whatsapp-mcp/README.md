# whatsapp-mcp

A personal **WhatsApp MCP server** — connect your own WhatsApp account to any
MCP client (Claude Desktop, Claude Code, etc.) so an AI assistant can read,
search, and send your WhatsApp messages.

Built in TypeScript on top of [Baileys](https://github.com/WhiskeySockets/Baileys)
(a pure-WebSocket WhatsApp Web multi-device client — no browser required) and the
official [`@modelcontextprotocol/sdk`](https://github.com/modelcontextprotocol/typescript-sdk).

> ⚠️ **Personal use.** This links your real WhatsApp account as a companion
> device, the same way WhatsApp Web does. It is an unofficial client. Use it on
> your own account, at your own risk. Don't use it for bulk/automated messaging —
> that can get your number banned.

## Capabilities

| Tool | What it does |
|------|--------------|
| `get_status` | Connection / login status |
| `list_chats` | Recent chats (filter by name, groups only) |
| `get_messages` | Recent messages from a chat |
| `search_messages` | Full-text search across stored history |
| `search_contacts` | Find contacts by name / number |
| `list_groups` | All groups you're in (live) |
| `get_group_participants` | Group members & metadata |
| `send_message` | Send a text message |
| `send_media` | Send image / video / audio / document from a file path |
| `download_media` | Save media from a received message to disk |

Recipients can be given as a **contact/group name**, a **phone number** (with
country code), or a raw **JID**. When a name is ambiguous, send tools refuse and
list the candidates instead of guessing.

## Requirements

- Node.js ≥ 20
- A phone with WhatsApp installed (to link the device via QR code)

## Install

```bash
cd whatsapp-mcp
npm install
npm run build
```

## Link your account (one time)

```bash
npm run login
```

Scan the QR code that appears with **WhatsApp → Settings → Linked Devices →
Link a Device**. Credentials are saved to the data directory (default
`~/.whatsapp-mcp/auth`). After linking you can stop the script (Ctrl+C).

You only repeat this if you log out or delete the auth folder.

## Connect it to an MCP client

### Claude Desktop

Add to `claude_desktop_config.json`
(macOS: `~/Library/Application Support/Claude/claude_desktop_config.json`):

```json
{
  "mcpServers": {
    "whatsapp": {
      "command": "node",
      "args": ["/absolute/path/to/whatsapp-mcp/dist/index.js"]
    }
  }
}
```

### Claude Code

```bash
claude mcp add whatsapp -- node /absolute/path/to/whatsapp-mcp/dist/index.js
```

Restart the client. Try: *"List my recent WhatsApp chats"* or *"Send a WhatsApp
message to Alice saying I'm running 10 minutes late."*

## Configuration

Environment variables (see `.env.example`):

| Variable | Default | Purpose |
|----------|---------|---------|
| `WHATSAPP_MCP_DATA_DIR` | `~/.whatsapp-mcp` | Auth, message DB, downloaded media |
| `LOG_LEVEL` | `error` | `silent`/`error`/`warn`/`info`/`debug` (logs go to stderr) |

## How it works

- The server keeps a live Baileys connection and streams incoming chats,
  contacts, and messages into a local **SQLite** database (`store.db`).
- Read/search tools answer from SQLite; send/group tools use the live socket.
- **History scope:** the server only records messages it sees **while running**,
  plus the recent history WhatsApp syncs at login. It is not a full backup of
  your entire message history.
- Media bytes aren't stored in the DB — `download_media` re-decrypts a message's
  media on demand and writes it to the media directory.

## Privacy & security

- Everything runs locally. No data is sent anywhere except to WhatsApp itself.
- The `auth/` folder **is a live login to your WhatsApp account** — treat it like
  a password. It is git-ignored; never commit or share it.
- The message database is unencrypted on disk; protect the data directory with
  normal filesystem permissions.

## Project layout

```
src/
  config.ts     Paths & env config
  logger.ts     pino logger (stderr only — never pollutes MCP stdout)
  store.ts      SQLite store (chats / contacts / messages)
  messages.ts   Extract text & media type from Baileys messages
  whatsapp.ts   Baileys connection, event→store plumbing, send/resolve
  tools.ts      MCP tool definitions
  index.ts      MCP stdio server entry point
  login.ts      Standalone QR-login helper
```

## License

MIT
