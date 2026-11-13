package com.campus.remarket.member.model;


/**
 * school 테이블의 학교 도메인 객체. 학교명·이메일 도메인·주소·좌표·이미지와 동시 수정 확인용 version을 보관한다.
 */
public class School {
    private Long id;
    private String name; // 예: 인하대학교
    private String region; // 예: 인천 미추홀구
    private String emailDomain; // 예: "inha.edu" 또는 여러 개면 "inha.edu,inha.ac.kr" (쉼표로 구분)
    private String address;
    private java.math.BigDecimal latitude;
    private java.math.BigDecimal longitude;
    private String photo;
    private String mapImage;
    private String campusCode;
    private Long version = 0L;

    protected School() {
    } // MyBatis가 DB 조회 결과를 담는 기본 생성자 (밖에서는 못 쓰게 protected)

    public School(String name, String region, String emailDomain) { // 새 학교를 만들 때 쓰는 생성자
        this.name = name;
        this.region = region;
        this.emailDomain = emailDomain;
    }

    public boolean allowsEmail(String email) { // 이 학교 웹메일인지 확인 (예: abc@inha.edu)
        if (email == null) return false;
        String mail = email.toLowerCase();
        for (String domain : emailDomain.split(",")) { // 도메인이 여러 개면 하나씩 비교
            if (mail.endsWith("@" + domain.trim())) return true; // 하나라도 맞으면 통과
        }
        return false;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getRegion() {
        return region;
    }

    public String getEmailDomain() {
        return emailDomain;
    }

    public String getAddress() {
        return address;
    }

    public java.math.BigDecimal getLatitude() {
        return latitude;
    }

    public java.math.BigDecimal getLongitude() {
        return longitude;
    }

    public String getPhoto() {
        return photo;
    }

    public String getMapImage() {
        return mapImage;
    }

    public String getCampusCode() {
        return campusCode;
    }

    public void advanceVersion() {
        version++;
    }

    public Long getVersion() {
        return version;
    }

    public void campus(String code) {
        campusCode = code;
    }

    public void update(
            String name,
            String region,
            String domain,
            String address,
            java.math.BigDecimal lat,
            java.math.BigDecimal lng,
            String photo,
            String mapImage) {
        this.name = name;
        this.region = region;
        emailDomain = domain;
        this.address = address;
        latitude = lat;
        longitude = lng;
        this.photo = photo;
        this.mapImage = mapImage;
    }
}
