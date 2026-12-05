package com.tailr.backend.export;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;

import org.springframework.stereotype.Service;

@Service
public class ExportService {

    public enum Format {
        DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
        PDF("application/pdf");

        public final String contentType;

        Format(String contentType) {
            this.contentType = contentType;
        }
    }

    public byte[] export(String resumeText, Format format) {
        var blocks = ResumeLayout.parse(resumeText);
        try {
            return format == Format.DOCX ? DocxWriter.write(blocks) : PdfWriter.write(blocks);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not build the " + format + " file", e);
        }
    }

    /** "Riya Sharma" on the first line → "Riya_Sharma_Resume.pdf". */
    public static String fileName(String resumeText, Format format) {
        String name = resumeText.lines().map(String::strip).filter(l -> !l.isEmpty()).findFirst().orElse("")
                .replaceAll("[^\\p{L}\\p{N} ]", "").strip().replaceAll("\\s+", "_");
        String prefix = name.isEmpty() || name.length() > 40 ? "" : name + "_";
        return prefix + "Resume." + format.name().toLowerCase(Locale.ROOT);
    }
}