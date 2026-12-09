package football;

import javax.swing.*;
import java.awt.*;

/** Отрисовка поля, ворот, игроков, мяча и стрелок последнего хода. */
public class FieldPanel extends JPanel {
    private static final Color COLOR_A = new Color(220, 80, 70);
    private static final Color COLOR_B = new Color(70, 110, 220);
    private static final int[] DX = {0, 0, 1, -1, 0};
    private static final int[] DY = {-1, 1, 0, 0, 0};

    private Game game;
    private State state;
    private State prev;   // состояние до последнего хода (null - стрелки не рисуются)
    private int[] actions; // действия последнего хода

    public FieldPanel() {
        setPreferredSize(new Dimension(700, 420));
        setBackground(Color.WHITE);
    }

    public void show(Game game, State state, State prev, int[] actions) {
        this.game = game;
        this.state = state;
        this.prev = prev;
        this.actions = actions;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (game == null) {
            return;
        }
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int cols = game.width + 2;
        int rows = game.height;
        int availH = getHeight() - 36;
        int cell = Math.max(10, Math.min((getWidth() - 20) / cols, (availH - 10) / rows));
        int ox = (getWidth() - cell * cols) / 2;
        int oy = (availH - cell * rows) / 2 + 4;

        g.setStroke(new BasicStroke(2f));
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < game.width; x++) {
                g.setColor(new Color(200, 235, 200));
                g.fillRect(ox + (x + 1) * cell, oy + y * cell, cell, cell);
                g.setColor(new Color(40, 90, 120));
                g.drawRect(ox + (x + 1) * cell, oy + y * cell, cell, cell);
            }
            if (game.isGoalRow(y)) {
                g.setColor(new Color(255, 215, 210)); // ворота A (слева)
                g.fillRect(ox, oy + y * cell, cell, cell);
                g.setColor(new Color(40, 90, 120));
                g.drawRect(ox, oy + y * cell, cell, cell);
                g.setColor(new Color(210, 220, 255)); // ворота B (справа)
                g.fillRect(ox + (game.width + 1) * cell, oy + y * cell, cell, cell);
                g.setColor(new Color(40, 90, 120));
                g.drawRect(ox + (game.width + 1) * cell, oy + y * cell, cell, cell);
            }
        }

        // пунктирные круги - где игрок был до хода
        if (prev != null) {
            for (int p = 0; p < game.players; p++) {
                if (prev.pos()[p] != state.pos()[p]) {
                    drawGhost(g, prev.pos()[p], game.isTeamA(p) ? COLOR_A : COLOR_B, ox, oy, cell);
                }
            }
        }

        for (int p = 0; p < game.players; p++) {
            drawPlayer(g, state.pos()[p], game.playerName(p), game.isTeamA(p) ? COLOR_A : COLOR_B,
                    state.ball() == p, ox, oy, cell);
        }

        // стрелки выбранных действий
        if (prev != null && actions != null) {
            for (int p = 0; p < game.players; p++) {
                drawAction(g, state.pos()[p], actions[p], ox, oy, cell);
            }
        }

        // легенда
        g.setColor(Color.DARK_GRAY);
        g.setFont(getFont().deriveFont(Font.PLAIN, 12f));
        g.drawString("С ↑   Ю ↓   З ←   В →    ■ - стоять.   Стрелка - выбранное действие, пунктир - прежняя клетка.",
                10, getHeight() - 12);
    }

    private void drawGhost(Graphics2D g, int pos, Color color, int ox, int oy, int cell) {
        int x = ox + (pos % game.width + 1) * cell;
        int y = oy + (pos / game.width) * cell;
        int d = cell * 7 / 10;
        g.setColor(color);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
                new float[]{4f, 4f}, 0f));
        g.drawOval(x + (cell - d) / 2, y + (cell - d) / 2, d, d);
        g.setStroke(new BasicStroke(2f));
    }

    private void drawPlayer(Graphics2D g, int pos, String name, Color color, boolean hasBall,
                            int ox, int oy, int cell) {
        int x = ox + (pos % game.width + 1) * cell;
        int y = oy + (pos / game.width) * cell;
        int d = cell * 7 / 10;
        int px = x + (cell - d) / 2;
        int py = y + (cell - d) / 2;
        g.setColor(color);
        g.fillOval(px, py, d, d);
        g.setColor(Color.WHITE);
        g.setFont(g.getFont().deriveFont(Font.BOLD, name.length() > 1 ? d / 3f : d / 2f));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(name, px + (d - fm.stringWidth(name)) / 2, py + (d + fm.getAscent() - fm.getDescent()) / 2);
        if (hasBall) {
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(4f));
            g.drawOval(px - 3, py - 3, d + 6, d + 6);
            int b = Math.max(8, cell / 5);
            g.setColor(Color.YELLOW);
            g.fillOval(px + d - b / 2, py + d - b / 2, b, b);
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(1.5f));
            g.drawOval(px + d - b / 2, py + d - b / 2, b, b);
        }
        g.setStroke(new BasicStroke(2f));
    }

    private void drawAction(Graphics2D g, int pos, int action, int ox, int oy, int cell) {
        double cx = ox + (pos % game.width + 1) * cell + cell / 2.0;
        double cy = oy + (pos / game.width) * cell + cell / 2.0;
        g.setColor(Color.BLACK);
        if (action == Game.STAND) {
            int s = Math.max(6, cell / 8);
            g.fillRect((int) (cx - s / 2.0), (int) (cy + cell * 0.30), s, s);
            return;
        }
        double dx = DX[action];
        double dy = DY[action];
        double x1 = cx + dx * cell * 0.30;
        double y1 = cy + dy * cell * 0.30;
        double x2 = cx + dx * cell * 0.62;
        double y2 = cy + dy * cell * 0.62;
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine((int) x1, (int) y1, (int) x2, (int) y2);
        double head = Math.max(6, cell / 6.0);
        // наконечник
        double bx = x2 - dx * head;
        double by = y2 - dy * head;
        g.drawLine((int) x2, (int) y2, (int) (bx - dy * head * 0.6), (int) (by + dx * head * 0.6));
        g.drawLine((int) x2, (int) y2, (int) (bx + dy * head * 0.6), (int) (by - dx * head * 0.6));
        g.setStroke(new BasicStroke(2f));
    }
}
