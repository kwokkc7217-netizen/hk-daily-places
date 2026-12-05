package com.hkdaily.places.seed;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hkdaily.places.model.Place;
import com.hkdaily.places.repository.PlaceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Bulk seed (src/main/resources/seed/bulk-places.json).
 * Upsert by slug (idempotent): already there means skip, only missing entries are added.
 */
@Component
@Order(3)
public class BulkSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(BulkSeeder.class);

    private final PlaceRepository placeRepository;
    private final ObjectMapper objectMapper;

    public BulkSeeder(PlaceRepository placeRepository, ObjectMapper objectMapper) {
        this.placeRepository = placeRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(String... args) throws Exception {
        List<Map<String, Object>> entries;
        try (InputStream in = getClass().getResourceAsStream("/seed/bulk-places.json")) {
            if (in == null) {
                log.warn("bulk-places.json not found, skipping bulk seed");
                return;
            }
            entries = objectMapper.readValue(in, new TypeReference<>() {});
        }
        int inserted = 0;
        for (Map<String, Object> e : entries) {
            String slug = str(e.get("slug"));
            if (slug.isEmpty() || placeRepository.findBySlug(slug).isPresent()) {
                continue;
            }
            try {
                Place p = new Place();
                p.setSlug(slug);
                p.setTitle(str(e.get("title")));
                p.setDescription(str(e.get("description")));
                p.setCategory(Place.Category.valueOf(str(e.get("category"))));
                p.setStatus(Place.Status.PUBLISHED);
                p.setMapQuery(strOrNull(e.get("mapQuery")));
                p.setYoutubeId(strOrNull(e.get("youtubeId")));
                p.setImageUrl(strOrNull(e.get("imageUrl")));
                p.setPublishedAt(LocalDateTime.parse(str(e.get("publishedAt"))));
                Object vc = e.get("viewCount");
                p.setViewCount(vc instanceof Number n ? n.longValue() : 0L);
                placeRepository.save(p);
                inserted++;
            } catch (Exception ex) {
                // One bad entry must not break the whole boot: log it, move on to the next one
                log.warn("BulkSeeder: skipped slug '{}': {}", slug, ex.getMessage());
            }
        }
        log.info("BulkSeeder: inserted {} new places ({} total in file)", inserted, entries.size());
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString().strip();
    }

    private static String strOrNull(Object o) {
        if (o == null) {
            return null;
        }
        String s = o.toString().strip();
        return s.isEmpty() ? null : s;
    }
}
