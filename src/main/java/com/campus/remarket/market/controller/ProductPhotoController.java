package com.campus.remarket.market.controller;

import com.campus.remarket.auth.MarketMember;
import com.campus.remarket.market.service.ProductPhotos;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Map;

/**
 * 중고거래 상품 사진 업로드·조회 HTTP 진입점. 학생 권한 확인 후 10MB 미만 이미지를 저장하고 URL을 반환한다.
 */
@RestController
public class ProductPhotoController {
    private final MarketMember member;
    private final ProductPhotos photos;

    public ProductPhotoController(MarketMember member, ProductPhotos photos) {
        this.member = member;
        this.photos = photos;
    }

    @PostMapping(value = "/api/products/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> upload(@RequestParam("photo") MultipartFile photo) {
        member.studentKey();
        String savedName = photos.save(photo);
        return Map.of("name", savedName, "url", "/api/products/photo/" + savedName);
    }

    @GetMapping("/api/products/photo/{name}")
    public ResponseEntity<Resource> photo(@PathVariable String name) {
        Resource resource = photos.load(name);
        if (resource == null) {
            return ResponseEntity.notFound().build();
        }
        MediaType type =
                MediaTypeFactory.getMediaType(resource)
                        .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .contentType(type)
                .body(resource);
    }
}
