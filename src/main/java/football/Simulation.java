package football;

import java.util.Random;

/** Тестирование стратегии команды A против случайной стратегии команды B. */
public final class Simulation {
    public static final long TEST_STEPS = 100_000;
    public static final double DRAW_PROBABILITY = 0.1;

    private Simulation() {
    }

    public record Result(int winsA, int winsB, int draws) {
        public int games() {
            return winsA + winsB + draws;
        }

        public double winPercent() {
            int decisiveGames = winsA + winsB;
            return decisiveGames == 0 ? 0 : 100.0 * winsA / decisiveGames;
        }
    }

    /** Заполняет act: игроки A действуют по стратегии agent, игроки B - случайно. */
    public static void chooseActions(Game game, Agent agent, State s, int[] act, Random rnd) {
        for (int p = 0; p < game.players; p++) {
            act[p] = game.isTeamA(p) ? agent.chooseAction(game.observe(s, p), rnd)
                    : rnd.nextInt(Game.ACTIONS);
        }
    }

    /** Каждый шаг с вероятностью 0,1 объявляется ничьей (игра начинается заново). */
    public static Result evaluate(Game game, Agent agent, long steps, Random rnd) {
        int winsA = 0;
        int winsB = 0;
        int draws = 0;
        int[] act = new int[game.players];
        State s = game.initialState(rnd);
        for (long i = 0; i < steps; i++) {
            chooseActions(game, agent, s, act, rnd);
            StepResult r = game.step(s, act, rnd);
            s = r.next();
            if (r.reward() > 0) {
                winsA++;
            } else if (r.reward() < 0) {
                winsB++;
            } else if (rnd.nextDouble() < DRAW_PROBABILITY) {
                draws++;
                s = game.initialState(rnd);
            }
        }
        return new Result(winsA, winsB, draws);
    }
}
