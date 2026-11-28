package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.clinical.trichology.domain.AssessmentData.MarkerScore;
import com.becommerce.crm.clinical.trichology.domain.AssessmentData.SystemScore;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/**
 * Gráficos do laudo tricológico desenhados com Java2D (PNG), sem biblioteca extra.
 * Qualquer falha devolve {@code null} e o laudo sai sem o gráfico.
 */
public final class TrichologyCharts {

    static final int W = 1000;
    private static final Color TEXT = new Color(33, 37, 41);
    private static final Color MUTED = new Color(120, 128, 140);
    private static final Color GRID = new Color(226, 232, 240);
    private static final Color CURRENT = new Color(18, 92, 150);
    private static final Color PREVIOUS = new Color(160, 190, 215);
    private static final Color GOOD = new Color(46, 139, 87);
    private static final Color WARN = new Color(217, 145, 30);
    private static final Color BAD = new Color(200, 60, 50);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yy");

    /** Barra por região: valor atual e, se houver, do exame anterior. */
    public record RegionValue(String label, BigDecimal current, BigDecimal previous) {
    }

    /** Ponto da evolução entre exames publicados. */
    public record HistoryPoint(LocalDate date, Integer rps, BigDecimal density) {
    }

    private TrichologyCharts() {
    }

    /** Barras por região (ex.: densidade em fios/cm²), com o anterior lado a lado e uma linha de referência. */
    public static byte[] regionBars(String title, String unit, List<RegionValue> values, Double reference,
                                    String referenceLabel) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        int h = 380;
        return draw(W, h, g -> {
            title(g, title);
            int left = 70;
            int right = W - 20;
            int top = 50;
            int bottom = h - 70;
            double max = values.stream().flatMap(v -> java.util.stream.Stream.of(v.current(), v.previous()))
                    .filter(java.util.Objects::nonNull).mapToDouble(BigDecimal::doubleValue).max().orElse(1);
            if (reference != null) {
                max = Math.max(max, reference);
            }
            max = niceMax(max);
            axis(g, left, right, top, bottom, max, unit);
            boolean hasPrevious = values.stream().anyMatch(v -> v.previous() != null);
            int slot = (right - left) / values.size();
            int barW = Math.max(12, Math.min(60, slot / (hasPrevious ? 3 : 2)));
            for (int i = 0; i < values.size(); i++) {
                RegionValue v = values.get(i);
                int cx = left + slot * i + slot / 2;
                if (hasPrevious) {
                    bar(g, cx - barW, barW, v.previous(), max, top, bottom, PREVIOUS);
                    bar(g, cx, barW, v.current(), max, top, bottom, CURRENT);
                } else {
                    bar(g, cx - barW / 2, barW, v.current(), max, top, bottom, CURRENT);
                }
                centered(g, shorten(v.label(), 16), cx, bottom + 22, MUTED, 15);
            }
            if (reference != null) {
                int y = (int) (bottom - (reference / max) * (bottom - top));
                g.setColor(WARN);
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
                        new float[]{8f, 6f}, 0f));
                g.drawLine(left, y, right, y);
                g.setStroke(new BasicStroke(1f));
                text(g, referenceLabel, right - 260, y - 6, WARN, 14);
            }
            if (hasPrevious) {
                legend(g, left, h - 22, new String[]{"Exame anterior", "Exame atual"},
                        new Color[]{PREVIOUS, CURRENT});
            }
        });
    }

    /** Nota (0–100) por sistema do RPS. */
    public static byte[] rpsSystems(List<SystemScore> systems, int overall) {
        if (systems == null || systems.isEmpty()) {
            return null;
        }
        int h = 60 + systems.size() * 42 + 30;
        return draw(W, h, g -> {
            title(g, "RPS por sistema — geral " + overall + "/100");
            int labelW = 220;
            int left = labelW + 20;
            int right = W - 80;
            int y = 60;
            for (SystemScore s : systems) {
                text(g, label(s.system()), 20, y + 20, TEXT, 16);
                g.setColor(GRID);
                g.fillRoundRect(left, y + 4, right - left, 22, 8, 8);
                g.setColor(scoreColor(s.score()));
                g.fillRoundRect(left, y + 4, (int) ((right - left) * Math.max(0, Math.min(100, s.score())) / 100.0),
                        22, 8, 8);
                text(g, String.valueOf(s.score()), right + 12, y + 21, TEXT, 16);
                y += 42;
            }
        });
    }

    /** Cada marcador na sua faixa de referência: faixa em verde e o valor como ponto. */
    public static byte[] markers(List<MarkerScore> markers) {
        if (markers == null || markers.isEmpty()) {
            return null;
        }
        List<MarkerScore> list = markers.stream().filter(m -> m.value() != null && m.referenceMin() != null
                && m.referenceMax() != null).toList();
        if (list.isEmpty()) {
            return null;
        }
        int h = 60 + list.size() * 40 + 20;
        return draw(W, h, g -> {
            title(g, "Marcadores laboratoriais na faixa de referência");
            int left = 300;
            int right = W - 140;
            int y = 60;
            for (MarkerScore m : list) {
                double min = m.referenceMin().doubleValue();
                double max = m.referenceMax().doubleValue();
                double value = m.value().doubleValue();
                double span = Math.max(max - min, 1e-6);
                double lo = Math.min(min - span * 0.5, value);
                double hi = Math.max(max + span * 0.5, value);
                java.util.function.DoubleUnaryOperator x = v -> left + (v - lo) / (hi - lo) * (right - left);
                text(g, shorten(m.label(), 26), 20, y + 18, TEXT, 15);
                g.setColor(GRID);
                g.fillRoundRect(left, y + 6, right - left, 14, 6, 6);
                g.setColor(new Color(200, 235, 210));
                g.fillRect((int) x.applyAsDouble(min), y + 6, (int) (x.applyAsDouble(max) - x.applyAsDouble(min)), 14);
                boolean inside = value >= min && value <= max;
                g.setColor(inside ? GOOD : BAD);
                int px = (int) x.applyAsDouble(value);
                g.fillOval(px - 8, y + 5, 16, 16);
                text(g, m.value().stripTrailingZeros().toPlainString() + " " + (m.unit() == null ? "" : m.unit()),
                        right + 12, y + 19, inside ? TEXT : BAD, 14);
                y += 40;
            }
        });
    }

    /** Evolução entre exames publicados: RPS geral e densidade média. */
    public static byte[] history(List<HistoryPoint> points) {
        if (points == null || points.size() < 2) {
            return null;
        }
        int h = 360;
        return draw(W, h, g -> {
            title(g, "Evolução entre exames");
            int left = 70;
            int right = W - 70;
            int top = 50;
            int bottom = h - 70;
            double maxDensity = niceMax(points.stream().map(HistoryPoint::density)
                    .filter(java.util.Objects::nonNull).mapToDouble(BigDecimal::doubleValue).max().orElse(1));
            axis(g, left, right, top, bottom, 100, "RPS");
            int n = points.size();
            int step = n == 1 ? 0 : (right - left) / (n - 1);
            int[] rx = new int[n];
            Integer[] ry = new Integer[n];
            Integer[] dy = new Integer[n];
            for (int i = 0; i < n; i++) {
                HistoryPoint p = points.get(i);
                rx[i] = left + step * i;
                ry[i] = p.rps() == null ? null : (int) (bottom - p.rps() / 100.0 * (bottom - top));
                dy[i] = p.density() == null ? null
                        : (int) (bottom - p.density().doubleValue() / maxDensity * (bottom - top));
                centered(g, p.date() == null ? "" : DAY.format(p.date()), rx[i], bottom + 22, MUTED, 14);
            }
            line(g, rx, ry, CURRENT);
            line(g, rx, dy, GOOD);
            for (int i = 0; i < n; i++) {
                if (ry[i] != null) {
                    text(g, String.valueOf(points.get(i).rps()), rx[i] + 6, ry[i] - 8, CURRENT, 14);
                }
                if (dy[i] != null) {
                    text(g, points.get(i).density().stripTrailingZeros().toPlainString(), rx[i] + 6, dy[i] + 18,
                            GOOD, 14);
                }
            }
            legend(g, left, h - 22, new String[]{"RPS geral (0–100)", "Densidade média (fios/cm²)"},
                    new Color[]{CURRENT, GOOD});
        });
    }

    // ------------------------------------------------------------ desenho

    private static byte[] draw(int w, int h, Consumer<Graphics2D> painter) {
        try {
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            painter.accept(g);
            g.dispose();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void title(Graphics2D g, String title) {
        text(g, title, 20, 30, TEXT, 20, Font.BOLD);
    }

    private static void axis(Graphics2D g, int left, int right, int top, int bottom, double max, String unit) {
        for (int i = 0; i <= 4; i++) {
            int y = (int) (bottom - (bottom - top) * i / 4.0);
            g.setColor(GRID);
            g.drawLine(left, y, right, y);
            String v = BigDecimal.valueOf(max * i / 4.0).setScale(0, java.math.RoundingMode.HALF_UP).toPlainString();
            text(g, v, 10, y + 5, MUTED, 13);
        }
        text(g, unit == null ? "" : unit, left, top - 12, MUTED, 13);
    }

    private static void bar(Graphics2D g, int x, int w, BigDecimal value, double max, int top, int bottom, Color c) {
        if (value == null) {
            return;
        }
        int hh = (int) (value.doubleValue() / max * (bottom - top));
        g.setColor(c);
        g.fillRect(x, bottom - hh, w, hh);
        centered(g, value.stripTrailingZeros().toPlainString(), x + w / 2, bottom - hh - 6, TEXT, 13);
    }

    private static void line(Graphics2D g, int[] xs, Integer[] ys, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(3f));
        Integer px = null;
        Integer py = null;
        for (int i = 0; i < xs.length; i++) {
            if (ys[i] == null) {
                continue;
            }
            if (px != null) {
                g.drawLine(px, py, xs[i], ys[i]);
            }
            g.fillOval(xs[i] - 6, ys[i] - 6, 12, 12);
            px = xs[i];
            py = ys[i];
        }
        g.setStroke(new BasicStroke(1f));
    }

    private static void legend(Graphics2D g, int x, int y, String[] labels, Color[] colors) {
        int cx = x;
        for (int i = 0; i < labels.length; i++) {
            g.setColor(colors[i]);
            g.fillRect(cx, y - 12, 16, 16);
            text(g, labels[i], cx + 24, y + 2, TEXT, 14);
            cx += 40 + g.getFontMetrics().stringWidth(labels[i]) + 30;
        }
    }

    private static void text(Graphics2D g, String s, int x, int y, Color c, int size) {
        text(g, s, x, y, c, size, Font.PLAIN);
    }

    private static void text(Graphics2D g, String s, int x, int y, Color c, int size, int style) {
        g.setFont(new Font(Font.SANS_SERIF, style, size));
        g.setColor(c);
        g.drawString(s == null ? "" : s, x, y);
    }

    private static void centered(Graphics2D g, String s, int cx, int y, Color c, int size) {
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, size));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(c);
        g.drawString(s, cx - fm.stringWidth(s) / 2, y);
    }

    static double niceMax(double v) {
        if (v <= 0) {
            return 1;
        }
        double mag = Math.pow(10, Math.floor(Math.log10(v)));
        double n = v / mag;
        double nice = n <= 1 ? 1 : n <= 2 ? 2 : n <= 2.5 ? 2.5 : n <= 5 ? 5 : 10;
        return nice * mag;
    }

    private static Color scoreColor(int score) {
        return score >= 70 ? GOOD : score >= 40 ? WARN : BAD;
    }

    private static String shorten(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    /** Rótulo legível do sistema do RPS (ex.: FERRO → Ferro). */
    static String label(String system) {
        if (system == null || system.isBlank()) {
            return "";
        }
        return switch (system) {
            case "HEMATOLOGIA" -> "Hematologia";
            case "TIREOIDE" -> "Tireoide";
            case "VITAMINAS" -> "Vitaminas";
            case "MINERAIS" -> "Minerais";
            case "HORMONIOS" -> "Hormônios";
            case "METABOLISMO" -> "Metabolismo";
            case "INFLAMACAO" -> "Inflamação";
            case "FERRO" -> "Ferro";
            default -> system.charAt(0) + system.substring(1).toLowerCase(java.util.Locale.ROOT);
        };
    }
}
