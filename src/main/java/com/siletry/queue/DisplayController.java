package com.siletry.queue;

import com.siletry.auth.CurrentUser;
import com.siletry.queue.DisplayService.DisplaySettings;
import com.siletry.queue.DisplayService.DisplayView;
import org.springframework.web.bind.annotation.*;

@RestController
public class DisplayController {

    private final DisplayService display;

    public DisplayController(DisplayService display) {
        this.display = display;
    }

    /** Public: polled by the waiting-room TV every few seconds. */
    @GetMapping("/api/public/display/{code}")
    public DisplayView view(@PathVariable String code) {
        return display.view(code);
    }

    /** Staff: get (and create on first use) the clinic's display link. */
    @GetMapping("/api/clinic/display")
    public DisplaySettings settings() {
        return display.settings(CurrentUser.clinicId());
    }

    /** Owner: make a new link so the old one stops working. */
    @PostMapping("/api/clinic/display/rotate")
    public DisplaySettings rotate() {
        CurrentUser.requireOwner();
        return display.rotate(CurrentUser.clinicId());
    }
}
