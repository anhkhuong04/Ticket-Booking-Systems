package com.lak.moviebooking.catalog.api;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.catalog.application.MediaStorageProvider;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.mockito.Mockito.when;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.eq;
import static org.assertj.core.api.Assertions.assertThat;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
@SpringBootTest(properties={"app.media.cloudinary.enabled=true","app.media.cloudinary.cloud-name=test-cloud",
        "app.media.cloudinary.api-key=test-key","app.media.cloudinary.api-secret=test-secret"})
class MediaUploadIT extends SeatHoldManagementIT {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AccessTokenIssuer tokens;
    @Autowired private MockMvc mvc;
    @MockitoBean private MediaStorageProvider provider;
    @Test void passesRealBytesToStorageAndRecordsSafeGlobalEvidence() throws Exception {
        byte[] bytes=java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jQ1QAAAAASUVORK5CYII=");
        when(provider.upload(aryEq(bytes),eq("image/png"),eq("png"))).thenReturn("https://res.cloudinary.com/test-cloud/image/upload/poster.png");
        mvc.perform(multipart("/api/admin/media/uploads").file(new MockMultipartFile("file","poster.png","image/png",bytes))
                .header("Authorization","Bearer "+actor("SUPER_ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("secureUrl").value("https://res.cloudinary.com/test-cloud/image/upload/poster.png"));
        assertThat(jdbc.queryForObject("SELECT scope_type FROM audit_logs WHERE action='MEDIA_UPLOADED'",String.class)).isEqualTo("GLOBAL");
        assertThat(jdbc.queryForObject("SELECT metadata->>'sizeBytes' FROM audit_logs WHERE action='MEDIA_UPLOADED'",String.class)).isEqualTo(Integer.toString(bytes.length));
    }
    @Test void checksActualContentInsteadOfTrustingTheFilenameAndMimeDeclaration() throws Exception {
        mvc.perform(multipart("/api/admin/media/uploads")
                .file(new MockMultipartFile("file","poster.png","image/png","<html>bad</html>".getBytes()))
                .header("Authorization","Bearer "+actor("SUPER_ADMIN")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("INVALID_MEDIA_UPLOAD"));
    }
    @Test void checksActualByteCountAndRejectsUnauthorizedRoles() throws Exception {
        var file=new MockMultipartFile("file","poster.png","image/png",new byte[3*1024*1024+1]);
        mvc.perform(multipart("/api/admin/media/uploads").file(file).header("Authorization","Bearer "+actor("SUPER_ADMIN")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("INVALID_MEDIA_UPLOAD"));
        mvc.perform(multipart("/api/admin/media/uploads").file(file).header("Authorization","Bearer "+actor("CINEMA_MANAGER")))
                .andExpect(status().isForbidden());
    }
    private String actor(String role) {
        var f=fixture(); UUID id=f.firstUserId();
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code=?",id,role);
        return tokens.issue(id,Set.of(role),Instant.now());
    }
}
