package com.tailr.backend.export;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PreviewRequest(@NotBlank @Size(max = 20_000) String resumeText) {
}
