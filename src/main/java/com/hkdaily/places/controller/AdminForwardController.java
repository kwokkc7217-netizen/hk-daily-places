package com.hkdaily.places.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The React CMS is an SPA: any path under /admin whose last segment has no dot
 * (/admin, /admin/new, /admin/edit/123…) forwards to /admin/index.html,
 * where React Router takes over.
 * <p>
 * Dotted paths (/admin/assets/index-*.js) do not match and go through the
 * static resource handler as usual. /api/admin/** has a different prefix,
 * so it never gets caught here.
 * <p>
 * Note: PathPattern forbids anything after ** (boot fails with
 * "No more pattern data allowed after **"), so routes are listed level by level;
 * CMS routes are at most two levels deep, listed to three for safety.
 */
@Controller
public class AdminForwardController {

    @GetMapping(value = {
            "/admin",
            "/admin/{p:[^.]*}",
            "/admin/{p:[^.]*}/{q:[^.]*}",
            "/admin/{p:[^.]*}/{q:[^.]*}/{r:[^.]*}"})
    public String admin() {
        return "forward:/admin/index.html";
    }
}
