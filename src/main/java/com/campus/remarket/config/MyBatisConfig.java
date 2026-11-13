package com.campus.remarket.config;

import java.util.Properties;

import org.apache.ibatis.mapping.DatabaseIdProvider;
import org.apache.ibatis.mapping.VendorDatabaseIdProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 운영 MySQL과 테스트 H2의 DDL 차이를 Mapper XML의 databaseId로 선택한다.
 */
@Configuration(proxyBeanMethods = false)
public class MyBatisConfig {
    @Bean
    DatabaseIdProvider databaseIdProvider() {
        var provider = new VendorDatabaseIdProvider();
        var vendors = new Properties();
        vendors.setProperty("MySQL", "mysql");
        vendors.setProperty("H2", "h2");
        provider.setProperties(vendors);
        return provider;
    }
}
