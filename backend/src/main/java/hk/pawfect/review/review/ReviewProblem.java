package hk.pawfect.review.review;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
public class ReviewProblem extends ResponseStatusException {
    public ReviewProblem(HttpStatus status, String message) { super(status, message); }
    public static ReviewProblem bad(String message) { return new ReviewProblem(HttpStatus.BAD_REQUEST, message); }
    public static ReviewProblem forbidden(String message) { return new ReviewProblem(HttpStatus.FORBIDDEN, message); }
    public static ReviewProblem missing(String message) { return new ReviewProblem(HttpStatus.NOT_FOUND, message); }
    public static ReviewProblem conflict(String message) { return new ReviewProblem(HttpStatus.CONFLICT, message); }
}
