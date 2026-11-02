package hk.pawfect.review.service;
import hk.pawfect.review.persistence.EvidenceEntity;
import hk.pawfect.review.persistence.EvidenceRepository;
import hk.pawfect.review.persistence.ReportRepository;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.api.ReviewViews;

import hk.pawfect.shared.*;import hk.pawfect.booking.BookingRepository;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;import java.time.Clock;import java.util.*;import static hk.pawfect.review.api.ReviewViews.*;
@Service public class ReportEvidenceService {
 private final EvidenceRepository evidence;private final ReportRepository reports;
 public ReportEvidenceService(EvidenceRepository evidence,ReportRepository reports){this.evidence=evidence;this.reports=reports;}
    @Transactional(readOnly=true)
    public EvidenceEntity download(Actor actor,String id) {
        var file=evidence.findById(id).orElseThrow(() -> ReviewProblem.missing("Evidence not found."));
        var report=reports.findById(file.reportId).orElseThrow(() -> ReviewProblem.missing("Report not found."));
        if(actor.role()!=Role.ADMIN && !report.reporterId.equals(actor.userId())) throw ReviewProblem.forbidden("Evidence is private to its reporter and admins.");
        return file;
    }
}
