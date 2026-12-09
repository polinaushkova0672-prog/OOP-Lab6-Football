package football;

import java.util.Random;

/**
 * Правила игры «Футбол» на сетке width x height.
 * Игроки 0..teamSize-1 - команда A (бьёт в левые ворота), остальные - команда B (правые ворота).
 * Поддерживается 2 игрока (A, B) и 4 игрока (A1, A2 против B1, B2). Мяч один.
 */
public class Game {
    public static final int N = 0, S = 1, E = 2, W = 3, STAND = 4;
    public static final int ACTIONS = 5;
    public static final String[] ACTION_NAMES = {"С", "Ю", "В", "З", "Стоять"};
    public static final double GAMMA = 0.9;

    private static final int[] DX = {0, 0, 1, -1, 0};
    private static final int[] DY = {-1, 1, 0, 0, 0};

    public final int width;
    public final int height;
    public final int cells;
    public final int players;
    public final int teamSize;
    private final int goalFrom;
    private final int goalTo;
    private final int secondRow;

    public Game(int width, int height, int players) {
        if (width < 4 || height < 2) {
            throw new IllegalArgumentException("Минимальный размер поля 4x2");
        }
        if (players != 2 && players != 4) {
            throw new IllegalArgumentException("Число игроков: 2 или 4");
        }
        this.width = width;
        this.height = height;
        this.cells = width * height;
        this.players = players;
        this.teamSize = players / 2;
        // ворота занимают одну или две средние строки
        this.goalFrom = (height - 1) / 2;
        this.goalTo = height / 2;
        this.secondRow = goalTo != goalFrom ? goalTo : goalFrom + 1;
    }

    public boolean isTeamA(int p) {
        return p < teamSize;
    }

    public String playerName(int p) {
        if (players == 2) {
            return p == 0 ? "A" : "B";
        }
        return (isTeamA(p) ? "A" : "B") + (p % teamSize + 1);
    }

    public boolean isGoalRow(int y) {
        return y >= goalFrom && y <= goalTo;
    }

    // ---- наблюдение игрока команды A (по нему строится таблица обучения) ----

    /** Число различных наблюдений. */
    public int observations() {
        return players == 2 ? cells * cells * 2 : cells * (1 + 2 * cells);
    }

    /**
     * Наблюдение игрока p команды A.
     * 2 игрока: полное состояние (клетка A, клетка B, владелец мяча).
     * 4 игрока: полное состояние слишком велико для таблицы (cells^4 * 4), поэтому игрок видит
     * свою клетку и мяч: у него самого / у партнёра (клетка) / у соперника (клетка).
     */
    public int observe(State s, int p) {
        if (players == 2) {
            return (s.pos()[0] * cells + s.pos()[1]) * 2 + s.ball();
        }
        int h = s.ball();
        int code;
        if (h == p) {
            code = 0;
        } else if (isTeamA(h)) {
            code = 1 + s.pos()[h];
        } else {
            code = 1 + cells + s.pos()[h];
        }
        return s.pos()[p] * (1 + 2 * cells) + code;
    }

    /** Число совместных действий команды B (противник для игрока команды A). */
    public int opponentActions() {
        int n = 1;
        for (int i = 0; i < teamSize; i++) {
            n *= ACTIONS;
        }
        return n;
    }

    /** Номер совместного действия команды B. */
    public int encodeOpponent(int[] act) {
        int o = 0;
        for (int j = teamSize - 1; j >= 0; j--) {
            o = o * ACTIONS + act[teamSize + j];
        }
        return o;
    }

    // ---- начальное состояние и ход ----

    /** Начальное состояние: команда A справа, команда B слева, мяч у случайного игрока. */
    public State initialState(Random rnd) {
        int[] rows = {goalFrom, secondRow};
        int[] pos = new int[players];
        for (int j = 0; j < teamSize; j++) {
            pos[j] = rows[j] * width + (width - 2);
            pos[teamSize + j] = rows[teamSize == 1 ? 1 : 1 - j] * width + 1;
        }
        return new State(pos, rnd.nextInt(players));
    }

    /** Один ход: все игроки выбирают действия, выполняются в случайном порядке. */
    public StepResult step(State s, int[] act, Random rnd) {
        int[] pos = s.pos().clone();
        int ball = s.ball();

        int[] order = new int[players];
        for (int i = 0; i < players; i++) {
            order[i] = i;
        }
        for (int i = players - 1; i > 0; i--) { // случайный порядок
            int j = rnd.nextInt(i + 1);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }

        for (int who : order) {
            if (act[who] == STAND) {
                continue;
            }
            int nx = pos[who] % width + DX[act[who]];
            int ny = pos[who] / width + DY[act[who]];

            // игрок с мячом заходит в ворота своей команды - гол
            if (ball == who && isGoal(who, nx, ny)) {
                return new StepResult(initialState(rnd), isTeamA(who) ? 1 : -1);
            }
            // за пределы поля - остаётся на месте
            if (nx < 0 || nx >= width || ny < 0 || ny >= height) {
                continue;
            }
            int np = ny * width + nx;
            // клетка занята другим игроком: хода нет, а мяч (если он был у идущего) переходит к неподвижному
            int occupant = -1;
            for (int q = 0; q < players; q++) {
                if (q != who && pos[q] == np) {
                    occupant = q;
                    break;
                }
            }
            if (occupant >= 0) {
                if (ball == who) {
                    ball = occupant;
                }
                continue;
            }
            pos[who] = np;
        }
        return new StepResult(new State(pos, ball), 0);
    }

    /** Ворота команды A слева, ворота команды B справа. */
    private boolean isGoal(int who, int nx, int ny) {
        if (!isGoalRow(ny)) {
            return false;
        }
        return isTeamA(who) ? nx == -1 : nx == width;
    }
}
