package com.example.shelegpt.service;

import com.example.shelegpt.model.IngestOutCome;
import org.springframework.web.multipart.MultipartFile;

public interface PdfIngestService {

    IngestOutCome ingestfile(MultipartFile multipartFile);

    void removeByKey(String key);
}
