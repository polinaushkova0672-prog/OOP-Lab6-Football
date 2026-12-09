package football;

import java.util.Arrays;
import java.util.Random;
import java.util.function.LongConsumer;

/**
 * MR: minimax-Q обучение. Команда A обучается, команда B играет случайно.
 * Для игрока команды A "действие противника" - совместное действие команды B.
 * Игроки команды A используют одну общую таблицу.
 */
public class MinimaxQAgent implements Agent {
    private static final double EXPLORE = 0.2;

    private final Game game;
    private final double[][][] q; // q[наблюдение][своё действие][действие противника]
    private final double[] v;
    private final double[][] pi;

    public MinimaxQAgent(Game game) {
        this.game = game;
        int n = game.observations();
        int opp = game.opponentActions();
        q = new double[n][Game.ACTIONS][opp];
        v = new double[n];
        pi = new double[n][Game.ACTIONS];
        for (int s = 0; s < n; s++) {
            for (double[] row : q[s]) {
                Arrays.fill(row, 1.0);
            }
            v[s] = 1.0;
            Arrays.fill(pi[s], 1.0 / Game.ACTIONS);
        }
    }

    public void train(long steps, Random rnd, LongConsumer progress) {
        int k = game.teamSize;
        double alpha = 1.0;
        double decay = Math.pow(0.01, 1.0 / steps);
        State s = game.initialState(rnd);
        int[] act = new int[game.players];
        int[] obs = new int[k];
        for (long i = 0; i < steps; i++) {
            for (int p = 0; p < game.players; p++) {
                if (p < k) {
                    obs[p] = game.observe(s, p);
                    act[p] = rnd.nextDouble() < EXPLORE ? rnd.nextInt(Game.ACTIONS) : sample(pi[obs[p]], rnd);
                } else {
                    act[p] = rnd.nextInt(Game.ACTIONS);
                }
            }
            int o = game.encodeOpponent(act);
            StepResult r = game.step(s, act, rnd);
            for (int p = 0; p < k; p++) {
                int ob = obs[p];
                double target = r.reward() != 0 ? r.reward() : Game.GAMMA * v[game.observe(r.next(), p)];
                q[ob][act[p]][o] = (1 - alpha) * q[ob][act[p]][o] + alpha * target;
                v[ob] = MatrixGame.solve(q[ob], pi[ob]);
            }
            alpha *= decay;
            s = r.next();
            if (progress != null && (i & 0xFFFF) == 0) {
                progress.accept(i);
            }
        }
    }

    @Override
    public int chooseAction(int observation, Random rnd) {
        return sample(pi[observation], rnd);
    }

    private static int sample(double[] p, Random rnd) {
        double x = rnd.nextDouble();
        double acc = 0;
        for (int a = 0; a < p.length; a++) {
            acc += p[a];
            if (x < acc) {
                return a;
            }
        }
        return p.length - 1;
    }
}
