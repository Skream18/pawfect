package hk.pawfect.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Writes the contract the frontend's types are generated from: backend/openapi.json. */
@SpringBootTest
@ActiveProfiles("test")
class ExportOpenApiSpecTest {

    @Autowired
    WebApplicationContext context;

    @Test
    void exportsTheSpecWithEveryStatusAsANamedType() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String json = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode schemas = new ObjectMapper().readTree(json).path("components").path("schemas");
        assertThat(enumValues(schemas, "BookingStatus")).containsExactly(
                "PENDING", "CONFIRMED", "IN_PROGRESS", "COMPLETED", "DECLINED", "EXPIRED", "CANCELLED");
        for (String name : List.of("BookingAction", "PaymentSummary", "DeclineReason", "CancellationReason",
                "VerificationStatus", "VerificationAction", "BackgroundCheckStatus", "BackgroundCheckMethod",
                "TransactionKind", "TransactionStatus", "PaymentMethod", "FailureReason")) {
            assertThat(enumValues(schemas, name)).as(name).isNotEmpty();
        }

        Files.writeString(Path.of("openapi.json"), json.endsWith("\n") ? json : json + "\n");
    }

    private static List<String> enumValues(JsonNode schemas, String name) {
        List<String> values = new ArrayList<>();
        schemas.path(name).path("enum").forEach(v -> values.add(v.asText()));
        return values;
    }
}
