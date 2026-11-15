package com.lavven777.officesupplies.domain.item.controller;

import com.lavven777.officesupplies.domain.item.dto.ItemDtos;
import com.lavven777.officesupplies.domain.inventory.service.InventoryHistoryService;
import com.lavven777.officesupplies.domain.inventory.service.InventoryHistoryService.HistoryResponse;
import com.lavven777.officesupplies.domain.item.service.ItemService;
import com.lavven777.officesupplies.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemApiController {
    private final ItemService itemService;
    private final InventoryHistoryService historyService;

    @GetMapping("/{id}/histories")
    public List<HistoryResponse> histories(@PathVariable Long id) {
        return historyService.findResponsesByItem(itemService.findById(id));
    }

    @GetMapping
    public List<ItemDtos.Response> list(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return (activeOnly ? itemService.findActiveItems() : itemService.findAll())
                .stream().map(ItemDtos.Response::from).toList();
    }

    @GetMapping("/{id}")
    public ItemDtos.Response detail(@PathVariable Long id) {
        return ItemDtos.Response.from(itemService.findById(id));
    }

    @PostMapping
    public ResponseEntity<ItemDtos.Response> create(@Valid @RequestBody ItemDtos.Create body) {
        var item = itemService.registerItem(body.toEntity());
        return ResponseEntity.created(URI.create("/api/items/" + item.getId()))
                .body(ItemDtos.Response.from(item));
    }

    @PostMapping("/{id}/deactivation")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        itemService.deactivateItem(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/inbounds")
    public ResponseEntity<Void> inbound(@PathVariable Long id, @Valid @RequestBody ItemDtos.Inbound body,
                                      @AuthenticationPrincipal CustomUserDetails user) {
        itemService.inboundStock(id, body.quantity(), user.getUser().getId());
        return ResponseEntity.noContent().build();
    }
}
