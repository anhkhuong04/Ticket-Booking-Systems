package com.lak.moviebooking.catalog.infrastructure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import com.lak.moviebooking.common.config.CloudinaryProperties;
import com.lak.moviebooking.common.application.error.ApplicationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
class CloudinaryMediaStorageProviderTests {
    @Test void sendsActualBytesWithSignedFormatRestrictionsAndNeverSendsTheSecret() {
        var builder=RestClient.builder(); var server=MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.cloudinary.com/v1_1/test-cloud/image/upload"))
                .andExpect(request -> assertThat(((MockClientHttpRequest)request).getBodyAsString())
                        .contains("jpg,png,webp,mp4,webm","name=\"signature\"","name=\"file\"","1dc909ef71be35bff67bdc4347b12da51360692b")
                        .doesNotContain("provider-secret"))
                .andRespond(withSuccess("{\"secure_url\":\"https://res.cloudinary.com/test-cloud/image/upload/p.png\",\"format\":\"png\",\"bytes\":20}",MediaType.APPLICATION_JSON));
        assertThat(provider(builder.build()).upload(new byte[20],"image/png","png"))
                .isEqualTo("https://res.cloudinary.com/test-cloud/image/upload/p.png");
        server.verify();
    }
    @Test void hidesProviderFailureBodiesAndRejectsForeignAssetUrls() {
        var builder=RestClient.builder(); var server=MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.cloudinary.com/v1_1/test-cloud/image/upload"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("provider-secret internal details"));
        server.expect(requestTo("https://api.cloudinary.com/v1_1/test-cloud/image/upload"))
                .andRespond(withSuccess("{\"secure_url\":\"https://evil.example/p.png\",\"format\":\"png\",\"bytes\":20}",MediaType.APPLICATION_JSON));
        var provider=provider(builder.build());
        for(int i=0;i<2;i++) assertThatThrownBy(() -> provider.upload(new byte[20],"image/png","png"))
                .isInstanceOf(ApplicationException.class).hasMessageNotContaining("provider-secret")
                .extracting(e -> ((ApplicationException)e).code()).isEqualTo("MEDIA_STORAGE_UNAVAILABLE");
        server.verify();
    }
    private CloudinaryMediaStorageProvider provider(RestClient client) {
        return new CloudinaryMediaStorageProvider(client,new CloudinaryProperties(true,"test-cloud","public-key","provider-secret","lak-movies",3),
                Clock.fixed(Instant.parse("2025-01-01T00:00:00Z"),ZoneOffset.UTC));
    }
}
