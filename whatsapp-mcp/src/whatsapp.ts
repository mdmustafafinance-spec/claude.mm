import makeWASocket, {
  useMultiFileAuthState,
  fetchLatestBaileysVersion,
  downloadMediaMessage,
  DisconnectReason,
  isJidGroup,
  jidNormalizedUser,
  type WASocket,
  type proto,
} from "@whiskeysockets/baileys";
import { Boom } from "@hapi/boom";
import qrcode from "qrcode-terminal";

import { AUTH_DIR } from "./config.js";
import { logger } from "./logger.js";
import { Store } from "./store.js";
import { extractText, mediaType } from "./messages.js";

export type ConnectionState = "connecting" | "open" | "close" | "qr";

export interface ResolveResult {
  jid?: string;
  candidates?: Array<{ jid: string; name: string | null }>;
  error?: string;
}

interface ClientOptions {
  /** Print the login QR code to stdout. Only the standalone login script does this. */
  printQr?: boolean;
}

export class WhatsAppClient {
  private sock: WASocket | undefined;
  private store: Store;
  private printQr: boolean;

  state: ConnectionState = "connecting";
  latestQr: string | undefined;
  selfJid: string | undefined;

  private readyResolve!: () => void;
  /** Resolves once the connection is fully open. */
  readonly ready: Promise<void>;

  constructor(store: Store, opts: ClientOptions = {}) {
    this.store = store;
    this.printQr = opts.printQr ?? false;
    this.ready = new Promise((resolve) => {
      this.readyResolve = resolve;
    });
  }

  async start(): Promise<void> {
    const { state, saveCreds } = await useMultiFileAuthState(AUTH_DIR);
    const { version } = await fetchLatestBaileysVersion();

    const sock = makeWASocket({
      version,
      auth: state,
      logger,
      printQRInTerminal: false,
      markOnlineOnConnect: false,
      syncFullHistory: false,
    });
    this.sock = sock;

    sock.ev.on("creds.update", saveCreds);
    sock.ev.on("connection.update", (update) => this.onConnectionUpdate(update));
    sock.ev.on("messaging-history.set", (h) => this.onHistorySet(h));
    sock.ev.on("messages.upsert", (m) => this.onMessagesUpsert(m));
    sock.ev.on("contacts.upsert", (c) => this.onContacts(c));
    sock.ev.on("contacts.update", (c) => this.onContacts(c));
    sock.ev.on("chats.upsert", (c) => this.onChats(c));
  }

  private onConnectionUpdate(update: Partial<{ connection: string; lastDisconnect: any; qr: string }>) {
    const { connection, lastDisconnect, qr } = update;

    if (qr) {
      this.state = "qr";
      this.latestQr = qr;
      if (this.printQr) {
        // Standalone login script: render a scannable QR to the terminal.
        qrcode.generate(qr, { small: true });
        console.error("\nScan the QR code above with WhatsApp → Settings → Linked Devices → Link a Device.\n");
      } else {
        logger.warn("WhatsApp is not linked yet. Run `npm run login` to scan the QR code.");
      }
    }

    if (connection === "open") {
      this.state = "open";
      this.latestQr = undefined;
      this.selfJid = this.sock?.user?.id ? jidNormalizedUser(this.sock.user.id) : undefined;
      logger.info("WhatsApp connection open");
      this.readyResolve();
    } else if (connection === "connecting") {
      this.state = "connecting";
    } else if (connection === "close") {
      this.state = "close";
      const statusCode = (lastDisconnect?.error as Boom)?.output?.statusCode;
      const loggedOut = statusCode === DisconnectReason.loggedOut;
      logger.warn({ statusCode, loggedOut }, "WhatsApp connection closed");
      if (!loggedOut) {
        // Transient drop — reconnect. Baileys recommends recreating the socket.
        setTimeout(() => this.start().catch((e) => logger.error(e, "reconnect failed")), 2000);
      } else {
        logger.error("Logged out. Delete the auth folder and run `npm run login` again.");
      }
    }
  }

  // ---- Event → store plumbing -------------------------------------------

  private onHistorySet(h: { chats: any[]; contacts: any[]; messages: proto.IWebMessageInfo[] }) {
    for (const chat of h.chats ?? []) this.storeChat(chat);
    for (const contact of h.contacts ?? []) this.storeContact(contact);
    for (const msg of h.messages ?? []) this.storeMessage(msg);
  }

  private onMessagesUpsert(m: { messages: proto.IWebMessageInfo[]; type: string }) {
    for (const msg of m.messages) this.storeMessage(msg);
  }

  private onContacts(contacts: any[]) {
    for (const c of contacts) this.storeContact(c);
  }

  private onChats(chats: any[]) {
    for (const c of chats) this.storeChat(c);
  }

  private storeChat(chat: any) {
    if (!chat?.id) return;
    this.store.upsertChat({
      jid: chat.id,
      name: chat.name || chat.subject || null,
      isGroup: isJidGroup(chat.id) ?? false,
      lastMessageTime: chat.conversationTimestamp ? Number(chat.conversationTimestamp) : null,
    });
  }

  private storeContact(contact: any) {
    if (!contact?.id) return;
    const number = contact.id.endsWith("@s.whatsapp.net") ? contact.id.split("@")[0] : null;
    this.store.upsertContact({
      jid: contact.id,
      name: contact.name || null,
      notify: contact.notify || contact.verifiedName || null,
      number,
    });
  }

  private storeMessage(msg: proto.IWebMessageInfo) {
    const chatJid = msg.key?.remoteJid;
    const id = msg.key?.id;
    if (!chatJid || !id || !msg.message) return;

    const fromMe = msg.key.fromMe ? 1 : 0;
    const isGroup = isJidGroup(chatJid) ?? false;
    const sender = fromMe ? this.selfJid ?? null : isGroup ? msg.key.participant ?? null : chatJid;
    const ts = msg.messageTimestamp ? Number(msg.messageTimestamp) : Math.floor(Date.now() / 1000);
    const media = mediaType(msg.message);

    this.store.upsertChat({
      jid: chatJid,
      name: isGroup ? undefined : msg.pushName || undefined,
      isGroup,
      lastMessageTime: ts,
    });

    this.store.insertMessage({
      id,
      chat_jid: chatJid,
      sender,
      sender_name: msg.pushName ?? null,
      from_me: fromMe,
      timestamp: ts,
      text: extractText(msg.message) || null,
      media_type: media,
      // Keep the raw proto only for media messages, so download_media can
      // re-decrypt them later without bloating the DB for plain text.
      raw: media ? JSON.stringify({ key: msg.key, message: msg.message }) : null,
    });
  }

  // ---- Recipient resolution ---------------------------------------------

  /**
   * Resolve a free-form recipient (JID, phone number, or contact/chat name)
   * to a single WhatsApp JID. Returns candidates when a name is ambiguous so
   * the caller never silently sends to the wrong person.
   */
  async resolveRecipient(query: string): Promise<ResolveResult> {
    const trimmed = query.trim();

    // Already a JID.
    if (trimmed.includes("@s.whatsapp.net") || trimmed.includes("@g.us")) {
      return { jid: trimmed };
    }

    // Phone-number-like input.
    const digits = trimmed.replace(/[^\d]/g, "");
    if (digits.length >= 7 && /^[\d +()-]+$/.test(trimmed)) {
      if (!this.sock) return { error: "Not connected to WhatsApp." };
      try {
        const results = await this.sock.onWhatsApp(digits);
        const hit = results?.find((r) => r.exists);
        if (hit) return { jid: hit.jid };
        return { error: `The number ${digits} is not registered on WhatsApp.` };
      } catch (e) {
        return { error: `Failed to verify number: ${String(e)}` };
      }
    }

    // Name lookup against stored contacts/chats.
    const matches = this.store.findByName(trimmed);
    if (matches.length === 0) {
      return { error: `No contact or chat found matching "${trimmed}". Try a phone number or run list_chats / search_contacts first.` };
    }
    if (matches.length === 1) {
      return { jid: matches[0].jid };
    }
    return { candidates: matches.slice(0, 10).map((m) => ({ jid: m.jid, name: m.name })) };
  }

  // ---- Actions ----------------------------------------------------------

  private requireSock(): WASocket {
    if (!this.sock || this.state !== "open") {
      throw new Error(
        `WhatsApp is not connected (state: ${this.state}). If you have never linked, run \`npm run login\`.`,
      );
    }
    return this.sock;
  }

  async sendText(jid: string, text: string) {
    const sock = this.requireSock();
    return sock.sendMessage(jid, { text });
  }

  async sendMedia(jid: string, opts: { type: "image" | "video" | "audio" | "document"; buffer: Buffer; caption?: string; mimetype?: string; fileName?: string; voiceNote?: boolean }) {
    const sock = this.requireSock();
    switch (opts.type) {
      case "image":
        return sock.sendMessage(jid, { image: opts.buffer, caption: opts.caption });
      case "video":
        return sock.sendMessage(jid, { video: opts.buffer, caption: opts.caption });
      case "audio":
        return sock.sendMessage(jid, {
          audio: opts.buffer,
          mimetype: opts.mimetype || "audio/mp4",
          ptt: opts.voiceNote ?? false,
        });
      case "document":
        return sock.sendMessage(jid, {
          document: opts.buffer,
          mimetype: opts.mimetype || "application/octet-stream",
          fileName: opts.fileName || "file",
          caption: opts.caption,
        });
    }
  }

  async listGroups() {
    const sock = this.requireSock();
    const groups = await sock.groupFetchAllParticipating();
    return Object.values(groups).map((g) => {
      this.store.upsertChat({ jid: g.id, name: g.subject, isGroup: true });
      return {
        jid: g.id,
        subject: g.subject,
        size: g.participants?.length ?? 0,
        owner: g.owner ?? null,
        description: g.desc ?? null,
      };
    });
  }

  async getGroupParticipants(jid: string) {
    const sock = this.requireSock();
    const meta = await sock.groupMetadata(jid);
    return {
      jid: meta.id,
      subject: meta.subject,
      description: meta.desc ?? null,
      participants: meta.participants.map((p) => ({
        jid: p.id,
        admin: p.admin ?? null,
      })),
    };
  }

  async downloadMedia(chatJid: string, messageId: string): Promise<{ buffer: Buffer; type: string }> {
    const row = this.store.getMessageRaw(chatJid, messageId);
    if (!row) throw new Error(`Message ${messageId} not found in chat ${chatJid}.`);
    if (!row.raw) throw new Error(`Message ${messageId} has no downloadable media.`);
    const sock = this.requireSock();
    const full = JSON.parse(row.raw) as proto.IWebMessageInfo;
    const buffer = (await downloadMediaMessage(
      full,
      "buffer",
      {},
      { logger, reuploadRequest: sock.updateMediaMessage },
    )) as Buffer;
    return { buffer, type: row.media_type || "media" };
  }
}
