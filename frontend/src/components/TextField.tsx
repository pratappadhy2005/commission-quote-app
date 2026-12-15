import { useId, type ComponentProps, type ReactNode } from 'react';

interface TextFieldProps extends Omit<ComponentProps<'input'>, 'prefix'> {
  label: string;
  hint?: string;
  error?: string | undefined;
  prefix?: ReactNode;
  suffix?: ReactNode;
}

/**
 * Labelled text input with hint and error text wired up for screen readers
 * (aria-describedby, aria-invalid). Accepts a ref (React 19), so react-hook-form's
 * register() can be spread straight onto it.
 */
export function TextField({ label, hint, error, prefix, suffix, id, className = '', ...inputProps }: TextFieldProps) {
  const generatedId = useId();
  const inputId = id ?? generatedId;
  const hintId = hint ? `${inputId}-hint` : undefined;
  const errorId = error ? `${inputId}-error` : undefined;
  const describedBy = [hintId, errorId].filter(Boolean).join(' ') || undefined;

  return (
    <div className={className}>
      <label htmlFor={inputId} className="block text-sm font-semibold text-gray-900">
        {label}
      </label>
      {hint && (
        <p id={hintId} className="mt-0.5 text-sm text-gray-600">
          {hint}
        </p>
      )}
      <div
        className={`mt-2 flex min-h-11 items-center rounded-lg bg-white ring-1 ring-inset transition-shadow
          focus-within:ring-2 ${error ? 'ring-red-600 focus-within:ring-red-600' : 'ring-gray-400 focus-within:ring-blue-900'}`}
      >
        {prefix && <span className="pl-3 text-base text-gray-700 select-none">{prefix}</span>}
        <input
          id={inputId}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className="w-full min-w-0 bg-transparent px-3 py-2.5 text-base text-gray-900 placeholder:text-gray-500 focus:outline-none"
          {...inputProps}
        />
        {suffix && <span className="pr-3 text-sm text-gray-700 select-none">{suffix}</span>}
      </div>
      {error && (
        <p id={errorId} className="mt-1.5 text-sm font-medium text-red-700">
          {error}
        </p>
      )}
    </div>
  );
}
