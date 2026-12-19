package client;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Peringkat akhir + tombol Main lagi (khusus host). */
public class ResultPanel extends Theme.Backdrop {
    private final RankList rankList = new RankList();
    private final Theme.Btn againBtn = new Theme.Btn("Main lagi", Theme.Kind.PRIMARY);
    private final JLabel waitLabel = Theme.label(" ", Theme.head(Font.ITALIC, 15), Theme.MUTED);
    private final JLabel subtitle = Theme.label(" ", Theme.head(Font.ITALIC, 20), Theme.MUTED);

    public ResultPanel(MainFrame frame) {
        super(new GridBagLayout());
        setBorder(new EmptyBorder(30, 50, 30, 50));

        JPanel inner = Theme.plain(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();

        // judul + piringan kecil
        Theme.Record rec = new Theme.Record(110);
        rec.setLabel("1", Theme.MUSTARD);
        JPanel head = Theme.plain(new GridBagLayout());
        GridBagConstraints h = new GridBagConstraints();
        h.gridx = 0; h.gridheight = 2; h.insets = new Insets(0, 0, 0, 20);
        head.add(rec, h);
        h.gridx = 1; h.gridheight = 1; h.insets = new Insets(0, 0, 0, 0); h.anchor = GridBagConstraints.SOUTHWEST;
        head.add(Theme.label("Hasil akhir", Theme.head(Font.BOLD, 40), Theme.CREAM), h);
        h.gridy = 1; h.anchor = GridBagConstraints.NORTHWEST;
        head.add(subtitle, h);
        g.gridx = 0; g.gridy = 0; g.anchor = GridBagConstraints.WEST;
        inner.add(head, g);

        // daftar peringkat
        Theme.Panel card = new Theme.Panel(new BorderLayout(), 560);
        card.setBorder(new EmptyBorder(14, 24, 14, 24));
        JScrollPane sp = new JScrollPane(rankList);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setBorder(null);
        sp.setPreferredSize(new Dimension(520, 280));
        card.add(sp, BorderLayout.CENTER);
        g.gridy = 1; g.insets = new Insets(20, 0, 0, 0); g.fill = GridBagConstraints.HORIZONTAL;
        inner.add(card, g);

        // tombol
        JPanel btns = Theme.plain(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        Theme.Btn exitBtn = new Theme.Btn("Keluar", Theme.Kind.GHOST);
        btns.add(waitLabel);
        btns.add(againBtn);
        btns.add(exitBtn);
        g.gridy = 2; g.insets = new Insets(16, 0, 0, 0);
        inner.add(btns, g);

        add(inner);
        againBtn.addActionListener(e -> frame.startGame());
        exitBtn.addActionListener(e -> frame.leaveRoom());
    }

    /** ranking: "nama:skor,nama:skor" (sudah urut dari tertinggi) */
    public void show(String ranking, boolean host) {
        rankList.set(ranking);
        String top = rankList.topName();
        subtitle.setText(top.isEmpty() ? " " : top + " juara kali ini");
        setHost(host);
    }

    public void setHost(boolean host) {
        againBtn.setEnabled(host);
        waitLabel.setText(host ? " " : "Menunggu host memulai lagi");
    }

    private static class RankList extends JComponent {
        private static final int ROW = 66;
        private final List<String> names = new ArrayList<>();
        private final List<Integer> scores = new ArrayList<>();

        void set(String ranking) {
            names.clear();
            scores.clear();
            for (String e : ranking.split(",")) {
                String[] kv = e.split(":");
                if (kv.length < 2) continue;
                try { scores.add(Integer.parseInt(kv[1].trim())); names.add(kv[0]); } catch (NumberFormatException ignored) {}
            }
            revalidate();
            repaint();
        }

        String topName() { return names.isEmpty() ? "" : names.get(0); }

        @Override public Dimension getPreferredSize() { return new Dimension(480, Math.max(1, names.size()) * ROW); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth();
            int max = 1;
            for (int s : scores) max = Math.max(max, s);
            for (int i = 0; i < names.size(); i++) {
                int y = i * ROW;
                boolean first = i == 0;
                if (first) { // penanda juara: garis mustard di kiri
                    g.setColor(Theme.MUSTARD);
                    g.fill(new RoundRectangle2D.Float(0, y + 10, 4, ROW - 20, 4, 4));
                }
                g.setFont(Theme.head(Font.BOLD, 30));
                g.setColor(first ? Theme.MUSTARD : Theme.MUTED);
                FontMetrics fm = g.getFontMetrics();
                String rank = String.valueOf(i + 1);
                g.drawString(rank, 14 + (30 - fm.stringWidth(rank)) / 2f, y + (ROW + fm.getAscent() - fm.getDescent()) / 2f);

                Theme.drawAvatar(g, names.get(i), 62, y + 15, 36);

                g.setFont(Theme.body(Font.BOLD, 19));
                g.setColor(Theme.CREAM);
                g.drawString(names.get(i), 112, y + 31);

                int barX = 112, barW = w - barX - 120;
                g.setColor(Theme.PLUM3);
                g.fill(new RoundRectangle2D.Float(barX, y + 41, barW, 6, 6, 6));
                g.setColor(first ? Theme.MUSTARD : Theme.LABELS[1]);
                g.fill(new RoundRectangle2D.Float(barX, y + 41, Math.max(6, barW * scores.get(i) / (float) max), 6, 6, 6));

                String sc = String.valueOf(scores.get(i));
                g.setFont(Theme.head(Font.BOLD, 26));
                g.setColor(Theme.CREAM);
                FontMetrics f1 = g.getFontMetrics();
                g.setFont(Theme.body(Font.PLAIN, 14));
                FontMetrics f2 = g.getFontMetrics();
                int unitW = f2.stringWidth(" poin");
                g.setFont(Theme.head(Font.BOLD, 26));
                g.drawString(sc, w - unitW - f1.stringWidth(sc) - 6, y + (ROW + f1.getAscent() - f1.getDescent()) / 2f);
                g.setFont(Theme.body(Font.PLAIN, 14));
                g.setColor(Theme.MUTED);
                g.drawString(" poin", w - unitW - 6, y + (ROW + f1.getAscent() - f1.getDescent()) / 2f);

                if (i < names.size() - 1) {
                    g.setColor(Theme.PLUM3);
                    g.drawLine(14, y + ROW - 1, w, y + ROW - 1);
                }
            }
            g.dispose();
        }
    }
}
