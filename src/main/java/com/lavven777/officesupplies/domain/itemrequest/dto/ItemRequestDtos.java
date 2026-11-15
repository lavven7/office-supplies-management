package com.lavven777.officesupplies.domain.itemrequest.dto;

import com.lavven777.officesupplies.domain.itemrequest.entity.ItemRequest;
import com.lavven777.officesupplies.domain.itemrequest.entity.ItemRequestStatus;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

public final class ItemRequestDtos {
    private ItemRequestDtos() {}
    public record Create(@NotNull @Positive Long itemId, @NotNull @Positive Integer quantity) {}
    public record Reject(@NotBlank @Size(max = 500) String rejectReason) {}
    public record Detail(Long itemId, String itemName, Integer quantity) {}
    public record Response(Long id, Long requesterId, ItemRequestStatus status,
                           Long approverId, LocalDateTime approvalDate, String rejectReason,
                           List<Detail> details) {
        public static Response from(ItemRequest request) {
            return new Response(request.getId(), request.getRequester().getId(), request.getStatus(),
                    request.getApprover() == null ? null : request.getApprover().getId(),
                    request.getApprovalDate(), request.getRejectReason(),
                    request.getDetails().stream().map(d -> new Detail(d.getItem().getId(),
                            d.getItem().getName(), d.getQuantity())).toList());
        }
    }
}
