package cl.duoc.ticketconsumer.controller;

import java.util.Map;

import cl.duoc.ticketconsumer.service.RabbitListenerControlService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/rabbit-listener")
public class RabbitListenerAdminController {

    private final RabbitListenerControlService controlService;

    public RabbitListenerAdminController(RabbitListenerControlService controlService) {
        this.controlService = controlService;
    }

    @PostMapping("/pausar/{id}")
    public Map<String, String> pause(@PathVariable String id) {
        controlService.pause(id);
        return Map.of("id", id, "status", controlService.status(id));
    }

    @PostMapping("/reanudar/{id}")
    public Map<String, String> resume(@PathVariable String id) {
        controlService.resume(id);
        return Map.of("id", id, "status", controlService.status(id));
    }

    @GetMapping("/status/{id}")
    public Map<String, String> status(@PathVariable String id) {
        return Map.of("id", id, "status", controlService.status(id));
    }
}
