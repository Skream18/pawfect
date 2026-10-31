package hk.pawfect.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import hk.pawfect.account.Account;
import hk.pawfect.account.AccountRepository;
import hk.pawfect.shared.Money;
import hk.pawfect.shared.Role;
import hk.pawfect.verification.VerificationDocument;
import hk.pawfect.verification.VerificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VerificationControllerTest {

    private static final String ADMIN = "ADMIN:sam";
    private static final String BIO = "I look after dogs and cats in Tai Hang, including overnight stays and midday walks.";
    private static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule());

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private PasswordEncoder passwords;

    @Test
    void submittingNeedsAProfileAndBothValidFiles() throws Exception {
        String sitter = sitter();

        mvc.perform(multipart("/api/verification-applications")
                        .file(pdf("governmentId", "hkid.pdf"))
                        .file(pdf("proofOfAddress", "address.pdf"))
                        .header(ActorResolver.HEADER, sitter))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(VerificationService.PROFILE_REQUIRED));

        saveProfile(sitter);

        mvc.perform(multipart("/api/verification-applications")
                        .file(new MockMultipartFile("governmentId", "notes.txt", "text/plain", "hello".getBytes()))
                        .file(pdf("proofOfAddress", "address.pdf"))
                        .header(ActorResolver.HEADER, sitter))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(VerificationDocument.BAD_TYPE));
    }

    @Test
    void approvalWaitsForAPassedBackgroundCheck() throws Exception {
        String sitter = sitter();
        saveProfile(sitter);
        String id = submit(sitter);

        mvc.perform(get("/api/verification-applications")
                        .param("pending", "true")
                        .header(ActorResolver.HEADER, ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + id + "')]", hasSize(1)));

        mvc.perform(post("/api/verification-applications/{id}/approve", id).header(ActorResolver.HEADER, ADMIN))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/verification-applications/{id}/start-review", id).header(ActorResolver.HEADER, ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"));
        mvc.perform(post("/api/verification-applications/{id}/background-check", id)
                        .header(ActorResolver.HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"method\":\"MANUAL\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/verification-applications/{id}/background-check/result", id)
                        .header(ActorResolver.HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"passed\":true}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/verification-applications/{id}/approve", id).header(ActorResolver.HEADER, ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approved").value(true));

        mvc.perform(get("/api/sitter-profile").header(ActorResolver.HEADER, sitter))
                .andExpect(jsonPath("$.documentsRequired").value(false));
    }

    @Test
    void aRevisionCanBeAnsweredWithOneReplacementFile() throws Exception {
        String sitter = sitter();
        saveProfile(sitter);
        String id = submit(sitter);

        mvc.perform(post("/api/verification-applications/{id}/start-review", id).header(ActorResolver.HEADER, ADMIN))
                .andExpect(status().isOk());
        mvc.perform(post("/api/verification-applications/{id}/request-revision", id)
                        .header(ActorResolver.HEADER, ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of(
                                "note", "The address proof is cut off",
                                "deadline", "2026-11-08"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVISION_REQUESTED"))
                .andExpect(jsonPath("$.revisionNote").value("The address proof is cut off"));

        mvc.perform(multipart("/api/verification-applications/{id}/resubmit", id)
                        .file(pdf("proofOfAddress", "address-v2.pdf"))
                        .header(ActorResolver.HEADER, sitter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.claimedBy").value(nullValue()))
                .andExpect(jsonPath("$.documents[0].kind").value("GOVERNMENT_ID"))
                .andExpect(jsonPath("$.documents[0].fileName").value("hkid.pdf"))
                .andExpect(jsonPath("$.documents[1].fileName").value("address-v2.pdf"));
    }

    @Test
    void theSitterAndAdminCanOpenAStoredDocument() throws Exception {
        String sitter = sitter();
        saveProfile(sitter);
        String id = submit(sitter);

        mvc.perform(get("/api/verification-applications/" + id).header(ActorResolver.HEADER, sitter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents[0].kind").value("GOVERNMENT_ID"))
                .andExpect(jsonPath("$.documents[0].fileName").value("hkid.pdf"));

        mvc.perform(get("/api/verification-applications/" + id + "/documents/GOVERNMENT_ID")
                        .header(ActorResolver.HEADER, ADMIN))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", "inline; filename=\"hkid.pdf\""))
                .andExpect(content().bytes(new byte[] {'%', 'P', 'D', 'F'}));

        mvc.perform(get("/api/verification-applications/" + id).header(ActorResolver.HEADER, "OWNER:mei"))
                .andExpect(status().isNotFound());
    }

    private String submit(String sitter) throws Exception {
        String body = mvc.perform(multipart("/api/verification-applications")
                        .file(pdf("governmentId", "hkid.pdf"))
                        .file(pdf("proofOfAddress", "address.pdf"))
                        .header(ActorResolver.HEADER, sitter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.documents", hasSize(2)))
                .andExpect(jsonPath("$.documents[0].sizeBytes").value(4))
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).get("id").asText();
    }

    private void saveProfile(String sitter) throws Exception {
        mvc.perform(put("/api/sitter-profile")
                        .header(ActorResolver.HEADER, sitter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of(
                                "districtId", "tai-hang",
                                "bio", BIO,
                                "skills", List.of("Overnight stays"),
                                "petTypes", List.of("DOG"),
                                "nightlyRate", Money.hkd(8_000),
                                "radiusKm", 5))))
                .andExpect(status().isOk());
    }

    private String sitter() {
        String id = "sitter-" + UUID.randomUUID();
        accounts.save(Account.activated(id, id + "@example.com", "Test Sitter", Role.SITTER,
                passwords.encode("pawfect-demo")));
        return "SITTER:" + id;
    }

    private static MockMultipartFile pdf(String part, String name) {
        return new MockMultipartFile(part, name, "application/pdf", new byte[] {'%', 'P', 'D', 'F'});
    }
}
