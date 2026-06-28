import Database from "better-sqlite3";

export interface ChatRow {
  jid: string;
  name: string | null;
  is_group: number;
  last_message_time: number | null;
}

export interface ContactRow {
  jid: string;
  name: string | null;
  notify: string | null;
  number: string | null;
}

export interface MessageRow {
  id: string;
  chat_jid: string;
  sender: string | null;
  sender_name: string | null;
  from_me: number;
  timestamp: number;
  text: string | null;
  media_type: string | null;
  raw: string | null;
}

/**
 * SQLite-backed store for chats, contacts, and message history. The MCP server
 * keeps this populated from the live WhatsApp connection so that read/search
 * tools can answer instantly without round-tripping to WhatsApp.
 */
export class Store {
  private db: Database.Database;

  constructor(path: string) {
    this.db = new Database(path);
    this.db.pragma("journal_mode = WAL");
    this.init();
  }

  private init() {
    this.db.exec(`
      CREATE TABLE IF NOT EXISTS chats (
        jid TEXT PRIMARY KEY,
        name TEXT,
        is_group INTEGER DEFAULT 0,
        last_message_time INTEGER
      );
      CREATE TABLE IF NOT EXISTS contacts (
        jid TEXT PRIMARY KEY,
        name TEXT,
        notify TEXT,
        number TEXT
      );
      CREATE TABLE IF NOT EXISTS messages (
        id TEXT NOT NULL,
        chat_jid TEXT NOT NULL,
        sender TEXT,
        sender_name TEXT,
        from_me INTEGER DEFAULT 0,
        timestamp INTEGER,
        text TEXT,
        media_type TEXT,
        raw TEXT,
        PRIMARY KEY (id, chat_jid)
      );
      CREATE INDEX IF NOT EXISTS idx_messages_chat ON messages(chat_jid, timestamp DESC);
      CREATE INDEX IF NOT EXISTS idx_messages_ts ON messages(timestamp DESC);
    `);
  }

  upsertChat(chat: { jid: string; name?: string | null; isGroup?: boolean; lastMessageTime?: number | null }) {
    this.db
      .prepare(
        `INSERT INTO chats (jid, name, is_group, last_message_time)
         VALUES (@jid, @name, @is_group, @last_message_time)
         ON CONFLICT(jid) DO UPDATE SET
           name = COALESCE(excluded.name, chats.name),
           is_group = excluded.is_group,
           last_message_time = MAX(COALESCE(excluded.last_message_time, 0), COALESCE(chats.last_message_time, 0))`,
      )
      .run({
        jid: chat.jid,
        name: chat.name ?? null,
        is_group: chat.isGroup ? 1 : 0,
        last_message_time: chat.lastMessageTime ?? null,
      });
  }

  upsertContact(contact: { jid: string; name?: string | null; notify?: string | null; number?: string | null }) {
    this.db
      .prepare(
        `INSERT INTO contacts (jid, name, notify, number)
         VALUES (@jid, @name, @notify, @number)
         ON CONFLICT(jid) DO UPDATE SET
           name = COALESCE(excluded.name, contacts.name),
           notify = COALESCE(excluded.notify, contacts.notify),
           number = COALESCE(excluded.number, contacts.number)`,
      )
      .run({
        jid: contact.jid,
        name: contact.name ?? null,
        notify: contact.notify ?? null,
        number: contact.number ?? null,
      });
  }

  insertMessage(msg: MessageRow) {
    this.db
      .prepare(
        `INSERT INTO messages (id, chat_jid, sender, sender_name, from_me, timestamp, text, media_type, raw)
         VALUES (@id, @chat_jid, @sender, @sender_name, @from_me, @timestamp, @text, @media_type, @raw)
         ON CONFLICT(id, chat_jid) DO UPDATE SET
           text = COALESCE(excluded.text, messages.text),
           media_type = COALESCE(excluded.media_type, messages.media_type),
           raw = COALESCE(excluded.raw, messages.raw)`,
      )
      .run(msg);
  }

  getChats(opts: { limit: number; query?: string; onlyGroups?: boolean }): ChatRow[] {
    const clauses: string[] = [];
    const params: Record<string, unknown> = { limit: opts.limit };
    if (opts.query) {
      clauses.push("name LIKE @query");
      params.query = `%${opts.query}%`;
    }
    if (opts.onlyGroups) clauses.push("is_group = 1");
    const where = clauses.length ? `WHERE ${clauses.join(" AND ")}` : "";
    return this.db
      .prepare(
        `SELECT * FROM chats ${where}
         ORDER BY last_message_time DESC NULLS LAST LIMIT @limit`,
      )
      .all(params) as ChatRow[];
  }

  getMessages(opts: { chatJid: string; limit: number; before?: number }): MessageRow[] {
    const params: Record<string, unknown> = { chat: opts.chatJid, limit: opts.limit };
    let beforeClause = "";
    if (opts.before) {
      beforeClause = "AND timestamp < @before";
      params.before = opts.before;
    }
    const rows = this.db
      .prepare(
        `SELECT * FROM messages
         WHERE chat_jid = @chat ${beforeClause}
         ORDER BY timestamp DESC LIMIT @limit`,
      )
      .all(params) as MessageRow[];
    return rows.reverse(); // chronological order for display
  }

  searchMessages(opts: { query: string; limit: number; chatJid?: string }): MessageRow[] {
    const params: Record<string, unknown> = { query: `%${opts.query}%`, limit: opts.limit };
    let chatClause = "";
    if (opts.chatJid) {
      chatClause = "AND chat_jid = @chat";
      params.chat = opts.chatJid;
    }
    return this.db
      .prepare(
        `SELECT * FROM messages
         WHERE text LIKE @query ${chatClause}
         ORDER BY timestamp DESC LIMIT @limit`,
      )
      .all(params) as MessageRow[];
  }

  searchContacts(opts: { query: string; limit: number }): ContactRow[] {
    const q = `%${opts.query}%`;
    return this.db
      .prepare(
        `SELECT * FROM contacts
         WHERE name LIKE @q OR notify LIKE @q OR number LIKE @q OR jid LIKE @q
         ORDER BY COALESCE(name, notify, number) LIMIT @limit`,
      )
      .all({ q, limit: opts.limit }) as ContactRow[];
  }

  /** Find chats/contacts whose display name matches, for recipient resolution. */
  findByName(query: string): Array<{ jid: string; name: string | null; kind: "contact" | "chat" }> {
    const q = `%${query}%`;
    const contacts = this.db
      .prepare(`SELECT jid, COALESCE(name, notify) AS name FROM contacts WHERE name LIKE @q OR notify LIKE @q`)
      .all({ q }) as Array<{ jid: string; name: string | null }>;
    const chats = this.db
      .prepare(`SELECT jid, name FROM chats WHERE name LIKE @q`)
      .all({ q }) as Array<{ jid: string; name: string | null }>;
    const seen = new Set<string>();
    const out: Array<{ jid: string; name: string | null; kind: "contact" | "chat" }> = [];
    for (const c of contacts) {
      if (seen.has(c.jid)) continue;
      seen.add(c.jid);
      out.push({ ...c, kind: "contact" });
    }
    for (const c of chats) {
      if (seen.has(c.jid)) continue;
      seen.add(c.jid);
      out.push({ ...c, kind: "chat" });
    }
    return out;
  }

  getMessageRaw(chatJid: string, id: string): MessageRow | undefined {
    return this.db
      .prepare(`SELECT * FROM messages WHERE chat_jid = @chat AND id = @id`)
      .get({ chat: chatJid, id }) as MessageRow | undefined;
  }

  chatName(jid: string): string | null {
    const chat = this.db.prepare(`SELECT name FROM chats WHERE jid = @jid`).get({ jid }) as
      | { name: string | null }
      | undefined;
    if (chat?.name) return chat.name;
    const contact = this.db.prepare(`SELECT COALESCE(name, notify) AS name FROM contacts WHERE jid = @jid`).get({ jid }) as
      | { name: string | null }
      | undefined;
    return contact?.name ?? null;
  }
}
