package site.ng_archive.ecom_product.domain.dto;

public record OrderCanceledCommand(
    Long orderId,
    Long productId,
    Long quantity
) {
}
