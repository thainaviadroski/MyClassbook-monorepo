import { FormulaVariables, evaluateFormula, formulaError } from './grade-formula';

describe('evaluateFormula', () => {
  const vars = (grade: number): FormulaVariables => ({
    grade,
    academicWorksGrade: 4,
    examGrade: 6,
    finalGrade: 10,
  });

  it('evaluates the examples the API tests use', () => {
    expect(evaluateFormula('grade / 10 * 2', vars(8))).toBeCloseTo(1.6, 10);
    expect(evaluateFormula('grade / 10 * academicWorksGrade / 2', vars(8))).toBeCloseTo(1.6, 10);
  });

  it('follows operator precedence, parentheses and unary signs', () => {
    expect(evaluateFormula('1 + 2 * 3', vars(0))).toBe(7);
    expect(evaluateFormula('(1 + 2) * 3', vars(0))).toBe(9);
    expect(evaluateFormula('-grade + 10', vars(8))).toBe(2);
    expect(evaluateFormula('--2 + +1', vars(0))).toBe(3);
    expect(evaluateFormula('.5 * 10.', vars(0))).toBe(5);
    expect(evaluateFormula('grade / 10 * (finalGrade - examGrade) / 3', vars(8))).toBeCloseTo(1.0667, 4);
  });

  it('supports min and max with any number of arguments', () => {
    expect(evaluateFormula('min(grade, 2)', vars(8))).toBe(2);
    expect(evaluateFormula('max(grade - 5, 0) / 5 * 2', vars(8))).toBeCloseTo(1.2, 10);
    expect(evaluateFormula('max(1)', vars(0))).toBe(1);
    expect(evaluateFormula('min(3, 1, 2)', vars(0))).toBe(1);
  });

  it('reports errors with the API messages and positions', () => {
    expect(formulaError('nota / 10', vars(8))).toBe(
      "Invalid formula: Unknown variable 'nota' (available: grade, academicWorksGrade, examGrade, finalGrade) at position 1",
    );
    expect(formulaError('avg(grade)', vars(8))).toBe("Invalid formula: Unknown function 'avg' (available: min, max) at position 1");
    expect(formulaError('(grade / 10', vars(8))).toBe("Invalid formula: Expected ')' at position 12");
    expect(formulaError('grade ^ 2', vars(8))).toBe("Invalid formula: Unexpected '^' at position 7");
    expect(formulaError('grade *', vars(8))).toBe('Invalid formula: Formula ends unexpectedly at position 8');
    expect(formulaError('1.2.3', vars(8))).toBe("Invalid formula: Invalid number '1.2.3' at position 1");
    expect(formulaError('Grade', vars(8))).toContain("Unknown variable 'Grade'");
    expect(formulaError('toString', vars(8))).toContain("Unknown variable 'toString'");
    expect(formulaError('grade / (examGrade - 6)', vars(8))).toBe('Formula divides by zero');
    expect(formulaError('  ', vars(8))).toBe('Formula is empty');
    expect(formulaError('1+'.repeat(100) + '1', vars(8))).toBe('Formula is longer than 200 characters');
    expect(formulaError('grade / 10 * 2', vars(8))).toBeNull();
  });
});
