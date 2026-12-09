package football;

/** Состояние игры: клетки всех игроков и номер игрока, владеющего мячом. */
public record State(int[] pos, int ball) {
}
