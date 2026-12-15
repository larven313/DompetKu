import React, { useRef } from 'react';

interface RupiahInputProps {
  value: string;
  onChange: (rawDigits: string) => void;
  allowNegative?: boolean;
  placeholder?: string;
  className?: string;
  ariaLabel?: string;
  required?: boolean;
}

export function formatInlineRupiahInput(raw: string): string {
  const cleaned = raw.trim();
  if (!cleaned) return 'Rp. ';
  if (cleaned === '-') return '-Rp. ';
  const isNeg = cleaned.startsWith('-');
  const digits = isNeg ? cleaned.slice(1).replace(/\D/g, '') : cleaned.replace(/\D/g, '');
  if (!digits) return isNeg ? '-Rp. ' : 'Rp. ';
  const grouped = digits.replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return isNeg ? `-Rp. ${grouped}` : `Rp. ${grouped}`;
}

export function sanitizeRawRupiahInput(inputValue: string, allowNegative = false): string {
  const trimmed = inputValue.trim();
  const isNeg = allowNegative && trimmed.startsWith('-');
  const digits = trimmed.replace(/rp\.?/gi, '').replace(/\D/g, '');
  if (!digits) return isNeg ? '-' : '';
  return isNeg ? `-${digits}` : digits;
}

export const RupiahInput: React.FC<RupiahInputProps> = ({
  value,
  onChange,
  allowNegative = false,
  placeholder = 'Rp. 0',
  className = '',
  ariaLabel,
  required = false,
}) => {
  const inputRef = useRef<HTMLInputElement>(null);
  const displayValue = formatInlineRupiahInput(value);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const el = e.target;
    const rawStr = el.value;
    const cursorPos = el.selectionStart ?? rawStr.length;
    const digitsBeforeCursor = rawStr.slice(0, cursorPos).replace(/\D/g, '').length;

    const nextRaw = sanitizeRawRupiahInput(rawStr, allowNegative);
    onChange(nextRaw);

    const nextFormatted = formatInlineRupiahInput(nextRaw);
    requestAnimationFrame(() => {
      const node = inputRef.current;
      if (!node) return;
      let count = 0;
      let newPos = nextFormatted.length;
      const prefixEnd = nextFormatted.indexOf('Rp. ') + 4;
      if (digitsBeforeCursor === 0) {
        newPos = Math.max(prefixEnd, 0);
      } else {
        for (let i = 0; i < nextFormatted.length; i++) {
          if (/\d/.test(nextFormatted[i])) {
            count++;
            if (count === digitsBeforeCursor) {
              newPos = i + 1;
              break;
            }
          }
        }
      }
      try {
        node.setSelectionRange(newPos, newPos);
      } catch {
        // Ignore selection errors on unsupported types
      }
    });
  };

  return (
    <input
      ref={inputRef}
      type="text"
      inputMode="numeric"
      value={displayValue}
      onChange={handleChange}
      placeholder={placeholder}
      aria-label={ariaLabel}
      required={required}
      className={className}
    />
  );
};
