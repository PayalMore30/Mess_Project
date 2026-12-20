package com.mess.Service;

import com.mess.Entity.MealOrder;
import com.mess.Entity.MealOrderItem;
import com.mess.Entity.Subscription;
import com.mess.Repository.MealOrderRepository;
import com.mess.Repository.SubscriptionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.temporal.WeekFields;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final MealOrderRepository mealOrderRepository;
    private final SubscriptionRepository subscriptionRepository;

    public ReportService(
            MealOrderRepository mealOrderRepository,
            SubscriptionRepository subscriptionRepository) {
        this.mealOrderRepository = mealOrderRepository;
        this.subscriptionRepository = subscriptionRepository;
    }

    // =========================================================
    // MAIN REPORT GENERATION
    // =========================================================

    public ReportSummary generateReport(LocalDate from, LocalDate to) {

        if (from == null || to == null) {
            throw new IllegalArgumentException(
                    "Start and end dates are required.");
        }

        if (from.isAfter(to)) {
            throw new IllegalArgumentException(
                    "From date cannot be later than To date.");
        }

        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();

        List<MealOrder> orders = mealOrderRepository.findAll()
                .stream()
                .filter(o -> o.getCreatedAt() != null)
                .filter(o -> !o.getCreatedAt().isBefore(start)
                        && o.getCreatedAt().isBefore(end))
                .sorted(Comparator.comparing(
                        MealOrder::getCreatedAt).reversed())
                .collect(Collectors.toList());

        List<Subscription> subscriptions = subscriptionRepository.findAll()
                .stream()
                .filter(s -> s.getCreatedAt() != null)
                .filter(s -> !s.getCreatedAt().isBefore(start)
                        && s.getCreatedAt().isBefore(end))
                .sorted(Comparator.comparing(
                        Subscription::getCreatedAt).reversed())
                .collect(Collectors.toList());

        // Expiring subscriptions are selected using their END DATE,
        // not their creation date.
        List<Subscription> expiringSubscriptions =
                subscriptionRepository.findAll()
                        .stream()
                        .filter(s -> parseDate(s.getEndDate()) != null)
                        .filter(s -> {
                            LocalDate expiryDate = parseDate(s.getEndDate());
                            return !expiryDate.isBefore(from)
                                    && !expiryDate.isAfter(to);
                        })
                        .sorted(Comparator.comparing(
                                s -> parseDate(s.getEndDate())))
                        .collect(Collectors.toList());

        ReportSummary report = new ReportSummary();

        report.setFrom(from);
        report.setTo(to);

        // Existing report data
        report.setOrderDetails(buildOrderDetails(orders));
        report.setSubscriptionRows(buildSubscriptionRows(subscriptions));
        report.setDailyRows(buildDailyRows(orders));
        report.setMonthlyRows(buildMonthlyRows(orders));
        report.setCustomerRows(buildCustomerRows(orders));
        report.setFoodRows(buildFoodRows(orders));

        // New report data
        report.setWeeklyRows(buildWeeklyRows(orders));
        report.setYearlyRows(buildYearlyRows(orders));
        report.setTopSellingFoodRows(buildTopSellingFoodRows(orders));
        report.setCustomerWiseOrderRows(buildOrderDetails(orders));
        report.setPaymentRows(buildPaymentRows(orders, subscriptions));
        report.setPendingPaymentRows(
                buildPendingPaymentRows(orders, subscriptions));
        report.setOrderStatusRows(buildOrderStatusRows(orders));
        report.setExpiringSubscriptionRows(
                buildSubscriptionRows(expiringSubscriptions));
        report.setInactiveSubscriptionRows(
                buildInactiveSubscriptionRows(subscriptions));

        // Order summary
        int totalOrders = orders.size();
        int cancelledOrders = countStatus(orders, "CANCELLED");
        int deliveredOrders = countStatus(orders, "DELIVERED");

        report.setTotalOrders(totalOrders);
        report.setCancelledOrders(cancelledOrders);
        report.setDeliveredOrders(deliveredOrders);
        report.setPendingOrders(
                totalOrders - cancelledOrders - deliveredOrders);

        // Sales summary
        BigDecimal foodSales = BigDecimal.ZERO;
        BigDecimal deliveryCharges = BigDecimal.ZERO;
        BigDecimal orderValue = BigDecimal.ZERO;
        BigDecimal receivedOrderPayment = BigDecimal.ZERO;
        BigDecimal pendingOrderPayment = BigDecimal.ZERO;

        for (MealOrder order : orders) {

            if (isStatus(order.getOrderStatus(), "CANCELLED")) {
                continue;
            }

            foodSales = foodSales.add(decimal(order.getSubtotal()));
            deliveryCharges = deliveryCharges.add(
                    decimal(order.getDeliveryCharge()));
            orderValue = orderValue.add(decimal(order.getTotalAmount()));

            if (isStatus(order.getPaymentStatus(), "PAID")) {
                receivedOrderPayment = receivedOrderPayment.add(
                        decimal(order.getTotalAmount()));
            } else {
                pendingOrderPayment = pendingOrderPayment.add(
                        decimal(order.getTotalAmount()));
            }
        }

        report.setTotalFoodSales(foodSales.doubleValue());
        report.setTotalDeliveryCharges(deliveryCharges.doubleValue());
        report.setTotalOrderValue(orderValue.doubleValue());
        report.setReceivedOrderPayment(
                receivedOrderPayment.doubleValue());
        report.setPendingOrderPayment(
                pendingOrderPayment.doubleValue());

        // Subscription summary
        report.setTotalSubscriptions(subscriptions.size());
        report.setActiveSubscriptions(
                countSubscriptionStatus(subscriptions, "ACTIVE"));
        report.setPendingSubscriptions(
                countSubscriptionStatus(subscriptions, "PENDING"));
        report.setExpiredSubscriptions(
                countSubscriptionStatus(subscriptions, "EXPIRED"));
        report.setCancelledSubscriptions(
                countSubscriptionStatus(subscriptions, "CANCELLED"));

        BigDecimal subscriptionValue = BigDecimal.ZERO;
        BigDecimal receivedSubscriptionPayment = BigDecimal.ZERO;
        BigDecimal pendingSubscriptionPayment = BigDecimal.ZERO;

        for (Subscription subscription : subscriptions) {

            BigDecimal total = decimal(subscription.getTotalPrice());

            if (!isStatus(
                    subscription.getSubscriptionStatus(), "CANCELLED")) {
                subscriptionValue = subscriptionValue.add(total);
            }

            if (isStatus(subscription.getPaymentStatus(), "PAID")) {
                receivedSubscriptionPayment =
                        receivedSubscriptionPayment.add(total);
            } else {
                pendingSubscriptionPayment =
                        pendingSubscriptionPayment.add(total);
            }
        }

        report.setSubscriptionValue(subscriptionValue.doubleValue());
        report.setReceivedSubscriptionPayment(
                receivedSubscriptionPayment.doubleValue());
        report.setPendingSubscriptionPayment(
                pendingSubscriptionPayment.doubleValue());

        report.setTotalExpiringSubscriptions(
                expiringSubscriptions.size());

        return report;
    }

    // =========================================================
    // 1. ORDER DETAILS
    // =========================================================

    private List<OrderDetailRow> buildOrderDetails(
            List<MealOrder> orders) {

        List<OrderDetailRow> result = new ArrayList<>();

        for (MealOrder order : orders) {

            String items = "-";

            if (order.getItems() != null && !order.getItems().isEmpty()) {
                items = order.getItems().stream()
                        .map(item -> safe(item.getName())
                                + " x " + item.getQuantity())
                        .collect(Collectors.joining(", "));
            }

            result.add(new OrderDetailRow(
                    order.getId(),
                    safe(order.getCustomerName()),
                    safe(order.getEmail()),
                    safe(order.getPhone()),
                    order.getCreatedAt(),
                    items,
                    amount(order.getSubtotal()),
                    amount(order.getDeliveryCharge()),
                    amount(order.getTotalAmount()),
                    safe(order.getPaymentMethod()),
                    safe(order.getPaymentStatus()),
                    safe(order.getOrderStatus())
            ));
        }

        return result;
    }

    // =========================================================
    // 2. SUBSCRIPTION DETAILS
    // =========================================================

    private List<SubscriptionRow> buildSubscriptionRows(
            List<Subscription> subscriptions) {

        List<SubscriptionRow> result = new ArrayList<>();

        for (Subscription s : subscriptions) {

            result.add(new SubscriptionRow(
                    safe(s.getSubscriptionCode()),
                    safe(s.getCustomerName()),
                    safe(s.getEmail()),
                    safe(s.getMobile()),
                    s.getCreatedAt(),
                    safe(s.getPlanName()),
                    safe(s.getDuration()),
                    safe(s.getDiet()),
                    safe(s.getDiningType()),
                    dateText(s.getStartDate()),
                    dateText(s.getEndDate()),
                    amount(s.getBasePrice()),
                    amount(s.getDeliveryCharge()),
                    amount(s.getTotalPrice()),
                    safe(s.getPaymentStatus()),
                    safe(s.getSubscriptionStatus())
            ));
        }

        return result;
    }

    // =========================================================
    // 3. DAILY SALES REPORT
    // =========================================================

    private List<DailyRow> buildDailyRows(List<MealOrder> orders) {

        Map<LocalDate, List<MealOrder>> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        o -> o.getCreatedAt().toLocalDate(),
                        TreeMap::new,
                        Collectors.toList()));

        List<DailyRow> result = new ArrayList<>();

        grouped.forEach((date, list) -> {

            List<MealOrder> validOrders = nonCancelledOrders(list);

            BigDecimal food = sum(validOrders,
                    o -> decimal(o.getSubtotal()));

            BigDecimal delivery = sum(validOrders,
                    o -> decimal(o.getDeliveryCharge()));

            BigDecimal total = sum(validOrders,
                    o -> decimal(o.getTotalAmount()));

            result.add(new DailyRow(
                    date,
                    list.size(),
                    food.doubleValue(),
                    delivery.doubleValue(),
                    total.doubleValue()
            ));
        });

        return result;
    }

    // =========================================================
    // 4. WEEKLY SALES REPORT
    // =========================================================

    private List<WeeklyRow> buildWeeklyRows(List<MealOrder> orders) {

        WeekFields weekFields = WeekFields.ISO;

        Map<String, List<MealOrder>> grouped = orders.stream()
                .collect(Collectors.groupingBy(order -> {
                    LocalDate date = order.getCreatedAt().toLocalDate();
                    int week = date.get(weekFields.weekOfWeekBasedYear());
                    int year = date.get(weekFields.weekBasedYear());
                    return year + "-W" + String.format("%02d", week);
                }, TreeMap::new, Collectors.toList()));

        List<WeeklyRow> result = new ArrayList<>();

        grouped.forEach((week, list) -> {

            List<MealOrder> validOrders = nonCancelledOrders(list);

            BigDecimal food = sum(validOrders,
                    o -> decimal(o.getSubtotal()));

            BigDecimal delivery = sum(validOrders,
                    o -> decimal(o.getDeliveryCharge()));

            BigDecimal total = sum(validOrders,
                    o -> decimal(o.getTotalAmount()));

            result.add(new WeeklyRow(
                    week,
                    list.size(),
                    food.doubleValue(),
                    delivery.doubleValue(),
                    total.doubleValue()
            ));
        });

        return result;
    }

    // =========================================================
    // 5. MONTHLY SALES REPORT
    // =========================================================

    private List<MonthlyRow> buildMonthlyRows(List<MealOrder> orders) {

        Map<YearMonth, List<MealOrder>> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        o -> YearMonth.from(o.getCreatedAt()),
                        TreeMap::new,
                        Collectors.toList()));

        List<MonthlyRow> result = new ArrayList<>();

        grouped.forEach((month, list) -> {

            List<MealOrder> validOrders = nonCancelledOrders(list);

            BigDecimal food = sum(validOrders,
                    o -> decimal(o.getSubtotal()));

            BigDecimal delivery = sum(validOrders,
                    o -> decimal(o.getDeliveryCharge()));

            BigDecimal total = sum(validOrders,
                    o -> decimal(o.getTotalAmount()));

            result.add(new MonthlyRow(
                    month.toString(),
                    list.size(),
                    food.doubleValue(),
                    delivery.doubleValue(),
                    total.doubleValue()
            ));
        });

        return result;
    }

    // =========================================================
    // 6. YEARLY SALES REPORT
    // =========================================================

    private List<YearlyRow> buildYearlyRows(List<MealOrder> orders) {

        Map<Year, List<MealOrder>> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        o -> Year.from(o.getCreatedAt()),
                        TreeMap::new,
                        Collectors.toList()));

        List<YearlyRow> result = new ArrayList<>();

        grouped.forEach((year, list) -> {

            List<MealOrder> validOrders = nonCancelledOrders(list);

            BigDecimal food = sum(validOrders,
                    o -> decimal(o.getSubtotal()));

            BigDecimal delivery = sum(validOrders,
                    o -> decimal(o.getDeliveryCharge()));

            BigDecimal total = sum(validOrders,
                    o -> decimal(o.getTotalAmount()));

            result.add(new YearlyRow(
                    year.toString(),
                    list.size(),
                    food.doubleValue(),
                    delivery.doubleValue(),
                    total.doubleValue()
            ));
        });

        return result;
    }

    // =========================================================
    // 7. CUSTOMER REPORT
    // =========================================================

    private List<CustomerRow> buildCustomerRows(
            List<MealOrder> orders) {

        Map<String, List<MealOrder>> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        this::customerKey,
                        LinkedHashMap::new,
                        Collectors.toList()));

        List<CustomerRow> result = new ArrayList<>();

        grouped.values().forEach(list -> {

            MealOrder latest = list.stream()
                    .max(Comparator.comparing(
                            MealOrder::getCreatedAt))
                    .orElseThrow();

            List<MealOrder> validOrders = nonCancelledOrders(list);

            BigDecimal food = sum(validOrders,
                    o -> decimal(o.getSubtotal()));

            BigDecimal delivery = sum(validOrders,
                    o -> decimal(o.getDeliveryCharge()));

            BigDecimal total = sum(validOrders,
                    o -> decimal(o.getTotalAmount()));

            result.add(new CustomerRow(
                    safe(latest.getCustomerName()),
                    safe(latest.getUsername()),
                    safe(latest.getPhone()),
                    list.size(),
                    food.doubleValue(),
                    delivery.doubleValue(),
                    total.doubleValue(),
                    latest.getCreatedAt()
            ));
        });

        result.sort(Comparator.comparing(
                CustomerRow::getLastOrderDateTime,
                Comparator.nullsLast(Comparator.reverseOrder())));

        return result;
    }

    // =========================================================
    // 8. FOOD SALES REPORT
    // =========================================================

    private List<FoodRow> buildFoodRows(List<MealOrder> orders) {

        Map<String, FoodAccumulator> grouped = new TreeMap<>(
                String.CASE_INSENSITIVE_ORDER);

        for (MealOrder order : orders) {

            if (isStatus(order.getOrderStatus(), "CANCELLED")
                    || order.getItems() == null) {
                continue;
            }

            for (MealOrderItem item : order.getItems()) {

                if (item.getQuantity() <= 0) {
                    continue;
                }

                String name = safe(item.getName());

                FoodAccumulator accumulator =
                        grouped.computeIfAbsent(
                                name, k -> new FoodAccumulator());

                accumulator.quantity += item.getQuantity();

                BigDecimal itemRevenue = decimal(item.getPrice())
                        .multiply(BigDecimal.valueOf(item.getQuantity()));

                accumulator.revenue =
                        accumulator.revenue.add(itemRevenue);
            }
        }

        List<FoodRow> result = new ArrayList<>();

        grouped.forEach((name, value) ->
                result.add(new FoodRow(
                        name,
                        value.quantity,
                        value.revenue.doubleValue()
                )));

        result.sort(Comparator.comparingDouble(
                FoodRow::getRevenue).reversed());

        return result;
    }

    // =========================================================
    // 9. TOP-SELLING FOOD REPORT
    // =========================================================

    private List<FoodRow> buildTopSellingFoodRows(
            List<MealOrder> orders) {

        List<FoodRow> result = buildFoodRows(orders);

        result.sort(Comparator.comparingInt(
                FoodRow::getQuantity).reversed());

        return result;
    }

    // =========================================================
    // 10. PAYMENT REPORT
    // =========================================================

    private List<PaymentRow> buildPaymentRows(
            List<MealOrder> orders,
            List<Subscription> subscriptions) {

        List<PaymentRow> result = new ArrayList<>();

        for (MealOrder order : orders) {

            result.add(new PaymentRow(
                    "Order",
                    String.valueOf(order.getId()),
                    safe(order.getCustomerName()),
                    order.getCreatedAt(),
                    safe(order.getPaymentMethod()),
                    safe(order.getPaymentStatus()),
                    amount(order.getTotalAmount())
            ));
        }

        for (Subscription subscription : subscriptions) {

            result.add(new PaymentRow(
                    "Subscription",
                    safe(subscription.getSubscriptionCode()),
                    safe(subscription.getCustomerName()),
                    subscription.getCreatedAt(),
                    "-",
                    safe(subscription.getPaymentStatus()),
                    amount(subscription.getTotalPrice())
            ));
        }

        result.sort(Comparator.comparing(
                PaymentRow::getDate,
                Comparator.nullsLast(Comparator.reverseOrder())));

        return result;
    }

    // =========================================================
    // 11. PENDING PAYMENT REPORT
    // =========================================================

    private List<PaymentRow> buildPendingPaymentRows(
            List<MealOrder> orders,
            List<Subscription> subscriptions) {

        return buildPaymentRows(orders, subscriptions)
                .stream()
                .filter(p -> !isStatus(p.getPaymentStatus(), "PAID"))
                .collect(Collectors.toList());
    }

    // =========================================================
    // 12. ORDER STATUS REPORT
    // =========================================================

    private List<OrderStatusRow> buildOrderStatusRows(
            List<MealOrder> orders) {

        Map<String, List<MealOrder>> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        o -> safe(o.getOrderStatus()).toUpperCase(
                                Locale.ROOT),
                        TreeMap::new,
                        Collectors.toList()));

        List<OrderStatusRow> result = new ArrayList<>();

        grouped.forEach((status, list) -> {

            BigDecimal total = sum(list,
                    o -> decimal(o.getTotalAmount()));

            result.add(new OrderStatusRow(
                    status,
                    list.size(),
                    total.doubleValue()
            ));
        });

        return result;
    }

    // =========================================================
    // 13. EXPIRING SUBSCRIPTION REPORT
    // =========================================================

    // Expiring subscription rows are generated from subscriptions
    // whose end date falls within the selected date range.
    // The rows are populated in generateReport().

    // =========================================================
    // 14. ACTIVE SUBSCRIPTION REPORT
    // =========================================================

    // Active subscriptions are available through:
    // ReportSummary.getActiveSubscriptions()
    // ReportSummary.getSubscriptionRows()

    // =========================================================
    // 15. INACTIVE SUBSCRIPTION REPORT
    // =========================================================

    private List<SubscriptionRow> buildInactiveSubscriptionRows(
            List<Subscription> subscriptions) {

        List<Subscription> inactive = subscriptions.stream()
                .filter(s -> !isStatus(
                        s.getSubscriptionStatus(), "ACTIVE"))
                .collect(Collectors.toList());

        return buildSubscriptionRows(inactive);
    }

    // =========================================================
    // COMMON METHODS
    // =========================================================

    private List<MealOrder> nonCancelledOrders(
            List<MealOrder> orders) {

        return orders.stream()
                .filter(o -> !isStatus(
                        o.getOrderStatus(), "CANCELLED"))
                .collect(Collectors.toList());
    }

    private String customerKey(MealOrder order) {

        if (order.getUsername() != null
                && !order.getUsername().isBlank()) {
            return "USER:" + order.getUsername()
                    .trim().toLowerCase(Locale.ROOT);
        }

        if (order.getEmail() != null
                && !order.getEmail().isBlank()) {
            return "EMAIL:" + order.getEmail()
                    .trim().toLowerCase(Locale.ROOT);
        }

        return "PHONE:" + safe(order.getPhone());
    }

    private BigDecimal sum(
            List<MealOrder> orders,
            Function<MealOrder, BigDecimal> mapper) {

        return orders.stream()
                .map(mapper)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private int countStatus(
            List<MealOrder> orders, String status) {

        return (int) orders.stream()
                .filter(o -> isStatus(o.getOrderStatus(), status))
                .count();
    }

    private int countSubscriptionStatus(
            List<Subscription> subscriptions, String status) {

        return (int) subscriptions.stream()
                .filter(s -> isStatus(
                        s.getSubscriptionStatus(), status))
                .count();
    }

    private boolean isStatus(String actual, String expected) {
        return actual != null
                && actual.trim().equalsIgnoreCase(expected);
    }

    private BigDecimal decimal(Object value) {

        if (value == null) {
            return BigDecimal.ZERO;
        }

        if (value instanceof BigDecimal bd) {
            return bd;
        }

        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }

        return BigDecimal.ZERO;
    }

    private double amount(Object value) {
        return decimal(value).doubleValue();
    }

    private String safe(String value) {
        return value == null || value.isBlank()
                ? "-" : value.trim();
    }

    private String dateText(Object value) {
        return value == null ? "-" : value.toString();
    }

    private LocalDate parseDate(Object value) {
        if (value == null) {
            return null;
        }

        try {
            return LocalDate.parse(value.toString());
        } catch (Exception ex) {
            return null;
        }
    }

    private static class FoodAccumulator {
        int quantity = 0;
        BigDecimal revenue = BigDecimal.ZERO;
    }

    // =========================================================
    // REPORT SUMMARY DTO
    // =========================================================

    public static class ReportSummary {

        private LocalDate from;
        private LocalDate to;

        private int totalOrders;
        private int deliveredOrders;
        private int pendingOrders;
        private int cancelledOrders;

        private double totalFoodSales;
        private double totalDeliveryCharges;
        private double totalOrderValue;
        private double receivedOrderPayment;
        private double pendingOrderPayment;

        private int totalSubscriptions;
        private int activeSubscriptions;
        private int pendingSubscriptions;
        private int expiredSubscriptions;
        private int cancelledSubscriptions;

        private double subscriptionValue;
        private double receivedSubscriptionPayment;
        private double pendingSubscriptionPayment;

        private int totalExpiringSubscriptions;

        private List<OrderDetailRow> orderDetails = new ArrayList<>();
        private List<SubscriptionRow> subscriptionRows = new ArrayList<>();
        private List<DailyRow> dailyRows = new ArrayList<>();
        private List<WeeklyRow> weeklyRows = new ArrayList<>();
        private List<MonthlyRow> monthlyRows = new ArrayList<>();
        private List<YearlyRow> yearlyRows = new ArrayList<>();
        private List<CustomerRow> customerRows = new ArrayList<>();
        private List<FoodRow> foodRows = new ArrayList<>();
        private List<FoodRow> topSellingFoodRows = new ArrayList<>();
        private List<OrderDetailRow> customerWiseOrderRows = new ArrayList<>();
        private List<PaymentRow> paymentRows = new ArrayList<>();
        private List<PaymentRow> pendingPaymentRows = new ArrayList<>();
        private List<OrderStatusRow> orderStatusRows = new ArrayList<>();
        private List<SubscriptionRow> expiringSubscriptionRows = new ArrayList<>();
        private List<SubscriptionRow> inactiveSubscriptionRows = new ArrayList<>();

        public LocalDate getFrom() { return from; }
        public void setFrom(LocalDate v) { from = v; }

        public LocalDate getTo() { return to; }
        public void setTo(LocalDate v) { to = v; }

        public int getTotalOrders() { return totalOrders; }
        public void setTotalOrders(int v) { totalOrders = v; }

        public int getDeliveredOrders() { return deliveredOrders; }
        public void setDeliveredOrders(int v) { deliveredOrders = v; }

        public int getPendingOrders() { return pendingOrders; }
        public void setPendingOrders(int v) { pendingOrders = v; }

        public int getCancelledOrders() { return cancelledOrders; }
        public void setCancelledOrders(int v) { cancelledOrders = v; }

        public double getTotalFoodSales() { return totalFoodSales; }
        public void setTotalFoodSales(double v) { totalFoodSales = v; }

        public double getTotalDeliveryCharges() { return totalDeliveryCharges; }
        public void setTotalDeliveryCharges(double v) { totalDeliveryCharges = v; }

        public double getTotalOrderValue() { return totalOrderValue; }
        public void setTotalOrderValue(double v) { totalOrderValue = v; }

        public double getReceivedOrderPayment() { return receivedOrderPayment; }
        public void setReceivedOrderPayment(double v) { receivedOrderPayment = v; }

        public double getPendingOrderPayment() { return pendingOrderPayment; }
        public void setPendingOrderPayment(double v) { pendingOrderPayment = v; }

        public int getTotalSubscriptions() { return totalSubscriptions; }
        public void setTotalSubscriptions(int v) { totalSubscriptions = v; }

        public int getActiveSubscriptions() { return activeSubscriptions; }
        public void setActiveSubscriptions(int v) { activeSubscriptions = v; }

        public int getPendingSubscriptions() { return pendingSubscriptions; }
        public void setPendingSubscriptions(int v) { pendingSubscriptions = v; }

        public int getExpiredSubscriptions() { return expiredSubscriptions; }
        public void setExpiredSubscriptions(int v) { expiredSubscriptions = v; }

        public int getCancelledSubscriptions() { return cancelledSubscriptions; }
        public void setCancelledSubscriptions(int v) { cancelledSubscriptions = v; }

        public double getSubscriptionValue() { return subscriptionValue; }
        public void setSubscriptionValue(double v) { subscriptionValue = v; }

        public double getReceivedSubscriptionPayment() {
            return receivedSubscriptionPayment;
        }
        public void setReceivedSubscriptionPayment(double v) {
            receivedSubscriptionPayment = v;
        }

        public double getPendingSubscriptionPayment() {
            return pendingSubscriptionPayment;
        }
        public void setPendingSubscriptionPayment(double v) {
            pendingSubscriptionPayment = v;
        }

        public int getTotalExpiringSubscriptions() {
            return totalExpiringSubscriptions;
        }
        public void setTotalExpiringSubscriptions(int v) {
            totalExpiringSubscriptions = v;
        }

        public List<OrderDetailRow> getOrderDetails() { return orderDetails; }
        public void setOrderDetails(List<OrderDetailRow> v) { orderDetails = v; }

        public List<SubscriptionRow> getSubscriptionRows() { return subscriptionRows; }
        public void setSubscriptionRows(List<SubscriptionRow> v) { subscriptionRows = v; }

        public List<DailyRow> getDailyRows() { return dailyRows; }
        public void setDailyRows(List<DailyRow> v) { dailyRows = v; }

        public List<WeeklyRow> getWeeklyRows() { return weeklyRows; }
        public void setWeeklyRows(List<WeeklyRow> v) { weeklyRows = v; }

        public List<MonthlyRow> getMonthlyRows() { return monthlyRows; }
        public void setMonthlyRows(List<MonthlyRow> v) { monthlyRows = v; }

        public List<YearlyRow> getYearlyRows() { return yearlyRows; }
        public void setYearlyRows(List<YearlyRow> v) { yearlyRows = v; }

        public List<CustomerRow> getCustomerRows() { return customerRows; }
        public void setCustomerRows(List<CustomerRow> v) { customerRows = v; }

        public List<FoodRow> getFoodRows() { return foodRows; }
        public void setFoodRows(List<FoodRow> v) { foodRows = v; }

        public List<FoodRow> getTopSellingFoodRows() { return topSellingFoodRows; }
        public void setTopSellingFoodRows(List<FoodRow> v) { topSellingFoodRows = v; }

        public List<OrderDetailRow> getCustomerWiseOrderRows() {
            return customerWiseOrderRows;
        }
        public void setCustomerWiseOrderRows(List<OrderDetailRow> v) {
            customerWiseOrderRows = v;
        }

        public List<PaymentRow> getPaymentRows() { return paymentRows; }
        public void setPaymentRows(List<PaymentRow> v) { paymentRows = v; }

        public List<PaymentRow> getPendingPaymentRows() {
            return pendingPaymentRows;
        }
        public void setPendingPaymentRows(List<PaymentRow> v) {
            pendingPaymentRows = v;
        }

        public List<OrderStatusRow> getOrderStatusRows() {
            return orderStatusRows;
        }
        public void setOrderStatusRows(List<OrderStatusRow> v) {
            orderStatusRows = v;
        }

        public List<SubscriptionRow> getExpiringSubscriptionRows() {
            return expiringSubscriptionRows;
        }
        public void setExpiringSubscriptionRows(List<SubscriptionRow> v) {
            expiringSubscriptionRows = v;
        }

        public List<SubscriptionRow> getInactiveSubscriptionRows() {
            return inactiveSubscriptionRows;
        }
        public void setInactiveSubscriptionRows(List<SubscriptionRow> v) {
            inactiveSubscriptionRows = v;
        }
    }

    // =========================================================
    // ORDER DETAIL ROW
    // =========================================================

    public static class OrderDetailRow {

        private Long orderId;
        private String customerName;
        private String email;
        private String phone;
        private LocalDateTime orderDateTime;
        private String items;
        private double foodSales;
        private double deliveryCharge;
        private double totalAmount;
        private String paymentMethod;
        private String paymentStatus;
        private String orderStatus;

        public OrderDetailRow(
                Long id, String name, String email, String phone,
                LocalDateTime date, String items,
                double food, double delivery, double total,
                String method, String payment, String status) {

            this.orderId = id;
            this.customerName = name;
            this.email = email;
            this.phone = phone;
            this.orderDateTime = date;
            this.items = items;
            this.foodSales = food;
            this.deliveryCharge = delivery;
            this.totalAmount = total;
            this.paymentMethod = method;
            this.paymentStatus = payment;
            this.orderStatus = status;
        }

        public Long getOrderId() { return orderId; }
        public String getCustomerName() { return customerName; }
        public String getEmail() { return email; }
        public String getPhone() { return phone; }
        public LocalDateTime getOrderDateTime() { return orderDateTime; }
        public String getItems() { return items; }
        public double getFoodSales() { return foodSales; }
        public double getDeliveryCharge() { return deliveryCharge; }
        public double getTotalAmount() { return totalAmount; }
        public String getPaymentMethod() { return paymentMethod; }
        public String getPaymentStatus() { return paymentStatus; }
        public String getOrderStatus() { return orderStatus; }
    }

    // =========================================================
    // SUBSCRIPTION ROW
    // =========================================================

    public static class SubscriptionRow {

        private String code;
        private String customerName;
        private String email;
        private String mobile;
        private LocalDateTime createdAt;
        private String planName;
        private String duration;
        private String diet;
        private String diningType;
        private String startDate;
        private String endDate;
        private double basePrice;
        private double deliveryCharge;
        private double totalPrice;
        private String paymentStatus;
        private String subscriptionStatus;

        public SubscriptionRow(
                String code, String name, String email,
                String mobile, LocalDateTime createdAt, String plan,
                String duration, String diet, String dining,
                String start, String end, double base,
                double delivery, double total,
                String payment, String status) {

            this.code = code;
            this.customerName = name;
            this.email = email;
            this.mobile = mobile;
            this.createdAt = createdAt;
            this.planName = plan;
            this.duration = duration;
            this.diet = diet;
            this.diningType = dining;
            this.startDate = start;
            this.endDate = end;
            this.basePrice = base;
            this.deliveryCharge = delivery;
            this.totalPrice = total;
            this.paymentStatus = payment;
            this.subscriptionStatus = status;
        }

        public String getCode() { return code; }
        public String getCustomerName() { return customerName; }
        public String getEmail() { return email; }
        public String getMobile() { return mobile; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public String getPlanName() { return planName; }
        public String getDuration() { return duration; }
        public String getDiet() { return diet; }
        public String getDiningType() { return diningType; }
        public String getStartDate() { return startDate; }
        public String getEndDate() { return endDate; }
        public double getBasePrice() { return basePrice; }
        public double getDeliveryCharge() { return deliveryCharge; }
        public double getTotalPrice() { return totalPrice; }
        public String getPaymentStatus() { return paymentStatus; }
        public String getSubscriptionStatus() { return subscriptionStatus; }
    }

    // =========================================================
    // DAILY ROW
    // =========================================================

    public static class DailyRow {

        private LocalDate date;
        private int orders;
        private double revenue;
        private double deliveryCharges;
        private double totalOrderValue;

        public DailyRow(
                LocalDate date, int orders, double revenue,
                double delivery, double total) {
            this.date = date;
            this.orders = orders;
            this.revenue = revenue;
            this.deliveryCharges = delivery;
            this.totalOrderValue = total;
        }

        public LocalDate getDate() { return date; }
        public int getOrders() { return orders; }
        public double getRevenue() { return revenue; }
        public double getDeliveryCharges() { return deliveryCharges; }
        public double getTotalOrderValue() { return totalOrderValue; }
    }

    // =========================================================
    // WEEKLY ROW
    // =========================================================

    public static class WeeklyRow {

        private String week;
        private int orders;
        private double revenue;
        private double deliveryCharges;
        private double totalOrderValue;

        public WeeklyRow(
                String week, int orders, double revenue,
                double delivery, double total) {
            this.week = week;
            this.orders = orders;
            this.revenue = revenue;
            this.deliveryCharges = delivery;
            this.totalOrderValue = total;
        }

        public String getWeek() { return week; }
        public int getOrders() { return orders; }
        public double getRevenue() { return revenue; }
        public double getDeliveryCharges() { return deliveryCharges; }
        public double getTotalOrderValue() { return totalOrderValue; }
    }

    // =========================================================
    // MONTHLY ROW
    // =========================================================

    public static class MonthlyRow {

        private String month;
        private int orders;
        private double revenue;
        private double deliveryCharges;
        private double totalOrderValue;

        public MonthlyRow(
                String month, int orders, double revenue,
                double delivery, double total) {
            this.month = month;
            this.orders = orders;
            this.revenue = revenue;
            this.deliveryCharges = delivery;
            this.totalOrderValue = total;
        }

        public String getMonth() { return month; }
        public int getOrders() { return orders; }
        public double getRevenue() { return revenue; }
        public double getDeliveryCharges() { return deliveryCharges; }
        public double getTotalOrderValue() { return totalOrderValue; }
    }

    // =========================================================
    // YEARLY ROW
    // =========================================================

    public static class YearlyRow {

        private String year;
        private int orders;
        private double revenue;
        private double deliveryCharges;
        private double totalOrderValue;

        public YearlyRow(
                String year, int orders, double revenue,
                double delivery, double total) {
            this.year = year;
            this.orders = orders;
            this.revenue = revenue;
            this.deliveryCharges = delivery;
            this.totalOrderValue = total;
        }

        public String getYear() { return year; }
        public int getOrders() { return orders; }
        public double getRevenue() { return revenue; }
        public double getDeliveryCharges() { return deliveryCharges; }
        public double getTotalOrderValue() { return totalOrderValue; }
    }

    // =========================================================
    // CUSTOMER ROW
    // =========================================================

    public static class CustomerRow {

        private String name;
        private String username;
        private String phone;
        private int orders;
        private double spending;
        private double deliveryCharges;
        private double totalSpent;
        private LocalDateTime lastOrderDateTime;

        public CustomerRow(
                String name, String username, String phone,
                int orders, double spending, double delivery,
                double total, LocalDateTime lastOrderDateTime) {
            this.name = name;
            this.username = username;
            this.phone = phone;
            this.orders = orders;
            this.spending = spending;
            this.deliveryCharges = delivery;
            this.totalSpent = total;
            this.lastOrderDateTime = lastOrderDateTime;
        }

        public String getName() { return name; }
        public String getUsername() { return username; }
        public String getPhone() { return phone; }
        public int getOrders() { return orders; }
        public double getSpending() { return spending; }
        public double getDeliveryCharges() { return deliveryCharges; }
        public double getTotalSpent() { return totalSpent; }
        public LocalDateTime getLastOrderDateTime() {
            return lastOrderDateTime;
        }
        public LocalDateTime getLastOrderDate() {
            return lastOrderDateTime;
        }
        public void setLastOrderDate(LocalDateTime date) {
            this.lastOrderDateTime = date;
        }
    }

    // =========================================================
    // FOOD ROW
    // =========================================================

    public static class FoodRow {

        private String name;
        private int quantity;
        private double revenue;

        public FoodRow(String name, int quantity, double revenue) {
            this.name = name;
            this.quantity = quantity;
            this.revenue = revenue;
        }

        public String getName() { return name; }
        public int getQuantity() { return quantity; }
        public double getRevenue() { return revenue; }
    }

    // =========================================================
    // PAYMENT ROW
    // =========================================================

    public static class PaymentRow {

        private String paymentType;
        private String reference;
        private String customerName;
        private LocalDateTime date;
        private String paymentMethod;
        private String paymentStatus;
        private double amount;

        public PaymentRow(
                String type, String reference, String customer,
                LocalDateTime date, String method,
                String status, double amount) {
            this.paymentType = type;
            this.reference = reference;
            this.customerName = customer;
            this.date = date;
            this.paymentMethod = method;
            this.paymentStatus = status;
            this.amount = amount;
        }

        public String getPaymentType() { return paymentType; }
        public String getReference() { return reference; }
        public String getCustomerName() { return customerName; }
        public LocalDateTime getDate() { return date; }
        public String getPaymentMethod() { return paymentMethod; }
        public String getPaymentStatus() { return paymentStatus; }
        public double getAmount() { return amount; }
    }

    // =========================================================
    // ORDER STATUS ROW
    // =========================================================

    public static class OrderStatusRow {

        private String status;
        private int orders;
        private double totalAmount;

        public OrderStatusRow(
                String status, int orders, double totalAmount) {
            this.status = status;
            this.orders = orders;
            this.totalAmount = totalAmount;
        }

        public String getStatus() { return status; }
        public int getOrders() { return orders; }
        public double getTotalAmount() { return totalAmount; }
    }
}