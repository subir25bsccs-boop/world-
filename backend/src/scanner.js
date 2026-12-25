'use strict';

const crypto = require('node:crypto');
const fs = require('node:fs');
const net = require('node:net');
const path = require('node:path');
const { isPrivateOrReservedIp } = require('./security');

function mapSeverity(impact) {
  switch ((impact || '').toLowerCase()) {
    case 'critical':
      return 'critical';
    case 'serious':
      return 'serious';
    case 'moderate':
      return 'moderate';
    case 'minor':
      return 'minor';
    default:
      return 'moderate';
  }
}

function mapCategory(ruleId) {
  const id = (ruleId || '').toLowerCase();
  if (id.includes('image-alt') || id.includes('alt')) return 'alt_text';
  if (id.includes('contrast')) return 'contrast';
  if (id.includes('label') || id.includes('select-name') || id.includes('input-')) return 'form';
  if (id.includes('tabindex') || id.includes('focus') || id.includes('keyboard')) return 'keyboard';
  return 'aria';
}

function extractWcag(tags = []) {
  for (const tag of tags) {
    const m = /^wcag(\d)(\d)(\d+)$/i.exec(tag);
    if (m) return `${m[1]}.${m[2]}.${m[3]}`;
  }
  return '4.1.2';
}

function buildFixSuggestion(ruleId, htmlSnippet) {
  const snippet = htmlSnippet || '';
  const id = (ruleId || '').toLowerCase();

  if (id.includes('image-alt')) {
    return {
      solution: 'Add a concise, descriptive alt attribute to informative images, or alt="" for purely decorative images.',
      correctedCode: snippet.includes('<img')
        ? snippet.replace(/<img\b/i, '<img alt="Describe the image content"')
        : '<img src="example.png" alt="Describe the image content" />',
    };
  }
  if (id.includes('color-contrast')) {
    return {
      solution: 'Increase foreground/background contrast to at least 4.5:1 for normal text (3:1 for large text) under WCAG 2.2 AA.',
      correctedCode: '.accessible-text {\n  color: #F8FAFC;\n  background-color: #0B192C;\n  /* Contrast ratio > 14:1 */\n}',
    };
  }
  if (id.includes('label')) {
    return {
      solution: 'Associate an explicit <label for="..."> element or aria-label with every form control.',
      correctedCode: '<label for="email-input">Email address</label>\n<input id="email-input" name="email" type="email" />',
    };
  }
  if (id.includes('keyboard') || id.includes('tabindex') || id.includes('focus')) {
    return {
      solution: 'Use native interactive elements (<button>, <a>) instead of non-semantic clickable elements, avoid positive tabindex values, and preserve visible focus outlines.',
      correctedCode: '<button type="button" class="action-btn">Submit</button>\n\n.action-btn:focus-visible {\n  outline: 2px solid #22D3EE;\n  outline-offset: 2px;\n}',
    };
  }
  return {
    solution: 'Review the element semantics, ARIA roles, and accessible name to satisfy WCAG 2.2 AA.',
    correctedCode: snippet || '<button type="button" aria-label="Descriptive action">Action</button>',
  };
}

function calculateScore({ critical, serious, moderate, minor, passed }) {
  const penalty = critical * 12 + serious * 7 + moderate * 3 + minor * 1;
  const totalChecks = passed + critical + serious + moderate + minor;
  if (totalChecks === 0) return null;
  const baseRate = (passed / totalChecks) * 100;
  const weighted = Math.min(baseRate, Math.max(0, 100 - penalty));
  return Math.round(Math.max(0, Math.min(100, weighted)));
}

function wcagStatusFromScore(score, critical, serious) {
  if (score === null) return 'Inconclusive';
  if (critical === 0 && serious === 0 && score >= 90) return 'WCAG 2.2 AA Strong';
  if (critical === 0 && score >= 75) return 'Needs Minor Fixes';
  if (score >= 50) return 'WCAG 2.2 AA Partial';
  return 'WCAG 2.2 Non-Compliant';
}

function resolveAxeSource() {
  const axePath = require.resolve('axe-core/axe.min.js');
  return fs.readFileSync(axePath, 'utf8');
}

async function runRealScan(targetUrl, { timeoutMs = 45000, allowLoopback = false } = {}) {
  const started = Date.now();
  let playwright;
  try {
    playwright = require('playwright');
  } catch {
    throw new Error('Playwright is not installed on this server. Run: npm install && npx playwright install chromium');
  }

  const axeSource = resolveAxeSource();
  let browser;
  try {
    browser = await playwright.chromium.launch({
      headless: true,
      args: ['--no-sandbox', '--disable-setuid-sandbox', '--disable-dev-shm-usage'],
    });

    const context = await browser.newContext({
      javaScriptEnabled: true,
      bypassCSP: true,
      ignoreHTTPSErrors: false,
      viewport: { width: 1280, height: 800 },
      userAgent:
        'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 AccessAudit/1.0',
    });

    const page = await context.newPage();

    if (!allowLoopback) {
      await page.route('**/*', async (route) => {
        try {
          const u = new URL(route.request().url());
          if (u.protocol !== 'http:' && u.protocol !== 'https:') {
            return route.abort();
          }
          const host = u.hostname.toLowerCase();
          if (host === 'localhost' || host.endsWith('.local')) {
            return route.abort();
          }
          if (net.isIP(host) && isPrivateOrReservedIp(host)) {
            return route.abort();
          }
        } catch {
          return route.abort();
        }
        return route.continue();
      });
    }

    await page.goto(targetUrl, {
      waitUntil: 'domcontentloaded',
      timeout: timeoutMs,
    });
    await page.waitForLoadState('load', { timeout: 8000 }).catch(() => {});
    await page.waitForTimeout(800);

    const finalUrl = page.url();
    const pageTitle = (await page.title()) || finalUrl;

    await page.evaluate(axeSource);
    const axeResult = await page.evaluate(async () => {
      return await window.axe.run(document, {
        runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa', 'best-practice'] },
      });
    });

    // Bounded keyboard trap heuristic
    const keyboardFindings = await page.evaluate(() => {
      const findings = [];
      const positiveTab = Array.from(document.querySelectorAll('[tabindex]')).filter(
        (el) => Number(el.getAttribute('tabindex')) > 0,
      );
      positiveTab.slice(0, 5).forEach((el) => {
        findings.push({
          ruleId: 'positive-tabindex',
          title: 'Positive tabindex disrupts keyboard order',
          description: 'Using tabindex > 0 forces an unnatural focus order for keyboard users.',
          severity: 'moderate',
          wcag: '2.4.3',
          html: el.outerHTML.slice(0, 280),
        });
      });
      const clickables = Array.from(document.querySelectorAll('div[onclick], span[onclick]'));
      clickables.slice(0, 5).forEach((el) => {
        if (!el.hasAttribute('tabindex') && !el.hasAttribute('role')) {
          findings.push({
            ruleId: 'non-keyboard-clickable',
            title: 'Clickable element not reachable by keyboard',
            description: 'Non-semantic element with onclick handler cannot be activated via Tab/Enter.',
            severity: 'serious',
            wcag: '2.1.1',
            html: el.outerHTML.slice(0, 280),
          });
        }
      });
      return findings;
    });

    const issues = [];
    for (const v of axeResult.violations || []) {
      const severity = mapSeverity(v.impact);
      const wcag = extractWcag(v.tags);
      const category = mapCategory(v.id);
      for (const node of (v.nodes || []).slice(0, 10)) {
        const html = (node.html || '').slice(0, 400);
        const fix = buildFixSuggestion(v.id, html);
        issues.push({
          id: `${v.id}-${issues.length + 1}`,
          name: v.help || v.id,
          rule_id: v.id,
          category,
          description: v.description || node.failureSummary || v.help,
          severity,
          wcag_criterion: wcag,
          affected_html: html,
          selector: Array.isArray(node.target) ? node.target.join(' ') : '',
          suggested_solution: fix.solution,
          corrected_code: fix.correctedCode,
          detection_type: 'automated',
        });
      }
    }

    for (const kb of keyboardFindings) {
      const fix = buildFixSuggestion(kb.ruleId, kb.html);
      issues.push({
        id: `${kb.ruleId}-${issues.length + 1}`,
        name: kb.title,
        rule_id: kb.ruleId,
        category: 'keyboard',
        description: kb.description,
        severity: kb.severity,
        wcag_criterion: kb.wcag,
        affected_html: kb.html,
        selector: '',
        suggested_solution: fix.solution,
        corrected_code: fix.correctedCode,
        detection_type: 'automated',
      });
    }

    const critical = issues.filter((i) => i.severity === 'critical').length;
    const serious = issues.filter((i) => i.severity === 'serious').length;
    const moderate = issues.filter((i) => i.severity === 'moderate').length;
    const minor = issues.filter((i) => i.severity === 'minor').length;
    const passed = (axeResult.passes || []).length;
    const incomplete = (axeResult.incomplete || []).length;
    const score = calculateScore({ critical, serious, moderate, minor, passed });

    return {
      id: crypto.randomUUID(),
      requested_url: targetUrl,
      final_url: finalUrl,
      page_title: pageTitle,
      status: 'completed',
      score_overall: score,
      wcag_status: wcagStatusFromScore(score, critical, serious),
      total_violations: issues.length,
      critical_count: critical,
      serious_count: serious,
      moderate_count: moderate,
      minor_count: minor,
      passed_count: passed,
      incomplete_count: incomplete,
      duration_ms: Date.now() - started,
      issues,
      created_at: new Date().toISOString(),
      disclaimer:
        'Automated WCAG 2.2 check via Playwright + axe-core. Manual screen reader and keyboard-trap testing is recommended for full conformance.',
    };
  } finally {
    if (browser) {
      await browser.close().catch(() => {});
    }
  }
}

module.exports = {
  runRealScan,
  calculateScore,
};
