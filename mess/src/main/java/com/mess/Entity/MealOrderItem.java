
package com.mess.Entity;

import jakarta.persistence.*;

@Entity
@Table(name = "meal_order_items")
public class MealOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long foodId;

    @Column(nullable = false)
    private String name;

    private double price;
    private int quantity;
    private String imageUrl;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private MealOrder mealOrder;

    public Long getId() { return id; }

    public Long getFoodId() { return foodId; }
    public void setFoodId(Long foodId) { this.foodId = foodId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public MealOrder getMealOrder() { return mealOrder; }
    public void setMealOrder(MealOrder mealOrder) {
        this.mealOrder = mealOrder;
    }
}
