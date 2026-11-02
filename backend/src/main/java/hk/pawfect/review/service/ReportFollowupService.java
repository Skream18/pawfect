package hk.pawfect.review.service;
import hk.pawfect.review.persistence.EvidenceEntity;
import hk.pawfect.review.persistence.EvidenceRepository;
import hk.pawfect.review.persistence.ReportFollowupEntity;
import hk.pawfect.review.persistence.ReportFollowupRepository;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.report.EvidenceValidator;
import hk.pawfect.review.account.AccountStatus;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.api.ReviewViews;

import hk.pawfect.shared.*;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;import java.time.Clock;import java.util.*;import static hk.pawfect.review.api.ReviewViews.*;
@Service public class ReportFollowupService {
 private final ReportRepository reports;private final ReportFollowupRepository updates;private final EvidenceRepository evidence;private final EvidenceValidator validator;private final AccountStatus status;private final Clock clock;
 public ReportFollowupService(ReportRepository reports,ReportFollowupRepository updates,EvidenceRepository evidence,EvidenceValidator validator,AccountStatus status,Clock clock){this.reports=reports;this.updates=updates;this.evidence=evidence;this.validator=validator;this.status=status;this.clock=clock;}
 @Transactional public FollowupView append(Actor actor,String id,FollowupRequest input){
  status.requireActive(actor);var report=reports.lockById(id).orElseThrow(()->ReviewProblem.missing("Report not found."));
  if(!report.reporterId.equals(actor.userId()))throw ReviewProblem.forbidden("Only the original reporter may add information.");
  if(input==null||input.text()==null||input.text().isBlank()||input.text().trim().length()>3000)throw ReviewProblem.bad("Provide 1 to 3,000 characters of additional information.");
  String key;try{key=UUID.fromString(input.clientRequestId()).toString();}catch(Exception e){throw ReviewProblem.bad("Provide a valid follow-up request ID.");}
  var files=validator.validate(input.evidence(),id);String hash=fingerprint(input.text().trim(),files);
  var existing=updates.findById(key);if(existing.isPresent()){var u=existing.get();if(!u.reportId.equals(id)||!u.authorId.equals(actor.userId())||!u.requestHash.equals(hash))throw ReviewProblem.conflict("This request ID was already used.");return view(u);}
  if(!report.status.equals("PENDING"))throw ReviewProblem.conflict("This report is resolved and cannot receive additional information.");
  if(evidence.countByReportId(id)+files.size()>3)throw ReviewProblem.bad("A report can contain up to 3 evidence files in total.");
  var update=new ReportFollowupEntity();update.id=key;update.reportId=id;update.authorId=actor.userId();update.text=input.text().trim();update.requestHash=hash;update.createdAt=clock.instant();updates.saveAndFlush(update);
  for(var file:files)file.followupId=key;evidence.saveAllAndFlush(files);return view(update);
 }
 @Transactional(readOnly=true) public FollowupPage list(Actor actor,String id,int page,int size){
  var r=reports.findById(id).orElseThrow(()->ReviewProblem.missing("Report not found."));
  if(actor.role()!=Role.ADMIN&&!r.reporterId.equals(actor.userId()))throw ReviewProblem.forbidden("Additional information and evidence are private to the reporter and admins.");
  var result=updates.findByReportIdOrderByCreatedAtAscIdAsc(id,ReviewViews.pageRequest(page,size));return new FollowupPage(result.getContent().stream().map(this::view).toList(),result.getTotalElements(),result.hasNext(),evidence.countByReportId(id));
 }
 private String fingerprint(String text,List<EvidenceEntity> files){
  try{var digest=java.security.MessageDigest.getInstance("SHA-256");digest.update(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));for(var f:files){digest.update(("\u0000"+f.name+"\u0000"+f.type+"\u0000"+f.size+"\u0000").getBytes(java.nio.charset.StandardCharsets.UTF_8));digest.update(f.content);}return java.util.HexFormat.of().formatHex(digest.digest());}catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
 }
 private FollowupView view(ReportFollowupEntity u){return new FollowupView(u.id,u.text,u.createdAt,evidence.findMetadataByFollowupId(u.id));}
}
