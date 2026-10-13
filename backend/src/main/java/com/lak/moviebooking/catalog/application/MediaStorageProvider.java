package com.lak.moviebooking.catalog.application;
public interface MediaStorageProvider {
    String upload(byte[] bytes,String contentType,String format);
}
