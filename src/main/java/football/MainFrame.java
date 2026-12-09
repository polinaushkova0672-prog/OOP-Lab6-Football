package football;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainFrame extends JFrame {
    private static final String MR_LABEL = "MR — minimax-Q";
    private static final String QR_LABEL = "QR — Q-обучение";
    private static final int MAX_TRAINING_STEPS = 100_000_000;
    private final JSpinner widthSp = new JSpinner(new SpinnerNumberModel(5, 4, 12, 1));
    private final JSpinner heightSp = new JSpinner(new SpinnerNumberModel(4, 2, 10, 1));
    private final JComboBox<Integer> playersBox = new JComboBox<>(new Integer[]{2, 4});
    private final JButton createBtn = new JButton("Создать поле");
    private final JSpinner stepsSp = new JSpinner(new SpinnerNumberModel(1_000_000, 1, MAX_TRAINING_STEPS, 1));
    private final JButton trainBtn = new JButton("Обучить MR и QR");
    private final JProgressBar bar = new JProgressBar(0, 100);

    private final FieldPanel field = new FieldPanel();
    private final JComboBox<String> strategyBox = new JComboBox<>(new String[]{MR_LABEL, QR_LABEL});
    private final JButton playBtn = new JButton("Старт");
    private final JButton stepBtn = new JButton("Шаг");
    private final JButton backBtn = new JButton("Шаг назад");
    private final JSlider delaySlider = new JSlider(50, 1000, 300);
    private final JLabel statusLabel = new JLabel(" ");
    private final JTextArea logArea = new JTextArea();

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[][]{{MR_LABEL, "", "", "", "", ""}, {QR_LABEL, "", "", "", "", ""}},
            new Object[]{"Стратегия A", "Игры всего", "Победы A", "Победы B", "Ничьи", "% побед A без ничьих"}) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    /** Снимок демонстрации перед ходом - для кнопки «Шаг назад». */
    private record Frame(State state, State lastPrev, int[] lastAct,
                         int goalsA, int goalsB, int draws, int stepNo, int logLength) {
    }

    private final Random rnd = new Random();
    private final Timer timer;
    private final List<Frame> history = new ArrayList<>();

    private Game game = new Game(5, 4, 2);
    private MinimaxQAgent mr;
    private QAgent qr;
    private boolean training;

    private State state;
    private State lastPrev;
    private int[] lastAct;
    private int goalsA;
    private int goalsB;
    private int draws;
    private int stepNo;

    public MainFrame() {
        super("Футбол: minimax-Q и Q-обучение");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("Ширина:"));
        row1.add(widthSp);
        row1.add(new JLabel("Высота:"));
        row1.add(heightSp);
        row1.add(new JLabel("Игроков:"));
        row1.add(playersBox);
        row1.add(createBtn);
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(new JLabel("Шагов на каждую стратегию:"));
        stepsSp.setEditor(new JSpinner.NumberEditor(stepsSp, "0"));
        JFormattedTextField stepsField = ((JSpinner.NumberEditor) stepsSp.getEditor()).getTextField();
        stepsField.setColumns(10);
        stepsField.setFocusLostBehavior(JFormattedTextField.PERSIST);
        row2.add(stepsSp);
        row2.add(trainBtn);
        bar.setStringPainted(true);
        row2.add(bar);
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(row1);
        top.add(row2);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(new JLabel("Стратегия команды A (B играет случайно):"));
        controls.add(strategyBox);
        controls.add(playBtn);
        controls.add(stepBtn);
        controls.add(backBtn);
        controls.add(new JLabel("Задержка, мс:"));
        delaySlider.setPreferredSize(new Dimension(130, 24));
        controls.add(delaySlider);
        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusRow.add(statusLabel);

        JTable table = new JTable(tableModel);
        table.setToolTipText("100 000 тестовых шагов для каждой стратегии. Процент = победы A / (победы A + победы B) × 100.");
        table.setPreferredScrollableViewportSize(new Dimension(500, 40));
        JPanel bottom = new JPanel(new BorderLayout());
        JPanel bottomTop = new JPanel();
        bottomTop.setLayout(new BoxLayout(bottomTop, BoxLayout.Y_AXIS));
        bottomTop.add(controls);
        bottomTop.add(statusRow);
        bottom.add(bottomTop, BorderLayout.NORTH);
        bottom.add(new JScrollPane(table), BorderLayout.CENTER);

        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setPreferredSize(new Dimension(430, 300));
        JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.add(new JLabel(" Лог (клетка = (столбец, строка), с 1 от левого верхнего угла)"), BorderLayout.NORTH);
        logPanel.add(logScroll, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(field, BorderLayout.CENTER);
        add(logPanel, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        createBtn.addActionListener(e -> createField());
        trainBtn.addActionListener(e -> train());
        playBtn.addActionListener(e -> togglePlay());
        stepBtn.addActionListener(e -> {
            stopTimer();
            doStep();
        });
        backBtn.addActionListener(e -> {
            stopTimer();
            stepBack();
        });
        timer = new Timer(delaySlider.getValue(), e -> doStep());
        delaySlider.addChangeListener(e -> timer.setDelay(delaySlider.getValue()));

        resetGame();
        pack();
        setLocationRelativeTo(null);
    }

    // ---------- поле ----------

    /** Создаёт поле по заданным размерам. Если размер или число игроков изменились, обучение сбрасывается. */
    private void createField() {
        stopTimer();
        int w = (Integer) widthSp.getValue();
        int h = (Integer) heightSp.getValue();
        int n = (Integer) playersBox.getSelectedItem();
        boolean same = w == game.width && h == game.height && n == game.players;
        if (!same) {
            game = new Game(w, h, n);
            mr = null;
            qr = null;
            bar.setValue(0);
            for (int row = 0; row < 2; row++) {
                for (int column = 1; column < tableModel.getColumnCount(); column++) {
                    tableModel.setValueAt("", row, column);
                }
            }
        }
        resetGame();
    }

    private void resetGame() {
        history.clear();
        logArea.setText("");
        state = game.initialState(rnd);
        lastPrev = null;
        lastAct = null;
        goalsA = 0;
        goalsB = 0;
        draws = 0;
        stepNo = 0;
        refresh();
    }

    private void refresh() {
        field.show(game, state, lastPrev, lastAct);
        statusLabel.setText("Шаг " + stepNo + "   |   Голы: A " + goalsA + " : " + goalsB + " B   |   Ничьих: " + draws);
        updateButtons();
    }

    private void updateButtons() {
        boolean trained = mr != null && qr != null && !training;
        playBtn.setEnabled(trained);
        stepBtn.setEnabled(trained);
        backBtn.setEnabled(trained && !history.isEmpty());
        createBtn.setEnabled(!training);
        trainBtn.setEnabled(!training);
        stepsSp.setEnabled(!training);
        widthSp.setEnabled(!training);
        heightSp.setEnabled(!training);
        playersBox.setEnabled(!training);
    }

    // ---------- обучение ----------

    private void train() {
        try {
            stepsSp.commitEdit();
        } catch (ParseException ex) {
            JOptionPane.showMessageDialog(this, "Введите целое число шагов от 1 до " + MAX_TRAINING_STEPS + ".");
            ((JSpinner.NumberEditor) stepsSp.getEditor()).getTextField().requestFocusInWindow();
            return;
        }
        stopTimer();
        final int w = (Integer) widthSp.getValue();
        final int h = (Integer) heightSp.getValue();
        final int n = (Integer) playersBox.getSelectedItem();
        final long steps = ((Number) stepsSp.getValue()).longValue();
        final Game g = new Game(w, h, n);

        training = true;
        bar.setValue(0);
        updateButtons();

        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            private MinimaxQAgent mrAgent;
            private QAgent qrAgent;
            private Simulation.Result rMR;
            private Simulation.Result rQR;

            @Override
            protected Void doInBackground() {
                Random r = new Random();
                mrAgent = new MinimaxQAgent(g);
                mrAgent.train(steps, r, done -> setProgress((int) (done * 50 / steps)));
                qrAgent = new QAgent(g);
                qrAgent.train(steps, r, done -> setProgress(50 + (int) (done * 50 / steps)));
                setProgress(99);
                rMR = Simulation.evaluate(g, mrAgent, Simulation.TEST_STEPS, r);
                rQR = Simulation.evaluate(g, qrAgent, Simulation.TEST_STEPS, r);
                return null;
            }

            @Override
            protected void done() {
                training = false;
                try {
                    get();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainFrame.this, "Ошибка: " + ex);
                    updateButtons();
                    return;
                }
                game = g;
                mr = mrAgent;
                qr = qrAgent;
                fillRow(0, rMR);
                fillRow(1, rQR);
                bar.setValue(100);
                resetGame();
                pack();
            }
        };
        worker.addPropertyChangeListener(e -> {
            if ("progress".equals(e.getPropertyName())) {
                bar.setValue((Integer) e.getNewValue());
            }
        });
        worker.execute();
    }

    private void fillRow(int row, Simulation.Result r) {
        tableModel.setValueAt(r.games(), row, 1);
        tableModel.setValueAt(r.winsA(), row, 2);
        tableModel.setValueAt(r.winsB(), row, 3);
        tableModel.setValueAt(r.draws(), row, 4);
        tableModel.setValueAt(r.winsA() + r.winsB() == 0 ? "—" : String.format("%.1f", r.winPercent()), row, 5);
    }

    // ---------- демонстрация ----------

    private void togglePlay() {
        if (timer.isRunning()) {
            stopTimer();
        } else {
            timer.start();
            playBtn.setText("Стоп");
        }
    }

    private void stopTimer() {
        timer.stop();
        playBtn.setText("Старт");
    }

    private static String cell(Game g, int pos) {
        return "(" + (pos % g.width + 1) + "," + (pos / g.width + 1) + ")";
    }

    /** Один шаг демонстрационной игры. */
    private void doStep() {
        if (mr == null || qr == null) {
            return;
        }
        history.add(new Frame(state, lastPrev, lastAct, goalsA, goalsB, draws, stepNo,
                logArea.getDocument().getLength()));

        Agent agent = strategyBox.getSelectedIndex() == 0 ? mr : qr;
        int[] act = new int[game.players];
        Simulation.chooseActions(game, agent, state, act, rnd);
        StepResult r = game.step(state, act, rnd);
        State before = state;
        stepNo++;

        StringBuilder line = new StringBuilder(String.format("#%d: ", stepNo));
        for (int p = 0; p < game.players; p++) {
            line.append(game.playerName(p)).append(' ').append(Game.ACTION_NAMES[act[p]])
                    .append(' ').append(cell(game, before.pos()[p]));
            if (r.reward() == 0) {
                int after = r.next().pos()[p];
                if (after != before.pos()[p]) {
                    line.append("→").append(cell(game, after));
                } else if (act[p] != Game.STAND) {
                    line.append(" (на месте)");
                }
            }
            line.append("; ");
        }

        if (r.reward() != 0) {
            if (r.reward() > 0) {
                goalsA++;
            } else {
                goalsB++;
            }
            line.append("ГОЛ команды ").append(r.reward() > 0 ? "A" : "B").append(", поле сброшено");
            state = r.next();
            lastPrev = null;
            lastAct = null;
        } else {
            State next = r.next();
            if (next.ball() != before.ball()) {
                line.append("мяч: ").append(game.playerName(before.ball()))
                        .append("→").append(game.playerName(next.ball()));
            } else {
                line.append("мяч у ").append(game.playerName(next.ball()));
            }
            if (rnd.nextDouble() < Simulation.DRAW_PROBABILITY) {
                draws++;
                line.append("; НИЧЬЯ (вероятность 0,1), поле сброшено");
                state = game.initialState(rnd);
                lastPrev = null;
                lastAct = null;
            } else {
                state = next;
                lastPrev = before;
                lastAct = act;
            }
        }
        logArea.append(line + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
        refresh();
    }

    private void stepBack() {
        if (history.isEmpty()) {
            return;
        }
        Frame f = history.remove(history.size() - 1);
        state = f.state();
        lastPrev = f.lastPrev();
        lastAct = f.lastAct();
        goalsA = f.goalsA();
        goalsB = f.goalsB();
        draws = f.draws();
        stepNo = f.stepNo();
        logArea.replaceRange("", f.logLength(), logArea.getDocument().getLength());
        refresh();
    }
}
