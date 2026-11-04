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
class ReportEvidenceAndFollowupTest extends ReviewIntegrationSupport {
    @Test void reporterCanAppendPrivateInformationAndEvidenceWithoutChangingOriginalReport() {
        var r=moderation.submit(owner,report("wing"));String key=UUID.randomUUID().toString();var file=new EvidenceInput("proof.pdf","application/pdf",9,"data:application/pdf;base64,JVBERi0xLjcK");
        var request=new FollowupRequest(key,"Additional facts",List.of(file));var u=followupService.append(owner,r.id(),request);
        assertThat(u.evidence()).hasSize(1);assertThat(reports.findById(r.id()).orElseThrow().details).isEqualTo(r.details());assertThat(jobs.count()).isEqualTo(2);
        assertThat(history.history(admin,"wing").activities()).anyMatch(a->a.title().equals("Additional report information"));
        assertThat(followupService.list(owner,r.id(),0,10).items()).hasSize(1);assertThat(followupService.list(admin,r.id(),0,10).evidenceCount()).isEqualTo(1);
        assertThatThrownBy(()->followupService.list(sitter,r.id(),0,10)).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->followupService.append(sitter,r.id(),request)).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->followupService.append(admin,r.id(),request)).isInstanceOf(ReviewProblem.class);
        String evidenceId=u.evidence().getFirst().id();assertThat(moderation.download(owner,evidenceId).content).hasSize(9);
        assertThatThrownBy(()->moderation.download(sitter,evidenceId)).isInstanceOf(ReviewProblem.class);
        assertThat(followupService.append(owner,r.id(),request).id()).isEqualTo(u.id());assertThat(followups.count()).isEqualTo(1);assertThat(evidence.count()).isEqualTo(1);
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(key,"Changed",List.of(file)))).isInstanceOf(ReviewProblem.class);
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(key,"Additional facts",List.of()))).isInstanceOf(ReviewProblem.class);
    }

    @Test void followupsEnforceTotalEvidenceLimitAndRejectResolvedReports() {
        var file=new EvidenceInput("proof.pdf","application/pdf",9,"data:application/pdf;base64,JVBERi0xLjcK");var r=moderation.submit(owner,new ReportRequest(null,"wing",Reason.SAFETY_VIOLATION,"Original",List.of(file)));
        followupService.append(owner,r.id(),new FollowupRequest(UUID.randomUUID().toString(),"More",List.of(file,file)));
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(UUID.randomUUID().toString(),"Too many",List.of(file)))).isInstanceOf(ReviewProblem.class);
        assertThat(followups.count()).isEqualTo(1);assertThat(evidence.count()).isEqualTo(3);
        moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"Closed",false));
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(UUID.randomUUID().toString(),"Late",null))).isInstanceOf(ReviewProblem.class);
        assertThat(followupService.list(owner,r.id(),0,10).items()).hasSize(1);
    }

    @ParameterizedTest @NullSource @ValueSource(strings={""," ","x"}) void invalidFollowupInputsAreRejected(String text) {
        var r=moderation.submit(owner,report("wing"));String key="x".equals(text)?"invalid":UUID.randomUUID().toString();
        assertThatThrownBy(()->followupService.append(owner,r.id(),new FollowupRequest(key,text,null))).isInstanceOf(ReviewProblem.class);assertThat(followups.count()).isZero();
    }

    @Test void followupAndResolutionUseTheSameLockAndNeverModifyAResolvedReport() throws Exception {
        var r=moderation.submit(owner,report("wing"));
        try(var pool=Executors.newFixedThreadPool(2)){
            var tasks=List.<Callable<Boolean>>of(()->{try{followupService.append(owner,r.id(),new FollowupRequest(UUID.randomUUID().toString(),"Facts",null));return true;}catch(ReviewProblem e){return false;}},()->{moderation.resolve(admin,r.id(),new ResolveRequest(Resolution.DISMISS,"Complete",false));return true;});
            var result=pool.invokeAll(tasks);boolean appended=result.get(0).get();assertThat(result.get(1).get()).isTrue();assertThat(followups.count()).isEqualTo(appended?1:0);
        }
        assertThat(reports.findById(r.id()).orElseThrow().status).isEqualTo("RESOLVED");
    }

    @Test void reportAndEvidenceArePrivateAndDurable() throws Exception {
        var file=new EvidenceInput("proof.pdf","application/pdf",9,"data:application/pdf;base64,JVBERi0xLjcK");
        var report=submitReport.execute(owner,new ReportRequest(null,"wing",Reason.SAFETY_VIOLATION,"Investigate this incident.",List.of(file)));
        assertThat(report.evidence()).hasSize(1);assertThat(moderation.list(sitter).getFirst().evidence()).isEmpty();assertThat(moderation.list(Actor.owner("kit"))).isEmpty();
        String id=report.evidence().getFirst().id();assertThat(moderation.download(owner,id).content).hasSize(9);
        assertThatThrownBy(() -> moderation.download(sitter,id)).isInstanceOf(ReviewProblem.class);
        mvc.perform(get("/api/reports/evidence/{id}",id).header(ActorResolver.HEADER,"ADMIN:sam")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
            .andExpect(content().contentType("application/pdf"))
            .andExpect(content().bytes(java.util.Base64.getDecoder().decode("JVBERi0xLjcK")));
        mvc.perform(get("/api/reports/evidence/{id}",id).header(ActorResolver.HEADER,"OWNER:kit")).andExpect(status().isForbidden());
        assertThat(reports.findById(report.id())).isPresent();
    }

    @Test void invalidEvidenceRollsBackTheWholeReport() {
        assertThatThrownBy(() -> moderation.submit(owner,new ReportRequest(null,"wing",Reason.SAFETY_VIOLATION,"Details",List.of(new EvidenceInput("bad.html","text/html",1,"x"))))).isInstanceOf(ReviewProblem.class);
        assertThat(reports.count()).isZero();assertThat(evidence.count()).isZero();
    }

    @Test void paginatedReportAndFollowupEndpointsPreservePrivacy() throws Exception {
        var r=submission.submit(owner,report("wing"));
        mvc.perform(get("/api/reports/page").header(ActorResolver.HEADER,"OWNER:mei").param("status","PENDING"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].id").value(r.id()));
        String requestId=UUID.randomUUID().toString();
        mvc.perform(post("/api/reports/{id}/followups",r.id()).header(ActorResolver.HEADER,"OWNER:mei")
            .contentType(MediaType.APPLICATION_JSON).content("{\"clientRequestId\":\""+requestId+"\",\"text\":\"Further facts\",\"evidence\":[]}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.text").value("Further facts"));
        mvc.perform(get("/api/reports/{id}/followups",r.id()).header(ActorResolver.HEADER,"ADMIN:sam"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].id").value(requestId));
        mvc.perform(get("/api/reports/{id}/followups",r.id()).header(ActorResolver.HEADER,"SITTER:wing"))
            .andExpect(status().isForbidden());
        assertThat(jobs.count()).isEqualTo(2); // Follow-up does not create another email.
    }

    @ParameterizedTest @NullSource @ValueSource(strings={"","not-a-uuid"})
    void invalidFollowupIdsNeverCreateAnUpdate(String key) {
        var r=submission.submit(owner,report("wing"));
        assertThatThrownBy(() -> followupService.append(owner,r.id(),new FollowupRequest(key,"New facts",List.of())))
            .isInstanceOf(ReviewProblem.class).hasMessageContaining("valid follow-up request ID");
        assertThat(followups.count()).isZero();assertThat(jobs.count()).isEqualTo(2);
    }
}
