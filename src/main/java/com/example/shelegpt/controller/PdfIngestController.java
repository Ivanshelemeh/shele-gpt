package com.example.shelegpt.controller;

import com.example.shelegpt.dto.IngestResult;
import com.example.shelegpt.service.PdfIngestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/chat/v1/documents/")
@RequiredArgsConstructor
@Validated
public class PdfIngestController {

    private final PdfIngestService ingestService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<IngestResult>> upload(@RequestPart("files") List<MultipartFile> files) {

        List<IngestResult> results = files.stream()
                                          .map(file -> {
                                              try {
                                                  var res = ingestService.ingestfile(file);
                                                  return IngestResult.ok(file.getOriginalFilename(), res.chunks());
                                              } catch (Exception e) {
                                                  return IngestResult.failed(
                                                          file.getOriginalFilename(),
                                                          e.getMessage()
                                                  );

                                              }
                                          }).toList();

        return ResponseEntity.ok(results);

    }

    @DeleteMapping("/chat/v1/documents/{key}")
    public ResponseEntity<Void> delete(@PathVariable String key) {
        ingestService.removeByKey(key);
        return ResponseEntity.noContent().build();

    }
}
