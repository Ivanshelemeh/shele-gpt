package com.example.shelegpt.service.impl;

import com.example.shelegpt.model.IngestOutCome;
import com.example.shelegpt.service.PdfIngestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.NotNull;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class PdfIngestServiceImpl implements PdfIngestService {

    private final VectorStore vectorStore;
    private final JdbcTemplate jdbcTemplate;

    private final TokenTextSplitter splitter =
            new TokenTextSplitter(800, 350, 5, 10000, true);

    private final FilterExpressionBuilder fb = new FilterExpressionBuilder();


    @Override
    public IngestOutCome ingestfile(MultipartFile multipartFile) {
        validate(multipartFile);
        String key = normalize(multipartFile.getOriginalFilename());
        String hashFile = makeSha(multipartFile);
        if (alreadyIngested(key, hashFile)) {
            log.info("Skip: content does not change,  key = {} , hash ={}", key, hashFile);
            return IngestOutCome.skipped(key);
        }

        long removed = deleteByKey(key);
        var chunks = readAndSplit(multipartFile, key, hashFile);
        vectorStore.add(chunks);
        log.info(
                "Ingested key={}, removedOld={}, chunks={}, hash={}",
                key, removed, chunks.size(), hashFile
        );

        return IngestOutCome.ingested(key, chunks.size(), removed);
    }

    @Override
    public void removeByKey(@NotNull String key) {
        vectorStore.delete("document_key == '" + key.toLowerCase() + "'");
    }

    private long deleteByKey(String key) {
        Long before = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM vector_store WHERE metadata ->> 'document_key' = ?",
                Long.class, key
        );

        Filter.Expression expr = fb.eq("document_key", key).build();
        try {
            vectorStore.delete(expr);
        } catch (Exception e) {
            log.error("Could not delete the previous version={}", key, e);
            throw e;
        }
        return before == null ? 0 : before;
    }


    private String normalize(String filename) {
        return Optional.ofNullable(filename)
                       .map(n -> n.trim().toLowerCase(Locale.ROOT))
                       .orElseThrow(() -> new IllegalArgumentException("File has not a naming"));

    }

    /**
     * Проверка по json-метаданным напрямую — без вызова embedding-API.
     */
    private boolean alreadyIngested(String key, String hash) {
        Integer cnt = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*) FROM vector_store
                        WHERE metadata ->> 'document_key'  = ?
                          AND metadata ->> 'content_hash'  = ?
                        """, Integer.class, key, hash
        );
        return cnt != null && cnt > 0;
    }

    private List<Document> readAndSplit(MultipartFile file, String key, String hash) {
        var config = PdfDocumentReaderConfig.builder()
                                            .withPagesPerDocument(1)
                                            .build();

        var reader = new PagePdfDocumentReader(file.getResource(), config);
        List<Document> pages = reader.get();

        pages.forEach(d -> {
            d.getMetadata().put("document_key", key);
            d.getMetadata().put("content_hash", hash);
            d.getMetadata().put("source", file.getOriginalFilename());
            d.getMetadata().put("ingested_at", Instant.now().toString());
        });
        return splitter.apply(pages);
    }

    private void validate(MultipartFile file) {
        if (file.isEmpty()) {
            log.error("File has come empty ={}", file.getName());
            throw new IllegalArgumentException("File is empty!");
        }
        boolean pdf = MediaType.APPLICATION_PDF_VALUE.equals(file.getContentType())
                      || Optional.ofNullable(file.getOriginalFilename())
                                 .map(n -> n.toLowerCase().endsWith(".pdf"))
                                 .orElse(false);
        if (!pdf) {
            throw new IllegalArgumentException("NO PDF:" + file.getOriginalFilename());
        }

    }

    private String makeSha(MultipartFile file) {
        try (var in = file.getInputStream()) {
            var md = MessageDigest.getInstance("SHA-256");
            var buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) {
                md.update(buf, 0, r);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (Exception e) {
            throw new IllegalStateException("Cound not count the hash", e);
        }
    }
}
