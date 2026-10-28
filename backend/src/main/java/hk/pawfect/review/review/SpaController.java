package hk.pawfect.review.review;
/** The packaged course release serves the React app directly, without a separate Node server. */
@org.springframework.stereotype.Controller
public class SpaController {
    @org.springframework.web.bind.annotation.GetMapping({"/owner", "/owner/**", "/sitter", "/sitter/**", "/admin", "/admin/**", "/login", "/register", "/register/**", "/styleguide"})
    public String app() {return "forward:/index.html";}
}
