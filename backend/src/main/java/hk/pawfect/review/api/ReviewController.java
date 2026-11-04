package hk.pawfect.review.api;
import hk.pawfect.review.service.ReviewService;
import hk.pawfect.review.service.AccountHistoryService;
import hk.pawfect.review.service.AccountOverviewService;
import hk.pawfect.review.notification.EmailSetupService;
import hk.pawfect.review.command.CmdHandleReport;
import hk.pawfect.review.command.CmdSubmitReport;
import hk.pawfect.review.service.ReportEvidenceService;
import hk.pawfect.review.service.ReportFollowupService;
import hk.pawfect.review.service.ReportQueryService;

import hk.pawfect.api.ActorResolver;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static hk.pawfect.review.api.ReviewViews.*;
@RestController
@RequestMapping("/api")
public class ReviewController {
    private final ReportQueryService queries;private final ReportFollowupService followups;private final AccountOverviewService overview;
    private final ActorResolver actors;private final ReviewService reviews;private final ReportEvidenceService evidence;private final EmailSetupService emailSetup;
    private final CmdSubmitReport submit;private final CmdHandleReport handle;private final AccountHistoryService history;
    public ReviewController(ActorResolver actors,ReviewService reviews,ReportEvidenceService evidence,EmailSetupService emailSetup,CmdSubmitReport submit,CmdHandleReport handle,AccountHistoryService history,ReportQueryService queries,ReportFollowupService followups,AccountOverviewService overview) {
        this.queries=queries;this.followups=followups;this.overview=overview;
        this.actors=actors;this.reviews=reviews;this.evidence=evidence;this.emailSetup=emailSetup;this.submit=submit;this.handle=handle;this.history=history;
    }
    @GetMapping("/bookings/{id}/review") public BookingReview review(@RequestHeader(ActorResolver.HEADER) String actor,@PathVariable String id) {return reviews.forBooking(actors.parse(actor),id);}
    @GetMapping("/sitters/{id}/reviews") public Summary summary(@PathVariable String id) {return reviews.summary(id);}
    @PostMapping("/reports") public ReportView report(@RequestHeader(ActorResolver.HEADER) String actor,@RequestBody ReportRequest input) {return submit.execute(actors.parse(actor),input);}
    @GetMapping("/reports") public List<ReportView> reports(@RequestHeader(ActorResolver.HEADER) String actor) {return queries.list(actors.parse(actor));}
    @GetMapping("/reports/page") public ReportPage reportPage(@RequestHeader(ActorResolver.HEADER) String actor,@RequestParam(required=false) Status status,@RequestParam(required=false) String targetUserId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return queries.page(actors.parse(actor),status,targetUserId,page,size);}
    @GetMapping("/reports/{id}/followups") public FollowupPage followups(@RequestHeader(ActorResolver.HEADER) String actor,@PathVariable String id,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return followups.list(actors.parse(actor),id,page,size);}
    @PostMapping("/reports/{id}/followups") public FollowupView addFollowup(@RequestHeader(ActorResolver.HEADER) String actor,@PathVariable String id,@RequestBody FollowupRequest input){return followups.append(actors.parse(actor),id,input);}
    @PostMapping("/account/messages/read") public ResponseEntity<Void> read(@RequestHeader(ActorResolver.HEADER) String actor,@RequestBody ReadRequest input){overview.markRead(actors.parse(actor),input);return ResponseEntity.noContent().build();}
    @PostMapping("/reports/{id}/resolve") public ResponseEntity<Void> resolve(@RequestHeader(ActorResolver.HEADER) String actor,@PathVariable String id,@RequestBody ResolveRequest input) {handle.execute(actors.parse(actor),id,input);return ResponseEntity.noContent().build();}
    @GetMapping("/reports/evidence/{id}") public ResponseEntity<byte[]> evidence(@RequestHeader(ActorResolver.HEADER) String actor,@PathVariable String id) {
        var file=evidence.download(actors.parse(actor),id);
        return ResponseEntity.ok().header("X-Content-Type-Options","nosniff").header("Cache-Control","no-store")
          .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.name,StandardCharsets.UTF_8).build().toString())
          .contentType(MediaType.parseMediaType(file.type)).body(file.content);
    }
    @GetMapping("/account/status") public AccountView account(@RequestHeader(ActorResolver.HEADER) String actor) {return overview.account(actors.parse(actor));}
    @GetMapping("/admin/accounts") public List<Person> accounts(@RequestHeader(ActorResolver.HEADER) String actor) {return overview.accounts(actors.parse(actor));}
    @GetMapping("/admin/accounts/{id}/history") public History history(@RequestHeader(ActorResolver.HEADER) String actor,@PathVariable String id) {return history.history(actors.parse(actor),id);}
    @GetMapping("/admin/email/status")
    public EmailSetupService.EmailSetup emailStatus(@RequestHeader(ActorResolver.HEADER) String actor) {return emailSetup.setup(actors.parse(actor));}
    @PostMapping("/admin/email/test/{userId}")
    public EmailSetupService.TestEmailResult testEmail(@RequestHeader(ActorResolver.HEADER) String actor,@PathVariable String userId,@RequestParam(defaultValue="") String note) {return emailSetup.test(actors.parse(actor),userId,note);}
}
