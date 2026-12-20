package com.mess.Repository;

import com.mess.Entity.FoodReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FoodReviewRepository extends JpaRepository<FoodReview, Long> {

    List<FoodReview> findTop10ByOrderByCreatedAtDesc();

    List<FoodReview> findByFoodIdOrderByCreatedAtDesc(Long foodId);

    long countByFoodId(Long foodId);

    @Query("select avg(r.rating) from FoodReview r where r.foodId = :foodId")
    Double findAverageRatingByFoodId(@Param("foodId") Long foodId);
}
