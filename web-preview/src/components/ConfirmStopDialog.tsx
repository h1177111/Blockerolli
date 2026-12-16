import { useEffect, useRef, useState } from 'react';
import { CHALLENGE_LENGTH } from '../blocker';

interface ConfirmStopDialogProps {
  open: boolean;
  code: string;
  onConfirm: (typed: string) => void;
  onCancel: () => void;
}

export function ConfirmStopDialog({
  open,
  code,
  onConfirm,
  onCancel,
}: ConfirmStopDialogProps) {
  const [typed, setTyped] = useState('');
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (open) {
      setTyped('');
      const frame = window.requestAnimationFrame(() => {
        inputRef.current?.focus();
      });
      return () => window.cancelAnimationFrame(frame);
    }
  }, [open, code]);

  useEffect(() => {
    if (!open) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onCancel();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [open, onCancel]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 px-4 py-6"
      role="dialog"
      aria-modal="true"
      aria-labelledby="impulse-dialog-title"
    >
      <div className="w-full max-w-md rounded-lg border border-[#2e2e2e] bg-[#1e1e1e] p-6 shadow-2xl">
        <h2
          id="impulse-dialog-title"
          className="text-lg font-semibold text-[#f2f2f2]"
        >
          Is this just an impulse?
        </h2>

        <p className="mt-3 text-sm text-[#b3b3b3]">Type this to turn off:</p>

        <div
          onCopy={(e) => e.preventDefault()}
          onCut={(e) => e.preventDefault()}
          onContextMenu={(e) => e.preventDefault()}
          className="font-code mt-3 select-none break-all rounded border border-[#2c2c2c] bg-[#141414] px-3.5 py-3 text-sm leading-relaxed tracking-wide text-[#f2f2f2]"
        >
          {code}
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            onConfirm(typed);
          }}
          className="mt-4"
        >
          <div className="flex items-center justify-between text-xs text-[#9a9a9a]">
            <label htmlFor="impulse-code-input">Verification code</label>
            <span className="font-code tabular-nums">
              {typed.length} / {CHALLENGE_LENGTH}
            </span>
          </div>

          <input
            ref={inputRef}
            id="impulse-code-input"
            type="text"
            value={typed}
            onChange={(e) => setTyped(e.target.value)}
            onPaste={(e) => e.preventDefault()}
            onDrop={(e) => e.preventDefault()}
            onCopy={(e) => e.preventDefault()}
            onCut={(e) => e.preventDefault()}
            onContextMenu={(e) => e.preventDefault()}
            autoComplete="off"
            autoCorrect="off"
            autoCapitalize="off"
            spellCheck={false}
            placeholder="Enter all 50 characters"
            className="font-code mt-2 min-h-[44px] w-full rounded border border-[#3a3a3a] bg-[#121212] px-3 py-2 text-sm text-[#f2f2f2] placeholder-[#6b6b6b] focus:border-[#a1a1aa] focus:outline-none"
          />

          <div className="mt-6 flex items-center justify-end gap-3">
            <button
              type="button"
              onClick={onCancel}
              className="min-h-[44px] whitespace-nowrap rounded px-4 py-2 text-sm font-medium text-[#d4d4d8] transition-colors hover:bg-[#2a2a2a] focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#a1a1aa]"
            >
              Keep it on
            </button>
            <button
              type="submit"
              className="min-h-[44px] whitespace-nowrap rounded bg-[#e4e4e7] px-4 py-2 text-sm font-medium text-[#121212] transition-colors hover:bg-white focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white"
            >
              Turn off
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
