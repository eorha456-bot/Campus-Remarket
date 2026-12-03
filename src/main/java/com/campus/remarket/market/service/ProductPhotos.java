package com.campus.remarket.market.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

/**
 * 중고거래 상품 사진 업로드·조회를 처리한다. 1장당 10MB 미만 이미지(jpg·png·webp·gif)만 허용하고
 * 실제 이미지 헤더·픽셀 크기를 검증한 뒤 UUID 파일명으로 저장한다.
 */
@Service
public class ProductPhotos {
    public static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final long MAX_PIXELS = 40_000_000L;
    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final Pattern SAVED_NAME =
            Pattern.compile("[0-9a-f\\-]{36}\\.(jpg|jpeg|png|webp|gif)");

    private final Path uploadDir;

    public ProductPhotos(@Value("${campus.upload-dir:./uploads}") String dir) {
        this.uploadDir = Paths.get(dir, "products").toAbsolutePath().normalize();
    }

    public String save(MultipartFile photo) {
        if (photo == null || photo.isEmpty()) {
            throw bad("업로드할 상품 사진을 선택해 주세요.");
        }
        if (photo.getSize() >= MAX_BYTES) {
            throw new ResponseStatusException(
                    HttpStatus.valueOf(413), "상품 사진은 1장당 10MB 미만만 올릴 수 있어요.");
        }

        String contentType = photo.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw bad("jpg, png, webp, gif 이미지 파일만 올릴 수 있어요.");
        }

        String ext = resolveExtension(photo.getOriginalFilename(), contentType);
        if (ext == null || !IMAGE_EXT.contains(ext)) {
            throw bad("jpg, png, webp, gif 이미지 파일만 올릴 수 있어요.");
        }

        validateImageBytes(photo, ext);

        String savedName = UUID.randomUUID() + "." + ext;
        try {
            Files.createDirectories(uploadDir);
            photo.transferTo(uploadDir.resolve(savedName));
        } catch (IOException e) {
            throw new UncheckedIOException("상품 사진 저장에 실패했어요.", e);
        }
        return savedName;
    }

    public Resource load(String name) {
        if (name == null || !SAVED_NAME.matcher(name).matches()) {
            return null;
        }
        Path file = uploadDir.resolve(name);
        return Files.isRegularFile(file) ? new FileSystemResource(file) : null;
    }

    private static String resolveExtension(String originalFilename, String contentType) {
        String name = originalFilename == null ? "" : originalFilename.trim();
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot + 1 < name.length()) {
            String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (IMAGE_EXT.contains(ext)) {
                return "jpeg".equals(ext) ? "jpg" : ext;
            }
            return null;
        }
        String normalizedType = contentType.toLowerCase(Locale.ROOT).split(";")[0].trim();
        return switch (normalizedType) {
            case "image/jpeg", "image/jpg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            case "image/gif" -> "gif";
            default -> null;
        };
    }

    private static void validateImageBytes(MultipartFile photo, String ext) {
        try {
            if ("webp".equals(ext)) {
                byte[] header = new byte[12];
                try (var in = photo.getInputStream()) {
                    if (in.readNBytes(header, 0, 12) < 12
                            || header[0] != 'R'
                            || header[1] != 'I'
                            || header[2] != 'F'
                            || header[3] != 'F'
                            || header[8] != 'W'
                            || header[9] != 'E'
                            || header[10] != 'B'
                            || header[11] != 'P') {
                        throw bad("올바른 이미지 파일이 아니에요.");
                    }
                }
                return;
            }
            try (var in = photo.getInputStream();
                    var image = ImageIO.createImageInputStream(in)) {
                var readers = ImageIO.getImageReaders(image);
                if (!readers.hasNext()) {
                    throw bad("올바른 이미지 파일이 아니에요.");
                }
                var reader = readers.next();
                try {
                    reader.setInput(image);
                    String format = reader.getFormatName();
                    boolean matches =
                            ("png".equals(ext) && "png".equalsIgnoreCase(format))
                                    || (("jpg".equals(ext) || "jpeg".equals(ext))
                                            && "jpeg".equalsIgnoreCase(format))
                                    || ("gif".equals(ext) && "gif".equalsIgnoreCase(format));
                    if (!matches || (long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                        throw bad("이미지 형식과 크기를 확인해 주세요.");
                    }
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException e) {
            throw bad("이미지 파일을 읽을 수 없어요.");
        }
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
