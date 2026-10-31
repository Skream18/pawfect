package hk.pawfect.review.report;
import hk.pawfect.review.review.ReviewProblem;
import hk.pawfect.review.review.ReviewViews;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.assertj.core.api.Assertions.*;
import static hk.pawfect.review.review.ReviewViews.*;
class ReportFactoryTest {
    @Test void validatesCategoryAndDescription() {
        var f=new ReportFactory();
        assertThatThrownBy(() -> f.create("mei","wing",null,null,"Details",Instant.now())).isInstanceOf(ReviewProblem.class);
        for(String text:java.util.Arrays.asList(null," ","x".repeat(3001))) assertThatThrownBy(() -> f.create("mei","wing",null,Reason.SAFETY_VIOLATION,text,Instant.now())).isInstanceOf(ReviewProblem.class);
        for(var reason:Reason.values()) assertThat(f.create("mei","wing",null,reason,"Details",Instant.now()).reason).isEqualTo(reason.name());
    }

    // Baseline FFFF, then one invalid condition at a time. Later operands are
    // deliberately not evaluated after Java's first true OR operand.
    static java.util.stream.Stream<org.junit.jupiter.params.provider.Arguments> detailPredicates() {
        return java.util.stream.Stream.of(
            org.junit.jupiter.params.provider.Arguments.of("valid baseline",Reason.SERVICE_DISPUTE,"Details",true),
            org.junit.jupiter.params.provider.Arguments.of("reason missing",null,"Details",false),
            org.junit.jupiter.params.provider.Arguments.of("details null",Reason.SERVICE_DISPUTE,null,false),
            org.junit.jupiter.params.provider.Arguments.of("details blank",Reason.SERVICE_DISPUTE,"   ",false),
            org.junit.jupiter.params.provider.Arguments.of("details too long",Reason.SERVICE_DISPUTE,"x".repeat(3001),false));
    }
    @org.junit.jupiter.params.ParameterizedTest(name="{0}")
    @org.junit.jupiter.params.provider.MethodSource("detailPredicates")
    void eachValidationConditionCanIndependentlyRejectAReport(String label,Reason reason,String details,boolean accepted) {
        var factory=new ReportFactory();
        if(accepted) assertThat(factory.create("mei","wing",null,reason,details,Instant.EPOCH).details).isEqualTo(details);
        else assertThatThrownBy(() -> factory.create("mei","wing",null,reason,details,Instant.EPOCH)).isInstanceOf(ReviewProblem.class);
    }
}
