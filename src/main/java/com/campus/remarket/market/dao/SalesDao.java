package com.campus.remarket.market.dao;

import com.campus.remarket.market.dto.SalesDto;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 판매글 SQL의 MyBatis 계약. SalesMapper.xml이 조회·저장·할인·행 잠금 쿼리를 구현한다.
 *
 * <p>메서드 이름은 XML의 SQL id와 일치해야 한다. 변경 건수 0은 대상 누락 또는 상태·버전 충돌을 뜻한다.
 */
@Mapper
public interface SalesDao {
    List<SalesDto> selectAll();
    List<SalesDto> selectBySchool(@Param("schoolId") Long schoolId);
    List<SalesDto> selectBySellerMember(@Param("sellerMemberId") Long sellerMemberId, @Param("schoolId") Long schoolId);
    List<SalesDto> selectByLegacySeller(@Param("seller") String seller, @Param("schoolId") Long schoolId);
    long countAll();

    SalesDto selectOne(@Param("id") Long id);

    int insert(SalesDto dto);

    int update(SalesDto dto);

    int delete(@Param("id") Long id);

    int discountStart(@Param("selno") Long selno, @Param("rate") int rate);

    int discountEnd(@Param("selno") Long selno);

    int bump(@Param("selno") Long selno);

    int statusUpdate(@Param("selno") Long selno, @Param("status") String status);

    Long lockSale(@Param("selno") Long selno);

    int countReservedOrders(@Param("selno") Long selno);

    int countCompletedOrReviewedOrders(@Param("selno") Long selno);

    int deleteNotificationDeliveriesBySale(@Param("selno") Long selno);

    int deleteSellerNotificationsBySale(@Param("selno") Long selno);

    int deleteReservationRequestsBySale(@Param("selno") Long selno);

    int deleteCanceledOrdersBySale(@Param("selno") Long selno);

    int countPhotoReferences(@Param("url") String url);

    List<String> findAllReferencedProductPhotos();
}
