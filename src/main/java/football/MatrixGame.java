package football;

/**
 * Решение матричной игры (линейное программирование симплекс-методом).
 * Игрок-максимизатор выбирает смешанную стратегию pi по строкам матрицы q[a][o],
 * противник выбирает столбец o и минимизирует выигрыш.
 */
public final class MatrixGame {
    private static final double EPS = 1e-9;

    private MatrixGame() {
    }

    /**
     * @param q  матрица выигрышей [действие игрока][действие противника]
     * @param pi сюда записывается оптимальная смешанная стратегия
     * @return цена игры
     */
    public static double solve(double[][] q, double[] pi) {
        int m = q.length;
        int n = q[0].length;

        // сдвигаем матрицу, чтобы все элементы были >= 1 (цена игры > 0)
        double min = Double.MAX_VALUE;
        for (double[] row : q) {
            for (double x : row) {
                min = Math.min(min, x);
            }
        }
        double shift = 1 - min;

        // двойственная задача: max sum(y) при M*y <= 1, y >= 0
        int cols = n + m + 1;
        double[][] t = new double[m + 1][cols];
        int[] basis = new int[m];
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                t[i][j] = q[i][j] + shift;
            }
            t[i][n + i] = 1;
            t[i][cols - 1] = 1;
            basis[i] = n + i;
        }
        for (int j = 0; j < n; j++) {
            t[m][j] = -1;
        }

        while (true) {
            int pc = -1;
            for (int j = 0; j < cols - 1; j++) { // правило Бленда
                if (t[m][j] < -EPS) {
                    pc = j;
                    break;
                }
            }
            if (pc < 0) {
                break;
            }
            int pr = -1;
            double best = Double.MAX_VALUE;
            for (int i = 0; i < m; i++) {
                if (t[i][pc] > EPS) {
                    double ratio = t[i][cols - 1] / t[i][pc];
                    if (pr < 0 || ratio < best - EPS
                            || (Math.abs(ratio - best) <= EPS && basis[i] < basis[pr])) {
                        best = ratio;
                        pr = i;
                    }
                }
            }
            if (pr < 0) {
                break;
            }
            double p = t[pr][pc];
            for (int j = 0; j < cols; j++) {
                t[pr][j] /= p;
            }
            for (int i = 0; i <= m; i++) {
                if (i != pr && t[i][pc] != 0) {
                    double f = t[i][pc];
                    for (int j = 0; j < cols; j++) {
                        t[i][j] -= f * t[pr][j];
                    }
                }
            }
            basis[pr] = pc;
        }

        double z = t[m][cols - 1];
        double sum = 0;
        for (int a = 0; a < m; a++) {
            pi[a] = Math.max(0, t[m][n + a]);
            sum += pi[a];
        }
        for (int a = 0; a < m; a++) {
            pi[a] /= sum;
        }
        return 1 / z - shift;
    }
}
