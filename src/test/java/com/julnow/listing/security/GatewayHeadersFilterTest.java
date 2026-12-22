package com.julnow.listing.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(GatewayHeadersFilterTest.TestAdminController.class)
class GatewayHeadersFilterTest {

    // Only for this test, until real admin endpoints exist
    @RestController
    static class TestAdminController {

        @GetMapping("/api/admin/test/whoami")
        String whoami(@AuthenticationPrincipal Long userId) {
            return String.valueOf(userId);
        }

        @GetMapping("/api/admin/test/listings")
        @PreAuthorize("hasAuthority('LISTINGS_VIEW')")
        String listings() {
            return "ok";
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void noHeadersIs401() throws Exception {
        mockMvc.perform(get("/api/admin/test/whoami"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void idWithoutRoleIs401() throws Exception {
        mockMvc.perform(get("/api/admin/test/whoami").header("X-User-Id", "5"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void roleWithoutIdIs401() throws Exception {
        mockMvc.perform(get("/api/admin/test/whoami").header("X-User-Role", "ADMIN"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blankRoleIs401() throws Exception {
        mockMvc.perform(get("/api/admin/test/whoami").header("X-User-Id", "5").header("X-User-Role", " "))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void zeroIdIs401() throws Exception {
        mockMvc.perform(get("/api/admin/test/whoami").header("X-User-Id", "0").header("X-User-Role", "ADMIN"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void idThatIsNotANumberIs401() throws Exception {
        mockMvc.perform(get("/api/admin/test/whoami").header("X-User-Id", "abc").header("X-User-Role", "ADMIN"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tenantHeadersAre403() throws Exception {
        mockMvc.perform(get("/api/admin/test/whoami").header("X-User-Id", "5").header("X-User-Role", "TENANT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminHeadersPassAndGiveTheUserId() throws Exception {
        mockMvc.perform(get("/api/admin/test/whoami").header("X-User-Id", "5").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(content().string("5"));
    }

    @Test
    void permissionFromHeaderPassesPreAuthorize() throws Exception {
        mockMvc.perform(get("/api/admin/test/listings")
                        .header("X-User-Id", "5")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Permissions", "OVERVIEW_VIEW,LISTINGS_VIEW"))
                .andExpect(status().isOk());
    }

    @Test
    void missingPermissionIs403() throws Exception {
        mockMvc.perform(get("/api/admin/test/listings")
                        .header("X-User-Id", "5")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Permissions", "OVERVIEW_VIEW"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
