package com.janeullah.healthinspectionrecords.config;

import java.io.IOException;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.jcache.JCacheCacheManager;
import org.springframework.cache.jcache.JCacheManagerFactoryBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

@Configuration
@EnableCaching(proxyTargetClass = true)
public class CacheConfiguration {
    @Bean
    public JCacheManagerFactoryBean nativeCacheManager() throws IOException {
        JCacheManagerFactoryBean factory = new JCacheManagerFactoryBean();
        factory.setCacheManagerUri(new ClassPathResource("ehcache.xml").getURI());
        return factory;
    }

    @Bean(name = {"cacheManager", "ehCacheCacheManager"})
    public JCacheCacheManager cacheManager(javax.cache.CacheManager nativeCacheManager) {
        JCacheCacheManager manager = new JCacheCacheManager(nativeCacheManager);
        manager.setTransactionAware(true);
        return manager;
    }
}
