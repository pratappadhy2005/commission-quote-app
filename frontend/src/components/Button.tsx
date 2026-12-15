import type { ComponentProps } from 'react';
import { Spinner } from './Spinner';

type Variant = 'primary' | 'secondary';

const VARIANTS: Record<Variant, string> = {
  primary: 'bg-blue-900 text-white hover:bg-blue-800 focus-visible:outline-blue-900',
  secondary: 'bg-white text-gray-900 ring-1 ring-inset ring-gray-400 hover:bg-gray-50 focus-visible:outline-blue-900',
};

interface ButtonProps extends ComponentProps<'button'> {
  variant?: Variant;
  loading?: boolean;
  loadingText?: string;
}

export function Button({ variant = 'primary', loading = false, loadingText, children, className = '', disabled, ...props }: ButtonProps) {
  return (
    <button
      {...props}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      className={`inline-flex min-h-11 items-center justify-center gap-2 rounded-lg px-5 py-2.5 text-sm font-semibold
        shadow-sm transition-colors focus-visible:outline-2 focus-visible:outline-offset-2
        disabled:cursor-not-allowed disabled:opacity-70 ${VARIANTS[variant]} ${className}`}
    >
      {loading && <Spinner />}
      {loading && loadingText ? loadingText : children}
    </button>
  );
}
