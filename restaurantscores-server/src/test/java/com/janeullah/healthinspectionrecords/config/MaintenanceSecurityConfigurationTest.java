package com.janeullah.healthinspectionrecords.config;

import org.junit.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.core.userdetails.UserDetailsService;
import static org.junit.Assert.*;

public class MaintenanceSecurityConfigurationTest {
    private final MaintenanceSecurityConfiguration configuration = new MaintenanceSecurityConfiguration();

    @Test(expected = UsernameNotFoundException.class)
    public void noSettingsMeanNoDefaultAdministrator() {
        configuration.maintenanceUsers("", "").loadUserByUsername("user");
    }

    @Test(expected = IllegalArgumentException.class)
    public void incompleteSettingsFailClosed() {
        configuration.maintenanceUsers("synthetic-admin", "");
    }

    @Test(expected = IllegalArgumentException.class)
    public void plaintextPasswordConfigurationIsRejected() {
        configuration.maintenanceUsers("synthetic-admin", "{noop}synthetic-only");
    }

    @Test
    public void configuredHashUsesTheFrameworkEncoder() {
        String hash = "{bcrypt}" + new BCryptPasswordEncoder().encode("synthetic-only");
        UserDetailsService users = configuration.maintenanceUsers("synthetic-admin", hash);
        var user = users.loadUserByUsername("synthetic-admin");
        assertTrue(user.getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));
        assertTrue(configuration.maintenancePasswordEncoder().matches("synthetic-only", user.getPassword()));
        assertFalse(configuration.maintenancePasswordEncoder().matches("different-synthetic-input", user.getPassword()));
    }
}
