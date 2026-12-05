package com.hkdaily.places.model;

import java.time.LocalDateTime;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A MongoDB Atlas search index document.
 * Postgres is the source of truth; this is only a denormalized copy for search.
 * _id is Place.slug directly, so save() is an upsert.
 */
@Document(collection = "place_search")
public class PlaceSearchDoc {

    @Id
    private String slug;

    private String title;

    private String description;

    /** Place.Category.name(), e.g. "FOOD" */
    private String category;

    private LocalDateTime publishedAt;

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(LocalDateTime publishedAt) {
        this.publishedAt = publishedAt;
    }
}
