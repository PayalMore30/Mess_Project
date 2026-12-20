package com.mess.Controller;


import com.mess.Entity.FoodItem;
import com.mess.Entity.FoodReview;
import com.mess.Entity.MealOrder;
import com.mess.Entity.User;
import com.mess.Repository.ContactMessageRepository;
import com.mess.Repository.FoodRepository;
import com.mess.Repository.FoodReviewRepository;
import com.mess.Repository.MealOrderRepository;
import com.mess.Repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;


import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private static final Set<String> ORDER_STATUSES = Set.of(
            "CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED");

    private final FoodRepository foodRepository;
    private final MealOrderRepository orderRepository;
    private final UserRepository userRepository;
    private final FoodReviewRepository reviewRepository;
    private final ContactMessageRepository contactRepository;
    

    public AdminController(
            FoodRepository foodRepository,
            MealOrderRepository orderRepository,
            UserRepository userRepository,
            FoodReviewRepository reviewRepository,
            ContactMessageRepository contactRepository) {

        this.foodRepository = foodRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.reviewRepository = reviewRepository;
        this.contactRepository = contactRepository;
        
    }

    @GetMapping
    public String dashboard(Model model) {
        List<MealOrder> orders = orderRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
        long cancelled = orders.stream().filter(o -> "CANCELLED".equalsIgnoreCase(o.getOrderStatus())).count();
        double orderValue = orders.stream()
                .filter(o -> !"CANCELLED".equalsIgnoreCase(o.getOrderStatus()))
                .mapToDouble(MealOrder::getTotalAmount).sum();
        model.addAttribute("foodCount", foodRepository.count());
        model.addAttribute("customerCount", userRepository.count());
        model.addAttribute("orderCount", orders.size());
        model.addAttribute("cancelledCount", cancelled);
        model.addAttribute("orderValue", orderValue);
        model.addAttribute("recentOrders", orders.stream().limit(8).toList());
        model.addAttribute("active", "dashboard");
        return "admin/dashboard";
    }

    @GetMapping("/foods")
    public String foods(@RequestParam(required = false) String q, Model model) {
        List<FoodItem> foods = foodRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        if (q != null && !q.isBlank()) {
            String term = q.trim().toLowerCase();
            foods = foods.stream().filter(f -> contains(f.getName(), term)
                    || contains(f.getCategory(), term) || contains(f.getFoodType(), term)).toList();
        }
        model.addAttribute("foods", foods);
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("active", "foods");
        return "admin/foods";
    }

    @GetMapping("/foods/new")
    public String newFood(Model model) {
        model.addAttribute("food", new FoodItem());
        model.addAttribute("formTitle", "Add food item");
        model.addAttribute("active", "foods");
        return "admin/food-form";
    }

    @GetMapping("/foods/{id}/edit")
    public String editFood(@PathVariable Long id, Model model, RedirectAttributes flash) {
        FoodItem food = foodRepository.findById(id).orElse(null);
        if (food == null) {
            flash.addFlashAttribute("errorMessage", "Food item was not found.");
            return "redirect:/admin/foods";
        }
        model.addAttribute("food", food);
        model.addAttribute("formTitle", "Edit food item");
        model.addAttribute("active", "foods");
        return "admin/food-form";
    }


		@PostMapping("/foods/save")
		public String saveFood(
		        @ModelAttribute("food") FoodItem submittedFood,
		        RedirectAttributes flash) {
		
		    Long id = submittedFood.getId();
		
		    if (submittedFood.getName() == null
		            || submittedFood.getName().isBlank()) {
		        flash.addFlashAttribute("errorMessage",
		                "Please enter the food name.");
		        return id == null
		                ? "redirect:/admin/foods/new"
		                : "redirect:/admin/foods/" + id + "/edit";
		    }
		
		    if (!Double.isFinite(submittedFood.getPrice())
		            || submittedFood.getPrice() < 0
		            || submittedFood.getPrice() > 100000) {
		        flash.addFlashAttribute("errorMessage",
		                "Please enter a valid price.");
		        return id == null
		                ? "redirect:/admin/foods/new"
		                : "redirect:/admin/foods/" + id + "/edit";
		    }
		
		    FoodItem food;
		
		    if (id != null) {
		        food = foodRepository.findById(id).orElse(null);
		
		        if (food == null) {
		            flash.addFlashAttribute("errorMessage",
		                    "Food item not found.");
		            return "redirect:/admin/foods";
		        }
		    } else {
		        food = new FoodItem();
		    }
		
		    food.setName(submittedFood.getName().trim());
		    food.setDescription(
		            submittedFood.getDescription() == null
		                    ? ""
		                    : submittedFood.getDescription().trim());
		    food.setCategory(
		            submittedFood.getCategory() == null
		                    || submittedFood.getCategory().isBlank()
		                    ? "Other"
		                    : submittedFood.getCategory().trim());
		    food.setFoodType(
		            submittedFood.getFoodType() == null
		                    || submittedFood.getFoodType().isBlank()
		                    ? "Veg"
		                    : submittedFood.getFoodType().trim());
		    food.setImageUrl(
		            submittedFood.getImageUrl() == null
		                    ? ""
		                    : submittedFood.getImageUrl().trim());
		    food.setPrice(submittedFood.getPrice());
		    food.setAvailable(submittedFood.isAvailable());
		
		    foodRepository.save(food);
		
		    flash.addFlashAttribute(
		            "successMessage",
		            id == null
		                    ? "Food item added successfully."
		                    : "Food item updated successfully.");
		
		    return "redirect:/admin/foods";
		}


		@PostMapping("/foods/{id}/delete")
		public String deleteFood(@PathVariable Long id,
		                         RedirectAttributes redirectAttributes) {
		    try {
		        if (!foodRepository.existsById(id)) {
		            redirectAttributes.addFlashAttribute(
		                "errorMessage", "Food item not found."
		            );
		            return "redirect:/admin/foods";
		        }

		        foodRepository.deleteById(id);

		        redirectAttributes.addFlashAttribute(
		            "successMessage", "Food item deleted successfully!"
		        );
		    } catch (Exception e) {
		        redirectAttributes.addFlashAttribute(
		            "errorMessage", "Unable to delete this food item."
		        );
		    }

		    return "redirect:/admin/foods";
		}

    @GetMapping("/orders")
    public String orders(@RequestParam(required = false) String status,
                         @RequestParam(required = false) String q, Model model) {
        List<MealOrder> orders = orderRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            orders = orders.stream().filter(o -> status.equalsIgnoreCase(o.getOrderStatus())).toList();
        }
        if (q != null && !q.isBlank()) {
            String term = q.trim().toLowerCase();
            orders = orders.stream().filter(o -> String.valueOf(o.getId()).contains(term)
                    || contains(o.getCustomerName(), term) || contains(o.getUsername(), term)
                    || contains(o.getPhone(), term)).toList();
        }
        model.addAttribute("orders", orders);
        model.addAttribute("statusFilter", status == null ? "ALL" : status);
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("statuses", ORDER_STATUSES);
        model.addAttribute("active", "orders");
        return "admin/orders";
    }

    @PostMapping("/orders/{id}/status")
    public String updateOrderStatus(@PathVariable Long id,
                                    @RequestParam String orderStatus,
                                    RedirectAttributes flash) {
        MealOrder order = orderRepository.findById(id).orElse(null);
        String normalized = orderStatus == null ? "" : orderStatus.trim().toUpperCase();
        if (order == null) {
            flash.addFlashAttribute("errorMessage", "Order was not found.");
        } else if (!ORDER_STATUSES.contains(normalized)) {
            flash.addFlashAttribute("errorMessage", "Invalid order status.");
        } else {
            order.setOrderStatus(normalized);
            orderRepository.save(order);
            flash.addFlashAttribute("successMessage", "Order #" + id + " status updated to " + normalized + ".");
        }
        return "redirect:/admin/orders";
    }

    @GetMapping("/customers")
    public String customers(@RequestParam(required = false) String q, Model model) {
    	List<User> customers = userRepository.findByRoleIgnoreCase("user");
    	model.addAttribute("customers", customers);;
        if (q != null && !q.isBlank()) {
            String term = q.trim().toLowerCase();
            customers = customers.stream().filter(u -> contains(u.getFullName(), term)
                    || contains(u.getEmail(), term) || contains(u.getMobile(), term)).toList();
        }
        model.addAttribute("customers", customers);
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("active", "customers");
        return "admin/customers";
    }

    @GetMapping("/reviews")
    public String reviews(Model model) {
        List<FoodReview> reviews = reviewRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        Map<Long, String> foodNames = new LinkedHashMap<>();
        for (FoodReview review : reviews) {
            if (review.getFoodId() != null && !foodNames.containsKey(review.getFoodId())) {
                foodNames.put(review.getFoodId(), foodRepository.findById(review.getFoodId())
                        .map(FoodItem::getName).orElse("Deleted food item"));
            }
        }
        model.addAttribute("reviews", reviews);
        model.addAttribute("foodNames", foodNames);
        model.addAttribute("active", "reviews");
        return "admin/reviews";
    }

    @PostMapping("/reviews/{id}/delete")
    public String deleteReview(@PathVariable Long id, RedirectAttributes flash) {
        if (reviewRepository.existsById(id)) {
            reviewRepository.deleteById(id);
            flash.addFlashAttribute("successMessage", "Review deleted.");
        } else {
            flash.addFlashAttribute("errorMessage", "Review was not found.");
        }
        return "redirect:/admin/reviews";
    }

    @GetMapping("/messages")
    public String messages(Model model) {
        model.addAttribute("messages", contactRepository.findAll(Sort.by(Sort.Direction.DESC, "id")));
        model.addAttribute("active", "messages");
        return "admin/messages";
    }

    @PostMapping("/messages/{id}/delete")
    public String deleteMessage(@PathVariable Long id, RedirectAttributes flash) {
        if (contactRepository.existsById(id)) {
            contactRepository.deleteById(id);
            flash.addFlashAttribute("successMessage", "Contact message deleted.");
        } else {
            flash.addFlashAttribute("errorMessage", "Contact message was not found.");
        }
        return "redirect:/admin/messages";
    }

    private boolean contains(String value, String term) {
        return value != null && value.toLowerCase().contains(term);
    }
    

@PostMapping("/foods/{id}/availability")
public String updateFoodAvailability(
        @PathVariable Long id,
        @RequestParam boolean available,
        RedirectAttributes flash) {

    FoodItem food = foodRepository.findById(id).orElse(null);

    if (food == null) {
        flash.addFlashAttribute(
                "errorMessage", "Food item not found.");
        return "redirect:/admin/foods";
    }

    food.setAvailable(available);
    foodRepository.save(food);

    flash.addFlashAttribute(
            "successMessage",
            food.getName() + " is now "
                    + (available ? "available." : "unavailable."));

    return "redirect:/admin/foods";
}

@GetMapping("/orders/today")
public String todaysOrders(Model model) {

    java.time.LocalDate today = java.time.LocalDate.now();

    List<MealOrder> orders = orderRepository
            .findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
            .stream()
            .filter(order -> order.getCreatedAt() != null
                    && order.getCreatedAt().toLocalDate().equals(today))
            .toList();

    model.addAttribute("orders", orders);
    model.addAttribute("statusFilter", "ALL");
    model.addAttribute("q", "");
    model.addAttribute("statuses", ORDER_STATUSES);
    model.addAttribute("active", "orders");
    model.addAttribute("todayOnly", true);

    return "admin/orders";
}




}
