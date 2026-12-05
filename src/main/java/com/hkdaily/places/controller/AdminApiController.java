package com.hkdaily.places.controller;

import com.hkdaily.places.model.AdminUser;
import com.hkdaily.places.model.MapLocation;
import com.hkdaily.places.model.Place;
import com.hkdaily.places.repository.AdminUserRepository;
import com.hkdaily.places.repository.MapLocationRepository;
import com.hkdaily.places.repository.PlaceRepository;
import com.hkdaily.places.service.PlaceSearchService;
import com.hkdaily.places.service.CloudinaryService;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * CMS-only REST API (all ADMIN, see SecurityConfig).
 * Public pages do not use this — they are Thymeleaf server-rendered.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminApiController {

    private final PlaceRepository placeRepository;
    private final MapLocationRepository mapLocationRepository;
    private final CloudinaryService cloudinaryService;
    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final PlaceSearchService searchService;

    public AdminApiController(PlaceRepository placeRepository,
                              MapLocationRepository mapLocationRepository,
                              CloudinaryService cloudinaryService,
                              AdminUserRepository adminUserRepository,
                              PasswordEncoder passwordEncoder,
                              PlaceSearchService searchService) {
        this.placeRepository = placeRepository;
        this.mapLocationRepository = mapLocationRepository;
        this.cloudinaryService = cloudinaryService;
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.searchService = searchService;
    }

    /** Public admin data — never includes passwordHash. */
    private record AdminUserDto(Long id, String username, String role, LocalDateTime createdAt) {
        static AdminUserDto from(AdminUser u) {
            return new AdminUserDto(u.getId(), u.getUsername(), u.getRole(), u.getCreatedAt());
        }
    }

    /** Proves the session works (React calls this on startup) */
    @GetMapping("/me")
    public Map<String, String> me(Authentication auth) {
        return Map.of("username", auth.getName());
    }

    /** CMS sees everything: drafts included */
    @GetMapping("/places")
    public List<Place> list() {
        return placeRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    @GetMapping("/places/{id}")
    public Place get(@PathVariable Long id) {
        return placeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/places")
    public Place create(@RequestBody Place input) {
        Place place = copyInto(new Place(), input);
        stampPublishedAt(place);
        Place saved = placeRepository.save(place);
        searchService.indexPlace(saved);
        return saved;
    }

    @PutMapping("/places/{id}")
    public Place update(@PathVariable Long id, @RequestBody Place input) {
        Place place = placeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        copyInto(place, input);
        stampPublishedAt(place);
        Place saved = placeRepository.save(place);
        searchService.indexPlace(saved);
        return saved;
    }

    @DeleteMapping("/places/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Place place = placeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        mapLocationRepository.deleteByPlaceId(id);
        placeRepository.delete(place);
        searchService.removeFromIndex(place.getSlug());
        return ResponseEntity.noContent().build();
    }

    // ================= Branch (map_locations) management =================

    /** All branches of one post */
    @GetMapping("/places/{id}/locations")
    public List<MapLocation> listLocations(@PathVariable Long id) {
        assertPlaceExists(id);
        return mapLocationRepository.findByPlaceIdOrderById(id);
    }

    /** Add a branch: branchName + latitude + longitude required */
    @PostMapping("/places/{id}/locations")
    public ResponseEntity<?> addLocation(@PathVariable Long id, @RequestBody MapLocation input) {
        Place place = placeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        ResponseEntity<?> bad = checkLocation(input);
        if (bad != null) {
            return bad;
        }
        MapLocation loc = new MapLocation();
        loc.setPlace(place);
        copyLocationInto(loc, input);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapLocationRepository.save(loc));
    }

    /** Update a branch */
    @PutMapping("/places/{id}/locations/{locId}")
    public ResponseEntity<?> updateLocation(@PathVariable Long id, @PathVariable Long locId,
                                            @RequestBody MapLocation input) {
        MapLocation loc = findLocationOf(id, locId);
        ResponseEntity<?> bad = checkLocation(input);
        if (bad != null) {
            return bad;
        }
        copyLocationInto(loc, input);
        return ResponseEntity.ok(mapLocationRepository.save(loc));
    }

    /** Delete a branch */
    @DeleteMapping("/places/{id}/locations/{locId}")
    public ResponseEntity<Void> deleteLocation(@PathVariable Long id, @PathVariable Long locId) {
        MapLocation loc = findLocationOf(id, locId);
        mapLocationRepository.delete(loc);
        return ResponseEntity.noContent().build();
    }

    private void assertPlaceExists(Long id) {
        if (!placeRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private MapLocation findLocationOf(Long placeId, Long locId) {
        assertPlaceExists(placeId);
        MapLocation loc = mapLocationRepository.findById(locId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!loc.getPlace().getId().equals(placeId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return loc;
    }

    private ResponseEntity<?> checkLocation(MapLocation input) {
        if (input == null || input.getBranchName() == null || input.getBranchName().isBlank()
                || input.getLatitude() == null || input.getLongitude() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "branchName + latitude + longitude required"));
        }
        return null;
    }

    private void copyLocationInto(MapLocation target, MapLocation input) {
        target.setBranchName(input.getBranchName().strip());
        target.setAddress(input.getAddress());
        target.setLatitude(input.getLatitude());
        target.setLongitude(input.getLongitude());
    }

    /** Image upload to Cloudinary; 503 when CLOUDINARY_URL is not set */
    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "empty file"));
            }
            String url = cloudinaryService.upload(file.getBytes());
            if (url == null) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("error", "upload failed"));
            }
            return ResponseEntity.ok(Map.of("url", url));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "image upload not configured"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "upload failed"));
        }
    }

    private Place copyInto(Place target, Place input) {
        target.setSlug(input.getSlug());
        target.setTitle(input.getTitle());
        target.setDescription(input.getDescription());
        if (input.getCategory() != null) {
            target.setCategory(input.getCategory());
        }
        if (input.getStatus() != null) {
            target.setStatus(input.getStatus());
        }
        target.setMapQuery(input.getMapQuery());
        target.setYoutubeId(input.getYoutubeId());
        target.setImageUrl(input.getImageUrl());
        if (input.getPublishedAt() != null) {
            target.setPublishedAt(input.getPublishedAt());
        }
        return target;
    }

    private void stampPublishedAt(Place place) {
        if (place.getStatus() == Place.Status.PUBLISHED && place.getPublishedAt() == null) {
            place.setPublishedAt(LocalDateTime.now());
        }
    }

    // ================= Admin account management =================

    /** Admin list (no passwordHash) */
    @GetMapping("/users")
    public List<AdminUserDto> listUsers() {
        return adminUserRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .map(AdminUserDto::from)
                .toList();
    }

    /** Add an admin */
    @PostMapping("/users")
    public ResponseEntity<?> createUser(@RequestBody Map<String, String> body) {
        String username = body.get("username");
        String password = body.get("password");
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "username and password required"));
        }
        String name = username.strip();
        if (adminUserRepository.existsByUsername(name)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "username already exists"));
        }
        AdminUser u = new AdminUser();
        u.setUsername(name);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setRole("ADMIN");
        AdminUser saved = adminUserRepository.save(u);
        return ResponseEntity.status(HttpStatus.CREATED).body(AdminUserDto.from(saved));
    }

    /** Delete an admin: cannot delete yourself, cannot delete the last one */
    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id, Authentication auth) {
        AdminUser target = adminUserRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        AdminUser me = adminUserRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (target.getId().equals(me.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "cannot delete yourself"));
        }
        if (adminUserRepository.countByRole("ADMIN") <= 1) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "cannot delete the last admin"));
        }
        adminUserRepository.delete(target);
        return ResponseEntity.noContent().build();
    }

    /** Change your own password (at least 8 characters) */
    @PutMapping("/users/me/password")
    public ResponseEntity<?> changeMyPassword(@RequestBody Map<String, String> body, Authentication auth) {
        String password = body.get("password");
        if (password == null || password.length() < 8) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "password must be at least 8 characters"));
        }
        AdminUser me = adminUserRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        me.setPasswordHash(passwordEncoder.encode(password));
        adminUserRepository.save(me);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
