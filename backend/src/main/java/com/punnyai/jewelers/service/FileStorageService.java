package com.punnyai.jewelers.service;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.config.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {
    private final AppProperties appProperties;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp", "svg", "mp4", "webm", "glb", "gltf", "pdf"
    );
    private static final Map<String, Set<String>> ALLOWED_MIME = Map.ofEntries(
            Map.entry("jpg", Set.of("image/jpeg")),
            Map.entry("jpeg", Set.of("image/jpeg")),
            Map.entry("png", Set.of("image/png")),
            Map.entry("webp", Set.of("image/webp")),
            Map.entry("mp4", Set.of("video/mp4")),
            Map.entry("webm", Set.of("video/webm")),
            Map.entry("glb", Set.of("model/gltf-binary", "application/octet-stream")),
            Map.entry("gltf", Set.of("model/gltf+json", "application/json", "application/octet-stream")),
            Map.entry("pdf", Set.of("application/pdf"))
    );

    public record StoredFile(String fileName, String url, String mimeType, long sizeBytes) {}

    public StoredFile store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Please select a file to upload.");
        }
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String cleanName = original.replaceAll("[^a-zA-Z0-9._-]", "_");
        int dot = cleanName.lastIndexOf('.');
        String ext = dot >= 0 ? cleanName.substring(dot + 1).toLowerCase() : "";

        if (!ALLOWED_EXTENSIONS.contains(ext) || "svg".equals(ext)) {
            throw ApiException.badRequest("Unsupported file type ." + ext + ". Allowed: jpg, jpeg, png, webp, mp4, webm, glb, gltf, pdf.");
        }

        String mime = file.getContentType() == null ? "application/octet-stream" : file.getContentType().toLowerCase();
        Set<String> validMimes = ALLOWED_MIME.getOrDefault(ext, Set.of());
        if (!validMimes.isEmpty() && !validMimes.contains(mime)) {
            throw ApiException.badRequest("MIME type " + mime + " does not match file extension ." + ext);
        }

        // Magic-byte validation for key binary formats
        try (InputStream is = file.getInputStream()) {
            byte[] head = is.readNBytes(12);
            validateMagicBytes(ext, head);
        } catch (IOException e) {
            throw ApiException.badRequest("Failed to read uploaded file.");
        }

        String safeFolder = folder.replaceAll("[^a-zA-Z0-9_-]", "");
        Path targetDir = Path.of(appProperties.getUploadDir()).toAbsolutePath().normalize().resolve(safeFolder);
        try {
            Files.createDirectories(targetDir);
            String storedName = UUID.randomUUID() + "." + ext;
            Path target = targetDir.resolve(storedName).normalize();
            if (!target.startsWith(targetDir)) {
                throw ApiException.badRequest("Invalid upload path.");
            }
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            String url = "/uploads/" + safeFolder + "/" + storedName;
            return new StoredFile(cleanName, url, mime, file.getSize());
        } catch (IOException e) {
            log.error("Upload failed: {}", e.getMessage());
            throw ApiException.badRequest("Could not store uploaded file.");
        }
    }

    private void validateMagicBytes(String ext, byte[] head) {
        if (head.length < 4) return;
        switch (ext) {
            case "png" -> {
                if ((head[0] & 0xFF) != 0x89 || head[1] != 0x50 || head[2] != 0x4E || head[3] != 0x47)
                    throw ApiException.badRequest("Invalid PNG file signature.");
            }
            case "jpg", "jpeg" -> {
                if ((head[0] & 0xFF) != 0xFF || (head[1] & 0xFF) != 0xD8)
                    throw ApiException.badRequest("Invalid JPEG file signature.");
            }
            case "pdf" -> {
                if (head[0] != '%' || head[1] != 'P' || head[2] != 'D' || head[3] != 'F')
                    throw ApiException.badRequest("Invalid PDF file signature.");
            }
            case "glb" -> {
                if (head[0] != 'g' || head[1] != 'l' || head[2] != 'T' || head[3] != 'F')
                    throw ApiException.badRequest("Invalid GLB binary file signature.");
            }
            default -> {}
        }
    }
}
