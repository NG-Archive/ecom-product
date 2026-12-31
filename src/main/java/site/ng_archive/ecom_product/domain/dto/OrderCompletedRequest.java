package site.ng_archive.ecom_product.domain.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OrderCompletedRequest(
    @NotNull(message = "order.id.null")
    Long orderId,

    @NotNull(message = "product.id.null")
    Long productId,

    @NotNull(message = "order.quantity.null")
    @Min(value = 1, message = "order.quantity.min")
    Long quantity
) {

    public OrderCompletedCommand toCommand() {
        return new OrderCompletedCommand(orderId, productId, quantity);
    }

}
