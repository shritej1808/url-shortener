package com.shritej.shortener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ShortenerIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private JsonNode create(String body, String ip) throws Exception {
        return json.readTree(mvc.perform(post("/api/links").contentType("application/json").content(body).with(r -> { r.setRemoteAddr(ip); return r; }))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void createRedirectStatsQrAndDelete() throws Exception {
        JsonNode c = create("{\"url\":\"https://example.com/docs?x=1\"}", "10.0.0.1");
        String code = c.get("code").asText(), token = c.get("manageToken").asText();
        assertThat(c.get("shortUrl").asText()).isEqualTo("https://sho.rt/" + code);

        mvc.perform(get("/" + code).header("User-Agent", "Mozilla/5.0 (iPhone) Mobile Safari/604.1").header("Referer", "https://www.linkedin.com/x"))
                .andExpect(status().isFound()).andExpect(header().string("Location", "https://example.com/docs?x=1"));
        mvc.perform(get("/" + code).header("User-Agent", "Mozilla/5.0 (Windows NT 10.0) Chrome/126.0 Safari/537.36")).andExpect(status().isFound());
        mvc.perform(get("/" + code).header("User-Agent", "facebookexternalhit/1.1")).andExpect(status().isFound());

        mvc.perform(get("/api/links/" + code + "/stats").header("X-Manage-Token", "wrong")).andExpect(status().isForbidden());
        mvc.perform(get("/api/links/" + code + "/stats").header("X-Manage-Token", token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(2))
                .andExpect(jsonPath("$.humanClicks30d").value(2))
                .andExpect(jsonPath("$.botClicks30d").value(1))
                .andExpect(jsonPath("$.devices.mobile").value(1))
                .andExpect(jsonPath("$.referrers['linkedin.com']").value(1))
                .andExpect(jsonPath("$.daily.length()").value(30));

        byte[] png = mvc.perform(get("/api/links/" + code + "/qr.png")).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(png).startsWith(new byte[]{(byte) 0x89, 'P', 'N', 'G'});

        mvc.perform(delete("/api/links/" + code).header("X-Manage-Token", token)).andExpect(status().isNoContent());
        mvc.perform(get("/" + code)).andExpect(status().isNotFound());   // cache evicted on delete
    }

    @Test
    void aliasesValidationExpiryAndRateLimit() throws Exception {
        create("{\"url\":\"https://example.com\",\"alias\":\"launch-day\"}", "10.0.0.2");
        mvc.perform(post("/api/links").contentType("application/json").content("{\"url\":\"https://example.org\",\"alias\":\"launch-day\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/links").contentType("application/json").content("{\"url\":\"javascript:alert(1)\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/launch-day")).andExpect(status().isFound());
        for (int i = 0; i < 5; i++)
            mvc.perform(post("/api/links").contentType("application/json").content("{\"url\":\"https://example.com/" + i + "\"}")
                    .with(r -> { r.setRemoteAddr("10.9.9.9"); return r; }));
        mvc.perform(post("/api/links").contentType("application/json").content("{\"url\":\"https://example.com/x\"}")
                .with(r -> { r.setRemoteAddr("10.9.9.9"); return r; })).andExpect(status().isTooManyRequests());
    }
}
