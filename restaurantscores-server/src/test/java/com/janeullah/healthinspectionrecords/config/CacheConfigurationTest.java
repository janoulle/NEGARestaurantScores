package com.janeullah.healthinspectionrecords.config;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.jcache.JCacheManagerFactoryBean;
import static org.junit.Assert.*;

public class CacheConfigurationTest {
    @Test
    public void storedListsKeepCopyOnReadAndWrite() throws Exception {
        CacheConfiguration configuration = new CacheConfiguration();
        JCacheManagerFactoryBean factory = configuration.nativeCacheManager();
        factory.afterPropertiesSet();
        try {
            var manager = configuration.cacheManager(factory.getObject());
            manager.afterPropertiesSet();
            assertTrue(manager.isTransactionAware());
            assertEquals(12, manager.getCacheNames().size());
            Cache cache = manager.getCache("restaurantsByCounty");
            assertNotNull(cache);
            ArrayList<String> original = new ArrayList<>(List.of("synthetic"));
            cache.put("fixture", original);
            original.add("outside mutation");
            @SuppressWarnings("unchecked")
            List<String> first = (List<String>) cache.get("fixture").get();
            assertEquals(List.of("synthetic"), first);
            first.add("retrieved mutation");
            assertEquals(List.of("synthetic"), cache.get("fixture").get());
        } finally {
            factory.destroy();
        }
    }
}
