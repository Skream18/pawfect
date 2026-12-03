package hk.pawfect.review.account;
import hk.pawfect.api.ActorResolver;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;
@Configuration
public class SuspensionConfiguration implements WebMvcConfigurer {
    private final AccountStatus status;private final ActorResolver actors;
    public SuspensionConfiguration(AccountStatus status,ActorResolver actors) {this.status=status;this.actors=actors;}
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
                String header=request.getHeader(ActorResolver.HEADER);
                if(header!=null && !(request.getMethod().equals("GET") && (request.getRequestURI().equals("/api/reports")||request.getRequestURI().equals("/api/reports/page")||request.getRequestURI().matches("/api/reports/[^/]+/followups")))) status.requireActive(actors.parse(header));
                return true;
            }
        }).addPathPatterns("/api/**").excludePathPatterns("/api/account/status","/api/account/messages/read","/api/demo/**");
    }
}
