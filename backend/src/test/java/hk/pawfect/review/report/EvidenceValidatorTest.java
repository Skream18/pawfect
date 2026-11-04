package hk.pawfect.review.report;
import hk.pawfect.review.api.ReviewProblem;
import hk.pawfect.review.api.ReviewViews;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static hk.pawfect.review.api.ReviewViews.*;
class EvidenceValidatorTest {
    EvidenceValidator validator=new EvidenceValidator();
    EvidenceInput file(String name,String type,byte[] bytes) {return new EvidenceInput(name,type,bytes.length,"data:"+type+";base64,"+Base64.getEncoder().encodeToString(bytes));}
    @Test void acceptsSupportedSignaturesAndOptionalEvidence() {
        assertThat(validator.validate(null,"r")).isEmpty();assertThat(validator.validate(List.of(),"r")).isEmpty();
        for(var f:List.of(file("p.png","image/png",new byte[]{(byte)137,80,78,71,13,10,26,10}),file("p.jpg","image/jpeg",new byte[]{-1,-40,-1}),file("p.webp","image/webp","RIFF1234WEBP".getBytes()),file("p.pdf","application/pdf","%PDF-1.7".getBytes()))) assertThat(validator.validate(List.of(f),"r")).hasSize(1);
    }
    @Test void rejectsCountNamesMimeSizePrefixEncodingAndContent() {
        var good=file("p.pdf","application/pdf","%PDF-1.7".getBytes());
        assertThatThrownBy(() -> validator.validate(Collections.nCopies(4,good),"r")).isInstanceOf(ReviewProblem.class);
        for(var bad:Arrays.asList(null,new EvidenceInput(null,"image/png",1,"x"),new EvidenceInput(" ","image/png",1,"x"),new EvidenceInput("x".repeat(201),"image/png",1,"x"),new EvidenceInput("../p.pdf","application/pdf",8,good.dataUrl()),new EvidenceInput("p","text/html",1,"x"),new EvidenceInput("p",null,1,"x"),new EvidenceInput("p","image/png",0,"x"),new EvidenceInput("p","image/png",524289,"x"),new EvidenceInput("p","image/png",1,null),new EvidenceInput("p","image/png",1,"x".repeat(700001)),new EvidenceInput("p","image/png",1,"https://remote"),new EvidenceInput("p","image/png",1,"data:image/png;base64,???"),new EvidenceInput("p","image/png",1,"data:image/png;base64,YQ=="),new EvidenceInput("p","application/pdf",1,good.dataUrl()))) {
            assertThatThrownBy(() -> validator.validate(Collections.singletonList(bad),"r")).isInstanceOf(ReviewProblem.class);
        }
    }
    @ParameterizedTest @ValueSource(strings={"image/png","image/jpeg","image/webp","application/pdf"}) void rejectsTruncatedSignatures(String type) {assertThatThrownBy(() -> validator.validate(List.of(file("p",type,new byte[]{1})),"r")).isInstanceOf(ReviewProblem.class);}

    @ParameterizedTest(name="attachment size {0} bytes: accepted={1}")
    @CsvSource({"524287,true", "524288,true", "524289,false"})
    void checksActualDecodedSizeAtThe512KbBoundary(int size, boolean accepted) {
        byte[] bytes=new byte[size];
        System.arraycopy("%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII),0,bytes,0,5);
        var input=file("boundary.pdf","application/pdf",bytes);
        if(accepted) {
            var stored=validator.validate(List.of(input),"report").getFirst();
            assertThat(stored.content).containsExactly(bytes);
            assertThat(stored.size).isEqualTo(size);
        } else assertThatThrownBy(() -> validator.validate(List.of(input),"report")).isInstanceOf(ReviewProblem.class);
    }
    @ParameterizedTest(name="attachment count {0}: accepted={1}")
    @CsvSource({"2,true", "3,true", "4,false"})
    void checksAttachmentCountBoundary(int count, boolean accepted) {
        var input=file("evidence.pdf","application/pdf","%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        if(accepted) assertThat(validator.validate(Collections.nCopies(count,input),"report")).hasSize(count);
        else assertThatThrownBy(() -> validator.validate(Collections.nCopies(count,input),"report")).isInstanceOf(ReviewProblem.class);
    }

    static java.util.stream.Stream<String> unsafeNames() {
        return java.util.stream.Stream.of("folder\\proof.pdf","..\\proof.pdf","proof"+(char)0+".pdf");
    }
    @ParameterizedTest @MethodSource("unsafeNames")
    void rejectsWindowsPathsAndControlCharacters(String name) {
        var proof=file(name,"application/pdf","%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        assertThatThrownBy(() -> validator.validate(List.of(proof),"report")).isInstanceOf(ReviewProblem.class);
    }

    @ParameterizedTest(name="reject mismatched {0} signature {1}")
    @CsvSource({"image/jpeg,00d8ff","image/jpeg,ff00ff","image/jpeg,ffd800","image/webp,4e4f50453132333457454250"})
    void rejectsSameLengthFilesWithCorruptMagicBytes(String type,String hex) {
        var proof=file("proof",type,java.util.HexFormat.of().parseHex(hex));
        assertThatThrownBy(() -> validator.validate(List.of(proof),"r"))
            .isInstanceOf(ReviewProblem.class).hasMessageContaining("does not match");
    }
}
