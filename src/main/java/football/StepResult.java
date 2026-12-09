package football;

/**
 * Результат одного хода.
 * reward: +1 - гол забила команда A, -1 - гол забила команда B, 0 - гола не было.
 * next: следующее состояние (после гола - начальное состояние).
 */
public record StepResult(State next, int reward) {
}
