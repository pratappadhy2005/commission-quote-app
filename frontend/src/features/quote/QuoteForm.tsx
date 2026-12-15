import { zodResolver } from '@hookform/resolvers/zod';
import { useEffect } from 'react';
import { useForm } from 'react-hook-form';
import type { FieldError, QuoteRequest } from '../../api/types';
import { Button } from '../../components/Button';
import { TextField } from '../../components/TextField';
import { RiskBandField } from './RiskBandField';
import { EMPTY_FORM, quoteFormSchema, type QuoteFormValues } from './quoteFormSchema';

const FIELDS = ['loanAmount', 'loanTermInMonths', 'riskBand'] as const;
type FieldName = (typeof FIELDS)[number];
/** Shared empty list, so the server-errors effect doesn't re-run on every render. */
const NO_ERRORS: FieldError[] = [];

interface QuoteFormProps {
  onSubmit: (request: QuoteRequest) => void;
  /** Called on any edit, so a result for different inputs doesn't stay on screen. */
  onEdit: () => void;
  isSubmitting: boolean;
  /** Field errors returned by the backend, shown on the matching inputs. */
  serverErrors?: FieldError[];
}

export function QuoteForm({ onSubmit, onEdit, isSubmitting, serverErrors = NO_ERRORS }: QuoteFormProps) {
  const {
    register,
    handleSubmit,
    setError,
    watch,
    formState: { errors },
  } = useForm<QuoteFormValues, unknown, QuoteRequest>({
    resolver: zodResolver(quoteFormSchema),
    defaultValues: EMPTY_FORM,
    mode: 'onTouched', // don't shout at people before they've finished typing
  });

  useEffect(() => {
    for (const { field, message } of serverErrors) {
      if ((FIELDS as readonly string[]).includes(field)) {
        setError(field as FieldName, { type: 'server', message }, { shouldFocus: true });
      }
    }
  }, [serverErrors, setError]);

  useEffect(() => {
    const subscription = watch(() => onEdit());
    return () => subscription.unsubscribe();
  }, [watch, onEdit]);

  return (
    <form onSubmit={handleSubmit(onSubmit)} noValidate aria-label="Loan details">
      <fieldset disabled={isSubmitting} className="space-y-6">
        <TextField
          label="Loan amount"
          hint="Between $1,000 and $10,000,000"
          prefix="$"
          inputMode="decimal"
          autoComplete="off"
          placeholder="e.g. 250,000"
          error={errors.loanAmount?.message}
          {...register('loanAmount')}
        />
        <TextField
          label="Loan term"
          hint="1 to 480 months (360 months = 30 years)"
          suffix="months"
          inputMode="numeric"
          autoComplete="off"
          placeholder="e.g. 360"
          error={errors.loanTermInMonths?.message}
          {...register('loanTermInMonths')}
        />
        <RiskBandField registration={register('riskBand')} error={errors.riskBand?.message} />
      </fieldset>

      <Button type="submit" className="mt-8 w-full" loading={isSubmitting} loadingText="Generating quote…">
        Generate Quote
      </Button>
    </form>
  );
}
