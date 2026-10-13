package com.lak.moviebooking.catalog.infrastructure;

import java.util.Map;
import java.util.UUID;
import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.audit.application.AuditRecord;
import com.lak.moviebooking.catalog.application.MediaUpload;
import com.lak.moviebooking.catalog.application.MediaStorageProvider;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.common.config.CloudinaryProperties;
import org.springframework.stereotype.Service;

@Service
class ValidatedMediaUpload implements MediaUpload {
    private final CloudinaryProperties properties;
    private final MediaStorageProvider provider;
    private final AuditLogWriter audit;
    ValidatedMediaUpload(CloudinaryProperties properties,MediaStorageProvider provider,AuditLogWriter audit) {
        this.properties=properties; this.provider=provider; this.audit=audit;
    }
    @Override
    public Result upload(UUID actorId,String filename,String contentType,byte[] bytes) {
        if(!properties.enabled()) throw ApplicationException.businessRule("MEDIA_UPLOAD_DISABLED","Media upload is not configured");
        String format=detect(bytes);
        String detectedType=switch(format == null ? "" : format) {
            case "jpg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            case "mp4" -> "video/mp4";
            case "webm" -> "video/webm";
            default -> null;
        };
        if(actorId==null || filename==null || filename.isBlank() || bytes==null || bytes.length==0
                || bytes.length>properties.maxUploadMegabytes()*1024L*1024L || detectedType==null || !detectedType.equals(contentType))
            throw ApplicationException.businessRule("INVALID_MEDIA_UPLOAD","Only valid JPEG, PNG, WebP, MP4 or WebM files up to 3 MiB are allowed");
        String url=provider.upload(bytes,detectedType,format);
        audit.record(new AuditRecord(actorId,"MEDIA_UPLOADED","media_upload",null,AuditRecord.Scope.GLOBAL,null,null,
                Map.of("contentType",detectedType,"sizeBytes",Integer.toString(bytes.length))));
        return new Result(url);
    }
    private String detect(byte[] b) {
        if(b==null || b.length<12) return null;
        if((b[0]&255)==255 && (b[1]&255)==216 && (b[2]&255)==255) return "jpg";
        if((b[0]&255)==137 && text(b,1,"PNG") && b[4]==13 && b[5]==10 && b[6]==26 && b[7]==10) return "png";
        if(text(b,0,"RIFF") && text(b,8,"WEBP")) return "webp";
        if(text(b,4,"ftyp")) return "mp4";
        if((b[0]&255)==26 && (b[1]&255)==69 && (b[2]&255)==223 && (b[3]&255)==163) return "webm";
        return null;
    }
    private boolean text(byte[] b,int at,String value) {
        for(int i=0;i<value.length();i++) if(b[at+i]!=(byte)value.charAt(i)) return false;
        return true;
    }
}
