package hk.pawfect.api;

import hk.pawfect.account.Account;
import hk.pawfect.account.AccountRepository;
import hk.pawfect.shared.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** An admin can delete anyone's account and everything attached to it; nobody else can. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAccountDeletionTest {

    private static final String ADMIN = "ADMIN:sam";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private PasswordEncoder passwords;

    @Test
    void anAdminDeletesAnAccountAndItIsBlockedAfterwards() throws Exception {
        String id = "gone-" + UUID.randomUUID();
        accounts.save(Account.activated(id, id + "@example.com", "Gone", Role.SITTER, passwords.encode("pawfect-demo")));

        mvc.perform(delete("/api/admin/accounts/" + id).header(ActorResolver.HEADER, ADMIN))
                .andExpect(status().isNoContent());

        assertThat(accounts.findById(id)).isEmpty();
        mvc.perform(get("/api/sitter-profile").header(ActorResolver.HEADER, "SITTER:" + id))
                .andExpect(status().isForbidden());
    }

    @Test
    void anOrdinaryUserCannotDeleteAccounts() throws Exception {
        mvc.perform(delete("/api/admin/accounts/someone").header(ActorResolver.HEADER, "OWNER:mei"))
                .andExpect(status().isForbidden());
    }

    @Test
    void anAdminCannotDeleteThemselves() throws Exception {
        mvc.perform(delete("/api/admin/accounts/sam").header(ActorResolver.HEADER, ADMIN))
                .andExpect(status().isBadRequest());
    }
}
