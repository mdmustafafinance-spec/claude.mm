import fs from "node:fs";
import path from "node:path";
import { z } from "zod";
import type { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";

import { WhatsAppClient } from "./whatsapp.js";
import { Store, type MessageRow } from "./store.js";
import { MEDIA_DIR } from "./config.js";

function text(s: string) {
  return { content: [{ type: "text" as const, text: s }] };
}

function iso(unixSeconds: number | null): string {
  if (!unixSeconds) return "";
  return new Date(unixSeconds * 1000).toISOString();
}

function formatMessage(m: MessageRow, store: Store): string {
  const who = m.from_me ? "me" : m.sender_name || store.chatName(m.sender ?? "") || m.sender || "unknown";
  const media = m.media_type ? `[${m.media_type}] ` : "";
  return `${iso(m.timestamp)} | ${who} | ${media}${m.text ?? ""} (id: ${m.id})`;
}

const EXT_BY_TYPE: Record<string, string> = {
  image: "jpg",
  video: "mp4",
  audio: "ogg",
  document: "bin",
  sticker: "webp",
};

const TYPE_BY_EXT: Record<string, "image" | "video" | "audio" | "document"> = {
  jpg: "image", jpeg: "image", png: "image", gif: "image", webp: "image",
  mp4: "video", mov: "video", mkv: "video",
  mp3: "audio", ogg: "audio", m4a: "audio", opus: "audio", wav: "audio",
};

const MIME_BY_EXT: Record<string, string> = {
  pdf: "application/pdf", doc: "application/msword", docx: "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
  xls: "application/vnd.ms-excel", xlsx: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
  mp3: "audio/mpeg", ogg: "audio/ogg", m4a: "audio/mp4", opus: "audio/ogg", wav: "audio/wav",
};

export function registerTools(server: McpServer, client: WhatsAppClient, store: Store) {
  server.tool(
    "get_status",
    "Check the WhatsApp connection status. Call this first if other tools report that WhatsApp is not connected.",
    {},
    async () => {
      const lines = [`Connection state: ${client.state}`];
      if (client.selfJid) lines.push(`Logged in as: ${client.selfJid}`);
      if (client.state === "qr") {
        lines.push("Not linked yet. Run `npm run login` in a terminal to scan the QR code, then restart the MCP server.");
      }
      return text(lines.join("\n"));
    },
  );

  server.tool(
    "list_chats",
    "List recent WhatsApp chats (most recently active first). Optionally filter by name or restrict to groups.",
    {
      limit: z.number().int().min(1).max(200).default(30).describe("Max chats to return"),
      query: z.string().optional().describe("Filter chats whose name contains this text"),
      only_groups: z.boolean().default(false).describe("Only return group chats"),
    },
    async ({ limit, query, only_groups }) => {
      const chats = store.getChats({ limit, query, onlyGroups: only_groups });
      if (chats.length === 0) return text("No chats found. The server only sees chats received while it is running, plus recent history synced at login.");
      const lines = chats.map(
        (c) => `${c.is_group ? "[group] " : ""}${c.name || "(no name)"} | ${c.jid} | last: ${iso(c.last_message_time)}`,
      );
      return text(lines.join("\n"));
    },
  );

  server.tool(
    "get_messages",
    "Get recent messages from a specific chat. The chat can be a contact/group name, a phone number, or a JID.",
    {
      chat: z.string().describe("Contact/group name, phone number, or JID"),
      limit: z.number().int().min(1).max(200).default(30).describe("Max messages to return"),
      before: z.number().int().optional().describe("Only messages before this unix timestamp (for paging)"),
    },
    async ({ chat, limit, before }) => {
      const resolved = await client.resolveRecipient(chat);
      if (resolved.error) return text(resolved.error);
      if (resolved.candidates) {
        return text(`"${chat}" is ambiguous. Candidates:\n` + resolved.candidates.map((c) => `- ${c.name || "(no name)"} → ${c.jid}`).join("\n"));
      }
      const msgs = store.getMessages({ chatJid: resolved.jid!, limit, before });
      if (msgs.length === 0) return text("No stored messages for this chat yet.");
      return text(msgs.map((m) => formatMessage(m, store)).join("\n"));
    },
  );

  server.tool(
    "search_messages",
    "Full-text search across stored message history. Optionally scope to one chat.",
    {
      query: z.string().describe("Text to search for"),
      limit: z.number().int().min(1).max(200).default(30).describe("Max results"),
      chat: z.string().optional().describe("Restrict to this contact/group name, number, or JID"),
    },
    async ({ query, limit, chat }) => {
      let chatJid: string | undefined;
      if (chat) {
        const resolved = await client.resolveRecipient(chat);
        if (resolved.error) return text(resolved.error);
        if (resolved.candidates) {
          return text(`"${chat}" is ambiguous. Candidates:\n` + resolved.candidates.map((c) => `- ${c.name || "(no name)"} → ${c.jid}`).join("\n"));
        }
        chatJid = resolved.jid;
      }
      const msgs = store.searchMessages({ query, limit, chatJid });
      if (msgs.length === 0) return text(`No messages matching "${query}".`);
      return text(
        msgs.map((m) => `${store.chatName(m.chat_jid) || m.chat_jid} :: ${formatMessage(m, store)}`).join("\n"),
      );
    },
  );

  server.tool(
    "search_contacts",
    "Search your WhatsApp contacts by name, push name, or number.",
    {
      query: z.string().describe("Text to search for in contact name or number"),
      limit: z.number().int().min(1).max(100).default(20).describe("Max results"),
    },
    async ({ query, limit }) => {
      const contacts = store.searchContacts({ query, limit });
      if (contacts.length === 0) return text(`No contacts matching "${query}".`);
      return text(
        contacts.map((c) => `${c.name || c.notify || "(no name)"} | ${c.number || ""} | ${c.jid}`).join("\n"),
      );
    },
  );

  server.tool(
    "list_groups",
    "List all WhatsApp groups you participate in (fetched live from WhatsApp).",
    {},
    async () => {
      const groups = await client.listGroups();
      if (groups.length === 0) return text("You are not in any groups.");
      return text(
        groups
          .sort((a, b) => b.size - a.size)
          .map((g) => `${g.subject} | ${g.size} members | ${g.jid}`)
          .join("\n"),
      );
    },
  );

  server.tool(
    "get_group_participants",
    "Get the participant list and metadata for a group.",
    {
      group: z.string().describe("Group name or JID"),
    },
    async ({ group }) => {
      const resolved = await client.resolveRecipient(group);
      if (resolved.error) return text(resolved.error);
      if (resolved.candidates) {
        return text(`"${group}" is ambiguous. Candidates:\n` + resolved.candidates.map((c) => `- ${c.name || "(no name)"} → ${c.jid}`).join("\n"));
      }
      if (!resolved.jid!.endsWith("@g.us")) return text(`"${group}" does not resolve to a group.`);
      const meta = await client.getGroupParticipants(resolved.jid!);
      const lines = [
        `Group: ${meta.subject}`,
        meta.description ? `Description: ${meta.description}` : "",
        `Participants (${meta.participants.length}):`,
        ...meta.participants.map((p) => `- ${p.jid}${p.admin ? ` (${p.admin})` : ""}`),
      ].filter(Boolean);
      return text(lines.join("\n"));
    },
  );

  server.tool(
    "send_message",
    "Send a WhatsApp text message to a contact, group, phone number, or JID.",
    {
      recipient: z.string().describe("Contact/group name, phone number (with country code), or JID"),
      message: z.string().describe("The text message to send"),
    },
    async ({ recipient, message }) => {
      const resolved = await client.resolveRecipient(recipient);
      if (resolved.error) return text(resolved.error);
      if (resolved.candidates) {
        return text(
          `"${recipient}" is ambiguous — not sending. Re-run with a specific JID:\n` +
            resolved.candidates.map((c) => `- ${c.name || "(no name)"} → ${c.jid}`).join("\n"),
        );
      }
      await client.sendText(resolved.jid!, message);
      return text(`Sent to ${store.chatName(resolved.jid!) || resolved.jid}.`);
    },
  );

  server.tool(
    "send_media",
    "Send an image, video, audio, or document from a local file path to a contact, group, or number.",
    {
      recipient: z.string().describe("Contact/group name, phone number, or JID"),
      file_path: z.string().describe("Absolute path to the local file to send"),
      caption: z.string().optional().describe("Optional caption (image/video/document only)"),
      voice_note: z.boolean().default(false).describe("For audio: send as a push-to-talk voice note"),
    },
    async ({ recipient, file_path, caption, voice_note }) => {
      if (!fs.existsSync(file_path)) return text(`File not found: ${file_path}`);
      const resolved = await client.resolveRecipient(recipient);
      if (resolved.error) return text(resolved.error);
      if (resolved.candidates) {
        return text(
          `"${recipient}" is ambiguous — not sending. Candidates:\n` +
            resolved.candidates.map((c) => `- ${c.name || "(no name)"} → ${c.jid}`).join("\n"),
        );
      }
      const ext = path.extname(file_path).slice(1).toLowerCase();
      const type = TYPE_BY_EXT[ext] || "document";
      const buffer = fs.readFileSync(file_path);
      await client.sendMedia(resolved.jid!, {
        type,
        buffer,
        caption,
        mimetype: MIME_BY_EXT[ext],
        fileName: path.basename(file_path),
        voiceNote: voice_note,
      });
      return text(`Sent ${type} (${path.basename(file_path)}) to ${store.chatName(resolved.jid!) || resolved.jid}.`);
    },
  );

  server.tool(
    "download_media",
    "Download the media attached to a stored message and save it to disk. Returns the saved file path.",
    {
      chat: z.string().describe("Contact/group name, phone number, or JID the message is in"),
      message_id: z.string().describe("The message id (shown in get_messages / search_messages output)"),
    },
    async ({ chat, message_id }) => {
      const resolved = await client.resolveRecipient(chat);
      if (resolved.error) return text(resolved.error);
      if (resolved.candidates) {
        return text(`"${chat}" is ambiguous. Candidates:\n` + resolved.candidates.map((c) => `- ${c.name || "(no name)"} → ${c.jid}`).join("\n"));
      }
      const { buffer, type } = await client.downloadMedia(resolved.jid!, message_id);
      const ext = EXT_BY_TYPE[type] || "bin";
      const out = path.join(MEDIA_DIR, `${message_id}.${ext}`);
      fs.writeFileSync(out, buffer);
      return text(`Saved ${type} (${buffer.length} bytes) to ${out}`);
    },
  );
}
