import { describe, expect, it } from 'vitest';
import { decryptPayloadString, encryptPayload, isEncryptedEnvelope } from './crypto';

const TEST_KEY = 'emVwdG8tZGV2LWFlcy0yNTYtZ2NtLWtleS0zMmJ5dGU=';

describe('AES-256-GCM payload crypto', () => {
  it('round-trips JSON payloads with unique IVs per encryption', async () => {
    const sample = { orderNumber: 'ZPT-101', total: '₹499.00', items: [1, 2, 3] };

    const firstRaw = await encryptPayload(sample, TEST_KEY);
    const secondRaw = await encryptPayload(sample, TEST_KEY);

    const first = JSON.parse(firstRaw) as unknown;
    const second = JSON.parse(secondRaw) as unknown;

    expect(isEncryptedEnvelope(first)).toBe(true);
    expect(isEncryptedEnvelope(second)).toBe(true);
    if (!isEncryptedEnvelope(first) || !isEncryptedEnvelope(second)) {
      throw new Error('Expected encrypted envelopes');
    }

    expect(first.payload).not.toBe(second.payload);
    expect(await decryptPayloadString(first.payload, TEST_KEY)).toEqual(sample);
    expect(await decryptPayloadString(second.payload, TEST_KEY)).toEqual(sample);
  });

  it('rejects tampered ciphertexts and invalid keys', async () => {
    const raw = await encryptPayload({ secret: 'value' }, TEST_KEY);
    const envelope = JSON.parse(raw) as { payload: string };
    const bytes = Uint8Array.from(atob(envelope.payload), (c) => c.charCodeAt(0));
    const lastIdx = bytes.length - 1;
    bytes[lastIdx] = (bytes[lastIdx] ?? 0) ^ 0xff;
    const tampered = btoa(String.fromCharCode(...bytes));

    await expect(decryptPayloadString(tampered, TEST_KEY)).rejects.toThrow();
    await expect(encryptPayload({ a: 1 }, 'c2hvcnQ=')).rejects.toThrow(/32 bytes/);
  });
});
