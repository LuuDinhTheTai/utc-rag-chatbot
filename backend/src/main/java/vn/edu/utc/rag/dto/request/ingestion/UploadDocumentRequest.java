package vn.edu.utc.rag.dto.request.ingestion;

import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.BindParam;
import org.springframework.web.multipart.MultipartFile;

public record UploadDocumentRequest(
    @NotNull MultipartFile file,
    @NotNull String title,
    @NotNull @BindParam("official_url") String officialUrl,
    @BindParam("campus_code") String campusCode,
    Integer year) {}
