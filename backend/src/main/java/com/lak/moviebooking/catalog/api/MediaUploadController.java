package com.lak.moviebooking.catalog.api;
import java.io.IOException;
import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.catalog.application.MediaUpload;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
@RestController
public class MediaUploadController {
    private final MediaUpload upload;
    private final CinemaScopeAuthorizer scopes;
    public MediaUploadController(MediaUpload upload,CinemaScopeAuthorizer scopes) { this.upload=upload; this.scopes=scopes; }
    @PostMapping(value="/api/admin/media/uploads",consumes="multipart/form-data")
    MediaUpload.Result upload(@AuthenticationPrincipal AuthenticatedPrincipal actor,@RequestPart("file") MultipartFile file) throws IOException {
        scopes.requireSuperAdmin(actor,"/api/admin/media/uploads");
        return upload.upload(actor.userId(),file.getOriginalFilename(),file.getContentType(),file.getBytes());
    }
}
