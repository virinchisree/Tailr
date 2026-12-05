package com.tailr.backend.export;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/export")
public class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    @PostMapping
    public ResponseEntity<byte[]> export(@Valid @RequestBody ExportRequest request) {
        var format = ExportService.Format.valueOf(request.format().toUpperCase(Locale.ROOT));
        byte[] file = exportService.export(request.resumeText(), format);
        String name = ExportService.fileName(request.resumeText(), format);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(format.contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .cacheControl(CacheControl.noStore()) // a resume shouldn't sit in any cache
                .body(file);
    }

    @PostMapping("/preview")
    public List<PreviewBlock> preview(@Valid @RequestBody PreviewRequest request) {
        return ResumeLayout.parse(request.resumeText()).stream()
                .map(b -> new PreviewBlock(b.kind().name(), b.text()))
                .toList();
    }
}