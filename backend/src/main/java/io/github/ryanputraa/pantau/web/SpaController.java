package io.github.ryanputraa.pantau.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Sends the Vue app's routes to index.html so a reload on /admin works. */
@Controller
public class SpaController {

    @GetMapping({"/admin", "/admin/**", "/m/{slug}"})
    public String app() {
        return "forward:/index.html";
    }
}
