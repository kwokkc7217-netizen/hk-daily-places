package com.hkdaily.places.service;

import com.cloudinary.Cloudinary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Cloudinary image upload.
 * <p>
 * CLOUDINARY_URL format: cloudinary://API_KEY:API_SECRET@CLOUD_NAME
 * (get it from the cloudinary.com console → Dashboard).
 * If unset, isConfigured() is false and upload throws IllegalStateException;
 * AdminApiController turns that into a 503 — the CMS still works, you just
 * paste image URLs by hand instead.
 */
@Service
public class CloudinaryService {

    private final Cloudinary cloudinary;

    public CloudinaryService(@Value("${CLOUDINARY_URL:}") String url) {
        this.cloudinary = (url == null || url.isBlank()) ? null : new Cloudinary(url);
    }

    public boolean isConfigured() {
        return cloudinary != null;
    }

    /**
     * @return the image's secure_url (CDN link)
     */
    public String upload(byte[] bytes) throws Exception {
        if (cloudinary == null) {
            throw new IllegalStateException("CLOUDINARY_URL not configured");
        }
        Map<?, ?> result = cloudinary.uploader().upload(bytes, Map.of("folder", "hk-daily-places"));
        Object secureUrl = result.get("secure_url");
        return secureUrl == null ? null : secureUrl.toString();
    }
}
