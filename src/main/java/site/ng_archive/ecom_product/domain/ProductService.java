package site.ng_archive.ecom_product.domain;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import site.ng_archive.ecom_common.auth.exception.ForbiddenException;
import site.ng_archive.ecom_common.handler.EntityNotFoundException;
import site.ng_archive.ecom_product.domain.dto.*;
import site.ng_archive.ecom_product.domain.requester.StockRequester;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final StockRequester stockRequester;

    private final TransactionalOperator transactionalOperator;

    public Flux<ProductListResponse> readAllProducts(long offset, int size, ProductSort sort) {
        Flux<Product> products = switch (sort) {
            case LATEST -> productRepository.findAllBy(offset, size);
            case SALES -> productRepository.findAllOrderBySalesCount(offset, size);
        };
        return products.map(ProductListResponse::from);
    }

    public Mono<ProductResponse> readProduct(Long id) {
        return productRepository.findById(id)
            .switchIfEmpty(Mono.error(() -> new EntityNotFoundException("product.notfound")))
            .flatMap(product -> stockRequester.getStock(id)
                .switchIfEmpty(Mono.error(() -> new EntityNotFoundException("stock.notfound")))
                .map(stock -> ProductResponse.of(product, stock.quantity()))
            );
    }

    public Mono<ProductResponse> createProduct(CreateProductCommand command) {
        Product product = Product.createInitial(command.name(), command.price(), command.memberId());

        return productRepository.save(product)
            .as(transactionalOperator::transactional)
            .flatMap(saved ->
                stockRequester.createStock(saved.id(), command.quantity())
                    .switchIfEmpty(Mono.error(() -> new EntityNotFoundException("stock.notfound")))
                    .then(updateProductStatus(saved, ProductStatus.ACTIVE))
                    .onErrorResume(e ->
                        updateProductStatus(saved, ProductStatus.FAILED)
                            .then(Mono.error(e)))
                    .thenReturn(ProductResponse.of(saved, command.quantity()))
            );
    }

    public Mono<UpdateProductResponse> updateProduct(UpdateProductCommand command) {
        return productRepository.findById(command.id())
            .switchIfEmpty(Mono.error(() -> new EntityNotFoundException("product.notfound")))
            .filter(product -> command.memberId().equals(product.memberId()))
            .switchIfEmpty(Mono.error(() -> new ForbiddenException("product.forbidden")))
            .flatMap(product -> {
                Product updatedProduct = product.update(command.name(), command.price(), command.status(), command.memberId());
                return productRepository.save(updatedProduct);
            })
            .map(UpdateProductResponse::from);
    }

    public Mono<ProductExistsResponse> existsProduct(Long id) {
        return productRepository.findById(id)
            .switchIfEmpty(Mono.error(() -> new EntityNotFoundException("product.notfound")))
            .map(ProductExistsResponse::of);
    }

    public Mono<Void> increaseSalesCount(OrderCompletedCommand command) {
        return productRepository.increaseSalesCount(command.productId(), command.quantity())
            .doOnNext(updatedRows -> {
                if (updatedRows == 0) {
                    log.error("판매량 집계 실패: 상품이 존재하지 않습니다. orderId={}, productId={}",
                        command.orderId(), command.productId());
                }
            })
            .then();
    }

    public Mono<Void> decreaseSalesCount(OrderCanceledCommand command) {
        return productRepository.decreaseSalesCount(command.productId(), command.quantity())
            .doOnNext(updatedRows -> {
                if (updatedRows == 0) {
                    log.error("판매량 차감 실패: 상품이 없거나 판매량이 차감 수량보다 적습니다. orderId={}, productId={}, quantity={}",
                        command.orderId(), command.productId(), command.quantity());
                }
            })
            .then();
    }

    private Mono<Void> updateProductStatus(Product product, ProductStatus status) {
        return productRepository.save(product.withStatus(status))
            .then();
    }

}
