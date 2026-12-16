export interface Passage {
  text: string;
  reference: string;
}

// Add more only from trusted sources. Never type scripture from memory.
export const PASSAGES: readonly Passage[] = [
  {
    text: 'Keep thy heart with all diligence; for out of it are the issues of life.',
    reference: 'Proverbs 4:23 (KJV)',
  },
];

export const BLOCKED_DOMAINS: readonly string[] = ['example.com'];
export const UPSTREAM_DNS = '1.1.1.3';

export const CHALLENGE_CHARSET = 'abcdefghjkmnpqrstuvwxyz23456789';
export const CHALLENGE_LENGTH = 50;

export interface DnsCheckResult {
  host: string;
  status: 'blocked' | 'forwarded';
  rcode: 'NXDOMAIN (0x8183)' | 'NOERROR (0x8180)';
  detail: string;
  timestamp: string;
}

export function pickRandomPassage(): Passage {
  const index = Math.floor(Math.random() * PASSAGES.length);
  return PASSAGES[index];
}

export function generateImpulseCode(): string {
  let code = '';
  for (let i = 0; i < CHALLENGE_LENGTH; i += 1) {
    const idx = Math.floor(Math.random() * CHALLENGE_CHARSET.length);
    code += CHALLENGE_CHARSET[idx];
  }
  return code;
}

export function normalizeHost(rawInput: string): string {
  const trimmed = rawInput.trim().toLowerCase();
  if (!trimmed) return '';

  const withoutProtocol = trimmed.replace(/^[a-z]+:\/\//, '');
  const hostPort = withoutProtocol.split('/')[0].split('?')[0].split('#')[0];
  const hostOnly = hostPort.split(':')[0];
  return hostOnly.replace(/\.+$/, '');
}

export function isHostBlocked(
  host: string,
  blocked: readonly string[] = BLOCKED_DOMAINS,
): boolean {
  if (!host) return false;
  return blocked.some(
    (domain) => host === domain || host.endsWith(`.${domain}`),
  );
}

export async function checkDomainFilter(
  rawInput: string,
  protectionOn: boolean,
): Promise<DnsCheckResult> {
  const host = normalizeHost(rawInput);
  const timestamp = new Date().toLocaleTimeString([], {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });

  if (protectionOn && isHostBlocked(host)) {
    return {
      host,
      status: 'blocked',
      rcode: 'NXDOMAIN (0x8183)',
      detail: `Blocked locally. "${host}" returned no such domain.`,
      timestamp,
    };
  }

  let resolvedAddress = '';
  try {
    const controller = new AbortController();
    const timer = window.setTimeout(() => controller.abort(), 2500);
    const response = await fetch(
      `https://family.cloudflare-dns.com/dns-query?name=${encodeURIComponent(host)}&type=A`,
      {
        headers: { Accept: 'application/dns-json' },
        signal: controller.signal,
      },
    );
    window.clearTimeout(timer);
    if (response.ok) {
      const data = (await response.json()) as {
        Answer?: Array<{ data?: string; type?: number }>;
      };
      const firstA = data.Answer?.find((entry) => entry.type === 1)?.data;
      if (firstA) {
        resolvedAddress = ` (${firstA})`;
      }
    }
  } catch {
    // Upstream lookup unavailable in sandboxed or offline environments; preserve filter result.
  }

  return {
    host,
    status: 'forwarded',
    rcode: 'NOERROR (0x8180)',
    detail: protectionOn
      ? `Forwarded to ${UPSTREAM_DNS} (Cloudflare family DNS)${resolvedAddress}.`
      : `Protection is off. Resolved normally via ${UPSTREAM_DNS}${resolvedAddress}.`,
    timestamp,
  };
}
