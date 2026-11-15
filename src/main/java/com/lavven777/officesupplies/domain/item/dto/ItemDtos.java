package com.lavven777.officesupplies.domain.item.dto;

import com.lavven777.officesupplies.domain.item.entity.Item;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public final class ItemDtos {
    private ItemDtos() {}

    public record Create(@NotBlank @Size(max = 100) String name, String description,
                         @Size(max = 50) String category,
                         @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal unitPrice,
                         @NotNull @PositiveOrZero Integer currentStock,
                         @NotNull @PositiveOrZero Integer minimumStock) {
        public Item toEntity() {
            return Item.builder().name(name).description(description).category(category)
                    .unitPrice(unitPrice).currentStock(currentStock).minimumStock(minimumStock).build();
        }
    }

    public record Inbound(@NotNull @Positive Integer quantity) {}

    public record Response(Long id, String name, String description, String category,
                           BigDecimal unitPrice, Integer currentStock, Integer minimumStock,
                           boolean active, boolean lowStock) {
        public static Response from(Item item) {
            return new Response(item.getId(), item.getName(), item.getDescription(), item.getCategory(),
                    item.getUnitPrice(), item.getCurrentStock(), item.getMinimumStock(),
                    item.isActive(), item.isLowStock());
        }
    }
}
