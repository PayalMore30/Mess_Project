package com.mess.Repository;

import com.mess.Entity.MealOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MealOrderRepository extends JpaRepository<MealOrder, Long> {

    List<MealOrder> findByUsernameOrderByCreatedAtDesc(String username);

    Optional<MealOrder> findByIdAndUsername(Long id, String username);


	@EntityGraph(attributePaths = "items")
	@Query("""
	    SELECT DISTINCT o
	    FROM MealOrder o
	    WHERE o.createdAt >= :start
	      AND o.createdAt < :end
	    ORDER BY o.createdAt DESC
	""")
	List<MealOrder> findOrdersForReport(
	        @Param("start") LocalDateTime start,
	        @Param("end") LocalDateTime end
	);


    @EntityGraph(attributePaths = "items")
    @Query("""
        SELECT DISTINCT o
        FROM MealOrder o
        ORDER BY o.createdAt DESC
    """)
    List<MealOrder> findAllOrdersForReport();
 // 
    Optional<MealOrder> findByRazorpayOrderIdAndUsername(
            String razorpayOrderId,
            String username
    );
}