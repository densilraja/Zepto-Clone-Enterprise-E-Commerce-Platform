/** Header exchanged when HTTP JSON bodies are AES-256-GCM encrypted. */
export const ENCRYPTED_HEADER = 'X-Payload-Encrypted';

/** Header identifying the active AES key version for zero-downtime key rotation. */
export const KEY_ID_HEADER = 'X-Key-Id';

/** Returns the active encryption key version id (defaults to `v1`). */
export function getEncryptionKeyId(): string {
  return (import.meta.env.VITE_PAYLOAD_ENCRYPTION_KEY_ID as string | undefined)?.trim() || 'v1';
}

const IV_BYTES = 12;
const KEY_BYTES = 32;
const MIN_DECODED_BYTES = IV_BYTES + 16;

interface EncryptionOverride {
  enabled: boolean;
  key: string;
}

let testOverride: EncryptionOverride | null = null;
const keyCache = new Map<string, CryptoKey>();

/**
 * Overrides encryption configuration at runtime (used by automated tests).
 * Pass {@code null} to restore environment defaults.
 */
export function setEncryptionOverride(override: EncryptionOverride | null): void {
  testOverride = override;
}

/** Returns the active Base64 AES-256 key from override or Vite env. */
function getConfiguredKey(): string {
  if (testOverride !== null) {
    return testOverride.key;
  }
  return (import.meta.env.VITE_PAYLOAD_ENCRYPTION_KEY as string | undefined)?.trim() ?? '';
}

/** Whether AES-256-GCM payload encryption is enabled for API traffic. */
export function isEncryptionEnabled(): boolean {
  if (testOverride !== null) {
    return testOverride.enabled && testOverride.key.length > 0;
  }
  const flag = (import.meta.env.VITE_PAYLOAD_ENCRYPTION_ENABLED as string | undefined)?.trim();
  return flag === 'true' && getConfiguredKey().length > 0;
}

/** Decodes a Base64 string into a Uint8Array. */
function fromBase64(base64: string): Uint8Array<ArrayBuffer> {
  const binary = atob(base64.trim());
  const buffer = new ArrayBuffer(binary.length);
  const bytes = new Uint8Array(buffer);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

/** Encodes a Uint8Array into a Base64 string. */
function toBase64(bytes: Uint8Array): string {
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
}

/** Imports and caches a 256-bit AES-GCM CryptoKey. */
async function importAesKey(keyBase64: string): Promise<CryptoKey> {
  const trimmed = keyBase64.trim();
  const cached = keyCache.get(trimmed);
  if (cached) {
    return cached;
  }
  const keyBytes = fromBase64(trimmed);
  if (keyBytes.length !== KEY_BYTES) {
    throw new Error('Payload encryption key must decode to exactly 32 bytes (256 bits)');
  }
  const cryptoKey = await globalThis.crypto.subtle.importKey(
    'raw',
    keyBytes,
    { name: 'AES-GCM' },
    false,
    ['encrypt', 'decrypt'],
  );
  keyCache.set(trimmed, cryptoKey);
  return cryptoKey;
}

/** Type guard for an encrypted `{ payload: string }` envelope. */
export function isEncryptedEnvelope(value: unknown): value is { payload: string } {
  return (
    typeof value === 'object' &&
    value !== null &&
    'payload' in value &&
    typeof value.payload === 'string' &&
    Object.keys(value).length === 1
  );
}

/**
 * Encrypts a JSON-serializable value into `{"payload":"<base64(iv || ciphertext || tag)>"}`.
 */
export async function encryptPayload(data: unknown, keyBase64?: string): Promise<string> {
  const key = await importAesKey(keyBase64 ?? getConfiguredKey());
  const iv = new Uint8Array(new ArrayBuffer(IV_BYTES));
  globalThis.crypto.getRandomValues(iv);
  const encoded = new TextEncoder().encode(JSON.stringify(data));
  const encryptedBuffer = await globalThis.crypto.subtle.encrypt(
    { name: 'AES-GCM', iv },
    key,
    encoded,
  );
  const cipherBytes = new Uint8Array(encryptedBuffer);
  const combined = new Uint8Array(IV_BYTES + cipherBytes.length);
  combined.set(iv, 0);
  combined.set(cipherBytes, IV_BYTES);
  return JSON.stringify({ payload: toBase64(combined) });
}

/**
 * Decrypts a Base64 AES-256-GCM string (`iv || ciphertext || tag`) and parses the resulting JSON.
 */
export async function decryptPayloadString(
  base64Payload: string,
  keyBase64?: string,
): Promise<unknown> {
  const key = await importAesKey(keyBase64 ?? getConfiguredKey());
  const combined = fromBase64(base64Payload);
  if (combined.length < MIN_DECODED_BYTES) {
    throw new Error('Encrypted payload is truncated or invalid');
  }
  const iv = combined.slice(0, IV_BYTES);
  const cipherBytes = combined.slice(IV_BYTES);
  const plainBuffer = await globalThis.crypto.subtle.decrypt(
    { name: 'AES-GCM', iv },
    key,
    cipherBytes,
  );
  const plaintext = new TextDecoder().decode(plainBuffer);
  return JSON.parse(plaintext) as unknown;
}
