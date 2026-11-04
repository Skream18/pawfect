package hk.pawfect.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import hk.pawfect.account.Account;
import hk.pawfect.account.AccountRepository;
import hk.pawfect.profile.SitterProfile;
import hk.pawfect.shared.Money;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SitterProfileControllerTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BIO = "I look after dogs and cats in Tai Hang, including overnight stays and midday walks.";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private PasswordEncoder passwords;

    @Test
    void aNewSitterGetsAnEmptyProfileThenASavedOne() throws Exception {
        String sitter = sitter();

        mvc.perform(get("/api/sitter-profile").header(ActorResolver.HEADER, sitter))
                .andExpect(status().isNoContent());

        mvc.perform(put("/api/sitter-profile")
                        .header(ActorResolver.HEADER, sitter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("tai-hang", BIO, 8_000, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.districtId").value("tai-hang"))
                .andExpect(jsonPath("$.nightlyRate.amountMinor").value(8_000))
                .andExpect(jsonPath("$.documentsRequired").value(true));

        mvc.perform(get("/api/sitter-profile").header(ActorResolver.HEADER, sitter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.radiusKm").value(5))
                .andExpect(jsonPath("$.skills[0]").value("Overnight stays"));
    }

    @Test
    void aShortBioIsRejected() throws Exception {
        mvc.perform(put("/api/sitter-profile")
                        .header(ActorResolver.HEADER, sitter())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("tai-hang", "Too short", 8_000, 5)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(SitterProfile.BIO));
    }

    @Test
    void anAdminCanReadTheApplicantsProfile() throws Exception {
        String sitter = sitter();
        String id = sitter.substring("SITTER:".length());

        mvc.perform(get("/api/sitter-profile/" + id).header(ActorResolver.HEADER, "ADMIN:sam"))
                .andExpect(status().isNoContent());

        mvc.perform(put("/api/sitter-profile")
                        .header(ActorResolver.HEADER, sitter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("tai-hang", BIO, 8_000, 5)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/sitter-profile/" + id).header(ActorResolver.HEADER, "ADMIN:sam"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value(BIO));

        mvc.perform(get("/api/sitter-profile/" + id).header(ActorResolver.HEADER, "OWNER:mei"))
                .andExpect(status().isForbidden());
    }

    @Test
    void anOwnerCannotSaveASitterProfile() throws Exception {
        mvc.perform(put("/api/sitter-profile")
                        .header(ActorResolver.HEADER, "OWNER:mei")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("tai-hang", BIO, 8_000, 5)))
                .andExpect(status().isForbidden());
    }

    private String sitter() {
        String id = "sitter-" + UUID.randomUUID();
        accounts.save(Account.activated(id, id + "@example.com", "Test Sitter", Role.SITTER, passwords.encode("pawfect-demo")));
        return "SITTER:" + id;
    }

    private static String profileJson(String district, String bio, long rateMinor, int radius) throws Exception {
        return JSON.writeValueAsString(Map.of(
                "districtId", district,
                "bio", bio,
                "skills", List.of("Overnight stays"),
                "petTypes", List.of("DOG"),
                "nightlyRate", Money.hkd(rateMinor),
                "radiusKm", radius));
    }
}
