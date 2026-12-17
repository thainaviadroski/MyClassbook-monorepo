package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Custom formula of an academic work grade (ASSIGNMENT / PROJECT / PARTICIPATION): turns the value the teacher
 * entered into the points the work adds to the period grade.
 * <p>
 * Syntax: numbers ({@code 2}, {@code 0.5}), the variables in {@link #VARIABLES}, {@code + - * /}, parentheses
 * and the functions {@code min(a, b, ...)} and {@code max(a, b, ...)}. Variable and function names are
 * case-sensitive. Example: {@code grade / 10 * academicWorksGrade / 2} (a work graded 0 to 10 worth half the
 * period's academic works points).
 * <p>
 * Evaluation uses {@link MathContext#DECIMAL64} and is not rounded, like the other calculated values.
 */
public final class GradeFormula {

    public static final int MAX_LENGTH = 200;

    // Value the teacher entered in the grade
    public static final String GRADE = "grade";
    // Limits of the grade's period (GradeDistributions)
    public static final String ACADEMIC_WORKS_GRADE = "academicWorksGrade";
    public static final String EXAM_GRADE = "examGrade";
    public static final String FINAL_GRADE = "finalGrade";

    public static final Set<String> VARIABLES = Set.of(GRADE, ACADEMIC_WORKS_GRADE, EXAM_GRADE, FINAL_GRADE);
    private static final Set<String> FUNCTIONS = Set.of("min", "max");

    private final String source;
    private final Node root;

    private GradeFormula(String source, Node root) {
        this.source = source;
        this.root = root;
    }

    /**
     * Parses and checks the formula (syntax, variables and functions).
     *
     * @throws InvalidFormulaException when the formula is not valid
     */
    public static GradeFormula parse(String formula) {
        if (formula == null || formula.isBlank()) {
            throw new InvalidFormulaException("Formula is empty");
        }
        if (formula.length() > MAX_LENGTH) {
            throw new InvalidFormulaException("Formula is longer than " + MAX_LENGTH + " characters");
        }
        Parser parser = new Parser(formula);
        Node root = parser.expression();
        parser.expectEnd();
        return new GradeFormula(formula, root);
    }

    /**
     * @param variables a value for every name in {@link #VARIABLES}
     * @throws InvalidFormulaException on a division by zero
     */
    public BigDecimal evaluate(Map<String, BigDecimal> variables) {
        return root.evaluate(variables);
    }

    public String source() {
        return source;
    }

    @Override
    public String toString() {
        return source;
    }

    // Invalid formula, or one that cannot be evaluated: answered with 422 like the other business rules
    public static class InvalidFormulaException extends BusinessRuleException {
        public InvalidFormulaException(String message) {
            super(message);
        }
    }

    private sealed interface Node permits Num, Var, Unary, Binary, Call {
        BigDecimal evaluate(Map<String, BigDecimal> variables);
    }

    private record Num(BigDecimal value) implements Node {
        public BigDecimal evaluate(Map<String, BigDecimal> variables) {
            return value;
        }
    }

    private record Var(String name) implements Node {
        public BigDecimal evaluate(Map<String, BigDecimal> variables) {
            BigDecimal value = variables.get(name);
            if (value == null) {
                throw new IllegalStateException("No value for formula variable " + name);
            }
            return value;
        }
    }

    private record Unary(Node operand) implements Node {
        public BigDecimal evaluate(Map<String, BigDecimal> variables) {
            return operand.evaluate(variables).negate();
        }
    }

    private record Binary(char operator, Node left, Node right) implements Node {
        public BigDecimal evaluate(Map<String, BigDecimal> variables) {
            BigDecimal a = left.evaluate(variables);
            BigDecimal b = right.evaluate(variables);
            return switch (operator) {
                case '+' -> a.add(b);
                case '-' -> a.subtract(b);
                case '*' -> a.multiply(b);
                case '/' -> {
                    if (b.signum() == 0) {
                        throw new InvalidFormulaException("Formula divides by zero");
                    }
                    yield a.divide(b, MathContext.DECIMAL64);
                }
                default -> throw new IllegalStateException("Unknown operator " + operator);
            };
        }
    }

    private record Call(String function, List<Node> arguments) implements Node {
        public BigDecimal evaluate(Map<String, BigDecimal> variables) {
            BigDecimal result = arguments.getFirst().evaluate(variables);
            for (Node argument : arguments.subList(1, arguments.size())) {
                BigDecimal value = argument.evaluate(variables);
                result = function.equals("min") ? result.min(value) : result.max(value);
            }
            return result;
        }
    }

    /**
     * Recursive descent parser:
     * <pre>
     * expression := term (('+' | '-') term)*
     * term       := factor (('*' | '/') factor)*
     * factor     := ('+' | '-') factor | primary
     * primary    := number | name | name '(' expression (',' expression)* ')' | '(' expression ')'
     * </pre>
     */
    private static final class Parser {

        private final String text;
        private int pos;

        Parser(String text) {
            this.text = text;
        }

        Node expression() {
            Node node = term();
            while (true) {
                if (accept('+')) {
                    node = new Binary('+', node, term());
                } else if (accept('-')) {
                    node = new Binary('-', node, term());
                } else {
                    return node;
                }
            }
        }

        private Node term() {
            Node node = factor();
            while (true) {
                if (accept('*')) {
                    node = new Binary('*', node, factor());
                } else if (accept('/')) {
                    node = new Binary('/', node, factor());
                } else {
                    return node;
                }
            }
        }

        private Node factor() {
            if (accept('+')) {
                return factor();
            }
            if (accept('-')) {
                return new Unary(factor());
            }
            return primary();
        }

        private Node primary() {
            skipSpaces();
            if (pos >= text.length()) {
                throw error("Formula ends unexpectedly");
            }
            char c = text.charAt(pos);
            if (accept('(')) {
                Node node = expression();
                expect(')');
                return node;
            }
            if (Character.isDigit(c) || c == '.') {
                return number();
            }
            if (Character.isLetter(c)) {
                return nameOrCall();
            }
            throw error("Unexpected '" + c + "'");
        }

        private Node number() {
            int start = pos;
            while (pos < text.length() && (Character.isDigit(text.charAt(pos)) || text.charAt(pos) == '.')) {
                pos++;
            }
            String digits = text.substring(start, pos);
            try {
                return new Num(new BigDecimal(digits));
            } catch (NumberFormatException e) {
                pos = start;
                throw error("Invalid number '" + digits + "'");
            }
        }

        private Node nameOrCall() {
            int start = pos;
            while (pos < text.length() && Character.isLetterOrDigit(text.charAt(pos))) {
                pos++;
            }
            String name = text.substring(start, pos);
            if (accept('(')) {
                if (!FUNCTIONS.contains(name)) {
                    pos = start;
                    throw error("Unknown function '" + name + "' (available: min, max)");
                }
                List<Node> arguments = new ArrayList<>();
                do {
                    arguments.add(expression());
                } while (accept(','));
                expect(')');
                return new Call(name, arguments);
            }
            if (!VARIABLES.contains(name)) {
                pos = start;
                throw error("Unknown variable '" + name + "' (available: " + GRADE + ", " + ACADEMIC_WORKS_GRADE
                        + ", " + EXAM_GRADE + ", " + FINAL_GRADE + ")");
            }
            return new Var(name);
        }

        void expectEnd() {
            skipSpaces();
            if (pos < text.length()) {
                throw error("Unexpected '" + text.charAt(pos) + "'");
            }
        }

        private void expect(char c) {
            if (!accept(c)) {
                throw error("Expected '" + c + "'");
            }
        }

        private boolean accept(char c) {
            skipSpaces();
            if (pos < text.length() && text.charAt(pos) == c) {
                pos++;
                return true;
            }
            return false;
        }

        private void skipSpaces() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
        }

        private InvalidFormulaException error(String message) {
            return new InvalidFormulaException("Invalid formula: " + message + " at position " + (pos + 1));
        }
    }
}
