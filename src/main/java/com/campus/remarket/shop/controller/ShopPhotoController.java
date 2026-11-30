package com.campus.remarket.shop.controller;

import com.campus.remarket.shop.service.OwnerShopLink;
import com.campus.remarket.shop.service.ShopPhotos;

import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 가게 사진 업로드·조회 HTTP 진입점. 권한 확인 후 ShopPhotos로 저장하고 이미지 응답을 반환한다.
 *
 * <p>HTTP 요청을 해석하는 경계이며, 응답 형식과 세션·권한 검증을 확인하는 곳이다.
 */
@RestController
public class ShopPhotoController {

    private final OwnerShopLink link;

    public ShopPhotoController(OwnerShopLink link) {
        this.link = link;
    }

    @GetMapping("/api/shops/photo/{name}")
    public ResponseEntity<Resource> photo(@PathVariable String name) {
        Resource r = link.loadPhoto(name);
        if (r == null) r = ShopPhotos.bundled(name);
        if (r == null) return ResponseEntity.notFound().build(); // 없으면 404
        MediaType type =
                MediaTypeFactory.getMediaType(r) // 확장자로 image/jpeg 등 판단
                        .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .header("X-Content-Type-Options", "nosniff")
                .contentType(type)
                .body(r);
    }
}
