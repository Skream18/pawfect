package hk.pawfect.review.notification;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
class SmtpEmailGatewayTest {
    @Test void missingConfigurationIsNotReady() {assertThat(new SmtpEmailGateway(new MockEnvironment()).configured()).isFalse();}
    @Test void deliversToALocalSmtpServer() throws Exception {
        try(var server=new ServerSocket(0,1,InetAddress.getLoopbackAddress());var worker=Executors.newSingleThreadExecutor()) {
            server.setSoTimeout(10000);
            var capture=worker.submit(() -> {
                try(var socket=server.accept()) {
                    socket.setSoTimeout(10000);var in=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));var out=new PrintWriter(socket.getOutputStream(),true);
                    out.print("220 localhost ESMTP\r\n");out.flush();StringBuilder body=new StringBuilder();String line;boolean data=false;
                    while((line=in.readLine())!=null) {
                        if(data) {if(line.equals(".")){data=false;out.print("250 accepted\r\n");out.flush();}else body.append(line).append('\n');continue;}
                        if(line.startsWith("DATA")){out.print("354 send message\r\n");data=true;}
                        else if(line.startsWith("QUIT")){out.print("221 bye\r\n");out.flush();break;}
                        else out.print("250 OK\r\n");out.flush();
                    }
                    return body.toString();
                }
            });
            var env=new MockEnvironment().withProperty("pawfect.mail.host","127.0.0.1").withProperty("pawfect.mail.port",String.valueOf(server.getLocalPort())).withProperty("pawfect.mail.from","pawfect@example.test").withProperty("pawfect.mail.starttls","false");
            var gateway=new SmtpEmailGateway(env);assertThat(gateway.configured()).isTrue();var receipt=gateway.send("owner@example.test","Pawfect report outcome","Investigation completed.");
            assertThat(receipt.messageId()).contains("@example.test>");assertThat(receipt.smtpResponse()).startsWith("250");
            String raw=capture.get(10,TimeUnit.SECONDS);
            assertThat(raw).contains("owner@example.test","Pawfect report outcome","multipart/alternative");
            var parsed=new jakarta.mail.internet.MimeMessage(jakarta.mail.Session.getInstance(new java.util.Properties()),new java.io.ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)));
            assertThat(collectBody(parsed,"text/plain")).contains("Investigation completed.","prin.sasuke@gmail.com","The Pawfect Team");
            assertThat(collectBody(parsed,"text/html")).contains("#f7f4ef","Pawfect","Investigation completed.","mailto:prin.sasuke@gmail.com");
        }
    }
    static String collectBody(jakarta.mail.Part part,String mime) throws Exception {
        if(part.isMimeType(mime)) return part.getContent().toString();
        if(part.isMimeType("multipart/*")) {
            var content=(jakarta.mail.Multipart)part.getContent();StringBuilder result=new StringBuilder();
            for(int i=0;i<content.getCount();i++) result.append(collectBody(content.getBodyPart(i),mime));
            return result.toString();
        }
        return "";
    }


    @org.junit.jupiter.params.ParameterizedTest(name="host={0}, sender={1}: configured={2}")
    @org.junit.jupiter.params.provider.CsvSource({"false,false,false","false,true,false","true,false,false","true,true,true"})
    void senderConfigurationTruthTable(boolean hostPresent,boolean senderPresent,boolean expected) {
        var env=new MockEnvironment().withProperty("pawfect.mail.host",hostPresent?"localhost":" ")
            .withProperty("pawfect.mail.from",senderPresent?"pawfect@example.test":" ");
        assertThat(new SmtpEmailGateway(env).configured()).isEqualTo(expected);
    }
}
