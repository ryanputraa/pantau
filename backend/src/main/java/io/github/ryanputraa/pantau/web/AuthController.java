package io.github.ryanputraa.pantau.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets the admin page check a token before saving it. The token filter does the real work. */
@RestController
public class AuthController {

    @GetMapping("/api/auth")
    public Map<String, Boolean> check() {
        return Map.of("ok", true);
    }
}
