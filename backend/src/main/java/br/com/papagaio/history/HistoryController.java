package br.com.papagaio.history;

import br.com.papagaio.history.HistoryService.Home;
import br.com.papagaio.history.HistoryService.Item;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HistoryController {
    private final HistoryService history;

    HistoryController(HistoryService history) {
        this.history = history;
    }

    @GetMapping("/api/history")
    List<Item> history(Authentication member) {
        return history.history(UUID.fromString(member.getName()));
    }

    @GetMapping("/api/home")
    Home home(Authentication member) {
        return history.home(UUID.fromString(member.getName()));
    }
}
