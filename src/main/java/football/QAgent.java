package football;

import java.util.Arrays;
import java.util.Random;
import java.util.function.LongConsumer;

/**
 * QR: обычное Q-обучение. Команда A обучается, команда B играет случайно.
 * Игроки команды A используют одну общую таблицу.
 */
public class QAgent implements Agent {
    private static final double EXPLORE = 0.2;

    private final Game game;
    private final double[][] q;

    public QAgent(Game game) {
        this.game = game;
        this.q = new double[game.observations()][Game.ACTIONS];
        for (double[] row : q) {
            Arrays.fill(row, 1.0);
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
                    act[p] = rnd.nextDouble() < EXPLORE ? rnd.nextInt(Game.ACTIONS) : best(obs[p], rnd);
                } else {
                    act[p] = rnd.nextInt(Game.ACTIONS);
                }
            }
            StepResult r = game.step(s, act, rnd);
            for (int p = 0; p < k; p++) {
                double target = r.reward() != 0 ? r.reward()
                        : Game.GAMMA * max(q[game.observe(r.next(), p)]);
                q[obs[p]][act[p]] = (1 - alpha) * q[obs[p]][act[p]] + alpha * target;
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
        return best(observation, rnd);
    }

    private int best(int o, Random rnd) {
        double[] row = q[o];
        int bestA = 0;
        int ties = 1;
        for (int a = 1; a < row.length; a++) {
            if (row[a] > row[bestA] + 1e-12) {
                bestA = a;
                ties = 1;
            } else if (Math.abs(row[a] - row[bestA]) <= 1e-12 && rnd.nextInt(++ties) == 0) {
                bestA = a;
            }
        }
        return bestA;
    }

    private static double max(double[] row) {
        double m = row[0];
        for (double x : row) {
            m = Math.max(m, x);
        }
        return m;
    }
}
