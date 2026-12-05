package com.tailr.backend.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.core.io.ClassPathResource;

final class PdfWriter {

    private static final PDRectangle SIZE = PDRectangle.A4;
    private static final float MARGIN = 54; // 0.75 inch
    private static final float WIDTH = SIZE.getWidth() - 2 * MARGIN;
    private static final float BULLET_INDENT = 12;

    private final PDDocument doc;
    private final PDFont regular;
    private final PDFont bold;
    private PDPageContentStream cs;
    private float y;

    private PdfWriter(PDDocument doc) {
        this.doc = doc;
        this.regular = font(doc, "fonts/NotoSans-Regular.ttf", Standard14Fonts.FontName.HELVETICA);
        this.bold = font(doc, "fonts/NotoSans-Bold.ttf", Standard14Fonts.FontName.HELVETICA_BOLD);
    }

    static byte[] write(List<ResumeLayout.Block> blocks) throws IOException {
        try (PDDocument doc = new PDDocument(); var out = new ByteArrayOutputStream()) {
            PdfWriter w = new PdfWriter(doc);
            w.newPage();
            for (ResumeLayout.Block b : blocks)
                w.render(b);
            w.cs.close();
            doc.save(out);
            return out.toByteArray();
        }
    }

    private void render(ResumeLayout.Block b) throws IOException {
        switch (b.kind()) {
            case NAME -> text(b.text(), bold, 18, 0, false);
            case CONTACT -> text(b.text(), regular, 9.5f, 0, false);
            case HEADING -> {
                y -= 8;
                text(b.text().toUpperCase(Locale.ROOT), bold, 11, 0, false);
                cs.setLineWidth(0.5f);
                cs.moveTo(MARGIN, y - 3);
                cs.lineTo(MARGIN + WIDTH, y - 3);
                cs.stroke();
                y -= 6;
            }
            case BULLET -> text(b.text(), regular, 10, BULLET_INDENT, true);
            case TEXT -> text(b.text(), regular, 10, 0, false);
            case GAP -> y -= 4;
        }
    }

    private void text(String raw, PDFont font, float size, float indent, boolean bullet) throws IOException {
        String s = safe(font, raw);
        float leading = size * 1.35f;
        boolean first = true;
        for (String line : wrap(s, font, size, WIDTH - indent)) {
            if (y - leading < MARGIN)
                newPage();
            y -= leading;
            if (bullet && first)
                drawBullet(MARGIN + 4, y, size);
            show(line, font, size, MARGIN + indent);
            first = false;
        }
    }

    private void drawBullet(float cx, float y, float size) throws IOException {
        float r = 1.6f;
        float cy = y + size * 0.28f;
        float k = 0.55228475f * r;
        cs.moveTo(cx - r, cy);
        cs.curveTo(cx - r, cy + k, cx - k, cy + r, cx, cy + r);
        cs.curveTo(cx + k, cy + r, cx + r, cy + k, cx + r, cy);
        cs.curveTo(cx + r, cy - k, cx + k, cy - r, cx, cy - r);
        cs.curveTo(cx - k, cy - r, cx - r, cy - k, cx - r, cy);
        cs.fill();
    }

    private void show(String s, PDFont font, float size, float x) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(s);
        cs.endText();
    }

    private void newPage() throws IOException {
        if (cs != null)
            cs.close();
        PDPage page = new PDPage(SIZE);
        doc.addPage(page);
        cs = new PDPageContentStream(doc, page);
        y = SIZE.getHeight() - MARGIN;
    }

    private static List<String> wrap(String text, PDFont font, float size, float width) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty())
                continue;
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (line.isEmpty() || font.getStringWidth(candidate) / 1000 * size <= width) {
                line.setLength(0);
                line.append(candidate);
            } else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (!line.isEmpty())
            lines.add(line.toString());
        return lines;
    }

    // swaps any character the font can't draw (and tabs or control characters) so
    // PDFBox never throws
    private static String safe(PDFont font, String s) {
        StringBuilder out = new StringBuilder();
        for (int cp : s.codePoints().toArray()) {
            String ch = Character.isISOControl(cp) ? " " : Character.toString(cp);
            try {
                font.encode(ch);
                out.append(ch);
            } catch (IOException | IllegalArgumentException e) {
                // skip it; a missing symbol looks better than "?"
            }
        }
        return out.toString();
    }

    private static PDFont font(PDDocument doc, String path, Standard14Fonts.FontName fallback) {
        ClassPathResource res = new ClassPathResource(path);
        if (res.exists()) {
            try (InputStream in = res.getInputStream()) {
                return PDType0Font.load(doc, in); // embeds only the characters used
            } catch (IOException ignored) {
                // fall through to the built-in font
            }
        }
        return new PDType1Font(fallback);
    }
}