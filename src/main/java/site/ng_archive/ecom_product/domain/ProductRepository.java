package site.ng_archive.ecom_product.domain;

import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProductRepository extends ReactiveCrudRepository<Product, Long> {

    @Query("""
            SELECT p.*
            FROM product p 
            JOIN (
                SELECT id 
                FROM product
                WHERE status = 'ACTIVE'
                ORDER BY id DESC LIMIT :size OFFSET :offset) temp
            ON p.id = temp.id
            ORDER BY p.id DESC
            """)
    Flux<Product> findAllBy(long offset, int size);

    @Query("""
            SELECT p.*
            FROM product p
            JOIN (
                SELECT id
                FROM product
                WHERE status = 'ACTIVE'
                ORDER BY sales_count DESC, id DESC LIMIT :size OFFSET :offset) temp
            ON p.id = temp.id
            ORDER BY p.sales_count DESC, p.id DESC
            """)
    Flux<Product> findAllOrderBySalesCount(long offset, int size);

    @Modifying
    @Query("""
            UPDATE product
            SET sales_count = sales_count + :quantity
            WHERE id = :id
            """)
    Mono<Long> increaseSalesCount(Long id, Long quantity);

    @Modifying
    @Query("""
            UPDATE product
            SET sales_count = sales_count - :quantity
            WHERE id = :id AND sales_count >= :quantity
            """)
    Mono<Long> decreaseSalesCount(Long id, Long quantity);

}
