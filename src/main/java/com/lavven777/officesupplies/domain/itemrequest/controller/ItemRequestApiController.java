package com.lavven777.officesupplies.domain.itemrequest.controller;

import com.lavven777.officesupplies.domain.itemrequest.dto.ItemRequestDtos;
import com.lavven777.officesupplies.domain.itemrequest.service.ItemRequestApiService;
import com.lavven777.officesupplies.domain.itemrequest.service.ItemRequestService;
import com.lavven777.officesupplies.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
public class ItemRequestApiController {
    private final ItemRequestApiService apiService;
    private final ItemRequestService service;

    @GetMapping
    public List<ItemRequestDtos.Response> list(@AuthenticationPrincipal CustomUserDetails user) {
        return apiService.list(user.getUser());
    }

    @GetMapping("/{id}")
    public ItemRequestDtos.Response detail(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails user) {
        return apiService.detail(id, user.getUser());
    }

    @PostMapping
    public ResponseEntity<ItemRequestDtos.Response> create(@Valid @RequestBody ItemRequestDtos.Create body,
                                                          @AuthenticationPrincipal CustomUserDetails user) {
        var result = apiService.create(user.getUser(), body);
        return ResponseEntity.created(URI.create("/api/requests/" + result.id())).body(result);
    }

    @PostMapping("/{id}/approval")
    public ResponseEntity<Void> approve(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails user) {
        service.approveRequest(id, user.getUser().getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/rejection")
    public ResponseEntity<Void> reject(@PathVariable Long id, @Valid @RequestBody ItemRequestDtos.Reject body,
                                      @AuthenticationPrincipal CustomUserDetails user) {
        service.rejectRequest(id, user.getUser().getId(), body.rejectReason());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/cancellation")
    public ResponseEntity<Void> cancel(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails user) {
        service.cancelRequest(id, user.getUser().getId());
        return ResponseEntity.noContent().build();
    }
}
