import { Component, LOCALE_ID, inject, input } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
} from '@angular/forms';

import { CompositionConfig, MissingPartPolicy, WorkRequirementMode } from '../../../../shared/models';
import {
  MISSING_PART_POLICY_LABELS,
  REQUIREMENT_MODE_LABELS,
  parseDecimal,
  weightPercentages,
  workGradeError,
} from '../../../../shared/work-grade/work-grade';

/** Settings of a new written + presentation work. */
export const DEFAULT_WORK_CONFIG: CompositionConfig = {
  writtenWeight: 0.6,
  presentationWeight: 0.4,
  requirementMode: 'WRITTEN_REQUIRED_ONLY',
  missingPartPolicy: 'REDISTRIBUTE_TO_PRESENT',
  zeroCountsAsMissing: false,
};

/**
 * Formula suggested for a composite work: its grade goes from 0 to 10, so without a formula it would
 * count as points and almost always exceed the period's works limit.
 */
export const DEFAULT_WORK_FORMULA = 'grade / 10 * academicWorksGrade';

export type WorkConfigForm = FormGroup<{
  /** Text, so that a decimal comma is accepted. */
  writtenWeight: FormControl<string>;
  presentationWeight: FormControl<string>;
  requirementMode: FormControl<WorkRequirementMode>;
  /** Ignored with BOTH_REQUIRED. */
  missingPartPolicy: FormControl<MissingPartPolicy>;
  zeroCountsAsMissing: FormControl<boolean>;
}>;

export type WorkConfigValue = ReturnType<WorkConfigForm['getRawValue']>;

export function workConfigForm(fb: NonNullableFormBuilder, config: CompositionConfig = DEFAULT_WORK_CONFIG): WorkConfigForm {
  const value = workConfigValue(config);
  return fb.group({
    writtenWeight: value.writtenWeight,
    presentationWeight: value.presentationWeight,
    requirementMode: fb.control<WorkRequirementMode>(value.requirementMode),
    missingPartPolicy: fb.control<MissingPartPolicy>(value.missingPartPolicy),
    zeroCountsAsMissing: value.zeroCountsAsMissing,
  }, { validators: workConfigValidator });
}

/** Form value showing these settings. */
export function workConfigValue(config: CompositionConfig): WorkConfigValue {
  return {
    writtenWeight: String(config.writtenWeight),
    presentationWeight: String(config.presentationWeight),
    requirementMode: config.requirementMode,
    missingPartPolicy: config.missingPartPolicy ?? 'REDISTRIBUTE_TO_PRESENT',
    zeroCountsAsMissing: !!config.zeroCountsAsMissing,
  };
}

/** The settings typed in the form. Weights are NaN or null when invalid or empty (see workConfigError). */
export function readWorkConfig(value: WorkConfigValue): CompositionConfig {
  return {
    writtenWeight: parseDecimal(value.writtenWeight) as number,
    presentationWeight: parseDecimal(value.presentationWeight) as number,
    requirementMode: value.requirementMode,
    missingPartPolicy: value.requirementMode === 'BOTH_REQUIRED' ? null : value.missingPartPolicy,
    zeroCountsAsMissing: value.zeroCountsAsMissing,
  };
}

/** Why the settings typed can't be used, or null. */
export function workConfigError(value: WorkConfigValue): string | null {
  return workGradeError({ ...readWorkConfig(value), writtenScore: null, presentationScore: null });
}

/** Group validator: { workConfig: message }. */
export function workConfigValidator(group: AbstractControl): ValidationErrors | null {
  const error = workConfigError((group as WorkConfigForm).getRawValue());
  return error ? { workConfig: error } : null;
}

/** The fields of a written + presentation work's settings, shared by the new column form and the settings modal. */
@Component({
  selector: 'app-work-config-fields',
  imports: [ReactiveFormsModule],
  template: `
    <div [formGroup]="form()" class="grid gap-3 sm:grid-cols-2">
      <label class="flex flex-col gap-1 font-medium">
        Peso da escrita
        <input type="text" formControlName="writtenWeight" inputmode="decimal" autocomplete="off"
          [attr.aria-describedby]="idPrefix() + '-weights-help'"
          class="w-full rounded-md border border-slate-300 bg-white px-3 py-2 tabular-nums dark:border-slate-700 dark:bg-slate-950" />
      </label>
      <label class="flex flex-col gap-1 font-medium">
        Peso da apresentação
        <input type="text" formControlName="presentationWeight" inputmode="decimal" autocomplete="off"
          [attr.aria-describedby]="idPrefix() + '-weights-help'"
          class="w-full rounded-md border border-slate-300 bg-white px-3 py-2 tabular-nums dark:border-slate-700 dark:bg-slate-950" />
      </label>
      <p [id]="idPrefix() + '-weights-help'" class="text-xs text-slate-500 sm:col-span-2 dark:text-slate-400">
        @if (percentages(); as percent) {
          Pesos normalizados: {{ percent[0] }}% (escrita) / {{ percent[1] }}% (apresentação).
        } @else {
          Pesos de 0 em diante, com até 4 casas decimais. Se não somarem 1, são normalizados.
        }
      </p>
      <label class="flex flex-col gap-1 font-medium">
        Etapas obrigatórias
        <select formControlName="requirementMode"
          class="w-full rounded-md border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950">
          @for (mode of modes; track mode) {
            <option [value]="mode">{{ modeLabels[mode] }}</option>
          }
        </select>
      </label>
      @if (form().controls.requirementMode.value !== 'BOTH_REQUIRED') {
        <label class="flex flex-col gap-1 font-medium">
          Se a etapa opcional não for realizada
          <select formControlName="missingPartPolicy"
            class="w-full rounded-md border border-slate-300 bg-white px-3 py-2 dark:border-slate-700 dark:bg-slate-950">
            @for (policy of policies; track policy) {
              <option [value]="policy">{{ policyLabels[policy] }}</option>
            }
          </select>
        </label>
      }
      <label class="flex items-center gap-2 sm:col-span-2">
        <input type="checkbox" formControlName="zeroCountsAsMissing" class="size-4" />
        Nota 0 em etapa obrigatória zera o trabalho
      </label>
      @if (form().errors?.['workConfig']; as error) {
        <p role="alert" class="text-red-700 sm:col-span-2 dark:text-red-300">{{ error }}</p>
      }
    </div>
  `,
})
export class WorkConfigFields {
  private readonly percentFormat = new Intl.NumberFormat(inject(LOCALE_ID), { maximumFractionDigits: 2 });

  readonly form = input.required<WorkConfigForm>();
  /** Prefix of the ids inside, unique on the page. */
  readonly idPrefix = input.required<string>();

  protected readonly modes = Object.keys(REQUIREMENT_MODE_LABELS) as WorkRequirementMode[];
  protected readonly modeLabels = REQUIREMENT_MODE_LABELS;
  protected readonly policies = Object.keys(MISSING_PART_POLICY_LABELS) as MissingPartPolicy[];
  protected readonly policyLabels = MISSING_PART_POLICY_LABELS;

  /** Effective weights, as formatted percentages, or null while the weights are invalid. */
  protected percentages(): [string, string] | null {
    const value = this.form().getRawValue();
    const written = parseDecimal(value.writtenWeight);
    const presentation = parseDecimal(value.presentationWeight);
    const percent = written == null || presentation == null ? null : weightPercentages(written, presentation);
    return percent && [this.percentFormat.format(percent[0]), this.percentFormat.format(percent[1])];
  }
}
