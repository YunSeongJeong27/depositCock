package com.depositcock.export;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ExportController {

    private final ExportService service;

    @GetMapping("/api/group-buys/{groupBuyId}/export.xlsx")
    public ResponseEntity<byte[]> orderSheet(@PathVariable Long groupBuyId) {
        ExportService.ExcelFile file = service.orderSheet(groupBuyId);
        return ResponseEntity.ok()
                // filename 은 영문 대체 이름, filename* 은 한글 이름 (RFC 6266)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"order-sheet.xlsx\"; filename*=UTF-8''"
                        + URLEncoder.encode(file.fileName(), StandardCharsets.UTF_8).replace("+", "%20"))
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file.content());
    }
}
