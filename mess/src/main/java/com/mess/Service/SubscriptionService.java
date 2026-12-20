package com.mess.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mess.Entity.Subscription;
import com.mess.Entity.User;
import com.mess.Repository.SubscriptionRepository;
import com.mess.Repository.UserRepository;

@Service
public class SubscriptionService {

	private final SubscriptionRepository subscriptionRepository;
	private final UserRepository userRepository;
	
    

	public SubscriptionService(
	        SubscriptionRepository subscriptionRepository,
	        UserRepository userRepository) {

	    this.subscriptionRepository = subscriptionRepository;
	    this.userRepository = userRepository;
	    
	}
    @Transactional
    public Subscription createSubscription(
            String email,
            String planName,
            String duration,
            String diet,
            String diningType,
            LocalDate startDate,
            String deliveryAddress,
            String specialNotes) {

        // Find logged-in customer
        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found."));

        // Validate duration
        if (!duration.equals("Monthly") &&
                !duration.equals("Weekly")) {
            throw new IllegalArgumentException("Invalid subscription duration.");
        }

        // Validate diet
        if (!diet.equals("Pure Veg") &&
                !diet.equals("Non-Veg")) {
            throw new IllegalArgumentException("Invalid diet preference.");
        }

        // Validate dining type
        if (!diningType.equals("Dine-in") &&
                !diningType.equals("Home Delivery")) {
            throw new IllegalArgumentException("Invalid dining type.");
        }

        if (startDate == null || startDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Please select a valid start date.");
        }

        if (diningType.equals("Home Delivery") &&
                (deliveryAddress == null || deliveryAddress.isBlank())) {
            throw new IllegalArgumentException(
                    "Delivery address is required for home delivery.");
        }

        // Determine plan key
        String planKey;

        switch (planName) {
            case "Daily Lunch":
                planKey = "lunch";
                break;

            case "Lunch + Dinner":
                planKey = "dual";
                break;

            case "Full Day Pass":
                planKey = "full";
                break;

            default:
                throw new IllegalArgumentException("Invalid meal plan.");
        }

        // Calculate base price on server
        BigDecimal basePrice = calculateBasePrice(
                duration, diet, planKey);

        // Delivery charges
        BigDecimal deliveryCharge = BigDecimal.ZERO;

        if (diningType.equals("Home Delivery")) {
            deliveryCharge = duration.equals("Monthly")
                    ? new BigDecimal("500")
                    : new BigDecimal("150");
        }

        BigDecimal totalPrice = basePrice.add(deliveryCharge);

        // Calculate inclusive end date
        LocalDate endDate = duration.equals("Monthly")
                ? startDate.plusDays(29)
                : startDate.plusDays(6);

        // Create subscription
        Subscription subscription = new Subscription();

        subscription.setSubscriptionCode(
                "SUB-" + UUID.randomUUID()
                        .toString().substring(0, 8).toUpperCase());

        subscription.setUser(user);

        subscription.setCustomerName(user.getFullName());
        subscription.setEmail(user.getEmail());
        subscription.setMobile(user.getMobile());

        subscription.setPlanName(planName);
        subscription.setDuration(duration);
        subscription.setDiet(diet);
        subscription.setDiningType(diningType);

        subscription.setStartDate(startDate);
        subscription.setEndDate(endDate);

        subscription.setDeliveryAddress(
                diningType.equals("Home Delivery")
                        ? deliveryAddress.trim()
                        : null);

        subscription.setSpecialNotes(specialNotes);

        subscription.setBasePrice(basePrice);
        subscription.setDeliveryCharge(deliveryCharge);
        subscription.setTotalPrice(totalPrice);

        subscription.setPaymentStatus("PENDING");
        subscription.setSubscriptionStatus("PENDING");

        return subscriptionRepository.save(subscription);
    }

    private BigDecimal calculateBasePrice(
            String duration,
            String diet,
            String planKey) {

        boolean monthly = duration.equals("Monthly");
        boolean nonVeg = diet.equals("Non-Veg");

        switch (planKey) {

            case "lunch":
                if (monthly) {
                    return new BigDecimal(nonVeg ? "2400" : "2000");
                }
                return new BigDecimal(nonVeg ? "750" : "600");

            case "dual":
                if (monthly) {
                    return new BigDecimal(nonVeg ? "4200" : "3500");
                }
                return new BigDecimal(nonVeg ? "1250" : "1000");

            case "full":
                if (monthly) {
                    return new BigDecimal(nonVeg ? "5800" : "5000");
                }
                return new BigDecimal(nonVeg ? "1700" : "1450");

            default:
                throw new IllegalArgumentException("Invalid plan.");
        }
    }
    
    @Transactional
    public Subscription completeDemoPayment(
            String subscriptionCode,
            String email) {

        Subscription subscription =
                subscriptionRepository
                        .findBySubscriptionCodeAndUser_Email(
                                subscriptionCode, email)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Subscription not found."));

        if ("PAID".equalsIgnoreCase(
                subscription.getPaymentStatus())) {
            return subscription;
        }

        if (!"PENDING".equalsIgnoreCase(
                subscription.getPaymentStatus())) {
            throw new IllegalArgumentException(
                    "This subscription cannot be paid.");
        }

        subscription.setPaymentStatus("PAID");
        subscription.setSubscriptionStatus("ACTIVE");
        
        return subscriptionRepository.save(subscription);
    }
    
    public Subscription getSubscriptionForPayment(
            String subscriptionCode, String email) {

        return subscriptionRepository
                .findBySubscriptionCodeAndUser_Email(
                        subscriptionCode, email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Subscription not found."));
    }
    
    @Transactional
    public Subscription createCustomSubscription(
            String email,
            List<String> selectedMeals,
            LocalDate startDate,
            LocalDate endDate,
            String diet,
            String diningType,
            String deliveryAddress,
            String specialNotes) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));

        // Validate selected meals
        if (selectedMeals == null || selectedMeals.isEmpty()) {
            throw new IllegalArgumentException("Please select at least one meal.");
        }

        List<String> allowedMeals = List.of("Breakfast", "Lunch", "Dinner");

        for (String meal : selectedMeals) {
            if (!allowedMeals.contains(meal)) {
                throw new IllegalArgumentException("Invalid meal selection.");
            }
        }

        // Validate dates
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Please select both start and end dates.");
        }

        if (startDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Start date cannot be in the past.");
        }

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date cannot be before start date.");
        }

        long numberOfDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;

        if (numberOfDays > 365) {
            throw new IllegalArgumentException("Custom subscription cannot exceed 365 days.");
        }

        // Validate diet
        if (!"Pure Veg".equals(diet) && !"Non-Veg".equals(diet)) {
            throw new IllegalArgumentException("Please select a valid food preference.");
        }

        // Validate dining type
        if (!"Dine-in".equals(diningType) && !"Home Delivery".equals(diningType)) {
            throw new IllegalArgumentException("Please select a valid dining option.");
        }

        if ("Home Delivery".equals(diningType)
                && (deliveryAddress == null || deliveryAddress.trim().isEmpty())) {
            throw new IllegalArgumentException("Delivery address is required for Home Delivery.");
        }

        // Per-meal daily rates
        BigDecimal breakfastRate = "Pure Veg".equals(diet)
                ? new BigDecimal("40") : new BigDecimal("50");

        BigDecimal lunchRate = "Pure Veg".equals(diet)
                ? new BigDecimal("70") : new BigDecimal("85");

        BigDecimal dinnerRate = "Pure Veg".equals(diet)
                ? new BigDecimal("70") : new BigDecimal("85");

        BigDecimal dailyMealPrice = BigDecimal.ZERO;

        if (selectedMeals.contains("Breakfast")) {
            dailyMealPrice = dailyMealPrice.add(breakfastRate);
        }

        if (selectedMeals.contains("Lunch")) {
            dailyMealPrice = dailyMealPrice.add(lunchRate);
        }

        if (selectedMeals.contains("Dinner")) {
            dailyMealPrice = dailyMealPrice.add(dinnerRate);
        }

        BigDecimal basePrice = dailyMealPrice.multiply(BigDecimal.valueOf(numberOfDays));

        // Home delivery charge: ₹20 per day
        BigDecimal deliveryCharge = "Home Delivery".equals(diningType)
                ? new BigDecimal("20").multiply(BigDecimal.valueOf(numberOfDays))
                : BigDecimal.ZERO;

        BigDecimal totalPrice = basePrice.add(deliveryCharge);

        // Create subscription
        Subscription subscription = new Subscription();

        subscription.setSubscriptionCode(
                "SUB-" + UUID.randomUUID().toString()
                        .substring(0, 8).toUpperCase()
        );

        subscription.setUser(user);
        subscription.setCustomerName(email);
        subscription.setEmail(email);

        subscription.setPlanName("Custom Plan");
        subscription.setDuration("Custom");

        subscription.setSelectedMeals(
                selectedMeals.stream().distinct().collect(Collectors.joining(","))
        );

        subscription.setStartDate(startDate);
        subscription.setEndDate(endDate);

        subscription.setDiet(diet);
        subscription.setDiningType(diningType);

        subscription.setDeliveryAddress(
                "Home Delivery".equals(diningType) ? deliveryAddress.trim() : null
        );

        subscription.setSpecialNotes(specialNotes);

        subscription.setBasePrice(basePrice);
        subscription.setDeliveryCharge(deliveryCharge);
        subscription.setTotalPrice(totalPrice);

        subscription.setPaymentStatus("PENDING");
        subscription.setSubscriptionStatus("PENDING");

        return subscriptionRepository.save(subscription);
    }
    
    public Subscription getPaidSubscription(String subscriptionCode, String email) {

        Subscription subscription = subscriptionRepository
                .findBySubscriptionCodeAndUser_Email(subscriptionCode, email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Subscription not found."));

        if (!"PAID".equalsIgnoreCase(subscription.getPaymentStatus())
                || !"ACTIVE".equalsIgnoreCase(subscription.getSubscriptionStatus())) {
            throw new IllegalArgumentException("Payment has not been completed.");
        }

        return subscription;
    }
    
    public List<Subscription> getVisibleSubscriptionsForCustomer(String email) {
        return subscriptionRepository.findVisibleSubscriptionsForCustomer(
                email,
                LocalDate.now()
        );
    }
    @Transactional
    public Subscription renewSubscription(String subscriptionCode, String email) {

        Subscription oldSubscription = subscriptionRepository
                .findBySubscriptionCodeAndUser_Email(subscriptionCode, email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Subscription not found."));

        String status = oldSubscription.getSubscriptionStatus();

        if ("DELETED".equalsIgnoreCase(status)
                || "CANCELLED".equalsIgnoreCase(status) == false
                   && oldSubscription.getEndDate() != null
                   && !oldSubscription.getEndDate().isBefore(LocalDate.now())
                   && !"ACTIVE".equalsIgnoreCase(status)) {
            throw new IllegalArgumentException(
                    "This subscription cannot be renewed.");
        }

        if (!"PAID".equalsIgnoreCase(oldSubscription.getPaymentStatus())) {
            throw new IllegalArgumentException(
                    "Only paid subscriptions can be renewed.");
        }

        Subscription renewed = new Subscription();

        renewed.setSubscriptionCode(
                "SUB-" + UUID.randomUUID().toString()
                        .substring(0, 8).toUpperCase());

        renewed.setUser(oldSubscription.getUser());
        renewed.setCustomerName(oldSubscription.getCustomerName());
        renewed.setEmail(oldSubscription.getEmail());
        renewed.setMobile(oldSubscription.getMobile());

        renewed.setPlanName(oldSubscription.getPlanName());
        renewed.setDuration(oldSubscription.getDuration());
        renewed.setDiet(oldSubscription.getDiet());
        renewed.setDiningType(oldSubscription.getDiningType());
        renewed.setSelectedMeals(oldSubscription.getSelectedMeals());

        LocalDate newStartDate = LocalDate.now();

        if (oldSubscription.getEndDate() != null
                && !oldSubscription.getEndDate().isBefore(LocalDate.now())) {
            newStartDate = oldSubscription.getEndDate().plusDays(1);
        }

        LocalDate newEndDate;

        if ("Monthly".equalsIgnoreCase(oldSubscription.getDuration())) {
            newEndDate = newStartDate.plusDays(29);
        } else if ("Weekly".equalsIgnoreCase(oldSubscription.getDuration())) {
            newEndDate = newStartDate.plusDays(6);
        } else {
            long days = ChronoUnit.DAYS.between(
                    oldSubscription.getStartDate(),
                    oldSubscription.getEndDate()) + 1;

            newEndDate = newStartDate.plusDays(Math.max(days - 1, 0));
        }

        renewed.setStartDate(newStartDate);
        renewed.setEndDate(newEndDate);

        renewed.setDeliveryAddress(oldSubscription.getDeliveryAddress());
        renewed.setSpecialNotes(oldSubscription.getSpecialNotes());

        renewed.setBasePrice(oldSubscription.getBasePrice());
        renewed.setDeliveryCharge(oldSubscription.getDeliveryCharge());
        renewed.setTotalPrice(oldSubscription.getTotalPrice());

        // New renewal must be paid again.
        renewed.setPaymentStatus("PENDING");
        renewed.setSubscriptionStatus("PENDING");

        return subscriptionRepository.save(renewed);
    }


    @Transactional
    public void cancelSubscription(String subscriptionCode, String email) {

        Subscription subscription = subscriptionRepository
                .findBySubscriptionCodeAndUser_Email(subscriptionCode, email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Subscription not found."));

        if (!"ACTIVE".equalsIgnoreCase(subscription.getSubscriptionStatus())) {
            throw new IllegalArgumentException(
                    "Only active subscriptions can be cancelled.");
        }

        subscription.setSubscriptionStatus("CANCELLED");
        subscriptionRepository.save(subscription);
    }


    @Transactional
    public void deleteSubscription(String subscriptionCode, String email) {

        Subscription subscription = subscriptionRepository
                .findBySubscriptionCodeAndUser_Email(subscriptionCode, email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Subscription not found."));

        if (!"CANCELLED".equalsIgnoreCase(
                subscription.getSubscriptionStatus())) {
            throw new IllegalArgumentException(
                    "Only cancelled subscriptions can be deleted.");
        }

        subscription.setSubscriptionStatus("DELETED");

        subscriptionRepository.save(subscription);
    }


    public List<Subscription> getCustomerSubscriptions(String email) {

        return subscriptionRepository
                .findByUser_EmailOrderByCreatedAtDesc(email)
                .stream()
                .filter(s -> s.getSubscriptionStatus() == null
                        || (!"CANCELLED".equalsIgnoreCase(
                                s.getSubscriptionStatus().trim())
                        && !"DELETED".equalsIgnoreCase(
                                s.getSubscriptionStatus().trim())))
                .collect(Collectors.toList());
    }
   
}