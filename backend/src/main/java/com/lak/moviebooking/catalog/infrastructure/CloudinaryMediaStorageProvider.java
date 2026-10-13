package com.lak.moviebooking.catalog.infrastructure;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import com.lak.moviebooking.catalog.application.MediaStorageProvider;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.common.config.CloudinaryProperties;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class CloudinaryMediaStorageProvider implements MediaStorageProvider {
    private final RestClient client;
    private final CloudinaryProperties properties;
    private final Clock clock;
    @Autowired
    CloudinaryMediaStorageProvider(CloudinaryProperties properties,Clock clock) {
        this(secureClient(RestClient.builder()),properties,clock);
    }
    CloudinaryMediaStorageProvider(RestClient client,CloudinaryProperties properties,Clock clock) {
        this.client=client; this.properties=properties; this.clock=clock;
    }
    private static RestClient secureClient(RestClient.Builder builder) {
        var factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000); factory.setReadTimeout(15000);
        return builder.clone().requestFactory(factory).build();
    }
    @Override
    public String upload(byte[] bytes,String contentType,String format) {
        long timestamp=clock.instant().getEpochSecond();
        String formats="jpg,png,webp,mp4,webm";
        String signature=sha1("allowed_formats="+formats+"&folder="+properties.folder()+"&timestamp="+timestamp+properties.apiSecret());
        var form=new LinkedMultiValueMap<String,Object>();
        ByteArrayResource file=new ByteArrayResource(bytes) {
            @Override public String getFilename() { return "media."+format; }
        };
        var headers=new HttpHeaders(); headers.setContentType(MediaType.parseMediaType(contentType));
        form.add("file",new HttpEntity<>(file,headers)); form.add("api_key",properties.apiKey());
        form.add("timestamp",Long.toString(timestamp)); form.add("signature",signature);
        form.add("folder",properties.folder()); form.add("allowed_formats",formats);
        String type=contentType.startsWith("video/") ? "video" : "image";
        try {
            ProviderResponse response=client.post().uri("https://api.cloudinary.com/v1_1/{cloud}/{type}/upload",properties.cloudName(),type)
                    .contentType(MediaType.MULTIPART_FORM_DATA).body(form).retrieve().body(ProviderResponse.class);
            if(response==null || response.secure_url()==null || !format.equals(response.format())
                    || response.bytes()<=0 || response.bytes()>properties.maxUploadMegabytes()*1024L*1024L) throw unavailable();
            URI uri=URI.create(response.secure_url());
            if(!"https".equals(uri.getScheme()) || !"res.cloudinary.com".equals(uri.getHost()) || uri.getUserInfo()!=null
                    || !uri.getPath().startsWith("/"+properties.cloudName()+"/")) throw unavailable();
            return uri.toString();
        } catch(RestClientException | IllegalArgumentException invalid) { throw unavailable(); }
    }
    private ApplicationException unavailable() {
        return ApplicationException.unavailable("MEDIA_STORAGE_UNAVAILABLE","Media upload could not be completed. Please try again");
    }
    private String sha1(String value) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch(java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException("Upload signing is unavailable"); }
    }
    record ProviderResponse(String secure_url,String format,long bytes) { }
}
