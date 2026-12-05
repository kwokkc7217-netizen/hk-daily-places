package com.hkdaily.places.controller;

import com.hkdaily.places.model.MapLocation;
import com.hkdaily.places.model.Place;
import com.hkdaily.places.repository.MapLocationRepository;
import com.hkdaily.places.repository.PlaceRepository;
import com.hkdaily.places.service.PlaceSearchService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.time.format.DateTimeFormatter;

/**
 * Public pages: home / category / detail.
 * Lists support paging (12 per page) and sorting (newest / oldest / most viewed).
 * Each detail page load adds 1 to viewCount (feeds the "most viewed" sort).
 */
@Controller
public class SiteController {

    private static final int PAGE_SIZE = 12;
    private static final Set<String> SORT_KEYS = Set.of("newest", "oldest", "popular");

    private final PlaceRepository placeRepository;
    private final MapLocationRepository mapLocationRepository;
    private final PlaceSearchService searchService;
    private final String googleMapsApiKey;

    public SiteController(PlaceRepository placeRepository,
                          MapLocationRepository mapLocationRepository,
                          PlaceSearchService searchService,
                          @Value("${GOOGLE_MAPS_API_KEY:}") String googleMapsApiKey) {
        this.placeRepository = placeRepository;
        this.mapLocationRepository = mapLocationRepository;
        this.searchService = searchService;
        this.googleMapsApiKey = googleMapsApiKey == null ? "" : googleMapsApiKey.trim();
    }

    @GetMapping("/")
    public String index(@RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "newest") String sort,
                        Model model) {
        Page<Place> places = findPlaces(null, page, sort);
        model.addAttribute("places", places);
        model.addAttribute("currentPage", places.getNumber());
        model.addAttribute("sort", sortKey(sort));
        model.addAttribute("baseUrl", "/");
        model.addAttribute("pageTitle", "首頁");
        model.addAttribute("pageDesc", "每日香港好去處：精選香港行山徑、購物熱點同電影推介，每日更新。");
        return "index";
    }

    @GetMapping("/category/{name}")
    public String category(@PathVariable String name,
                           @RequestParam(defaultValue = "0") int page,
                           @RequestParam(defaultValue = "newest") String sort,
                           Model model) {
        final Place.Category category;
        try {
            category = Place.Category.valueOf(name.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Page<Place> places = findPlaces(category, page, sort);
        model.addAttribute("category", category);
        model.addAttribute("places", places);
        model.addAttribute("currentPage", places.getNumber());
        model.addAttribute("sort", sortKey(sort));
        model.addAttribute("baseUrl", "/category/" + name.toLowerCase());
        model.addAttribute("pageTitle", category.getDisplayName());
        model.addAttribute("pageDesc", "香港" + category.getDisplayName() + "好去處精選，一文睇晒推介。");
        return "category";
    }

    @GetMapping("/place/{slug}")
    @Transactional
    public String detail(@PathVariable String slug, Model model) {
        Place place = placeRepository.findBySlugAndStatus(slug, Place.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        placeRepository.incrementViewCount(place.getId());
        model.addAttribute("place", place);
        model.addAttribute("pageTitle", place.getTitle());
        model.addAttribute("pageDesc", excerpt(place.getDescription(), 150));
        // Branches: if any, the detail page draws a multi-marker map (plain list of lat/lng, not the lazy Place, to avoid serialization problems)
        List<MapLocation> locations = mapLocationRepository.findByPlaceIdOrderById(place.getId());
        model.addAttribute("locations", locations);
        List<Map<String, Object>> markers = new ArrayList<>();
        for (MapLocation loc : locations) {
            if (loc.getLatitude() == null || loc.getLongitude() == null) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", loc.getBranchName());
            m.put("address", loc.getAddress() == null ? "" : loc.getAddress());
            m.put("lat", loc.getLatitude());
            m.put("lng", loc.getLongitude());
            markers.add(m);
        }
        model.addAttribute("markers", markers);
        model.addAttribute("mapsApiKey", googleMapsApiKey);
        // Related places: the Python recommender writes related_slugs (JSON array of slugs); turn them back into Places for the template.
        // Broken JSON / not computed yet counts as none — never break the whole page.
        List<Place> relatedPlaces = new ArrayList<>();
        if (place.getRelatedSlugs() != null && !place.getRelatedSlugs().isBlank()) {
            try {
                List<String> slugs = new ObjectMapper().readValue(place.getRelatedSlugs(), new TypeReference<List<String>>() {});
                for (String s : slugs) {
                    placeRepository.findBySlugAndStatus(s, Place.Status.PUBLISHED).ifPresent(relatedPlaces::add);
                    if (relatedPlaces.size() >= 5) {
                        break;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        model.addAttribute("relatedPlaces", relatedPlaces);
        return "detail";
    }

    @GetMapping("/api/hello")
    @ResponseBody
    public Map<String, String> hello() {
        return Map.of("message", "Hello from hk-daily-places", "service", "java");
    }

    /**
     * Site search: NoSQL (MongoDB Atlas Search) first, Postgres on failure.
     * At least 2 characters; results ranked by relevance (Mongo) or publish date (fallback).
     */
    @GetMapping("/search")
    public String search(@RequestParam(value = "q", required = false) String q, Model model) {
        String query = q == null ? "" : q.strip();
        List<PlaceSearchService.SearchHit> results = List.of();
        if (query.length() >= 2) {
            results = searchService.search(query);
        }
        model.addAttribute("q", query);
        model.addAttribute("results", results);
        model.addAttribute("pageTitle", query.isEmpty() ? "搜尋" : "搜尋：" + query);
        return "search";
    }

    /**
     * Sitemap: lists the home page and every published post, for Google Search Console to index one by one.
     * New posts from the daily cron show up here automatically, no manual update.
     */
    @GetMapping(value = "/sitemap.xml", produces = "application/xml")
    @ResponseBody
    public String sitemap(HttpServletRequest request) {
        // Base URL follows the request host so the same deployment serves
        // correct absolute URLs on every domain (onrender.com, duckdns.org, hkdailyplaces.win).
        // The app always sits behind a TLS-terminating proxy (Render / nginx),
        // so https is correct here.
        String baseUrl = "https://" + request.getServerName();
        List<Place> places = placeRepository.findByStatusOrderByPublishedAtDesc(Place.Status.PUBLISHED);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        sb.append("  <url><loc>").append(baseUrl).append("/</loc><changefreq>daily</changefreq></url>\n");
        for (Place p : places) {
            sb.append("  <url><loc>").append(baseUrl).append("/place/").append(p.getSlug()).append("</loc>");
            if (p.getPublishedAt() != null) {
                sb.append("<lastmod>").append(p.getPublishedAt().format(fmt)).append("</lastmod>");
            }
            sb.append("<changefreq>weekly</changefreq></url>\n");
        }
        sb.append("</urlset>");
        return sb.toString();
    }

    @GetMapping(value = "/robots.txt", produces = "text/plain")
    @ResponseBody
    public String robots(HttpServletRequest request) {
        // Same host-aware base URL as sitemap() so the Sitemap hint is correct on every domain.
        String baseUrl = "https://" + request.getServerName();
        return "User-agent: *\nAllow: /\n\nSitemap: " + baseUrl + "/sitemap.xml\n";
    }

    /** Paged query: bad sort falls back to newest; out-of-range page clamps to the last page. */
    private Page<Place> findPlaces(Place.Category category, int page, String sort) {
        String key = sortKey(sort);
        Sort sortObj = sortOf(key);
        int p = Math.max(page, 0);
        Page<Place> result = query(category, PageRequest.of(p, PAGE_SIZE, sortObj));
        int totalPages = result.getTotalPages();
        if (totalPages > 0 && p >= totalPages) {
            result = query(category, PageRequest.of(totalPages - 1, PAGE_SIZE, sortObj));
        }
        return result;
    }

    private Page<Place> query(Place.Category category, Pageable pageable) {
        if (category == null) {
            return placeRepository.findByStatus(Place.Status.PUBLISHED, pageable);
        }
        return placeRepository.findByCategoryAndStatus(category, Place.Status.PUBLISHED, pageable);
    }

    private static String sortKey(String sort) {
        return SORT_KEYS.contains(sort) ? sort : "newest";
    }

    private static Sort sortOf(String key) {
        return switch (key) {
            case "oldest" -> Sort.by(Sort.Direction.ASC, "publishedAt");
            case "popular" -> Sort.by(Sort.Direction.DESC, "viewCount");
            default -> Sort.by(Sort.Direction.DESC, "publishedAt");
        };
    }

    private static String excerpt(String text, int max) {
        if (text == null) {
            return "";
        }
        String oneLine = text.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= max ? oneLine : oneLine.substring(0, max) + "…";
    }
}
