package com.lak.moviebooking.catalog.application;
import java.util.UUID;
public interface MediaUpload {
    Result upload(UUID actorId,String filename,String contentType,byte[] bytes);
    record Result(String secureUrl) { }
}
