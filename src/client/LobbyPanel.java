package client;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Kiri: piringan + judul. Kanan: panel untuk (1) hubungkan, (2) buat/gabung room, (3) ruang tunggu. */
public class LobbyPanel extends Theme.Backdrop {
    private final MainFrame frame;
    private final CardLayout cl = new CardLayout();
    private final JPanel body = Theme.plain(cl);

    private final Theme.Field ipField = new Theme.Field("localhost", "192.168.1.5", 14);
    private final Theme.Field nameField = new Theme.Field("", "Nama panggilan", 14);
    private final Theme.Btn connectBtn = new Theme.Btn("Hubungkan", Theme.Kind.PRIMARY);

    private final JPanel chipPanel = Theme.plain(new GridLayout(0, 2, 8, 8));
    private final List<Theme.Btn> chips = new ArrayList<>();
    private String selectedCategory;
    private int rounds = 5;
    private final JLabel roundsLabel = Theme.label("5", Theme.head(Font.BOLD, 22), Theme.CREAM);
    private final Theme.Field codeField = new Theme.Field("", "Kode 4 huruf", 6);

    private final CodeBoxes codeBoxes = new CodeBoxes();
    private final PlayerList playerList = new PlayerList();
    private final JLabel hostLabel = Theme.label(" ", Theme.body(Font.PLAIN, 14), Theme.MUTED);
    private final Theme.Btn startBtn = new Theme.Btn("Mulai game", Theme.Kind.PRIMARY);

    public LobbyPanel(MainFrame frame) {
        super(new GridBagLayout());
        this.frame = frame;
        setBorder(new EmptyBorder(30, 50, 30, 50));

        // ----- kiri: hero -----
        JPanel hero = Theme.plain(new GridBagLayout());
        Theme.Record rec = new Theme.Record(290);
        rec.setLabel("SG", Theme.MUSTARD);
        rec.setSpinning(true);
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.gridy = 0; hero.add(rec, g);
        JLabel title = Theme.label("SongGuess", Theme.head(Font.BOLD, 46), Theme.CREAM);
        g.gridy = 1; g.insets = new Insets(18, 0, 0, 0); hero.add(title, g);
        JLabel tag = Theme.label("Tebak lagunya sebelum temanmu.", Theme.head(Font.ITALIC, 18), Theme.MUTED);
        g.gridy = 2; g.insets = new Insets(4, 0, 0, 0); hero.add(tag, g);

        // ----- kanan: panel form -----
        Theme.Panel form = new Theme.Panel(new BorderLayout(), 400);
        body.add(buildConnect(), "connect");
        body.add(buildMenu(), "menu");
        body.add(buildRoom(), "room");
        form.add(body, BorderLayout.CENTER);

        GridBagConstraints m = new GridBagConstraints();
        m.gridx = 0; m.weightx = 1; m.insets = new Insets(0, 0, 0, 30);
        add(hero, m);
        m.gridx = 1; m.weightx = 0; m.insets = new Insets(0, 0, 0, 0);
        add(form, m);
    }

    // ---------- helper tata letak ----------
    private static void row(JPanel p, Component c, int y, int top) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.gridy = y; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(top, 0, 0, 0);
        p.add(c, g);
    }

    private static JLabel heading(String t) { return Theme.label(t, Theme.head(Font.BOLD, 25), Theme.CREAM); }
    private static JLabel caption(String t) { return Theme.label(t, Theme.body(Font.PLAIN, 14), Theme.MUTED); }

    // ---------- 1. hubungkan ----------
    private JPanel buildConnect() {
        JPanel p = Theme.plain(new GridBagLayout());
        row(p, heading("Masuk ke server"), 0, 0);
        row(p, caption("Alamat server (lihat di console server)"), 1, 18);
        row(p, ipField, 2, 6);
        row(p, caption("Namamu di permainan"), 3, 14);
        row(p, nameField, 4, 6);
        row(p, connectBtn, 5, 22);
        connectBtn.addActionListener(e -> frame.connect(ipField.getText(), nameField.getText()));
        nameField.addActionListener(e -> connectBtn.doClick());
        return p;
    }

    // ---------- 2. buat / gabung ----------
    private JPanel buildMenu() {
        JPanel p = Theme.plain(new GridBagLayout());
        row(p, heading("Mulai bermain"), 0, 0);
        row(p, caption("Kategori lagu"), 1, 16);
        row(p, chipPanel, 2, 6);

        JPanel stepper = Theme.plain(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        Theme.Btn minus = new Theme.Btn("-", Theme.Kind.CHIP).compact();
        Theme.Btn plus = new Theme.Btn("+", Theme.Kind.CHIP).compact();
        roundsLabel.setPreferredSize(new Dimension(34, 30));
        roundsLabel.setHorizontalAlignment(SwingConstants.CENTER);
        stepper.add(minus); stepper.add(roundsLabel); stepper.add(plus);
        minus.addActionListener(e -> setRounds(rounds - 1));
        plus.addActionListener(e -> setRounds(rounds + 1));
        JPanel roundRow = Theme.plain(new BorderLayout());
        roundRow.add(caption("Jumlah ronde"), BorderLayout.WEST);
        roundRow.add(stepper, BorderLayout.EAST);
        row(p, roundRow, 3, 14);

        Theme.Btn createBtn = new Theme.Btn("Buat room", Theme.Kind.PRIMARY);
        createBtn.addActionListener(e -> frame.createRoom(selectedCategory, rounds));
        row(p, createBtn, 4, 18);

        row(p, Theme.label("atau masuk ke room temanmu", Theme.head(Font.ITALIC, 15), Theme.MUTED), 5, 22);

        ((AbstractDocument) codeField.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override public void insertString(FilterBypass fb, int off, String s, AttributeSet a) throws BadLocationException {
                replace(fb, off, 0, s, a);
            }
            @Override public void replace(FilterBypass fb, int off, int len, String s, AttributeSet a) throws BadLocationException {
                if (s == null) { super.replace(fb, off, len, s, a); return; }
                String up = s.toUpperCase().replaceAll("[^A-Z]", "");
                int room = 4 - (fb.getDocument().getLength() - len);
                if (room <= 0) return;
                if (up.length() > room) up = up.substring(0, room);
                super.replace(fb, off, len, up, a);
            }
        });
        Theme.Btn joinBtn = new Theme.Btn("Gabung", Theme.Kind.GHOST);
        joinBtn.addActionListener(e -> frame.joinRoom(codeField.getText()));
        codeField.addActionListener(e -> joinBtn.doClick());
        JPanel joinRow = Theme.plain(new BorderLayout(10, 0));
        joinRow.add(codeField, BorderLayout.CENTER);
        joinRow.add(joinBtn, BorderLayout.EAST);
        row(p, joinRow, 6, 8);
        return p;
    }

    private void setRounds(int r) {
        rounds = Math.max(1, Math.min(50, r));
        roundsLabel.setText(String.valueOf(rounds));
    }

    // ---------- 3. ruang tunggu ----------
    private JPanel buildRoom() {
        JPanel p = Theme.plain(new GridBagLayout());
        row(p, heading("Ruang tunggu"), 0, 0);
        row(p, caption("Kasih kode ini ke temanmu"), 1, 12);
        row(p, codeBoxes, 2, 8);

        JScrollPane sp = new JScrollPane(playerList);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.setBorder(null);
        sp.setPreferredSize(new Dimension(300, 170));
        row(p, caption("Pemain di room"), 3, 18);
        row(p, sp, 4, 4);
        row(p, hostLabel, 5, 8);

        JPanel btns = Theme.plain(new GridLayout(1, 2, 10, 0));
        Theme.Btn leaveBtn = new Theme.Btn("Keluar", Theme.Kind.GHOST);
        btns.add(startBtn);
        btns.add(leaveBtn);
        row(p, btns, 6, 14);
        startBtn.addActionListener(e -> frame.startGame());
        leaveBtn.addActionListener(e -> frame.leaveRoom());
        return p;
    }

    // ================= dipanggil MainFrame =================
    public void setBusy(boolean busy) { connectBtn.setEnabled(!busy); }
    public void showConnect() { setBusy(false); cl.show(body, "connect"); }
    public void showMenu() { cl.show(body, "menu"); }

    public void setCategories(String[] cats) {
        chipPanel.removeAll();
        chips.clear();
        selectedCategory = cats.length > 0 ? cats[0] : null;
        for (String c : cats) {
            Theme.Btn chip = new Theme.Btn(c, c.equals(selectedCategory) ? Theme.Kind.CHIP_ON : Theme.Kind.CHIP).compact();
            chip.addActionListener(e -> {
                selectedCategory = c;
                for (Theme.Btn b : chips) b.setKind(b.getText().equals(c) ? Theme.Kind.CHIP_ON : Theme.Kind.CHIP);
            });
            chips.add(chip);
            chipPanel.add(chip);
        }
        chipPanel.revalidate();
        chipPanel.repaint();
    }

    public void showRoom(String code) {
        codeBoxes.setCode(code);
        cl.show(body, "room");
    }

    public void setPlayers(String[] names, String host, boolean iAmHost) {
        playerList.set(names, host);
        startBtn.setEnabled(iAmHost);
        hostLabel.setText(iAmHost ? "Kamu host. Mulai kalau semua sudah masuk." : "Menunggu host memulai game...");
    }

    // ================= komponen gambar =================
    /** Empat kotak berisi huruf kode room. */
    private static class CodeBoxes extends JComponent {
        private String code = "";
        CodeBoxes() { setPreferredSize(new Dimension(300, 78)); }
        void setCode(String c) { code = c == null ? "" : c; repaint(); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int bw = 64, gap = 12, total = 4 * bw + 3 * gap;
            int x0 = (getWidth() - total) / 2;
            for (int i = 0; i < 4; i++) {
                int x = x0 + i * (bw + gap);
                RoundRectangle2D.Float box = new RoundRectangle2D.Float(x, 2, bw, getHeight() - 4, 14, 14);
                g.setColor(Theme.PLUM);
                g.fill(box);
                g.setColor(Theme.PLUM3);
                g.setStroke(new BasicStroke(1.5f));
                g.draw(box);
                if (i < code.length()) {
                    g.setFont(Theme.head(Font.BOLD, 40));
                    g.setColor(Theme.MUSTARD);
                    String s = String.valueOf(code.charAt(i));
                    FontMetrics fm = g.getFontMetrics();
                    g.drawString(s, x + (bw - fm.stringWidth(s)) / 2f, (getHeight() + fm.getAscent() - fm.getDescent()) / 2f);
                }
            }
            g.dispose();
        }
    }

    /** Daftar pemain: avatar berinisial + nama, host diberi tanda. */
    private static class PlayerList extends JComponent {
        private static final int ROW = 46;
        private final List<String> names = new ArrayList<>();
        private String host = "";

        void set(String[] arr, String host) {
            names.clear();
            for (String n : arr) if (!n.isEmpty()) names.add(n);
            this.host = host == null ? "" : host;
            revalidate();
            repaint();
        }

        @Override public Dimension getPreferredSize() { return new Dimension(280, Math.max(1, names.size()) * ROW); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            for (int i = 0; i < names.size(); i++) {
                String n = names.get(i);
                int y = i * ROW;
                Theme.drawAvatar(g, n, 2, y + 7, 32);
                g.setFont(Theme.body(Font.BOLD, 17));
                g.setColor(Theme.CREAM);
                FontMetrics fm = g.getFontMetrics();
                g.drawString(n, 46, y + (ROW + fm.getAscent() - fm.getDescent()) / 2f);
                if (n.equalsIgnoreCase(host)) {
                    g.setFont(Theme.head(Font.ITALIC, 15));
                    g.setColor(Theme.MUSTARD);
                    FontMetrics f2 = g.getFontMetrics();
                    g.drawString("host", getWidth() - f2.stringWidth("host") - 4, y + (ROW + f2.getAscent() - f2.getDescent()) / 2f);
                }
                if (i < names.size() - 1) {
                    g.setColor(Theme.PLUM3);
                    g.drawLine(46, y + ROW - 1, getWidth(), y + ROW - 1);
                }
            }
            g.dispose();
        }
    }
}
