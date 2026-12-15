package dev.thaina.myclassbook_api.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Map;

import static dev.thaina.myclassbook_api.support.GradeFixtures.bd;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GradeFormulaTest {

    // grade 8; period limits: academicWorksGrade 4, examGrade 6, finalGrade 10
    private static final Map<String, BigDecimal> VARIABLES = Map.of(
            GradeFormula.GRADE, bd("8"),
            GradeFormula.ACADEMIC_WORKS_GRADE, bd("4"),
            GradeFormula.EXAM_GRADE, bd("6"),
            GradeFormula.FINAL_GRADE, bd("10"));

    private static BigDecimal eval(String formula) {
        return GradeFormula.parse(formula).evaluate(VARIABLES);
    }

    @ParameterizedTest(name = "{0} = {1}")
    @DisplayName("Operators follow the usual precedence, with parentheses and unary signs")
    @CsvSource(delimiter = ';', value = {
            "1 + 2 * 3; 7",
            "(1 + 2) * 3; 9",
            "10 - 4 - 3; 3",
            "8 / 4 / 2; 1",
            "-2 + 5; 3",
            "-(2 + 3) * 2; -10",
            "+1.5; 1.5",
            "0.25 * 4; 1"
    })
    void arithmetic(String formula, String expected) {
        assertThat(eval(formula)).isEqualByComparingTo(expected);
    }

    @ParameterizedTest(name = "{0} = {1}")
    @DisplayName("Variables take the grade and the limits of its period")
    @CsvSource(delimiter = ';', value = {
            "grade; 8",
            "grade / 10 * 2; 1.6",
            "grade / 10 * academicWorksGrade; 3.2",
            "grade * examGrade / finalGrade; 4.8",
            "  grade/10*academicWorksGrade/2  ; 1.6"
    })
    void variables(String formula, String expected) {
        assertThat(eval(formula)).isEqualByComparingTo(expected);
    }

    @ParameterizedTest(name = "{0} = {1}")
    @DisplayName("min and max take two or more arguments")
    @CsvSource(delimiter = ';', value = {
            "min(grade, 2); 2",
            "max(grade - 10, 0); 0",
            "min(grade, academicWorksGrade, 3); 3",
            "max(1, min(grade / 2, 5)); 4"
    })
    void functions(String formula, String expected) {
        assertThat(eval(formula)).isEqualByComparingTo(expected);
    }

    @Test
    @DisplayName("Division keeps 16 significant digits instead of failing on non-terminating decimals")
    void divisionIsNotTruncated() {
        assertThat(eval("grade / 3")).isEqualByComparingTo("2.666666666666667");
    }

    @Test
    @DisplayName("Unknown variables are rejected when parsing, listing the available ones")
    void unknownVariableIsRejected() {
        assertThatThrownBy(() -> GradeFormula.parse("grade * bonus"))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("Unknown variable 'bonus'")
                .hasMessageContaining("academicWorksGrade")
                .hasMessageContaining("position 9");
    }

    @Test
    @DisplayName("Unknown functions are rejected when parsing")
    void unknownFunctionIsRejected() {
        assertThatThrownBy(() -> GradeFormula.parse("avg(grade, 2)"))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("Unknown function 'avg'");
    }

    @ParameterizedTest(name = "\"{0}\"")
    @DisplayName("Malformed formulas are rejected when parsing")
    @ValueSource(strings = {"grade +", "(grade", "grade)", "grade 2", "1..2", "grade ^ 2", "min()", "*2", "GRADE"})
    void malformedFormulasAreRejected(String formula) {
        assertThatThrownBy(() -> GradeFormula.parse(formula))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("Invalid formula");
    }

    @ParameterizedTest(name = "\"{0}\"")
    @DisplayName("Blank formulas are rejected")
    @ValueSource(strings = {"", "   "})
    void blankFormulaIsRejected(String formula) {
        assertThatThrownBy(() -> GradeFormula.parse(formula))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("empty");
    }

    @Test
    @DisplayName("Formulas longer than 200 characters are rejected")
    void tooLongFormulaIsRejected() {
        assertThatThrownBy(() -> GradeFormula.parse("grade" + " + 1".repeat(50)))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("longer than 200");
    }

    @Test
    @DisplayName("Division by zero fails on evaluation, not on parsing")
    void divisionByZeroFailsOnEvaluation() {
        GradeFormula formula = GradeFormula.parse("grade / (examGrade - 6)");

        assertThatThrownBy(() -> formula.evaluate(VARIABLES))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("divides by zero");
    }
}
