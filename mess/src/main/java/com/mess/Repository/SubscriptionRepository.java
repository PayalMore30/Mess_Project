package com.mess.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mess.Entity.Subscription;

public interface SubscriptionRepository
        extends JpaRepository<Subscription, Long> {

    List<Subscription> findAllByOrderByCreatedAtDesc();

    List<Subscription> findByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsBySubscriptionCode(String subscriptionCode);

    List<Subscription> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDesc(
            LocalDateTime start,
            LocalDateTime end
    );

    List<Subscription> findByUser_EmailOrderByCreatedAtDesc(
            String email
    );

    // Find customer's subscription for demo payment
    Optional<Subscription> findBySubscriptionCodeAndUser_Email(
            String subscriptionCode,
            String email
    );
    
 // Display only non-cancelled and non-expired subscriptions
 // in the customer's profile
 @Query("""
     SELECT s FROM Subscription s
     WHERE s.user.email = :email
     AND COALESCE(UPPER(s.subscriptionStatus), '') NOT IN ('CANCELLED', 'EXPIRED')
     AND (s.endDate IS NULL OR s.endDate >= :today)
     ORDER BY s.createdAt DESC
     """)
 List<Subscription> findVisibleSubscriptionsForCustomer(
         @Param("email") String email,
         @Param("today") LocalDate today
 );
}