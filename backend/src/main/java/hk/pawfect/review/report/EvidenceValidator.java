package hk.pawfect.review.report;
import hk.pawfect.review.persistence.EvidenceEntity;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.api.ReviewViews;

import java.util.*;
import org.springframework.stereotype.Component;
import static hk.pawfect.review.api.ReviewViews.*;
@Component
public class EvidenceValidator {
    public List<EvidenceEntity> validate(List<EvidenceInput> inputs, String reportId) {
        if(inputs==null) return List.of();
        if(inputs.size()>3) throw ReviewProblem.bad("Attach up to 3 evidence files.");
        List<EvidenceEntity> result=new ArrayList<>();
        for(var input:inputs) {
            if(input==null || input.name()==null || input.name().isBlank() || input.name().length()>200 || input.name().chars().anyMatch(ch -> ch=='/' || ch=='\\' || Character.isISOControl(ch))) throw ReviewProblem.bad("Invalid attachment name.");
            if(input.type()==null || !Set.of("image/png","image/jpeg","image/webp","application/pdf").contains(input.type())) throw ReviewProblem.bad("Use PNG, JPEG, WebP, or PDF files.");
            if(input.size()<1 || input.size()>524288 || input.dataUrl()==null || input.dataUrl().length()>700000) throw ReviewProblem.bad("Evidence files must be non-empty and at most 512 KB.");
            String prefix="data:"+input.type()+";base64,";
            if(!input.dataUrl().startsWith(prefix)) throw ReviewProblem.bad("Invalid evidence data.");
            byte[] bytes;
            try { bytes=Base64.getDecoder().decode(input.dataUrl().substring(prefix.length())); }
            catch(IllegalArgumentException e) { throw ReviewProblem.bad("Invalid evidence encoding."); }
            if(bytes.length!=input.size() || !matches(bytes,input.type())) throw ReviewProblem.bad("Evidence content does not match its type or size.");
            EvidenceEntity entity=new EvidenceEntity(); entity.id=UUID.randomUUID().toString();entity.reportId=reportId;
            entity.name=input.name();entity.type=input.type();entity.size=bytes.length;entity.content=bytes;result.add(entity);
        }
        return result;
    }
    private boolean matches(byte[] b,String type) {
        return switch(type) {
            case "image/png" -> b.length>=8 && Arrays.equals(Arrays.copyOf(b,8),new byte[]{(byte)137,80,78,71,13,10,26,10});
            case "image/jpeg" -> b.length>=3 && b[0]==(byte)255 && b[1]==(byte)216 && b[2]==(byte)255;
            case "image/webp" -> b.length>=12 && new String(b,0,4,java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF") && new String(b,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP");
            case "application/pdf" -> b.length>=5 && new String(b,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-");
            default -> false;
        };
    }
}
