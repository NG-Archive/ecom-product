package site.ng_archive.ecom_product.domain.dto;

public record OrderCompletedCommand(
    Long orderId,
    Long productId,
    Long quantity
) {
}
