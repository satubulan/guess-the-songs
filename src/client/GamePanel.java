package client;

import common.Protocol;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Satu ronde: pertanyaan di kiri atas, piringan-timer di kanan atas, empat pilihan jawaban. */
public class GamePanel extends Theme.Backdrop {
    private final MainFrame frame;
    private final JLabel roundLabel = Theme.label(" ", Theme.head(Font.ITALIC, 19), Theme.MUTED);
    private final JLabel questionLabel = Theme.label(" ", Theme.head(Font.BOLD, 34), Theme.CREAM);
    private final JLabel hintLabel = Theme.label(" ", Theme.body(Font.PLAIN, 15), Theme.MUTED);
    private final JLabel statusLabel = Theme.label(" ", Theme.body(Font.BOLD, 18), Theme.CREAM);
    private final JLabel scoreLabel = Theme.label(" ", Theme.body(Font.PLAIN, 15), Theme.MUTED);
    private final Theme.Record record = new Theme.Record(180);
    private final OptionButton[] buttons = new OptionButton[4];
    private int selected = -1;

    public GamePanel(MainFrame frame) {
        super(new BorderLayout(0, 18));
        this.frame = frame;
        setBorder(new EmptyBorder(26, 40, 22, 40));

        // atas: teks kiri, piringan kanan
        JPanel left = Theme.plain(new GridLayout(3, 1, 0, 2));
        left.add(roundLabel);
        left.add(questionLabel);
        left.add(hintLabel);
        JPanel top = Theme.plain(new BorderLayout());
        top.add(left, BorderLayout.CENTER);
        top.add(record, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);
        record.setLabel("--", Theme.MUSTARD);
        record.setProgress(0f, Theme.MUSTARD);

        // tengah: pilihan
        JPanel grid = Theme.plain(new GridLayout(2, 2, 16, 16));
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            buttons[i] = new OptionButton(i);
            buttons[i].addActionListener(e -> onClick(idx));
            grid.add(buttons[i]);
        }
        add(grid, BorderLayout.CENTER);

        // bawah: status + skor
        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);
        scoreLabel.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel south = Theme.plain(new GridLayout(2, 1, 0, 4));
        south.add(statusLabel);
        south.add(scoreLabel);
        add(south, BorderLayout.SOUTH);
    }

    private void onClick(int idx) {
        selected = idx;
        frame.sendAnswer(idx);
        setButtonsEnabled(false); // satu kali jawab per ronde
        buttons[idx].setState(OptionButton.State.SELECTED);
        setStatus("Jawaban terkirim, menunggu hasil...", Theme.MUSTARD);
    }

    private void setButtonsEnabled(boolean on) { for (OptionButton b : buttons) b.setEnabled(on); }

    // ================= dipanggil MainFrame =================
    public void prepare(int round, int total, boolean askTitle, String[] options) {
        roundLabel.setText("Ronde " + round + " dari " + total);
        questionLabel.setText(askTitle ? "Judul lagu apa ini?" : "Siapa penyanyinya?");
        hintLabel.setText("Dengarkan potongan lagunya, lalu pilih jawaban.");
        selected = -1;
        for (int i = 0; i < 4; i++) {
            buttons[i].setVisible(i < options.length);
            if (i < options.length) buttons[i].setText(options[i]);
            buttons[i].setState(OptionButton.State.IDLE);
        }
        setButtonsEnabled(false);
        record.setSpinning(false);
        record.setLabel("--", Theme.MUSTARD);
        record.setProgress(0f, Theme.MUSTARD);
        setStatus("Memuat lagu...", Theme.MUTED);
        scoreLabel.setText(" ");
    }

    public void go() {
        setButtonsEnabled(true);
        record.setSpinning(true);
        setTimer(Protocol.ROUND_SECONDS);
        setStatus("Lagu diputar. Pilih jawabanmu!", Theme.CREAM);
    }

    public void setStatus(String s) { setStatus(s, Theme.MUSTARD); }

    private void setStatus(String s, Color c) {
        statusLabel.setText(s);
        statusLabel.setForeground(c);
    }

    public void setTimer(int sec) {
        boolean low = sec <= 5;
        record.setLabel(String.valueOf(sec), low ? Theme.BAD : Theme.MUSTARD);
        record.setProgress(Math.min(1f, sec / (float) Protocol.ROUND_SECONDS), low ? Theme.BAD : Theme.MUSTARD);
    }

    public void showResult(boolean benar, int points) {
        setButtonsEnabled(false);
        if (selected >= 0) buttons[selected].setState(benar ? OptionButton.State.CORRECT : OptionButton.State.WRONG);
        if (benar) setStatus("Benar! +" + points + " poin. Menunggu ronde selesai...", Theme.GOOD);
        else setStatus("Salah. Menunggu ronde selesai...", Theme.BAD);
    }

    public void roundEnd(int correctIdx, String winner, String info, String scores) {
        setButtonsEnabled(false);
        record.setSpinning(false);
        record.setLabel("0", Theme.PLUM3);
        record.setProgress(0f, Theme.MUSTARD);
        if (correctIdx >= 0 && correctIdx < 4) buttons[correctIdx].setState(OptionButton.State.CORRECT);
        setStatus(("-".equals(winner) ? "Belum ada jawaban benar. " : winner + " paling cepat menjawab benar. ") + info, Theme.CREAM);

        StringBuilder sb = new StringBuilder("<html>");
        for (String e : scores.split(",")) {
            String[] kv = e.split(":");
            if (kv.length < 2) continue;
            sb.append("<font color='#FFF4DC'>").append(kv[0]).append("</font> <font color='#FFC93C'><b>")
              .append(kv[1]).append("</b></font>&nbsp;&nbsp;&nbsp;&nbsp;");
        }
        scoreLabel.setText(sb.append("</html>").toString());
    }

    // ================= tombol jawaban =================
    private static class OptionButton extends JButton {
        enum State { IDLE, SELECTED, CORRECT, WRONG }

        private final int index;
        private State state = State.IDLE;
        private boolean hover;

        OptionButton(int index) {
            this.index = index;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setFont(Theme.body(Font.BOLD, 19));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        void setState(State s) { state = s; repaint(); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth(), h = getHeight();
            boolean idleOff = state == State.IDLE && !isEnabled();

            Color fill = Theme.PLUM2, border = Theme.PLUM3;
            switch (state) {
                case SELECTED: fill = new Color(0x4A3578); border = Theme.MUSTARD; break;
                case CORRECT:  fill = new Color(0x1F5F46); border = Theme.GOOD; break;
                case WRONG:    fill = new Color(0x6B2230); border = Theme.BAD; break;
                default:       if (hover && isEnabled()) border = new Color(255, 244, 220, 150);
            }
            RoundRectangle2D.Float box = new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 20, 20);
            g.setColor(fill);
            g.fill(box);
            g.setColor(border);
            g.setStroke(new BasicStroke(state == State.IDLE ? 1.5f : 2.5f));
            g.draw(box);

            // label piringan kecil berisi huruf A-D
            int d = 44, bx = 18, by = (h - d) / 2;
            Color lc = Theme.LABELS[index % 4];
            g.setColor(idleOff ? new Color(lc.getRed(), lc.getGreen(), lc.getBlue(), 110) : lc);
            g.fill(new Ellipse2D.Float(bx, by, d, d));
            g.setColor(Theme.PLUM);
            g.setFont(Theme.head(Font.BOLD, 22));
            FontMetrics lf = g.getFontMetrics();
            String letter = String.valueOf((char) ('A' + index));
            g.drawString(letter, bx + (d - lf.stringWidth(letter)) / 2f, by + (d + lf.getAscent() - lf.getDescent()) / 2f);

            // teks maksimal 2 baris
            g.setFont(getFont());
            g.setColor(idleOff ? Theme.MUTED : Theme.CREAM);
            FontMetrics fm = g.getFontMetrics();
            int tx = bx + d + 18, maxW = w - tx - 18;
            List<String> lines = wrap(getText(), fm, maxW, 2);
            int lh = fm.getHeight();
            float y = (h - lh * lines.size()) / 2f + fm.getAscent();
            for (String ln : lines) { g.drawString(ln, tx, y); y += lh; }
            g.dispose();
        }

        private static List<String> wrap(String text, FontMetrics fm, int maxW, int maxLines) {
            List<String> lines = new ArrayList<>();
            String cur = "";
            for (String word : text.split(" ")) {
                String test = cur.isEmpty() ? word : cur + " " + word;
                if (fm.stringWidth(test) <= maxW) cur = test;
                else { if (!cur.isEmpty()) lines.add(cur); cur = word; }
            }
            if (!cur.isEmpty()) lines.add(cur);
            if (lines.size() > maxLines) {
                lines = new ArrayList<>(lines.subList(0, maxLines));
                lines.set(maxLines - 1, lines.get(maxLines - 1) + "...");
            }
            for (int i = 0; i < lines.size(); i++) {
                String s = lines.get(i);
                boolean cut = false;
                while (fm.stringWidth(s) > maxW && s.length() > 1) { s = s.substring(0, s.length() - 1); cut = true; }
                lines.set(i, cut ? s.substring(0, Math.max(0, s.length() - 2)) + "..." : s);
            }
            return lines;
        }
    }
}
