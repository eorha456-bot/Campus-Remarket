package com.campus.remarket.market.service;

import com.campus.remarket.market.dao.SalesDao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

/**
 * 업로드만 되고 어떤 판매글에서도 참조되지 않는 고아 상품 사진 파일을 주기적으로 정리한다.
 * 글 작성 중인 사용자의 파일을 건드리지 않도록 기본 24시간 이상 경과한 파일만 삭제한다.
 */
@Component
public class ProductPhotoCleanupJob {
    private final SalesDao salesDao;
    private final ProductPhotos photos;
    private final Duration minAge;

    public ProductPhotoCleanupJob(
            SalesDao salesDao,
            ProductPhotos photos,
            @Value("${campus.product-photos.orphan-min-age-hours:24}") long minAgeHours) {
        this.salesDao = salesDao;
        this.photos = photos;
        this.minAge = Duration.ofHours(Math.max(1L, minAgeHours));
    }

    @Scheduled(
            fixedDelayString = "${campus.product-photos.orphan-cleanup-ms:86400000}",
            initialDelayString = "${campus.product-photos.orphan-cleanup-initial-delay-ms:3600000}")
    public void scheduledCleanup() {
        cleanOrphans(minAge);
    }

    public int cleanOrphans(Duration ageThreshold) {
        Set<String> referenced = new HashSet<>(salesDao.findAllReferencedProductPhotos());
        return photos.purgeOrphans(referenced, ageThreshold);
    }
}
