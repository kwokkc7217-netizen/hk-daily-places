package com.hkdaily.places.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * One place (hiking / shopping / movie / food).
 * Public pages only show records with status = PUBLISHED.
 */
@Entity
@Table(name = "places")
public class Place {

    public enum Category {
        HIKING("行山"),
        SHOPPING("購物"),
        MOVIE("睇戲"),
        FOOD("食乜嘢？");

        private final String displayName;

        Category(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    public enum Status {
        DRAFT,
        PUBLISHED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.DRAFT;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    /** Google Maps search string, e.g. "龍脊, 香港" */
    private String mapQuery;

    /** YouTube video ID (nullable), e.g. "dQw4w9WgXcQ" */
    private String youtubeId;

    /** Image URL (Wikimedia-style percent-encoded URLs can run 500+ chars, hence TEXT) */
    @Column(columnDefinition = "TEXT")
    private String imageUrl;

    /**
     * "You might also like": related slugs JSON array written by the Python
     * recommender (tools/related/related.py, GitHub Action runs weekly),
     * e.g. ["slug-a","slug-b"]. Nullable — empty until computed.
     */
    @Column(columnDefinition = "TEXT")
    private String relatedSlugs;

    private LocalDateTime publishedAt;

    private LocalDateTime createdAt;

    /** View count (detail page load adds 1) */
    // Note: a primitive long makes Hibernate emit a NOT NULL column, and Postgres
    // refuses to add a NOT NULL column with no default to a table that has rows
    // (tried it — boot failed with "contains null values"). So give it a DB default
    // and old rows get 0 automatically.
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private long viewCount = 0;

    /** Content audit: total score (0–100) of the latest deterministic audit. Nullable — NULL until scored. */
    // Note: must be the wrapper Integer (nullable) — a primitive int/long makes
    // Hibernate emit a NOT NULL column, and Postgres refuses that on a table with
    // rows and no default (see the viewCount lesson above).
    private Integer auditScore;

    /** Content audit status: PASS / NEEDS_IMPROVEMENT / FAIL / REVIEW_REQUIRED. Nullable — NULL until scored. */
    private String auditStatus;

    /** Content audit: when this score was written. Nullable — NULL until scored. */
    private LocalDateTime auditedAt;

    /** LLM qualitative audit: total score (0–100) of the latest LLM audit. Nullable — NULL until scored. */
    // Note: wrapper Integer (nullable), same reason as auditScore above.
    private Integer auditLlmScore;

    /** LLM qualitative audit: when this score was written. Nullable — NULL until scored.
     * auditedAt cannot pick which posts the LLM should re-audit, because auditedAt
     * belongs to the deterministic audit and is rewritten every 30 days — without
     * its own timestamp, the LLM selector can never tell when a post was last LLM-scored. */
    private LocalDateTime auditLlmAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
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

    public String getMapQuery() {
        return mapQuery;
    }

    public void setMapQuery(String mapQuery) {
        this.mapQuery = mapQuery;
    }

    public String getYoutubeId() {
        return youtubeId;
    }

    public void setYoutubeId(String youtubeId) {
        this.youtubeId = youtubeId;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getRelatedSlugs() {
        return relatedSlugs;
    }

    public void setRelatedSlugs(String relatedSlugs) {
        this.relatedSlugs = relatedSlugs;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(LocalDateTime publishedAt) {
        this.publishedAt = publishedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public long getViewCount() {
        return viewCount;
    }

    public void setViewCount(long viewCount) {
        this.viewCount = viewCount;
    }

    public Integer getAuditScore() {
        return auditScore;
    }

    public void setAuditScore(Integer auditScore) {
        this.auditScore = auditScore;
    }

    public String getAuditStatus() {
        return auditStatus;
    }

    public void setAuditStatus(String auditStatus) {
        this.auditStatus = auditStatus;
    }

    public LocalDateTime getAuditedAt() {
        return auditedAt;
    }

    public void setAuditedAt(LocalDateTime auditedAt) {
        this.auditedAt = auditedAt;
    }

    public Integer getAuditLlmScore() {
        return auditLlmScore;
    }

    public void setAuditLlmScore(Integer auditLlmScore) {
        this.auditLlmScore = auditLlmScore;
    }

    public LocalDateTime getAuditLlmAt() {
        return auditLlmAt;
    }

    public void setAuditLlmAt(LocalDateTime auditLlmAt) {
        this.auditLlmAt = auditLlmAt;
    }
}
