package hk.pawfect.review.api;
import hk.pawfect.review.command.CmdSubmitReview;
import hk.pawfect.review.persistence.ReviewEntity;
import hk.pawfect.review.persistence.ReviewRepository;
import hk.pawfect.review.service.ReviewService;
import hk.pawfect.review.service.AccountHistoryService;
import hk.pawfect.review.service.AccountOverviewService;
import hk.pawfect.review.persistence.AccountRepository;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.notification.EmailGateway;
import hk.pawfect.review.persistence.EmailJobEntity;
import hk.pawfect.review.persistence.EmailJobRepository;
import hk.pawfect.review.notification.EmailOutbox;
import hk.pawfect.review.persistence.MessageEntity;
import hk.pawfect.review.persistence.MessageReadRepository;
import hk.pawfect.review.persistence.MessageRepository;
import hk.pawfect.review.command.CmdHandleReport;
import hk.pawfect.review.command.CmdSubmitReport;
import hk.pawfect.review.persistence.EvidenceEntity;
import hk.pawfect.review.persistence.EvidenceRepository;
import hk.pawfect.review.service.ReportDecisionService;
import hk.pawfect.review.service.ReportEvidenceService;
import hk.pawfect.review.persistence.ReportFollowupRepository;
import hk.pawfect.review.service.ReportFollowupService;
import hk.pawfect.review.service.ReportQueryService;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.service.ReportSubmissionService;

import hk.pawfect.booking.*;
import hk.pawfect.shared.*;
import hk.pawfect.config.DemoClock;
import hk.pawfect.api.ActorResolver;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static hk.pawfect.review.api.ReviewViews.*;
/** Focused integration tests using the shared isolated Spring/H2 fixture. */
class ReviewApiContractTest extends ReviewIntegrationSupport {
    @Test void everyPublicModuleEndpointHasAWorkingContract() throws Exception {
        String id=booking("mei","wing",BookingStatus.COMPLETED,false);
        mvc.perform(post("/api/bookings/{id}/review",id).header(ActorResolver.HEADER,"OWNER:mei").contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5,\"comment\":\"Great care\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/bookings/{id}/review",id).header(ActorResolver.HEADER,"OWNER:mei")).andExpect(status().isOk()).andExpect(jsonPath("$.review.rating").value(5));
        mvc.perform(get("/api/sitters/wing/reviews")).andExpect(status().isOk()).andExpect(jsonPath("$.reviewCount").value(1));
        var response=mvc.perform(post("/api/reports").header(ActorResolver.HEADER,"SITTER:wing").contentType(MediaType.APPLICATION_JSON).content("{\"reviewId\":\""+rows.findByBookingId(id).orElseThrow().id+"\",\"reason\":\"CONTENT_VIOLATION\",\"details\":\"Investigate this review.\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String reportId=new com.fasterxml.jackson.databind.ObjectMapper().readTree(response).get("id").asText();
        mvc.perform(get("/api/reports").header(ActorResolver.HEADER,"ADMIN:sam")).andExpect(status().isOk());
        mvc.perform(post("/api/reports/{id}/resolve",reportId).header(ActorResolver.HEADER,"ADMIN:sam").contentType(MediaType.APPLICATION_JSON).content("{\"resolution\":\"REMOVE_REVIEW\",\"decision\":\"Violation found.\"}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/accounts").header(ActorResolver.HEADER,"ADMIN:sam")).andExpect(status().isOk());
        mvc.perform(get("/api/admin/accounts/mei/history").header(ActorResolver.HEADER,"ADMIN:sam")).andExpect(status().isOk()).andExpect(jsonPath("$.activities").isArray());
        mvc.perform(get("/api/account/status").header(ActorResolver.HEADER,"OWNER:mei")).andExpect(status().isOk()).andExpect(jsonPath("$.notices[0].emailStatus").value("PENDING"));
    }

    @Test void packagedFrontendRoutesForwardToTheApp() throws Exception {
        mvc.perform(get("/admin/reports")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }
}
