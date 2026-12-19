package dev.ironlog.messages;

import dev.ironlog.identity.AppUserRepository;
import dev.ironlog.messages.MessageService.Message;
import java.security.Principal;
import java.time.ZoneId;
import java.util.Set;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/messages")
class MessageController {
    private static final Set<String> EVENTS = Set.of("MISSION_COMPLETED", "LEVEL_UP", "NEW_RECORD", "CHALLENGE_STARTED");
    private final AppUserRepository users;
    private final MessageService messages;
    MessageController(AppUserRepository users, MessageService messages) { this.users = users; this.messages = messages; }

    @GetMapping
    Message event(@RequestParam String context, Principal p) {
        if (!EVENTS.contains(context)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contexto inválido.");
        return messages.event(users.findByEmail(p.getName()).orElseThrow().getId(), context);
    }

    @GetMapping("/open")
    ResponseEntity<Message> open(Principal p) {
        var u = users.findByEmail(p.getName()).orElseThrow();
        return messages.open(u.getId(), ZoneId.of(u.getTimezone())).map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
