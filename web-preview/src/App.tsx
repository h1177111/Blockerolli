import { useEffect, useRef, useState } from 'react';
import {
  BLOCKED_DOMAINS,
  UPSTREAM_DNS,
  checkDomainFilter,
  generateImpulseCode,
  pickRandomPassage,
  type DnsCheckResult,
  type Passage,
} from './blocker';
import { ConfirmStopDialog } from './components/ConfirmStopDialog';

const STORAGE_KEY = 'blocker_protection_active';

export function App() {
  const [protectionOn, setProtectionOn] = useState<boolean>(() => {
    try {
      return window.localStorage.getItem(STORAGE_KEY) === 'true';
    } catch {
      return false;
    }
  });
  const [passage, setPassage] = useState<Passage>(() => pickRandomPassage());
  const [dialogOpen, setDialogOpen] = useState(false);
  const [impulseCode, setImpulseCode] = useState('');
  const [toastMessage, setToastMessage] = useState<string | null>(null);
  const [blockedNotification, setBlockedNotification] = useState<string | null>(
    null,
  );
  const [domainInput, setDomainInput] = useState('example.com');
  const [dnsChecking, setDnsChecking] = useState(false);
  const [lastDnsResult, setLastDnsResult] = useState<DnsCheckResult | null>(
    null,
  );
  const [passageHighlighted, setPassageHighlighted] = useState(false);

  const passageRef = useRef<HTMLElement>(null);
  const toastTimerRef = useRef<number | null>(null);

  useEffect(() => {
    try {
      window.localStorage.setItem(STORAGE_KEY, String(protectionOn));
    } catch {
      // Ignore storage failures in restricted contexts.
    }
  }, [protectionOn]);

  useEffect(() => {
    const refreshPassage = () => {
      if (document.visibilityState === 'visible') {
        setPassage(pickRandomPassage());
      }
    };
    window.addEventListener('focus', refreshPassage);
    document.addEventListener('visibilitychange', refreshPassage);
    return () => {
      window.removeEventListener('focus', refreshPassage);
      document.removeEventListener('visibilitychange', refreshPassage);
    };
  }, []);

  useEffect(() => {
    return () => {
      if (toastTimerRef.current !== null) {
        window.clearTimeout(toastTimerRef.current);
      }
    };
  }, []);

  function showToast(message: string) {
    setToastMessage(message);
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    toastTimerRef.current = window.setTimeout(() => {
      setToastMessage(null);
    }, 2800);
  }

  async function handleTurnOn() {
    if (
      typeof Notification !== 'undefined' &&
      Notification.permission === 'default'
    ) {
      try {
        await Notification.requestPermission();
      } catch {
        // Notification permission is optional on web.
      }
    }
    setProtectionOn(true);
    setBlockedNotification(null);
  }

  function handleOpenConfirmStop() {
    if (!protectionOn) return;
    setImpulseCode(generateImpulseCode());
    setDialogOpen(true);
  }

  function handleConfirmStop(typed: string) {
    setDialogOpen(false);
    if (typed === impulseCode) {
      setProtectionOn(false);
      setBlockedNotification(null);
    } else {
      showToast("Doesn't match. Still on.");
    }
  }

  function focusPassageFromNotification() {
    setPassage(pickRandomPassage());
    setBlockedNotification(null);
    setPassageHighlighted(true);
    passageRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    window.setTimeout(() => setPassageHighlighted(false), 1200);
  }

  function triggerBlockedNotification(host: string) {
    setBlockedNotification(host);
    if (
      typeof Notification !== 'undefined' &&
      Notification.permission === 'granted'
    ) {
      try {
        const note = new Notification('Take a moment', {
          body: 'Tap for something to read',
        });
        note.onclick = () => {
          window.focus();
          focusPassageFromNotification();
          note.close();
        };
      } catch {
        // Fallback in-app notification banner is always displayed.
      }
    }
  }

  async function handleTestDomain(event: React.FormEvent) {
    event.preventDefault();
    const cleaned = domainInput.trim();
    if (!cleaned) return;

    setDnsChecking(true);
    try {
      const result = await checkDomainFilter(cleaned, protectionOn);
      setLastDnsResult(result);
      if (result.status === 'blocked') {
        triggerBlockedNotification(result.host);
      }
    } finally {
      setDnsChecking(false);
    }
  }

  return (
    <div className="min-h-screen bg-[#121212] text-[#f2f2f2]">
      <main className="mx-auto max-w-xl px-6 py-12 md:py-20">
        <div className="flex items-center justify-between border-b border-[#262626] pb-4 text-sm text-[#a1a1aa]">
          <span className="font-medium text-[#f2f2f2]">Blocker</span>
          <span>
            {protectionOn ? 'Protection is on' : 'Protection is off'}
          </span>
        </div>

        {blockedNotification && (
          <button
            type="button"
            onClick={focusPassageFromNotification}
            className="mt-6 flex w-full items-center justify-between rounded border border-[#3a3a3a] bg-[#1e1e1e] px-4 py-3.5 text-left transition-colors hover:bg-[#262626] focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#a1a1aa]"
          >
            <div>
              <div className="text-sm font-medium text-[#f2f2f2]">
                Take a moment
              </div>
              <div className="mt-0.5 text-xs text-[#a1a1aa]">
                Tap for something to read · {blockedNotification} blocked
              </div>
            </div>
            <span className="ml-4 shrink-0 text-xs font-medium text-[#e4e4e7]">
              Read
            </span>
          </button>
        )}

        <section
          ref={passageRef}
          aria-label="Passage"
          className={`mt-10 rounded transition-colors duration-300 ${
            passageHighlighted ? 'bg-[#1c1c1c] p-4 -mx-4' : ''
          }`}
        >
          <blockquote className="font-passage text-[22px] leading-[1.65] text-[#f2f2f2]">
            {passage.text}
          </blockquote>
          <p className="font-passage mt-5 text-base text-[#b3b3b3]">
            {passage.reference}
          </p>
        </section>

        <section aria-label="Protection controls" className="mt-12 space-y-3">
          <button
            type="button"
            onClick={handleTurnOn}
            disabled={protectionOn}
            className={`min-h-[48px] w-full rounded px-5 py-3 text-sm font-medium transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white ${
              protectionOn
                ? 'cursor-default border border-[#2c2c2c] bg-[#1a1a1a] text-[#71717a]'
                : 'bg-[#e4e4e7] text-[#121212] hover:bg-white'
            }`}
          >
            Turn protection on
          </button>

          <button
            type="button"
            onClick={handleOpenConfirmStop}
            disabled={!protectionOn}
            className={`min-h-[48px] w-full rounded px-5 py-3 text-sm font-medium transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#a1a1aa] ${
              protectionOn
                ? 'border border-[#383838] bg-[#242424] text-[#f2f2f2] hover:bg-[#2e2e2e]'
                : 'cursor-default border border-[#242424] bg-[#161616] text-[#52525b]'
            }`}
          >
            Turn protection off
          </button>
        </section>

        <section
          aria-label="Local DNS filter check"
          className="mt-12 border-t border-[#262626] pt-8"
        >
          <h2 className="text-sm font-medium text-[#f2f2f2]">
            DNS filter check
          </h2>
          <p className="mt-1.5 text-xs leading-relaxed text-[#a1a1aa]">
            Blocked domains ({BLOCKED_DOMAINS.join(', ')}) return no such
            domain while protection is on. Other queries forward to{' '}
            <span className="font-code text-[#d4d4d8]">{UPSTREAM_DNS}</span>.
          </p>

          <form
            onSubmit={handleTestDomain}
            className="mt-4 flex flex-col gap-2.5 sm:flex-row"
          >
            <input
              type="text"
              value={domainInput}
              onChange={(e) => setDomainInput(e.target.value)}
              placeholder="example.com"
              aria-label="Domain to test"
              className="font-code min-h-[44px] flex-1 rounded border border-[#333333] bg-[#181818] px-3 py-2 text-sm text-[#f2f2f2] placeholder-[#6b6b6b] focus:border-[#a1a1aa] focus:outline-none"
            />
            <button
              type="submit"
              disabled={dnsChecking || !domainInput.trim()}
              className="min-h-[44px] shrink-0 whitespace-nowrap rounded border border-[#383838] bg-[#242424] px-4 py-2 text-sm font-medium text-[#f2f2f2] transition-colors hover:bg-[#2e2e2e] disabled:opacity-50"
            >
              {dnsChecking ? 'Checking...' : 'Open domain'}
            </button>
          </form>

          {lastDnsResult && (
            <div className="mt-4 rounded border border-[#2a2a2a] bg-[#181818] px-4 py-3 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2 text-[#d4d4d8]">
                <span className="font-code">{lastDnsResult.host}</span>
                <span className="font-code text-[#a1a1aa]">
                  {lastDnsResult.rcode}
                </span>
              </div>
              <p className="mt-1.5 text-[#a1a1aa]">{lastDnsResult.detail}</p>
            </div>
          )}
        </section>

        <footer className="mt-12 border-t border-[#262626] pt-6 text-xs leading-relaxed text-[#71717a]">
          Browser apps cannot intercept device-wide network packets like an
          Android VPN service; this web version simulates the local DNS filter
          above while preserving the passage view and 50-character impulse
          check.
        </footer>
      </main>

      {toastMessage && (
        <div
          role="status"
          aria-live="polite"
          className="fixed bottom-6 left-1/2 z-50 -translate-x-1/2 whitespace-nowrap rounded border border-[#383838] bg-[#242424] px-4 py-2.5 text-sm text-[#f2f2f2] shadow-lg"
        >
          {toastMessage}
        </div>
      )}

      <ConfirmStopDialog
        open={dialogOpen}
        code={impulseCode}
        onConfirm={handleConfirmStop}
        onCancel={() => setDialogOpen(false)}
      />
    </div>
  );
}

export default App;
