import type { proto } from "@whiskeysockets/baileys";

type WAMessageContent = proto.IMessage | null | undefined;

/**
 * WhatsApp wraps "real" message content inside ephemeral / view-once / caption
 * envelopes. Peel those away so callers see the underlying content directly.
 */
export function unwrapMessage(message: WAMessageContent): WAMessageContent {
  if (!message) return message;
  if (message.ephemeralMessage) return unwrapMessage(message.ephemeralMessage.message);
  if (message.viewOnceMessage) return unwrapMessage(message.viewOnceMessage.message);
  if (message.viewOnceMessageV2) return unwrapMessage(message.viewOnceMessageV2.message);
  if (message.viewOnceMessageV2Extension)
    return unwrapMessage(message.viewOnceMessageV2Extension.message);
  if (message.documentWithCaptionMessage)
    return unwrapMessage(message.documentWithCaptionMessage.message);
  return message;
}

/** Best-effort extraction of human-readable text from a message. */
export function extractText(raw: WAMessageContent): string {
  const m = unwrapMessage(raw);
  if (!m) return "";
  return (
    m.conversation ||
    m.extendedTextMessage?.text ||
    m.imageMessage?.caption ||
    m.videoMessage?.caption ||
    m.documentMessage?.caption ||
    m.buttonsResponseMessage?.selectedDisplayText ||
    m.listResponseMessage?.title ||
    m.templateButtonReplyMessage?.selectedDisplayText ||
    ""
  );
}

/** Returns the media kind of a message, or null if it carries no media. */
export function mediaType(raw: WAMessageContent): string | null {
  const m = unwrapMessage(raw);
  if (!m) return null;
  if (m.imageMessage) return "image";
  if (m.videoMessage) return "video";
  if (m.audioMessage) return "audio";
  if (m.documentMessage) return "document";
  if (m.stickerMessage) return "sticker";
  return null;
}
