package com.hkdaily.places.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Public-page analytics: reads the GA4 ID from the GA4_MEASUREMENT_ID env var.
 * Unset means an empty string, so layout.html emits no gtag snippet (zero side effects).
 */
@ControllerAdvice(assignableTypes = SiteController.class)
public class AnalyticsAdvice {

    private final String ga4Id;

    public AnalyticsAdvice(@Value("${GA4_MEASUREMENT_ID:}") String ga4Id) {
        this.ga4Id = ga4Id == null ? "" : ga4Id.trim();
    }

    @ModelAttribute("ga4Id")
    public String ga4Id() {
        return ga4Id;
    }
}
