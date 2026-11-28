package com.example.webapp;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET  /              web page (src/main/resources/static/index.html, served by Spring Boot)
 * GET  /info          app name, release version (set by the deployment), and the commit it was built from
 * GET  /healthz       "ok" for the Kubernetes probes and the load balancer; does NOT touch DynamoDB
 * GET  /items         list all items
 * POST /items         create an item
 * GET  /items/{id}    get one item
 * PUT  /items/{id}    update an item
 */
@RestController
public class ItemController {

    private final ItemStore items;
    private final String version;
    private final String commit;

    public ItemController(ItemStore items,
                          @Value("${app.version}") String version,
                          @Value("${app.commit}") String commit) {
        this.items = items;
        this.version = version;
        this.commit = commit;
    }

    @GetMapping("/info")
    public Map<String, String> info() {
        return Map.of("app", "sample-web-app", "version", version, "commit", commit);
    }

    // Kept independent of DynamoDB on purpose: if DynamoDB is slow or unreachable, Kubernetes must
    // not restart every pod, and the load balancer must not take the whole app offline.
    @GetMapping(value = "/healthz", produces = MediaType.TEXT_PLAIN_VALUE)
    public String health() {
        return "ok";
    }

    @GetMapping("/items")
    public List<Item> list() {
        return items.findAll();
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public Item create(@RequestBody ItemRequest request) {
        ItemRequest item = request.validated();
        return items.create(item.name(), item.description());
    }

    @GetMapping("/items/{id}")
    public Item get(@PathVariable("id") String id) {
        return items.findById(id).orElseThrow(ItemNotFoundException::new);
    }

    @PutMapping("/items/{id}")
    public Item update(@PathVariable("id") String id, @RequestBody ItemRequest request) {
        ItemRequest item = request.validated();
        return items.update(id, item.name(), item.description()).orElseThrow(ItemNotFoundException::new);
    }
}
