'use strict';

const dns = require('node:dns').promises;
const net = require('node:net');

class UrlValidationError extends Error {
  constructor(message) {
    super(message);
    this.name = 'UrlValidationError';
  }
}

function isPrivateOrReservedIp(ip) {
  if (net.isIPv4(ip)) {
    const parts = ip.split('.').map(Number);
    const [a, b] = parts;
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 169 && b === 254) return true; // link-local / cloud metadata
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true; // carrier-grade NAT
    if (a >= 224) return true; // multicast & reserved
    return false;
  }

  if (net.isIPv6(ip)) {
    const lower = ip.toLowerCase();
    if (lower === '::1' || lower === '::') return true;
    if (lower.startsWith('fc') || lower.startsWith('fd')) return true; // ULA
    if (lower.startsWith('fe80:')) return true; // link-local
    if (lower.startsWith('ff')) return true; // multicast
    if (lower.startsWith('::ffff:')) {
      return isPrivateOrReservedIp(lower.slice(7));
    }
    return false;
  }

  return true;
}

async function validatePublicUrl(rawUrl, { allowLoopback = false } = {}) {
  if (typeof rawUrl !== 'string' || !rawUrl.trim()) {
    throw new UrlValidationError('Please enter a valid website URL.');
  }

  let candidate = rawUrl.trim();
  if (!/^https?:\/\//i.test(candidate)) {
    candidate = `https://${candidate}`;
  }

  let parsed;
  try {
    parsed = new URL(candidate);
  } catch {
    throw new UrlValidationError('Malformed URL. Example: https://example.com');
  }

  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new UrlValidationError('Only HTTP and HTTPS websites are permitted.');
  }

  if (parsed.username || parsed.password) {
    throw new UrlValidationError('URLs with embedded credentials are not allowed.');
  }

  const hostname = parsed.hostname.toLowerCase();
  if (!hostname) {
    throw new UrlValidationError('URL must contain a valid hostname.');
  }

  if (!allowLoopback && (hostname === 'localhost' || hostname.endsWith('.local'))) {
    throw new UrlValidationError('Scanning localhost or internal domains is blocked.');
  }

  if (net.isIP(hostname)) {
    if (!allowLoopback && isPrivateOrReservedIp(hostname)) {
      throw new UrlValidationError('Scanning private or reserved IP addresses is blocked.');
    }
  } else {
    let records;
    try {
      records = await dns.lookup(hostname, { all: true, verbatim: true });
    } catch {
      throw new UrlValidationError(`Unable to resolve hostname: ${hostname}`);
    }
    if (!records.length) {
      throw new UrlValidationError(`Hostname did not resolve to any IP: ${hostname}`);
    }
    if (!allowLoopback) {
      for (const rec of records) {
        if (isPrivateOrReservedIp(rec.address)) {
          throw new UrlValidationError('Target domain resolves to a private/internal IP address.');
        }
      }
    }
  }

  return parsed.toString();
}

module.exports = {
  UrlValidationError,
  isPrivateOrReservedIp,
  validatePublicUrl,
};
