package com.tailr.backend.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.tailr.backend.export.ExportService.Format;
import com.tailr.backend.resume.parse.ResumeTextExtractor;

class ExportServiceTest {

    private final ExportService service = new ExportService();
    private final ResumeTextExtractor reader = new ResumeTextExtractor();
    private String resume;

    @BeforeEach
    void loadSample() throws Exception {
        resume = Files.readString(Path.of("src/main/resources/sample/resume.txt"));
    }

    @Test
    void pdfCanBeReadBackAsText() {
        byte[] pdf = service.export(resume, Format.PDF);

        assertThat(new String(pdf, 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        assertThat(reader.extract(pdf)).contains("Riya Sharma").contains("Built REST APIs").contains("EXPERIENCE");
    }

    @Test
    void docxCanBeReadBackAsText() {
        byte[] docx = service.export(resume, Format.DOCX);

        assertThat(reader.extract(docx)).contains("Riya Sharma").contains("Built REST APIs");
    }

    @Test
    void unusualCharactersNeverBreakThePdf() {
        String text = resume + "\nExpected salary ₹12 LPA\tnotice: 30 days — “immediate”";
        assertThatCode(() -> service.export(text, Format.PDF)).doesNotThrowAnyException();
    }

    @Test
    void fileNameComesFromTheName() {
        assertThat(ExportService.fileName(resume, Format.PDF)).isEqualTo("Riya_Sharma_Resume.pdf");
        assertThat(ExportService.fileName("!!!\nrest", Format.DOCX)).isEqualTo("Resume.docx");
    }

    @Test
    void layoutRecognisesTheParts() {
        var blocks = ResumeLayout.parse(resume);

        assertThat(blocks.get(0)).isEqualTo(new ResumeLayout.Block(ResumeLayout.Kind.NAME, "Riya Sharma"));
        assertThat(blocks).contains(new ResumeLayout.Block(ResumeLayout.Kind.HEADING, "Experience"));
        assertThat(blocks)
                .anyMatch(b -> b.kind() == ResumeLayout.Kind.BULLET && b.text().startsWith("Built REST APIs"));
    }
}