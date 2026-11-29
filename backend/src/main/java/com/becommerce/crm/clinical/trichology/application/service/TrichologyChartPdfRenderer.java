package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.clinical.trichology.domain.AssessmentData.MarkerScore;
import com.becommerce.crm.clinical.trichology.domain.AssessmentData.SystemScore;
import com.lowagie.text.Element;
import com.lowagie.text.Image;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Gráficos do laudo tricológico desenhados direto no PDF (vetoriais, via OpenPDF),
 * sem java.awt.Graphics nem fontes do sistema. Qualquer falha devolve {@code null}
 * e o laudo sai sem o gráfico.
 */
public final class TrichologyChartPdfRenderer {

    static final float W = 500f;
    private static final Color TEXT = new Color(33, 37, 41);
    private static final Color MUTED = new Color(120, 128, 140);
    private static final Color GRID = new Color(226, 232, 240);
    private static final Color CURRENT = new Color(18, 92, 150);
    private static final Color PREVIOUS = new Color(160, 190, 215);
    private static final Color GOOD = new Color(46, 139, 87);
    private static final Color GOOD_BAND = new Color(200, 235, 210);
    private static final Color WARN = new Color(217, 145, 30);
    private static final Color BAD = new Color(200, 60, 50);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yy");

    /** Barra por região: valor atual e, se houver, do exame anterior. */
    public record RegionValue(String label, BigDecimal current, BigDecimal previous) {
    }

    /** Ponto da evolução entre exames publicados. */
    public record HistoryPoint(LocalDate date, Integer rps, BigDecimal density) {
    }

    private TrichologyChartPdfRenderer() {
    }

    /** Barras por região (ex.: densidade em fios/cm²), com o anterior lado a lado e uma linha de referência. */
    public static Image regionBars(PdfWriter writer, String title, String unit, List<RegionValue> values,
                                   Double reference, String referenceLabel) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        float h = 190f;
        return draw(writer, h, c -> {
            c.title(title);
            float left = 40;
            float right = W - 10;
            float top = 28;
            float bottom = h - 36;
            double max = values.stream().flatMap(v -> Stream.of(v.current(), v.previous()))
                    .filter(Objects::nonNull).mapToDouble(BigDecimal::doubleValue).max().orElse(1);
            if (reference != null) {
                max = Math.max(max, reference);
            }
            double scaleMax = niceMax(max);
            c.axis(left, right, top, bottom, scaleMax, unit);
            boolean hasPrevious = values.stream().anyMatch(v -> v.previous() != null);
            float slot = (right - left) / values.size();
            float barW = Math.max(6, Math.min(30, slot / (hasPrevious ? 3 : 2)));
            for (int i = 0; i < values.size(); i++) {
                RegionValue v = values.get(i);
                float cx = left + slot * i + slot / 2;
                if (hasPrevious) {
                    c.bar(cx - barW, barW, v.previous(), scaleMax, top, bottom, PREVIOUS);
                    c.bar(cx, barW, v.current(), scaleMax, top, bottom, CURRENT);
                } else {
                    c.bar(cx - barW / 2, barW, v.current(), scaleMax, top, bottom, CURRENT);
                }
                c.text(shorten(v.label(), 18), cx, bottom + 11, MUTED, 7.5f, Element.ALIGN_CENTER);
            }
            if (reference != null) {
                float y = (float) (bottom - (reference / scaleMax) * (bottom - top));
                c.dashed(left, y, right, y, WARN);
                c.text(referenceLabel, right, y - 3, WARN, 7, Element.ALIGN_RIGHT);
            }
            if (hasPrevious) {
                c.legend(left, h - 8, new String[]{"Exame anterior", "Exame atual"},
                        new Color[]{PREVIOUS, CURRENT});
            }
        });
    }

    /** Nota (0–100) por sistema do RPS. */
    public static Image rpsSystems(PdfWriter writer, List<SystemScore> systems, int overall) {
        if (systems == null || systems.isEmpty()) {
            return null;
        }
        float h = 30 + systems.size() * 20 + 10;
        return draw(writer, h, c -> {
            c.title("RPS por sistema — geral " + overall + "/100");
            float left = 120;
            float right = W - 40;
            float y = 30;
            for (SystemScore s : systems) {
                c.text(label(s.system()), 10, y + 10, TEXT, 8.5f, Element.ALIGN_LEFT);
                c.rect(left, y + 2, right - left, 11, GRID);
                int score = Math.max(0, Math.min(100, s.score()));
                c.rect(left, y + 2, (right - left) * score / 100f, 11, scoreColor(score));
                c.text(String.valueOf(s.score()), right + 6, y + 10, TEXT, 8.5f, Element.ALIGN_LEFT);
                y += 20;
            }
        });
    }

    /** Cada marcador na sua faixa de referência: faixa em verde e o valor como ponto. */
    public static Image markers(PdfWriter writer, List<MarkerScore> markers) {
        if (markers == null) {
            return null;
        }
        List<MarkerScore> list = markers.stream().filter(m -> m.value() != null && m.referenceMin() != null
                && m.referenceMax() != null).toList();
        if (list.isEmpty()) {
            return null;
        }
        float h = 30 + list.size() * 20 + 10;
        return draw(writer, h, c -> {
            c.title("Marcadores laboratoriais na faixa de referência");
            float left = 150;
            float right = W - 70;
            float y = 30;
            for (MarkerScore m : list) {
                double min = m.referenceMin().doubleValue();
                double max = m.referenceMax().doubleValue();
                double value = m.value().doubleValue();
                double span = Math.max(max - min, 1e-6);
                double lo = Math.min(min - span * 0.5, value);
                double hi = Math.max(max + span * 0.5, value);
                java.util.function.DoubleUnaryOperator x = v -> left + (v - lo) / (hi - lo) * (right - left);
                c.text(shorten(m.label(), 30), 10, y + 9, TEXT, 8, Element.ALIGN_LEFT);
                c.rect(left, y + 3, right - left, 7, GRID);
                c.rect((float) x.applyAsDouble(min), y + 3,
                        (float) (x.applyAsDouble(max) - x.applyAsDouble(min)), 7, GOOD_BAND);
                boolean inside = value >= min && value <= max;
                c.dot((float) x.applyAsDouble(value), y + 6.5f, 4, inside ? GOOD : BAD);
                c.text(plain(m.value()) + " " + (m.unit() == null ? "" : m.unit()), right + 6, y + 9,
                        inside ? TEXT : BAD, 7.5f, Element.ALIGN_LEFT);
                y += 20;
            }
        });
    }

    /** Evolução entre exames publicados: RPS geral e densidade média. */
    public static Image history(PdfWriter writer, List<HistoryPoint> points) {
        if (points == null || points.size() < 2) {
            return null;
        }
        float h = 180f;
        return draw(writer, h, c -> {
            c.title("Evolução entre exames");
            float left = 40;
            float right = W - 40;
            float top = 28;
            float bottom = h - 36;
            double maxDensity = niceMax(points.stream().map(HistoryPoint::density)
                    .filter(Objects::nonNull).mapToDouble(BigDecimal::doubleValue).max().orElse(1));
            c.axis(left, right, top, bottom, 100, "RPS");
            int n = points.size();
            float step = (right - left) / (n - 1);
            float[] xs = new float[n];
            Float[] rps = new Float[n];
            Float[] dens = new Float[n];
            for (int i = 0; i < n; i++) {
                HistoryPoint p = points.get(i);
                xs[i] = left + step * i;
                rps[i] = p.rps() == null ? null : bottom - p.rps() / 100f * (bottom - top);
                dens[i] = p.density() == null ? null
                        : (float) (bottom - p.density().doubleValue() / maxDensity * (bottom - top));
                c.text(p.date() == null ? "" : DAY.format(p.date()), xs[i], bottom + 11, MUTED, 7.5f,
                        Element.ALIGN_CENTER);
            }
            c.polyline(xs, rps, CURRENT);
            c.polyline(xs, dens, GOOD);
            for (int i = 0; i < n; i++) {
                if (rps[i] != null) {
                    c.text(String.valueOf(points.get(i).rps()), xs[i] + 4, rps[i] - 4, CURRENT, 7.5f,
                            Element.ALIGN_LEFT);
                }
                if (dens[i] != null) {
                    c.text(plain(points.get(i).density()), xs[i] + 4, dens[i] + 10, GOOD, 7.5f,
                            Element.ALIGN_LEFT);
                }
            }
            c.legend(left, h - 8, new String[]{"RPS geral (0–100)", "Densidade média (fios/cm²)"},
                    new Color[]{CURRENT, GOOD});
        });
    }

    // ------------------------------------------------------------ desenho

    private static Image draw(PdfWriter writer, float h, Consumer<Canvas> painter) {
        if (writer == null) {
            return null;
        }
        try {
            PdfTemplate t = PdfTemplate.createTemplate(writer, W, h);
            painter.accept(new Canvas(t, h));
            return Image.getInstance(t);
        } catch (Exception e) {
            return null;
        }
    }

    /** Coordenadas de cima para baixo (y cresce para baixo), convertidas para o PDF. */
    private static final class Canvas {
        private final PdfContentByte cb;
        private final float h;
        private final BaseFont regular;
        private final BaseFont bold;

        Canvas(PdfContentByte cb, float h) throws Exception {
            this.cb = cb;
            this.h = h;
            this.regular = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
            this.bold = BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        }

        void title(String s) {
            write(s, 10, 14, TEXT, 10.5f, Element.ALIGN_LEFT, bold);
        }

        void text(String s, float x, float y, Color c, float size, int align) {
            write(s, x, y, c, size, align, regular);
        }

        private void write(String s, float x, float y, Color c, float size, int align, BaseFont font) {
            cb.beginText();
            cb.setFontAndSize(font, size);
            cb.setColorFill(c);
            cb.showTextAligned(align, s == null ? "" : s, x, h - y, 0);
            cb.endText();
        }

        void rect(float x, float y, float w, float hh, Color c) {
            if (w <= 0 || hh <= 0) {
                return;
            }
            cb.setColorFill(c);
            cb.rectangle(x, h - y - hh, w, hh);
            cb.fill();
        }

        void dot(float x, float y, float r, Color c) {
            cb.setColorFill(c);
            cb.circle(x, h - y, r);
            cb.fill();
        }

        void line(float x1, float y1, float x2, float y2, Color c, float width) {
            cb.setColorStroke(c);
            cb.setLineWidth(width);
            cb.moveTo(x1, h - y1);
            cb.lineTo(x2, h - y2);
            cb.stroke();
        }

        void dashed(float x1, float y1, float x2, float y2, Color c) {
            cb.saveState();
            cb.setLineDash(4f, 3f, 0f);
            line(x1, y1, x2, y2, c, 1f);
            cb.restoreState();
        }

        void axis(float left, float right, float top, float bottom, double max, String unit) {
            for (int i = 0; i <= 4; i++) {
                float y = bottom - (bottom - top) * i / 4f;
                line(left, y, right, y, GRID, 0.5f);
                String v = BigDecimal.valueOf(max * i / 4.0).setScale(0, RoundingMode.HALF_UP).toPlainString();
                text(v, left - 4, y + 2.5f, MUTED, 7, Element.ALIGN_RIGHT);
            }
            text(unit == null ? "" : unit, left, top - 6, MUTED, 7, Element.ALIGN_LEFT);
        }

        void bar(float x, float w, BigDecimal value, double max, float top, float bottom, Color c) {
            if (value == null) {
                return;
            }
            float hh = (float) (value.doubleValue() / max * (bottom - top));
            rect(x, bottom - hh, w, hh, c);
            text(plain(value), x + w / 2, bottom - hh - 3, TEXT, 7, Element.ALIGN_CENTER);
        }

        void polyline(float[] xs, Float[] ys, Color c) {
            Float px = null;
            Float py = null;
            for (int i = 0; i < xs.length; i++) {
                if (ys[i] == null) {
                    continue;
                }
                if (px != null) {
                    line(px, py, xs[i], ys[i], c, 1.6f);
                }
                dot(xs[i], ys[i], 3, c);
                px = xs[i];
                py = ys[i];
            }
        }

        void legend(float x, float y, String[] labels, Color[] colors) {
            float cx = x;
            for (int i = 0; i < labels.length; i++) {
                rect(cx, y - 7, 8, 8, colors[i]);
                text(labels[i], cx + 12, y, TEXT, 7.5f, Element.ALIGN_LEFT);
                cx += 12 + regular.getWidthPoint(labels[i], 7.5f) + 18;
            }
        }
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

    private static String plain(BigDecimal v) {
        return v == null ? "" : v.stripTrailingZeros().toPlainString();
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
            default -> system.charAt(0) + system.substring(1).toLowerCase(Locale.ROOT);
        };
    }
}
