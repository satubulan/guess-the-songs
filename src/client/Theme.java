package client;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.*;

/** Warna, font, dan komponen gambar-sendiri. Tema: piringan hitam (plum + mustard + krem). */
final class Theme {
    private Theme() {}

    static final Color PLUM = new Color(0x1D1233);   // latar
    static final Color PLUM2 = new Color(0x2A1B4A);  // panel
    static final Color PLUM3 = new Color(0x432F70);  // garis / hover
    static final Color CREAM = new Color(0xFFF4DC);  // teks utama
    static final Color MUTED = new Color(0xBBABDB);  // teks sekunder
    static final Color MUSTARD = new Color(0xFFC93C);
    static final Color GOOD = new Color(0x3DDC84);
    static final Color BAD = new Color(0xFF5A5F);
    // warna label piringan untuk pilihan A-D dan avatar
    static final Color[] LABELS = {
            new Color(0xFFC93C), new Color(0x5EB6FF), new Color(0xE58BFF), new Color(0xFF9F43)
    };

    static Font head(int style, float size) { return new Font("Georgia", style, 12).deriveFont(style, size); }
    static Font body(int style, float size) { return new Font("Segoe UI", style, 12).deriveFont(style, size); }

    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    static JPanel plain(LayoutManager lm) {
        JPanel p = new JPanel(lm);
        p.setOpaque(false);
        return p;
    }

    static JLabel label(String text, Font f, Color c) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(c);
        return l;
    }

    static Color avatarColor(String name) { return LABELS[Math.abs(name.hashCode()) % LABELS.length]; }

    static void drawAvatar(Graphics2D g, String name, int x, int y, int d) {
        g.setColor(avatarColor(name));
        g.fill(new Ellipse2D.Float(x, y, d, d));
        g.setColor(PLUM);
        g.setFont(head(Font.BOLD, d * 0.5f));
        String s = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, x + (d - fm.stringWidth(s)) / 2f, y + (d + fm.getAscent() - fm.getDescent()) / 2f);
    }

    // ============ latar: ungu plum + alur piringan samar di pojok ============
    static class Backdrop extends JPanel {
        Backdrop(LayoutManager lm) { super(lm); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int w = getWidth(), h = getHeight();
            g.setColor(PLUM);
            g.fillRect(0, 0, w, h);
            g.setStroke(new BasicStroke(1.5f));
            g.setColor(new Color(255, 255, 255, 11));
            float cx = w * 0.97f, cy = h * 1.02f;
            for (float r = 60; r < Math.max(w, h) * 1.0f; r += 34)
                g.draw(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
            g.dispose();
        }
    }

    // ============ panel solid membulat ============
    static class Panel extends JPanel {
        private final int minWidth;

        Panel(LayoutManager lm, int minWidth) {
            super(lm);
            this.minWidth = minWidth;
            setOpaque(false);
            setBorder(new EmptyBorder(26, 28, 26, 28));
        }

        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            d.width = Math.max(d.width, minWidth);
            return d;
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            g.setColor(PLUM2);
            g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 22, 22));
            g.setColor(PLUM3);
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new RoundRectangle2D.Float(0.6f, 0.6f, getWidth() - 1.2f, getHeight() - 1.2f, 22, 22));
            g.dispose();
            super.paintComponent(g0);
        }
    }

    // ============ tombol ============
    enum Kind { PRIMARY, GHOST, CHIP, CHIP_ON }

    static class Btn extends JButton {
        private Kind kind;
        private boolean hover;

        Btn(String text, Kind kind) {
            super(text);
            this.kind = kind;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setFont(body(Font.BOLD, 15));
            setBorder(new EmptyBorder(11, 22, 11, 22));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        Btn compact() { setBorder(new EmptyBorder(6, 14, 6, 14)); return this; }
        void setKind(Kind k) { kind = k; repaint(); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int w = getWidth(), h = getHeight();
            boolean en = isEnabled();
            RoundRectangle2D.Float box = new RoundRectangle2D.Float(0.75f, 0.75f, w - 1.5f, h - 1.5f, 14, 14);
            Color text = CREAM;
            g.setStroke(new BasicStroke(1.5f));
            switch (kind) {
                case PRIMARY:
                    g.setColor(!en ? PLUM3 : hover ? new Color(0xFFD866) : MUSTARD);
                    g.fill(box);
                    text = en ? PLUM : MUTED;
                    break;
                case GHOST:
                    if (hover && en) { g.setColor(new Color(255, 255, 255, 22)); g.fill(box); }
                    g.setColor(new Color(255, 244, 220, en ? 150 : 60));
                    g.draw(box);
                    if (!en) text = MUTED;
                    break;
                case CHIP:
                    if (hover) { g.setColor(PLUM3); g.fill(box); }
                    g.setColor(new Color(0x5A4690));
                    g.draw(box);
                    break;
                case CHIP_ON:
                    g.setColor(CREAM);
                    g.fill(box);
                    text = PLUM;
                    break;
            }
            g.setFont(getFont());
            g.setColor(text);
            FontMetrics fm = g.getFontMetrics();
            String s = getText();
            g.drawString(s, (w - fm.stringWidth(s)) / 2f, (h + fm.getAscent() - fm.getDescent()) / 2f);
            g.dispose();
        }
    }

    // ============ kolom isian ============
    static class Field extends JTextField {
        private final String hint;

        Field(String text, String hint, int cols) {
            super(text, cols);
            this.hint = hint;
            setOpaque(false);
            setForeground(CREAM);
            setCaretColor(MUSTARD);
            setSelectionColor(PLUM3);
            setSelectedTextColor(CREAM);
            setFont(body(Font.PLAIN, 17));
            setBorder(new EmptyBorder(11, 14, 11, 14));
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { repaint(); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            RoundRectangle2D.Float box = new RoundRectangle2D.Float(0.75f, 0.75f, getWidth() - 1.5f, getHeight() - 1.5f, 12, 12);
            g.setColor(PLUM);
            g.fill(box);
            g.setColor(isFocusOwner() ? MUSTARD : PLUM3);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(box);
            if (getText().isEmpty() && !isFocusOwner()) {
                g.setFont(getFont());
                g.setColor(new Color(0x7F70A8));
                FontMetrics fm = g.getFontMetrics();
                Insets in = getInsets();
                g.drawString(hint, in.left, (getHeight() + fm.getAscent() - fm.getDescent()) / 2f);
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    // ============ piringan hitam (hero + timer) ============
    static class Record extends JComponent {
        private double angle;
        private Color labelColor = MUSTARD;
        private String text = "";
        private float progress = -1f;
        private Color ringColor = MUSTARD;
        private final javax.swing.Timer spin = new javax.swing.Timer(40, e -> { angle += 0.07; repaint(); });

        Record(int size) {
            setPreferredSize(new Dimension(size, size));
            setMinimumSize(new Dimension(size, size));
            setOpaque(false);
        }

        void setSpinning(boolean on) { if (on) spin.start(); else spin.stop(); repaint(); }
        void setLabel(String t, Color c) { text = t; labelColor = c; repaint(); }
        /** progress 0..1 menampilkan cincin sisa waktu di luar piringan; negatif = tanpa cincin */
        void setProgress(float p, Color c) { progress = p; ringColor = c; repaint(); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float margin = progress >= 0 ? Math.min(w, h) * 0.1f : 3;
            float r = (Math.min(w, h) - 2 * margin) / 2f;

            if (progress >= 0) {
                float rr = r + margin * 0.55f;
                g.setStroke(new BasicStroke(Math.max(4f, margin * 0.4f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255, 255, 255, 30));
                g.draw(new Ellipse2D.Float(cx - rr, cy - rr, 2 * rr, 2 * rr));
                if (progress > 0) {
                    g.setColor(ringColor);
                    g.draw(new Arc2D.Float(cx - rr, cy - rr, 2 * rr, 2 * rr, 90, -360f * progress, Arc2D.OPEN));
                }
            }

            g.setColor(new Color(0x0E0820));
            g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));

            float lr = progress >= 0 ? r * 0.54f : r * 0.36f;
            g.setStroke(new BasicStroke(1f));
            g.setColor(new Color(255, 255, 255, 16));
            for (float gr = r - 5; gr > lr + 5; gr -= 4.5f)
                g.draw(new Ellipse2D.Float(cx - gr, cy - gr, 2 * gr, 2 * gr));

            // kilau yang ikut berputar
            float sr = r * 0.68f;
            float deg = (float) Math.toDegrees(angle);
            g.setStroke(new BasicStroke(r * 0.3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 255, 255, 24));
            g.draw(new Arc2D.Float(cx - sr, cy - sr, 2 * sr, 2 * sr, deg + 20, 36, Arc2D.OPEN));
            g.draw(new Arc2D.Float(cx - sr, cy - sr, 2 * sr, 2 * sr, deg + 200, 36, Arc2D.OPEN));

            // label tengah
            g.setColor(labelColor);
            g.fill(new Ellipse2D.Float(cx - lr, cy - lr, 2 * lr, 2 * lr));
            double mr = lr * 0.84;
            float dr = lr * 0.07f;
            g.setColor(new Color(0x1D, 0x12, 0x33, 140));
            g.fill(new Ellipse2D.Double(cx + Math.cos(angle) * mr - dr, cy - Math.sin(angle) * mr - dr, 2 * dr, 2 * dr));
            if (text.isEmpty()) {
                g.setColor(PLUM);
                g.fill(new Ellipse2D.Float(cx - lr * 0.1f, cy - lr * 0.1f, lr * 0.2f, lr * 0.2f));
            } else {
                g.setColor(PLUM);
                g.setFont(head(Font.BOLD, text.length() > 2 ? lr * 0.8f : lr * 1.05f));
                FontMetrics fm = g.getFontMetrics();
                g.drawString(text, cx - fm.stringWidth(text) / 2f, cy + (fm.getAscent() - fm.getDescent()) / 2f);
            }
            g.dispose();
        }
    }
}
