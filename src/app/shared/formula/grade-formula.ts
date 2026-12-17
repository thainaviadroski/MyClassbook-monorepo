/**
 * Client-side copy of the API's academic work formula (GradeFormula.java), used for previews and early
 * validation. It uses JS numbers instead of DECIMAL64, so the last digits may differ: the API's
 * weightedGrade is the source of truth.
 *
 * Syntax: numbers, the variables below (case-sensitive), + - * /, parentheses, unary minus and
 * min(a, b, ...) / max(a, b, ...).
 */
export type FormulaVariables = Record<FormulaVariable, number>;
export type FormulaVariable = (typeof FORMULA_VARIABLES)[number];

export const FORMULA_MAX_LENGTH = 200;
export const FORMULA_VARIABLES = ['grade', 'academicWorksGrade', 'examGrade', 'finalGrade'] as const;

/** Evaluates a formula like the API does. Throws an Error carrying the API's message when it is invalid. */
export function evaluateFormula(source: string, variables: FormulaVariables): number {
  if (!source.trim()) throw new Error('Formula is empty');
  if (source.length > FORMULA_MAX_LENGTH) {
    throw new Error(`Formula is longer than ${FORMULA_MAX_LENGTH} characters`);
  }
  let pos = 0;

  function fail(message: string): never {
    throw new Error(`Invalid formula: ${message} at position ${pos + 1}`);
  }
  function skipSpaces(): void {
    while (pos < source.length && /\s/.test(source[pos])) pos++;
  }
  function accept(c: string): boolean {
    skipSpaces();
    if (source[pos] === c) {
      pos++;
      return true;
    }
    return false;
  }
  function expect(c: string): void {
    if (!accept(c)) fail(`Expected '${c}'`);
  }
  function expression(): number {
    let value = term();
    for (;;) {
      if (accept('+')) value += term();
      else if (accept('-')) value -= term();
      else return value;
    }
  }
  function term(): number {
    let value = factor();
    for (;;) {
      if (accept('*')) value *= factor();
      else if (accept('/')) {
        const divisor = factor();
        if (divisor === 0) throw new Error('Formula divides by zero');
        value /= divisor;
      } else return value;
    }
  }
  function factor(): number {
    if (accept('+')) return factor();
    if (accept('-')) return -factor();
    return primary();
  }
  function primary(): number {
    skipSpaces();
    if (pos >= source.length) fail('Formula ends unexpectedly');
    if (accept('(')) {
      const value = expression();
      expect(')');
      return value;
    }
    const c = source[pos];
    if (/[\d.]/.test(c)) {
      const digits = /^[\d.]+/.exec(source.slice(pos))![0];
      if (!/^(\d+\.?\d*|\.\d+)$/.test(digits)) fail(`Invalid number '${digits}'`);
      pos += digits.length;
      return Number(digits);
    }
    if (/\p{L}/u.test(c)) {
      const start = pos;
      const name = /^[\p{L}\p{N}]+/u.exec(source.slice(pos))![0];
      pos += name.length;
      if (accept('(')) {
        if (name !== 'min' && name !== 'max') {
          pos = start;
          fail(`Unknown function '${name}' (available: min, max)`);
        }
        const args = [expression()];
        while (accept(',')) args.push(expression());
        expect(')');
        return name === 'min' ? Math.min(...args) : Math.max(...args);
      }
      if (!(FORMULA_VARIABLES as readonly string[]).includes(name)) {
        pos = start;
        fail(`Unknown variable '${name}' (available: ${FORMULA_VARIABLES.join(', ')})`);
      }
      return variables[name as FormulaVariable];
    }
    return fail(`Unexpected '${c}'`);
  }

  const result = expression();
  skipSpaces();
  if (pos < source.length) fail(`Unexpected '${source[pos]}'`);
  return result;
}

/** The formula's error message, or null when it is valid for these values. */
export function formulaError(source: string, variables: FormulaVariables): string | null {
  try {
    evaluateFormula(source, variables);
    return null;
  } catch (error) {
    return error instanceof Error ? error.message : String(error);
  }
}
