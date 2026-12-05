package com.tailr.backend.export;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ExportRequest(
        @NotBlank @Size(max = 20_000) String resumeText,
        @NotBlank @Pattern(regexp = "(?i)docx|pdf", message = "Choose DOCX or PDF.") String format) {
}