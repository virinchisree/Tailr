package com.tailr.backend.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

import org.apache.poi.xwpf.usermodel.Borders;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;

final class DocxWriter {

    private static final String FONT = "calibri";

    private DocxWriter() {
    }

    static byte[] write(List<ResumeLayout.Block> blocks) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(); var out = new ByteArrayOutputStream()) {
            for (ResumeLayout.Block b : blocks) {
                switch (b.kind()) {
                    case NAME -> paragraph(doc, b.text(), 20, true).setSpacingAfter(40);
                    case CONTACT -> paragraph(doc, b.text(), 10, false).setSpacingAfter(0);
                    case HEADING -> {
                        XWPFParagraph p = paragraph(doc, b.text().toUpperCase(Locale.ROOT), 11, true);
                        p.setSpacingBefore(240);
                        p.setSpacingAfter(80);
                        p.setBorderBottom(Borders.SINGLE);
                    }
                    case BULLET -> {
                        XWPFParagraph p = doc.createParagraph();
                        p.setIndentFromLeft(360); // wrapped lines line up with the text, not the bullet
                        p.setIndentationHanging(360);
                        p.setSpacingAfter(40);
                        XWPFRun r = run(p, 10, false);
                        r.setText("•");
                        r.addTab();
                        r.setText(b.text());
                    }
                    case TEXT -> paragraph(doc, b.text(), 10, false).setSpacingAfter(40);
                    case GAP -> {
                    } // paragraph spacing already separates blocks

                }
            }
            doc.write(out);
            return out.toByteArray();
        }
    }

    private static XWPFParagraph paragraph(XWPFDocument doc, String text, int size, boolean bold) {
        XWPFParagraph p = doc.createParagraph();
        run(p, size, bold).setText(text);
        return p;
    }

    private static XWPFRun run(XWPFParagraph p, int size, boolean bold) {
        XWPFRun r = p.createRun();
        r.setFontFamily(FONT);
        r.setFontSize(size);
        r.setBold(bold);
        return r;
    }
}
