
package com.mess.Controller;

import com.mess.Service.ReportService;
import java.io.IOException;
import com.mess.Service.ReportService.ReportSummary;
import com.mess.Service.ReportService.DailyRow;
import com.mess.Service.ReportService.MonthlyRow;
import com.mess.Service.ReportService.CustomerRow;
import com.mess.Service.ReportService.FoodRow;
import com.mess.Service.ReportService.OrderDetailRow;

import com.mess.Entity.Subscription;
import com.mess.Repository.SubscriptionRepository;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/reports")
public class ReportController {

    private final ReportService reportService;
    private final SubscriptionRepository subscriptionRepository;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy");

    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy hh:mm a");

    private static final float MARGIN = 42f;

    private static final float[] NAVY = {0.07f, 0.13f, 0.24f};
    private static final float[] ROYAL_NAVY = {0.12f, 0.21f, 0.36f};
    private static final float[] ORANGE = {1.00f, 107f / 255f, 53f / 255f};
    private static final float[] GOLD = {0.98f, 0.78f, 0.35f};
    private static final float[] LIGHT_BG = {0.96f, 0.97f, 0.99f};
    private static final float[] BORDER = {0.83f, 0.86f, 0.90f};
    private static final float[] TEXT = {0.14f, 0.18f, 0.25f};
    private static final float[] MUTED = {0.36f, 0.42f, 0.50f};

    public ReportController(
            ReportService reportService,
            SubscriptionRepository subscriptionRepository) {

        this.reportService = reportService;
        this.subscriptionRepository = subscriptionRepository;
    }

    // =========================================================
    // DASHBOARD
    // =========================================================

    @GetMapping
    public String reports(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,

            Model model) {

        LocalDate[] dates = resolveDates(from, to);

        ReportSummary report =
                reportService.generateReport(dates[0], dates[1]);

        LocalDateTime start = dates[0].atStartOfDay();
        LocalDateTime end = dates[1].plusDays(1).atStartOfDay();

        List<Subscription> subscriptions =
                subscriptionRepository
                        .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDesc(
                                start, end);

        model.addAttribute("report", report);
        model.addAttribute("subscriptions", subscriptions);
        model.addAttribute("from", dates[0]);
        model.addAttribute("to", dates[1]);
        model.addAttribute("active", "reports");

        return "admin/reports";
    }

    // =========================================================
    // DATE HANDLING
    // =========================================================

    private LocalDate[] resolveDates(LocalDate from, LocalDate to) {

        if (to == null) {
            to = LocalDate.now();
        }

        if (from == null) {
            from = to.withDayOfMonth(1);
        }

        if (from.isAfter(to)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date.");
        }

        return new LocalDate[]{from, to};
    }

    private ReportSummary getReport(LocalDate from, LocalDate to) {

        LocalDate[] dates = resolveDates(from, to);

        return reportService.generateReport(dates[0], dates[1]);
    }

    private List<Subscription> getAllSubscriptions() {
        return subscriptionRepository.findAll();
    }

    // =========================================================
    // REPORT 1 - DAILY SALES
    // =========================================================

    @GetMapping("/daily/pdf")
    public ResponseEntity<byte[]> dailyPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<String[]> rows = new ArrayList<>();

        for (DailyRow row : report.getDailyRows()) {
            rows.add(new String[]{
                    date(row.getDate()),
                    String.valueOf(row.getOrders()),
                    money(row.getRevenue()),
                    money(row.getDeliveryCharges()),
                    money(row.getTotalOrderValue())
            });
        }

        return pdfResponse(
                "Daily Sales Report",
                "Daily sales and order performance",
                report,
                new String[]{
                        "Date", "Total Orders", "Food Sales",
                        "Delivery Charges", "Total Order Value"
                },
                rows,
                "sakshi-mess-daily-sales.pdf"
        );
    }

    // =========================================================
    // REPORT 2 - WEEKLY SALES
    // =========================================================

    @GetMapping("/weekly/pdf")
    public ResponseEntity<byte[]> weeklyPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        Map<String, SalesAggregate> weekly = new TreeMap<>();

        WeekFields weekFields = WeekFields.ISO;

        for (DailyRow row : report.getDailyRows()) {

            LocalDate date = row.getDate();

            int week = date.get(weekFields.weekOfWeekBasedYear());
            int year = date.get(weekFields.weekBasedYear());

            String key = year + "-W" + String.format("%02d", week);

            SalesAggregate aggregate =
                    weekly.computeIfAbsent(key, k -> new SalesAggregate());

            aggregate.orders += row.getOrders();
            aggregate.foodSales += row.getRevenue();
            aggregate.delivery += row.getDeliveryCharges();
            aggregate.total += row.getTotalOrderValue();
        }

        List<String[]> rows = new ArrayList<>();

        weekly.forEach((week, value) ->
                rows.add(new String[]{
                        week,
                        String.valueOf(value.orders),
                        money(value.foodSales),
                        money(value.delivery),
                        money(value.total)
                })
        );

        return pdfResponse(
                "Weekly Sales Report",
                "Weekly order and revenue analysis",
                report,
                new String[]{
                        "Week", "Total Orders", "Food Sales",
                        "Delivery Charges", "Total Revenue"
                },
                rows,
                "sakshi-mess-weekly-sales.pdf"
        );
    }

    // =========================================================
    // REPORT 3 - MONTHLY SALES
    // =========================================================

    @GetMapping("/monthly/pdf")
    public ResponseEntity<byte[]> monthlyPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<String[]> rows = new ArrayList<>();

        for (MonthlyRow row : report.getMonthlyRows()) {
            rows.add(new String[]{
                    safe(row.getMonth()),
                    String.valueOf(row.getOrders()),
                    money(row.getRevenue()),
                    money(row.getDeliveryCharges()),
                    money(row.getTotalOrderValue())
            });
        }

        return pdfResponse(
                "Monthly Sales Report",
                "Monthly sales and revenue analysis",
                report,
                new String[]{
                        "Month", "Total Orders", "Food Sales",
                        "Delivery Charges", "Total Revenue"
                },
                rows,
                "sakshi-mess-monthly-sales.pdf"
        );
    }

    // =========================================================
    // REPORT 4 - YEARLY SALES
    // =========================================================

    @GetMapping("/yearly/pdf")
    public ResponseEntity<byte[]> yearlyPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        Map<Integer, SalesAggregate> yearly = new TreeMap<>();

        for (DailyRow row : report.getDailyRows()) {

            int year = row.getDate().getYear();

            SalesAggregate aggregate =
                    yearly.computeIfAbsent(year, k -> new SalesAggregate());

            aggregate.orders += row.getOrders();
            aggregate.foodSales += row.getRevenue();
            aggregate.delivery += row.getDeliveryCharges();
            aggregate.total += row.getTotalOrderValue();
        }

        List<String[]> rows = new ArrayList<>();

        yearly.forEach((year, value) ->
                rows.add(new String[]{
                        String.valueOf(year),
                        String.valueOf(value.orders),
                        money(value.foodSales),
                        money(value.delivery),
                        money(value.total)
                })
        );

        return pdfResponse(
                "Yearly Sales Report",
                "Year-wise business performance",
                report,
                new String[]{
                        "Year", "Total Orders", "Food Sales",
                        "Delivery Charges", "Total Revenue"
                },
                rows,
                "sakshi-mess-yearly-sales.pdf"
        );
    }

    // =========================================================
    // REPORT 5 - CUSTOM DATE RANGE / ORDER DETAILS
    // =========================================================

    @GetMapping("/custom/pdf")
    public ResponseEntity<byte[]> customDatePdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<String[]> rows = new ArrayList<>();

        for (OrderDetailRow row : report.getOrderDetails()) {
            rows.add(new String[]{
                    String.valueOf(row.getOrderId()),
                    safe(row.getCustomerName()),
                    safe(row.getPhone()),
                    dateTime(row.getOrderDateTime()),
                    safe(row.getItems()),
                    money(row.getFoodSales()),
                    money(row.getDeliveryCharge()),
                    money(row.getTotalAmount()),
                    safe(row.getPaymentStatus()),
                    safe(row.getOrderStatus())
            });
        }

        return pdfResponse(
                "Custom Date Range Report",
                "Detailed orders within the selected date range",
                report,
                new String[]{
                        "Order ID", "Customer", "Phone", "Order Date",
                        "Items", "Food Sales", "Delivery",
                        "Total", "Payment", "Order Status"
                },
                rows,
                "sakshi-mess-custom-date-report.pdf"
        );
    }

    // =========================================================
    // REPORT 6 - CUSTOMER REPORT
    // =========================================================

    @GetMapping("/customers/pdf")
    public ResponseEntity<byte[]> customerPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<String[]> rows = new ArrayList<>();

        for (CustomerRow row : report.getCustomerRows()) {
            rows.add(new String[]{
                    safe(row.getName()),
                    safe(row.getUsername()),
                    safe(row.getPhone()),
                    String.valueOf(row.getOrders()),
                    money(row.getSpending()),
                    money(row.getDeliveryCharges()),
                    money(row.getTotalSpent()),
                    
            });
        }

        return pdfResponse(
                "Customer Report",
                "Customer activity and spending summary",
                report,
                new String[]{
                        "Customer Name", "Username", "Phone",
                        "Orders", "Food Sales", "Delivery",
                        "Total Spent", "Last Order"
                },
                rows,
                "sakshi-mess-customer-report.pdf"
        );
    }

    // =========================================================
    // REPORT 7 - CUSTOMER-WISE ORDER DETAILS
    // =========================================================

    @GetMapping("/customer-orders/pdf")
    public ResponseEntity<byte[]> customerOrdersPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<OrderDetailRow> orders =
                new ArrayList<>(report.getOrderDetails());

        orders.sort(
                Comparator.comparing(
                        OrderDetailRow::getCustomerName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
                )
        );

        List<String[]> rows = new ArrayList<>();

        for (OrderDetailRow row : orders) {
            rows.add(new String[]{
                    safe(row.getCustomerName()),
                    String.valueOf(row.getOrderId()),
                    dateTime(row.getOrderDateTime()),
                    safe(row.getItems()),
                    money(row.getTotalAmount()),
                    safe(row.getPaymentStatus()),
                    safe(row.getOrderStatus())
            });
        }

        return pdfResponse(
                "Customer-wise Order Report",
                "Orders grouped by customer",
                report,
                new String[]{
                        "Customer", "Order ID", "Order Date",
                        "Items", "Order Amount", "Payment", "Status"
                },
                rows,
                "sakshi-mess-customer-wise-orders.pdf"
        );
    }

    // =========================================================
    // REPORT 8 - FOOD SALES
    // =========================================================

    @GetMapping("/foods/pdf")
    public ResponseEntity<byte[]> foodPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<String[]> rows = new ArrayList<>();

        for (FoodRow row : report.getFoodRows()) {
            rows.add(new String[]{
                    safe(row.getName()),
                    String.valueOf(row.getQuantity()),
                    money(row.getRevenue())
            });
        }

        return pdfResponse(
                "Food Sales Report",
                "Food item quantity and revenue analysis",
                report,
                new String[]{"Food Item", "Quantity Sold", "Total Sales"},
                rows,
                "sakshi-mess-food-sales.pdf"
        );
    }

    // =========================================================
    // REPORT 9 - TOP SELLING FOOD
    // =========================================================

    @GetMapping("/top-foods/pdf")
    public ResponseEntity<byte[]> topFoodsPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<FoodRow> foods = new ArrayList<>(report.getFoodRows());

        foods.sort(
                Comparator.comparingInt(FoodRow::getQuantity).reversed()
        );

        List<String[]> rows = new ArrayList<>();

        int rank = 1;

        for (FoodRow row : foods) {
            rows.add(new String[]{
                    String.valueOf(rank++),
                    safe(row.getName()),
                    String.valueOf(row.getQuantity()),
                    money(row.getRevenue())
            });
        }

        return pdfResponse(
                "Top-Selling Food Report",
                "Food items ranked by quantity sold",
                report,
                new String[]{
                        "Rank", "Food Item", "Quantity Sold", "Revenue"
                },
                rows,
                "sakshi-mess-top-selling-food.pdf"
        );
    }

    // =========================================================
    // REPORT 10 - PAYMENT REPORT
    // =========================================================

    @GetMapping("/payments/pdf")
    public ResponseEntity<byte[]> paymentPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<String[]> rows = new ArrayList<>();

        for (OrderDetailRow row : report.getOrderDetails()) {
            rows.add(new String[]{
                    String.valueOf(row.getOrderId()),
                    safe(row.getCustomerName()),
                    dateTime(row.getOrderDateTime()),
                    safe(row.getPaymentMethod()),
                    safe(row.getPaymentStatus()),
                    money(row.getTotalAmount())
            });
        }

        return pdfResponse(
                "Payment Report",
                "Recorded order payment transactions",
                report,
                new String[]{
                        "Order ID", "Customer", "Date",
                        "Payment Method", "Payment Status", "Amount"
                },
                rows,
                "sakshi-mess-payment-report.pdf"
        );
    }

    // =========================================================
    // REPORT 11 - PENDING PAYMENTS
    // =========================================================

    @GetMapping("/pending-payments/pdf")
    public ResponseEntity<byte[]> pendingPaymentPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        List<String[]> rows = new ArrayList<>();

        for (OrderDetailRow row : report.getOrderDetails()) {

            String status = safe(row.getPaymentStatus());

            if (!isPaid(status)) {
                rows.add(new String[]{
                        String.valueOf(row.getOrderId()),
                        safe(row.getCustomerName()),
                        safe(row.getPhone()),
                        dateTime(row.getOrderDateTime()),
                        safe(row.getPaymentMethod()),
                        status,
                        money(row.getTotalAmount())
                });
            }
        }

        return pdfResponse(
                "Pending Payment Report",
                "Orders with unpaid or pending payment status",
                report,
                new String[]{
                        "Order ID", "Customer", "Phone", "Order Date",
                        "Payment Method", "Payment Status", "Pending Amount"
                },
                rows,
                "sakshi-mess-pending-payments.pdf"
        );
    }

    // =========================================================
    // REPORT 12 - SUBSCRIPTION REPORT
    // =========================================================


@GetMapping("/subscriptions/pdf")
public void exportSubscriptionsPdf(
        @RequestParam("from") LocalDate from,
        @RequestParam("to") LocalDate to,
        jakarta.servlet.http.HttpServletResponse response) throws IOException {

    if (from == null || to == null || from.isAfter(to)) {
        throw new IllegalArgumentException("Please select a valid date range.");
    }

    var report = reportService.generateReport(from, to);
    var subscriptions = report.getSubscriptionRows();

    response.setContentType("application/pdf");
    response.setHeader(
            "Content-Disposition",
            "attachment; filename=sakshi-mess-subscription-report.pdf"
    );

    try (PDDocument document = new PDDocument()) {

        PDType1Font regular =
                new PDType1Font(Standard14Fonts.FontName.HELVETICA);

        PDType1Font bold =
                new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

        float[] widths = {
                72, 82, 112, 58, 78,
                52, 90, 68, 78, 88
        };

        List<String> headers = Arrays.asList(
                "Subscription Code",
                "Customer",
                "Email",
                "Mobile",
                "Plan",
                "Duration",
                "Created Date",
                "Total Price",
                "Payment Status",
                "Subscription Status"
        );

        List<List<String>> data = new ArrayList<>();

        for (var sub : subscriptions) {
            data.add(Arrays.asList(
                    pdfValue(sub.getCode()),
                    pdfValue(sub.getCustomerName()),
                    pdfValue(sub.getEmail()),
                    pdfValue(sub.getMobile()),
                    pdfValue(sub.getPlanName()),
                    pdfValue(sub.getDuration()),
                    pdfDateTime(sub.getCreatedAt()),
                    pdfMoney(sub.getTotalPrice()),
                    pdfValue(sub.getPaymentStatus()),
                    pdfValue(sub.getSubscriptionStatus())
            ));
        }


     // A4 PORTRAIT PAGE
     float pageWidth = PDRectangle.A4.getWidth();
     float pageHeight = PDRectangle.A4.getHeight();

     float left = 28f;
     float tableWidth = pageWidth - (2 * left);

     // Original column widths total = 778.
     // Scale all columns to fit A4 Portrait width.
     float originalTableWidth = 778f;
     float scale = tableWidth / originalTableWidth;

     for (int i = 0; i < widths.length; i++) {
         widths[i] = widths[i] * scale;
     }

     PDPage page = new PDPage(PDRectangle.A4);
     document.addPage(page);


        float y = drawSubscriptionFirstHeader(
                document, page, bold, regular,
                from, to, data.size(),
                report.getTotalOrders(),
                report.getTotalFoodSales(),
                report.getTotalDeliveryCharges(),
                report.getTotalOrderValue()
        );

        y = drawSubscriptionTableHeader(
                document, page, bold, headers,
                left, y, widths
        );

        for (List<String> row : data) {

            List<List<String>> wrappedCells = new ArrayList<>();
            int maxLines = 1;

            for (int i = 0; i < row.size(); i++) {
                List<String> lines = wrapSubscriptionText(
                        row.get(i),
                        regular,
                        6.5f,
                        widths[i] - 8
                );

                wrappedCells.add(lines);
                maxLines = Math.max(maxLines, lines.size());
            }

            float rowHeight = Math.max(23, maxLines * 8 + 9);

            // Start a new page when the current page has no space.
            if (y - rowHeight < 38) {

                drawSubscriptionFooter(
                        document, page, regular, bold,
                        document.getNumberOfPages()
                );

                page = new PDPage(
                        new PDRectangle(pageWidth, pageHeight)
                );

                document.addPage(page);

                y = drawSubscriptionContinuationHeader(
                        document, page, bold, regular, from, to
                );

                y = drawSubscriptionTableHeader(
                        document, page, bold, headers,
                        left, y, widths
                );
            }

            float x = left;

            try (PDPageContentStream cs =
                         new PDPageContentStream(document, page)) {

                for (int i = 0; i < row.size(); i++) {

                    cs.setStrokingColor(0.88f, 0.90f, 0.93f);
                    cs.setLineWidth(0.45f);
                    cs.addRect(x, y - rowHeight, widths[i], rowHeight);
                    cs.stroke();

                    List<String> lines = wrappedCells.get(i);

                    cs.setNonStrokingColor(0.20f, 0.25f, 0.32f);
                    cs.beginText();
                    cs.setFont(regular, 6.5f);
                    cs.newLineAtOffset(x + 4, y - 12);

                    for (int line = 0; line < lines.size(); line++) {
                        if (line > 0) {
                            cs.newLineAtOffset(0, -8);
                        }
                        cs.showText(lines.get(line));
                    }

                    cs.endText();

                    x += widths[i];
                }
            }

            y -= rowHeight;
        }

        drawSubscriptionFooter(
                document, page, regular, bold,
                document.getNumberOfPages()
        );

        document.save(response.getOutputStream());
    }
}

    // =========================================================
    // REPORT 13 - EXPIRING SUBSCRIPTIONS
    // =========================================================

    @GetMapping("/expiring-subscriptions/pdf")
    public ResponseEntity<byte[]> expiringSubscriptionPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        LocalDate[] dates = resolveDates(from, to);

        LocalDate today = LocalDate.now();
        LocalDate expiryLimit = today.plusDays(30);

        List<Subscription> subscriptions = getAllSubscriptions();

        List<String[]> rows = new ArrayList<>();

        for (Subscription s : subscriptions) {

            if (s.getEndDate() == null) {
                continue;
            }

            LocalDate endDate = s.getEndDate();

            if (!endDate.isBefore(today) && !endDate.isAfter(expiryLimit)) {
                rows.add(subscriptionRow(s));
            }
        }

        ReportSummary report =
                reportService.generateReport(dates[0], dates[1]);

        return pdfResponse(
                "Expiring Subscription Report",
                "Subscriptions ending within the next 30 days",
                report,
                subscriptionHeaders(),
                rows,
                "sakshi-mess-expiring-subscriptions.pdf"
        );
    }

    // =========================================================
    // REPORT 14 - ACTIVE / INACTIVE SUBSCRIPTIONS
    // =========================================================

    @GetMapping("/subscription-status/pdf")
    public ResponseEntity<byte[]> subscriptionStatusPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        LocalDate[] dates = resolveDates(from, to);

        List<Subscription> subscriptions = getAllSubscriptions();

        List<String[]> rows = new ArrayList<>();

        for (Subscription s : subscriptions) {
            rows.add(new String[]{
                    safe(s.getSubscriptionCode()),
                    safe(s.getCustomerName()),
                    safe(s.getMobile()),
                    safe(s.getPlanName()),
                    safe(s.getDuration()),
                    date(s.getStartDate()),
                    date(s.getEndDate()),
                    safe(s.getSubscriptionStatus()),
                    safe(s.getPaymentStatus())
            });
        }

        ReportSummary report =
                reportService.generateReport(dates[0], dates[1]);

        return pdfResponse(
                "Active and Inactive Subscription Report",
                "Current subscription status overview",
                report,
                new String[]{
                        "Subscription ID", "Customer", "Mobile",
                        "Plan", "Duration", "Start Date", "End Date",
                        "Subscription Status", "Payment Status"
                },
                rows,
                "sakshi-mess-subscription-status.pdf"
        );
    }

    // =========================================================
    // REPORT 15 - ORDER STATUS
    // =========================================================

    @GetMapping("/order-status/pdf")
    public ResponseEntity<byte[]> orderStatusPdf(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        Map<String, Integer> statusCounts = new TreeMap<>();

        for (OrderDetailRow row : report.getOrderDetails()) {

            String status = safe(row.getOrderStatus());

            statusCounts.merge(status, 1, Integer::sum);
        }

        List<String[]> rows = new ArrayList<>();

        statusCounts.forEach((status, count) ->
                rows.add(new String[]{
                        status,
                        String.valueOf(count)
                })
        );

        return pdfResponse(
                "Order Status Report",
                "Order distribution by current status",
                report,
                new String[]{"Order Status", "Number of Orders"},
                rows,
                "sakshi-mess-order-status.pdf"
        );
    }

    // =========================================================
    // COMMON SUBSCRIPTION METHODS
    // =========================================================

    private String[] subscriptionHeaders() {
        return new String[]{
                "Subscription ID",
                "Customer",
                "Email",
                "Mobile",
                "Plan",
                "Duration",
                "Created Date",
                "Total Price",
                "Payment Status",
                "Subscription Status"
        };
    }

    private String[] subscriptionRow(Subscription s) {

        return new String[]{
                safe(s.getSubscriptionCode()),
                safe(s.getCustomerName()),
                safe(s.getEmail()),
                safe(s.getMobile()),
                safe(s.getPlanName()),
                safe(s.getDuration()),
                dateTime(s.getCreatedAt()),
                money(s.getTotalPrice()),
                safe(s.getPaymentStatus()),
                safe(s.getSubscriptionStatus())
        };
    }

    // =========================================================
    // PDF RESPONSE
    // =========================================================

    private ResponseEntity<byte[]> pdfResponse(
            String title,
            String description,
            ReportSummary report,
            String[] headers,
            List<String[]> rows,
            String filename) throws Exception {

        byte[] pdf = createDocumentPdf(
                title, description, report, headers, rows
        );

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\""
                )
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    // =========================================================
    // PROFESSIONAL A4 PDF DOCUMENT
    // =========================================================


private byte[] createDocumentPdf(
        String title,
        String description,
        ReportSummary report,
        String[] headers,
        List<String[]> rows) throws Exception {

    try (PDDocument document = new PDDocument();
         ByteArrayOutputStream output = new ByteArrayOutputStream()) {

        PDType1Font regular = new PDType1Font(
                Standard14Fonts.FontName.HELVETICA
        );

        PDType1Font bold = new PDType1Font(
                Standard14Fonts.FontName.HELVETICA_BOLD
        );

        PDType1Font italic = new PDType1Font(
                Standard14Fonts.FontName.HELVETICA_OBLIQUE
        );

        // A4 PORTRAIT

     // Force A4 PORTRAIT orientation
     PDRectangle portraitPage = PDRectangle.A4;

     float pageWidth = portraitPage.getWidth();   // 595 points
     float pageHeight = portraitPage.getHeight(); // 842 points

     float tableWidth = pageWidth - (2 * MARGIN);

     float headerHeight = 28f;
     float rowHeight = 27f;

     float[] columnWidths =
             calculateColumnWidths(headers, tableWidth);

     int rowIndex = 0;
     int pageNumber = 0;


        do {
        	PDPage page = new PDPage(PDRectangle.A4);
        	document.addPage(page);
            pageNumber++;

            try (PDPageContentStream cs =
                         new PDPageContentStream(document, page)) {

                float y;

                if (pageNumber == 1) {
                    y = drawFirstPageHeader(
                            cs, bold, regular, title, description,
                            report, rows.size(), pageWidth, pageHeight
                    );

                    y = drawSummarySection(
                            cs, bold, regular, report,
                            MARGIN, y, tableWidth
                    );

                } else {
                    y = drawContinuationHeader(
                            cs, bold, regular, title, report,
                            pageWidth, pageHeight
                    );
                }

                drawTableHeader(
                        cs, bold, headers, MARGIN, y,
                        columnWidths, headerHeight
                );

                y -= headerHeight;

                int rowsOnPage = 0;

                // Keep footer area clear
                float bottomLimit = MARGIN + 25f;

                while (rowIndex < rows.size()
                        && y - rowHeight >= bottomLimit) {

                    drawTableRow(
                            cs, regular, bold,
                            headers,
                            rows.get(rowIndex),
                            MARGIN, y,
                            columnWidths,
                            rowHeight,
                            rowsOnPage % 2 == 1
                    );

                    y -= rowHeight;
                    rowIndex++;
                    rowsOnPage++;
                }

                if (rows.isEmpty()) {
                    drawEmptyMessage(
                            cs, italic, MARGIN, y, tableWidth
                    );
                }

                drawFooter(
                        cs, regular, pageWidth, pageNumber
                );
            }

        } while (rowIndex < rows.size() || pageNumber == 0);

        int totalPages = document.getNumberOfPages();

        for (int i = 0; i < totalPages; i++) {
            PDPage page = document.getPage(i);

            try (PDPageContentStream cs =
                         new PDPageContentStream(
                                 document,
                                 page,
                                 PDPageContentStream.AppendMode.APPEND,
                                 true,
                                 true
                         )) {

                String pageText =
                        "Page " + (i + 1) + " of " + totalPages;

                float textWidth =
                        bold.getStringWidth(pageText) / 1000f * 8f;

                drawText(
                        cs, bold, 8f,
                        pageWidth - MARGIN - textWidth,
                        MARGIN - 17f,
                        pageText,
                        NAVY
                );
            }
        }

        document.getDocumentInformation()
                .setTitle(title + " - Sakshi Mess");

        document.getDocumentInformation()
                .setAuthor("Sakshi Mess Administration");

        document.getDocumentInformation()
                .setSubject("Administrative Business Report");

        document.save(output);

        return output.toByteArray();
    }
}

    // =========================================================
    // FIRST PAGE HEADER - SAKSHI MESS BRANDING
    // =========================================================

    private float drawFirstPageHeader(
            PDPageContentStream cs,
            PDType1Font bold,
            PDType1Font regular,
            String title,
            String description,
            ReportSummary report,
            int totalRecords,
            float pageWidth,
            float pageHeight) throws Exception {

        float bannerHeight = 76f;
        float bannerY = pageHeight - MARGIN - bannerHeight;
        float metaWidth = 205f;

        cs.setNonStrokingColor(0.84f, 0.87f, 0.91f);
        cs.addRect(MARGIN + 2, bannerY - 2,
                pageWidth - 2 * MARGIN, bannerHeight);
        cs.fill();

        cs.setNonStrokingColor(NAVY[0], NAVY[1], NAVY[2]);
        cs.addRect(MARGIN, bannerY,
                pageWidth - 2 * MARGIN, bannerHeight);
        cs.fill();

        cs.setNonStrokingColor(
                ROYAL_NAVY[0], ROYAL_NAVY[1], ROYAL_NAVY[2]
        );

        cs.addRect(
                pageWidth - MARGIN - metaWidth,
                bannerY,
                metaWidth,
                bannerHeight
        );
        cs.fill();

        cs.setNonStrokingColor(ORANGE[0], ORANGE[1], ORANGE[2]);
        cs.addRect(MARGIN, bannerY + bannerHeight - 4f,
                pageWidth - 2 * MARGIN, 4f);
        cs.fill();

        float logoSize = 42f;
        float logoX = MARGIN + 14f;
        float logoY = bannerY + 17f;

        drawBrandLogo(cs, logoX, logoY, logoSize);

        float brandX = logoX + logoSize + 14f;

        drawText(
                cs, bold, 20f,
                brandX, bannerY + 48f,
                "SAKSHI MESS",
                new float[]{1f, 1f, 1f}
        );

        drawText(
                cs, regular, 9.5f,
                brandX, bannerY + 32f,
                "Homemade Meals, Tiffin & Subscription Operations",
                GOLD
        );

        drawText(
                cs, regular, 8.5f,
                brandX, bannerY + 17f,
                "Satara, Maharashtra",
                new float[]{0.84f, 0.88f, 0.95f}
        );

        float metaX = pageWidth - MARGIN - metaWidth + 13f;

        drawText(
                cs, bold, 8.5f,
                metaX, bannerY + 51f,
                "ADMINISTRATIVE REPORT",
                GOLD
        );

        drawText(
                cs, regular, 8.5f,
                metaX, bannerY + 34f,
                "Generated: " + LocalDate.now().format(DATE_FORMAT),
                new float[]{0.95f, 0.97f, 1f}
        );

        drawText(
                cs, regular, 8.5f,
                metaX, bannerY + 18f,
                "Records: " + totalRecords,
                new float[]{0.84f, 0.88f, 0.95f}
        );

        float titleY = bannerY - 29f;

        drawText(
                cs, bold, 16f,
                MARGIN, titleY,
                title.toUpperCase(Locale.ROOT),
                NAVY
        );

        drawText(
                cs, regular, 9f,
                MARGIN, titleY - 17f,
                safe(description),
                MUTED
        );

        String period =
                "REPORTING PERIOD: "
                        + report.getFrom().format(DATE_FORMAT)
                        + "  TO  "
                        + report.getTo().format(DATE_FORMAT);

        float periodWidth =
                bold.getStringWidth(period) / 1000f * 8.5f;

        drawText(
                cs, bold, 8.5f,
                pageWidth - MARGIN - periodWidth,
                titleY - 17f,
                period,
                ORANGE
        );

        return titleY - 39f;
    }

    // =========================================================
    // CONTINUATION PAGE HEADER
    // =========================================================

    private float drawContinuationHeader(
            PDPageContentStream cs,
            PDType1Font bold,
            PDType1Font regular,
            String title,
            ReportSummary report,
            float pageWidth,
            float pageHeight) throws Exception {

        float y = pageHeight - MARGIN - 27f;

        cs.setNonStrokingColor(NAVY[0], NAVY[1], NAVY[2]);
        cs.addRect(MARGIN, y, pageWidth - 2 * MARGIN, 27f);
        cs.fill();

        cs.setNonStrokingColor(ORANGE[0], ORANGE[1], ORANGE[2]);
        cs.addRect(MARGIN, y, 5f, 27f);
        cs.fill();

        drawText(
                cs, bold, 10f,
                MARGIN + 13f, y + 9f,
                "SAKSHI MESS  |  " + title.toUpperCase(Locale.ROOT),
                new float[]{1f, 1f, 1f}
        );

        String period =
                report.getFrom().format(DATE_FORMAT)
                        + " - "
                        + report.getTo().format(DATE_FORMAT);

        float width =
                regular.getStringWidth(period) / 1000f * 8f;

        drawText(
                cs, regular, 8f,
                pageWidth - MARGIN - width - 10f,
                y + 9f,
                period,
                GOLD
        );

        return y - 16f;
    }

    // =========================================================
    // SUMMARY SECTION
    // =========================================================

    private float drawSummarySection(
            PDPageContentStream cs,
            PDType1Font bold,
            PDType1Font regular,
            ReportSummary report,
            float x,
            float y,
            float width) throws Exception {

        float cardHeight = 43f;
        float gap = 10f;
        float cardWidth = (width - 3 * gap) / 4f;

        String[] labels = {
                "TOTAL ORDERS",
                "FOOD SALES",
                "DELIVERY CHARGES",
                "TOTAL ORDER VALUE"
        };

        String[] values = {
                String.valueOf(report.getTotalOrders()),
                money(report.getTotalFoodSales()),
                money(report.getTotalDeliveryCharges()),
                money(report.getTotalOrderValue())
        };

        for (int i = 0; i < 4; i++) {

            float cardX = x + i * (cardWidth + gap);

            cs.setNonStrokingColor(LIGHT_BG[0], LIGHT_BG[1], LIGHT_BG[2]);
            cs.addRect(cardX, y - cardHeight, cardWidth, cardHeight);
            cs.fill();

            cs.setStrokingColor(BORDER[0], BORDER[1], BORDER[2]);
            cs.setLineWidth(0.7f);
            cs.addRect(cardX, y - cardHeight, cardWidth, cardHeight);
            cs.stroke();

            cs.setNonStrokingColor(
                    i == 3 ? ORANGE[0] : NAVY[0],
                    i == 3 ? ORANGE[1] : NAVY[1],
                    i == 3 ? ORANGE[2] : NAVY[2]
            );

            cs.addRect(cardX, y - 3f, cardWidth, 3f);
            cs.fill();

            drawText(
                    cs, bold, 7.5f,
                    cardX + 9f, y - 15f,
                    labels[i],
                    MUTED
            );

            drawText(
                    cs, bold, 11f,
                    cardX + 9f, y - 32f,
                    values[i],
                    i == 3 ? ORANGE : NAVY
            );
        }

        return y - cardHeight - 17f;
    }

    // =========================================================
    // TABLE HEADER
    // =========================================================

    private void drawTableHeader(
            PDPageContentStream cs,
            PDType1Font bold,
            String[] headers,
            float x,
            float y,
            float[] widths,
            float height) throws Exception {

        float currentX = x;
        float bottomY = y - height;

        for (int i = 0; i < headers.length; i++) {

            cs.setNonStrokingColor(NAVY[0], NAVY[1], NAVY[2]);
            cs.addRect(currentX, bottomY, widths[i], height);
            cs.fill();

            cs.setNonStrokingColor(ORANGE[0], ORANGE[1], ORANGE[2]);
            cs.addRect(currentX, bottomY, widths[i], 2.5f);
            cs.fill();

            String value = fitText(
                    safe(headers[i]), bold, 8f, widths[i] - 12f
            );

            float textWidth =
                    bold.getStringWidth(value) / 1000f * 8f;

            float textX =
                    currentX + (widths[i] - textWidth) / 2f;

            drawText(
                    cs, bold, 8f,
                    textX, bottomY + 10f,
                    value,
                    new float[]{1f, 1f, 1f}
            );

            currentX += widths[i];
        }
    }

    // =========================================================
    // TABLE ROW
    // =========================================================

    private void drawTableRow(
            PDPageContentStream cs,
            PDType1Font regular,
            PDType1Font bold,
            String[] headers,
            String[] values,
            float x,
            float y,
            float[] widths,
            float height,
            boolean alternate) throws Exception {

        float currentX = x;
        float bottomY = y - height;

        for (int i = 0; i < widths.length; i++) {

            float[] background = alternate
                    ? new float[]{0.965f, 0.976f, 0.992f}
                    : new float[]{1f, 1f, 1f};

            cs.setNonStrokingColor(
                    background[0], background[1], background[2]
            );

            cs.addRect(currentX, bottomY, widths[i], height);
            cs.fill();

            cs.setStrokingColor(BORDER[0], BORDER[1], BORDER[2]);
            cs.setLineWidth(0.45f);
            cs.addRect(currentX, bottomY, widths[i], height);
            cs.stroke();

            String value =
                    values != null && i < values.length
                            ? safe(values[i])
                            : "-";

            String header =
                    headers != null && i < headers.length
                            ? headers[i].toLowerCase(Locale.ROOT)
                            : "";

            PDType1Font activeFont =
                    (i == 0 || header.contains("total"))
                            ? bold : regular;

            float fontSize = 8f;

            value = fitText(
                    value,
                    activeFont,
                    fontSize,
                    widths[i] - 12f
            );

            float textWidth =
                    activeFont.getStringWidth(value) / 1000f * fontSize;

            float textX = currentX + 6f;

            if (header.contains("amount")
                    || header.contains("sales")
                    || header.contains("revenue")
                    || header.contains("total")
                    || header.contains("quantity")
                    || header.contains("orders")
                    || header.contains("price")
                    || header.contains("delivery")) {

                textX = currentX + widths[i] - textWidth - 6f;
            }

            drawText(
                    cs, activeFont, fontSize,
                    textX, bottomY + 10f,
                    value,
                    TEXT
            );

            currentX += widths[i];
        }
    }

    // =========================================================
    // EMPTY REPORT MESSAGE
    // =========================================================

    private void drawEmptyMessage(
            PDPageContentStream cs,
            PDType1Font italic,
            float x,
            float y,
            float width) throws Exception {

        cs.setNonStrokingColor(LIGHT_BG[0], LIGHT_BG[1], LIGHT_BG[2]);
        cs.addRect(x, y - 42f, width, 42f);
        cs.fill();

        cs.setStrokingColor(BORDER[0], BORDER[1], BORDER[2]);
        cs.addRect(x, y - 42f, width, 42f);
        cs.stroke();

        drawText(
                cs, italic, 10f,
                x + 14f, y - 25f,
                "No records found for the selected reporting period.",
                MUTED
        );
    }

    // =========================================================
    // FOOTER
    // =========================================================

    private void drawFooter(
            PDPageContentStream cs,
            PDType1Font regular,
            float pageWidth,
            int pageNumber) throws Exception {

        float footerY = MARGIN - 16f;

        cs.setStrokingColor(BORDER[0], BORDER[1], BORDER[2]);
        cs.setLineWidth(0.7f);

        cs.moveTo(MARGIN, footerY + 10f);
        cs.lineTo(pageWidth - MARGIN, footerY + 10f);
        cs.stroke();

        drawText(
                cs, regular, 8f,
                MARGIN, footerY,
                "Sakshi Mess Admin Console  |  Confidential Business Report",
                MUTED
        );
    }

    // =========================================================
    // BRAND LOGO
    // =========================================================

    private void drawBrandLogo(
            PDPageContentStream cs,
            float x,
            float y,
            float size) throws Exception {

        cs.setNonStrokingColor(ORANGE[0], ORANGE[1], ORANGE[2]);
        cs.addRect(x, y, size, size);
        cs.fill();

        cs.setStrokingColor(1f, 1f, 1f);
        cs.setLineWidth(1.7f);

        float centerX = x + size / 2f;
        float centerY = y + size / 2f;

        // Fork
        float forkX = centerX - 6f;

        cs.moveTo(forkX, centerY - 10f);
        cs.lineTo(forkX, centerY + 2f);
        cs.stroke();

        cs.moveTo(forkX - 3f, centerY + 10f);
        cs.lineTo(forkX - 3f, centerY + 2f);

        cs.moveTo(forkX, centerY + 10f);
        cs.lineTo(forkX, centerY + 2f);

        cs.moveTo(forkX + 3f, centerY + 10f);
        cs.lineTo(forkX + 3f, centerY + 2f);
        cs.stroke();

        // Knife
        float knifeX = centerX + 6f;

        cs.moveTo(knifeX, centerY - 10f);
        cs.lineTo(knifeX, centerY + 10f);
        cs.stroke();
    }

    // =========================================================
    // PDF TEXT HELPER
    // =========================================================

    private void drawText(
            PDPageContentStream cs,
            PDType1Font font,
            float fontSize,
            float x,
            float y,
            String value,
            float[] color) throws Exception {

        cs.beginText();

        cs.setNonStrokingColor(
                color[0], color[1], color[2]
        );

        cs.setFont(font, fontSize);
        cs.newLineAtOffset(x, y);
        cs.showText(safe(value));
        cs.endText();
    }

    // =========================================================
    // COLUMN WIDTH CALCULATION
    // =========================================================

    private float[] calculateColumnWidths(
            String[] headers,
            float tableWidth) {

        float[] weights = new float[headers.length];

        float totalWeight = 0f;

        for (int i = 0; i < headers.length; i++) {

            String header = headers[i].toLowerCase(Locale.ROOT);

            float weight = 1f;

            if (header.contains("customer")
                    || header.contains("food")
                    || header.contains("items")
                    || header.contains("email")) {
                weight = 1.7f;
            }

            if (header.contains("date")
                    || header.contains("status")
                    || header.contains("payment")) {
                weight = 1.3f;
            }

            if (header.contains("description")) {
                weight = 2f;
            }

            weights[i] = weight;
            totalWeight += weight;
        }

        float[] widths = new float[headers.length];

        for (int i = 0; i < headers.length; i++) {
            widths[i] = (weights[i] / totalWeight) * tableWidth;
        }

        return widths;
    }

    // =========================================================
    // FIT TEXT
    // =========================================================

    private String fitText(
            String value,
            PDType1Font font,
            float fontSize,
            float maxWidth) throws Exception {

        if (value == null || value.isBlank()) {
            return "-";
        }

        if (font.getStringWidth(value) / 1000f * fontSize <= maxWidth) {
            return value;
        }

        String result = value;

        while (result.length() > 3) {

            result = result.substring(0, result.length() - 1);

            String shortened = result + "...";

            if (font.getStringWidth(shortened) / 1000f * fontSize
                    <= maxWidth) {
                return shortened;
            }
        }

        return "...";
    }

    // =========================================================
    // FORMAT HELPERS
    // =========================================================

    private String safe(String value) {

        if (value == null || value.isBlank()) {
            return "-";
        }

        return value.replaceAll("[^\\x20-\\x7E]", "?");
    }

    private String money(double amount) {
        return String.format(Locale.US, "Rs. %.2f", amount);
    }

    private String money(Number amount) {
        return amount == null
                ? "Rs. 0.00"
                : String.format(Locale.US, "Rs. %.2f", amount.doubleValue());
    }

    private String date(LocalDate value) {
        return value == null ? "-" : value.format(DATE_FORMAT);
    }

    private String dateTime(LocalDateTime value) {
        return value == null ? "-" : value.format(DATE_TIME_FORMAT);
    }

    private boolean isPaid(String status) {

        if (status == null) {
            return false;
        }

        String normalized = status.trim().toUpperCase(Locale.ROOT);

        return normalized.equals("PAID")
                || normalized.equals("SUCCESS")
                || normalized.equals("COMPLETED");
    }

    // =========================================================
    // SALES AGGREGATE
    // =========================================================

    private static class SalesAggregate {

        private int orders;
        private double foodSales;
        private double delivery;
        private double total;
    }

    // =========================================================
    // EXCEL EXPORT
    // =========================================================

    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to) throws Exception {

        ReportSummary report = getReport(from, to);

        byte[] excel = createExcel(report);

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=sakshi-mess-reports.xlsx"
                )
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                ))
                .body(excel);
    }

    private byte[] createExcel(ReportSummary report) throws Exception {

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            CellStyle titleStyle = workbook.createCellStyle();

            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleStyle.setFont(titleFont);

            CellStyle headerStyle = workbook.createCellStyle();

            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(
                    IndexedColors.LIGHT_CORNFLOWER_BLUE.getIndex()
            );
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            Sheet summary = workbook.createSheet("Summary");

            addExcelRow(summary, 0, titleStyle,
                    "SAKSHI MESS - REPORT SUMMARY");

            addExcelRow(summary, 1, null,
                    "From", report.getFrom().toString());

            addExcelRow(summary, 2, null,
                    "To", report.getTo().toString());

            addExcelRow(summary, 3, null,
                    "Total Orders", report.getTotalOrders());

            addExcelRow(summary, 4, null,
                    "Cancelled Orders", report.getCancelledOrders());

            addExcelRow(summary, 5, null,
                    "Delivered Orders", report.getDeliveredOrders());

            addExcelRow(summary, 6, null,
                    "Pending Orders", report.getPendingOrders());

            addExcelRow(summary, 7, null,
                    "Food Sales", report.getTotalFoodSales());

            addExcelRow(summary, 8, null,
                    "Delivery Charges", report.getTotalDeliveryCharges());

            addExcelRow(summary, 9, null,
                    "Total Order Value", report.getTotalOrderValue());

            // Daily
            Sheet daily = workbook.createSheet("Daily Sales");

            addExcelRow(daily, 0, headerStyle,
                    "Date", "Orders", "Food Sales",
                    "Delivery Charges", "Total Order Value");

            int r = 1;

            for (DailyRow row : report.getDailyRows()) {
                addExcelRow(daily, r++, null,
                        row.getDate().toString(),
                        row.getOrders(),
                        row.getRevenue(),
                        row.getDeliveryCharges(),
                        row.getTotalOrderValue());
            }

            // Monthly
            Sheet monthly = workbook.createSheet("Monthly Sales");

            addExcelRow(monthly, 0, headerStyle,
                    "Month", "Orders", "Food Sales",
                    "Delivery Charges", "Total Order Value");

            r = 1;

            for (MonthlyRow row : report.getMonthlyRows()) {
                addExcelRow(monthly, r++, null,
                        row.getMonth(),
                        row.getOrders(),
                        row.getRevenue(),
                        row.getDeliveryCharges(),
                        row.getTotalOrderValue());
            }

            // Customers
            Sheet customers = workbook.createSheet("Customers");

            addExcelRow(customers, 0, headerStyle,
                    "Customer", "Username", "Phone", "Orders",
                    "Food Sales", "Delivery", "Total Spent");

            r = 1;

            for (CustomerRow row : report.getCustomerRows()) {
                addExcelRow(customers, r++, null,
                        row.getName(),
                        row.getUsername(),
                        row.getPhone(),
                        row.getOrders(),
                        row.getSpending(),
                        row.getDeliveryCharges(),
                        row.getTotalSpent());
            }

            // Food
            Sheet foods = workbook.createSheet("Food Sales");

            addExcelRow(foods, 0, headerStyle,
                    "Food Item", "Quantity Sold", "Revenue");

            r = 1;

            for (FoodRow row : report.getFoodRows()) {
                addExcelRow(foods, r++, null,
                        row.getName(),
                        row.getQuantity(),
                        row.getRevenue());
            }

            // Orders
            Sheet orders = workbook.createSheet("Order Details");

            addExcelRow(orders, 0, headerStyle,
                    "Order ID", "Customer", "Phone", "Date",
                    "Items", "Food Sales", "Delivery",
                    "Total", "Payment Method", "Payment Status",
                    "Order Status");

            r = 1;

            for (OrderDetailRow row : report.getOrderDetails()) {
                addExcelRow(orders, r++, null,
                        row.getOrderId(),
                        row.getCustomerName(),
                        row.getPhone(),
                        dateTime(row.getOrderDateTime()),
                        row.getItems(),
                        row.getFoodSales(),
                        row.getDeliveryCharge(),
                        row.getTotalAmount(),
                        row.getPaymentMethod(),
                        row.getPaymentStatus(),
                        row.getOrderStatus());
            }

            // Subscriptions
            Sheet subscriptions = workbook.createSheet("Subscriptions");

            addExcelRow(subscriptions, 0, headerStyle,
                    "Subscription ID", "Customer", "Email",
                    "Mobile", "Plan", "Duration",
                    "Created Date", "Total Price",
                    "Payment Status", "Subscription Status");

            List<Subscription> subscriptionList =
                    subscriptionRepository
                            .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDesc(
                                    report.getFrom().atStartOfDay(),
                                    report.getTo().plusDays(1).atStartOfDay()
                            );

            r = 1;

            for (Subscription s : subscriptionList) {
                addExcelRow(subscriptions, r++, null,
                        s.getSubscriptionCode(),
                        s.getCustomerName(),
                        s.getEmail(),
                        s.getMobile(),
                        s.getPlanName(),
                        s.getDuration(),
                        dateTime(s.getCreatedAt()),
                        s.getTotalPrice(),
                        s.getPaymentStatus(),
                        s.getSubscriptionStatus());
            }

            for (Sheet sheet : workbook) {

                sheet.createFreezePane(0, 1);

                if (sheet.getRow(0) != null) {
                    int columns = sheet.getRow(0).getLastCellNum();

                    for (int i = 0; i < columns; i++) {
                        sheet.autoSizeColumn(i);
                    }
                }
            }

            workbook.write(output);

            return output.toByteArray();
        }
    }

    private void addExcelRow(
            Sheet sheet,
            int rowNumber,
            CellStyle style,
            Object... values) {

        Row row = sheet.createRow(rowNumber);

        for (int i = 0; i < values.length; i++) {

            Cell cell = row.createCell(i);
            Object value = values[i];

            if (value instanceof Number) {
                cell.setCellValue(((Number) value).doubleValue());
            } else {
                cell.setCellValue(
                        value == null ? "" : value.toString()
                );
            }

            if (style != null) {
                cell.setCellStyle(style);
            }
        }
    }

private float drawSubscriptionFirstHeader(
        PDDocument document,
        PDPage page,
        PDType1Font bold,
        PDType1Font regular,
        LocalDate from,
        LocalDate to,
        int records,
        Object totalOrders,
        Object foodSales,
        Object deliveryCharges,
        Object totalValue
) throws IOException {

    try (PDPageContentStream cs =
                 new PDPageContentStream(document, page)) {

        float width = page.getMediaBox().getWidth();

        // Main navy heading
        cs.setNonStrokingColor(0.10f, 0.15f, 0.22f);
        cs.addRect(0, 520, width, 75);
        cs.fill();

        pdfText(cs, bold, 19, 30, 565, "SAKSHI MESS");
        pdfText(cs, bold, 10, 650, 565, "ADMINISTRATIVE REPORT");

        pdfText(cs, regular, 9, 30, 548,
                "Homemade Meals, Tiffin & Subscription Operations");

        pdfText(cs, regular, 8, 650, 548,
                "Generated: " + LocalDate.now().format(
                        DateTimeFormatter.ofPattern("dd MMM yyyy")
                ));

        pdfText(cs, regular, 8, 30, 533,
                "Satara, Maharashtra");

        pdfText(cs, regular, 8, 650, 533,
                "Records: " + records);

        // Orange separator
        cs.setNonStrokingColor(0.91f, 0.47f, 0.14f);
        cs.addRect(0, 516, width, 3);
        cs.fill();

        pdfText(cs, bold, 14, 30, 492, "SUBSCRIPTION REPORT");

        pdfText(cs, regular, 8, 30, 477,
                "Subscription registrations and payment details");

        pdfText(cs, bold, 8, 575, 477,
                "REPORTING PERIOD: " + pdfDate(from)
                        + " TO " + pdfDate(to));

        // Summary cards
        String[] labels = {
                "TOTAL ORDERS",
                "FOOD SALES",
                "DELIVERY CHARGES",
                "TOTAL ORDER VALUE"
        };

        String[] values = {
                pdfValue(totalOrders),
                "Rs. " + pdfMoney(foodSales),
                "Rs. " + pdfMoney(deliveryCharges),
                "Rs. " + pdfMoney(totalValue)
        };

        float cardWidth = 190;
        float gap = 10;
        float x = 30;

        for (int i = 0; i < labels.length; i++) {

            cs.setNonStrokingColor(0.97f, 0.98f, 0.99f);
            cs.addRect(x, 420, cardWidth, 42);
            cs.fill();

            cs.setStrokingColor(0.89f, 0.91f, 0.94f);
            cs.addRect(x, 420, cardWidth, 42);
            cs.stroke();

            pdfText(cs, bold, 7, x + 8, 447, labels[i]);
            pdfText(cs, bold, 12, x + 8, 430, values[i]);

            x += cardWidth + gap;
        }
    }

    return 398;
}


private float drawSubscriptionContinuationHeader(
        PDDocument document,
        PDPage page,
        PDType1Font bold,
        PDType1Font regular,
        LocalDate from,
        LocalDate to
) throws IOException {

    try (PDPageContentStream cs =
                 new PDPageContentStream(document, page)) {

        float width = page.getMediaBox().getWidth();

        cs.setNonStrokingColor(0.10f, 0.15f, 0.22f);
        cs.addRect(0, 535, width, 60);
        cs.fill();

        pdfText(cs, bold, 15, 28, 570,
                "SAKSHI MESS | SUBSCRIPTION REPORT");

        pdfText(cs, regular, 9, 600, 570,
                pdfDate(from) + " - " + pdfDate(to));

        cs.setNonStrokingColor(0.91f, 0.47f, 0.14f);
        cs.addRect(0, 531, width, 3);
        cs.fill();
    }

    return 510;
}


private float drawSubscriptionTableHeader(
        PDDocument document,
        PDPage page,
        PDType1Font bold,
        List<String> headers,
        float left,
        float top,
        float[] widths
) throws IOException {

    float headerHeight = 32;
    float x = left;

    try (PDPageContentStream cs =
                 new PDPageContentStream(document, page)) {

        for (int i = 0; i < headers.size(); i++) {

            cs.setNonStrokingColor(0.92f, 0.94f, 0.96f);
            cs.addRect(x, top - headerHeight, widths[i], headerHeight);
            cs.fill();

            cs.setStrokingColor(0.84f, 0.87f, 0.90f);
            cs.addRect(x, top - headerHeight, widths[i], headerHeight);
            cs.stroke();

            List<String> lines = wrapSubscriptionText(
                    headers.get(i), bold, 6.5f, widths[i] - 8
            );

            cs.setNonStrokingColor(0.18f, 0.23f, 0.30f);
            cs.beginText();
            cs.setFont(bold, 6.5f);
            cs.newLineAtOffset(x + 4, top - 12);

            for (int line = 0; line < lines.size(); line++) {
                if (line > 0) {
                    cs.newLineAtOffset(0, -8);
                }
                cs.showText(lines.get(line));
            }

            cs.endText();

            x += widths[i];
        }
    }

    return top - headerHeight;
}


private List<String> wrapSubscriptionText(
        String text,
        PDType1Font font,
        float fontSize,
        float maxWidth
) throws IOException {

    List<String> lines = new ArrayList<>();
    StringBuilder current = new StringBuilder();

    String value = pdfValue(text);

    for (String word : value.split("\\s+")) {

        String candidate = current.length() == 0
                ? word
                : current + " " + word;

        float candidateWidth =
                font.getStringWidth(candidate) / 1000 * fontSize;

        if (candidateWidth <= maxWidth) {
            current.setLength(0);
            current.append(candidate);
            continue;
        }

        if (current.length() > 0) {
            lines.add(current.toString());
            current.setLength(0);
        }

        // Break long emails or codes without adding "...".
        StringBuilder part = new StringBuilder();

        for (char ch : word.toCharArray()) {

            String next = part.toString() + ch;

            float nextWidth =
                    font.getStringWidth(next) / 1000 * fontSize;

            if (nextWidth > maxWidth && part.length() > 0) {
                lines.add(part.toString());
                part.setLength(0);
            }

            part.append(ch);
        }

        current.append(part);
    }

    if (current.length() > 0) {
        lines.add(current.toString());
    }

    if (lines.isEmpty()) {
        lines.add("-");
    }

    return lines;
}


private void pdfText(
        PDPageContentStream cs,
        PDType1Font font,
        float size,
        float x,
        float y,
        String value
) throws IOException {

    cs.beginText();
    cs.setFont(font, size);
    cs.setNonStrokingColor(1f, 1f, 1f);
    cs.newLineAtOffset(x, y);
    cs.showText(pdfValue(value));
    cs.endText();
}


private void drawSubscriptionFooter(
        PDDocument document,
        PDPage page,
        PDType1Font regular,
        PDType1Font bold,
        int pageNumber
) throws IOException {

    float width = page.getMediaBox().getWidth();

    try (PDPageContentStream cs =
                 new PDPageContentStream(
                         document,
                         page,
                         PDPageContentStream.AppendMode.APPEND,
                         true,
                         true
                 )) {

        cs.setStrokingColor(0.91f, 0.47f, 0.14f);
        cs.moveTo(28, 28);
        cs.lineTo(width - 28, 28);
        cs.stroke();

        cs.setNonStrokingColor(0.40f, 0.44f, 0.50f);

        cs.beginText();
        cs.setFont(regular, 7);
        cs.newLineAtOffset(28, 16);
        cs.showText("Sakshi Mess Admin Console | Confidential Business Report");
        cs.endText();

        cs.beginText();
        cs.setFont(bold, 7);
        cs.newLineAtOffset(width - 70, 16);
        cs.showText("Page " + pageNumber);
        cs.endText();
    }
}


private String pdfValue(Object value) {

    if (value == null) {
        return "-";
    }

    String text = String.valueOf(value).trim();

    if (text.isEmpty() || text.equalsIgnoreCase("null")) {
        return "-";
    }

    return text
            .replace("₹", "Rs. ")
            .replace("\u2013", "-")
            .replace("\u2014", "-")
            .replace("\u2019", "'");
}


private String pdfMoney(Object value) {

    if (value == null) {
        return "0.00";
    }

    try {
        return new java.math.BigDecimal(value.toString())
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .toPlainString();
    } catch (NumberFormatException ex) {
        return value.toString();
    }
}


private String pdfDate(LocalDate date) {

    return date == null
            ? "-"
            : date.format(DateTimeFormatter.ofPattern("dd MMM yyyy"));
}


private String pdfDateTime(Object value) {

    if (value == null) {
        return "-";
    }

    if (value instanceof LocalDateTime dateTime) {
        return dateTime.format(
                DateTimeFormatter.ofPattern("dd MMM yyyy hh:mm a")
        );
    }

    return String.valueOf(value).replace("T", " ");
}

private static final float PDF_MARGIN = 35f;
private static final float PDF_BOTTOM_MARGIN = 40f;
private static final float PDF_TOP_MARGIN = 55f;
private static final float PDF_FONT_SIZE = 8f;
private static final float PDF_HEADER_FONT_SIZE = 8f;
private static final float PDF_CELL_PADDING = 6f;

private final PDType1Font PDF_FONT =
        new PDType1Font(Standard14Fonts.FontName.HELVETICA);

private final PDType1Font PDF_BOLD =
        new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);


/*
 * Wrap long text without removing any words.
 */
private List<String> wrapPdfText(
        String text,
        PDType1Font font,
        float fontSize,
        float maxWidth
) throws IOException {

    List<String> lines = new ArrayList<>();

    if (text == null || text.trim().isEmpty()) {
        lines.add("-");
        return lines;
    }

    String[] words = text.replace("\n", " ").split("\\s+");
    StringBuilder currentLine = new StringBuilder();

    for (String word : words) {

        String testLine = currentLine.length() == 0
                ? word
                : currentLine + " " + word;

        float width = font.getStringWidth(testLine)
                / 1000 * fontSize;

        if (width <= maxWidth) {
            currentLine.setLength(0);
            currentLine.append(testLine);
        } else {

            if (currentLine.length() > 0) {
                lines.add(currentLine.toString());
                currentLine.setLength(0);
            }

            // Handle a single word wider than the column.
            String remaining = word;

            while (!remaining.isEmpty()) {
                int cut = remaining.length();

                while (cut > 1 &&
                        font.getStringWidth(remaining.substring(0, cut))
                                / 1000 * fontSize > maxWidth) {
                    cut--;
                }

                lines.add(remaining.substring(0, cut));
                remaining = remaining.substring(cut);
            }
        }
    }

    if (currentLine.length() > 0) {
        lines.add(currentLine.toString());
    }

    return lines;
}


/*
 * Draw text inside a table cell.
 */
private void drawPdfCell(
        PDPageContentStream cs,
        String value,
        float x,
        float topY,
        float width,
        float height,
        boolean bold
) throws IOException {

    PDType1Font font = bold ? PDF_BOLD : PDF_FONT;

    List<String> lines = wrapPdfText(
            value,
            font,
            PDF_FONT_SIZE,
            width - (PDF_CELL_PADDING * 2)
    );

    cs.beginText();
    cs.setFont(font, PDF_FONT_SIZE);
    cs.setNonStrokingColor(45 / 255f, 55 / 255f, 72 / 255f);

    float textY = topY - PDF_CELL_PADDING - PDF_FONT_SIZE;

    for (String line : lines) {

        if (textY < topY - height + 3) {
            break;
        }

        cs.newLineAtOffset(0, 0);
        cs.setTextMatrix(
                org.apache.pdfbox.util.Matrix.getTranslateInstance(
                        x + PDF_CELL_PADDING,
                        textY
                )
        );

        cs.showText(line);
        textY -= PDF_FONT_SIZE + 3;
    }

    cs.endText();
}


/*
 * Calculate the required height for a complete row.
 */
private float calculatePdfRowHeight(
        List<String> row,
        float[] columnWidths
) throws IOException {

    int maxLines = 1;

    for (int i = 0; i < row.size(); i++) {

        List<String> lines = wrapPdfText(
                row.get(i),
                PDF_FONT,
                PDF_FONT_SIZE,
                columnWidths[i] - (PDF_CELL_PADDING * 2)
        );

        maxLines = Math.max(maxLines, lines.size());
    }

    return Math.max(
            30f,
            (maxLines * (PDF_FONT_SIZE + 3))
                    + (PDF_CELL_PADDING * 2)
    );
}


/*
 * Draw one complete row.
 */
private void drawPdfTableRow(
        PDPageContentStream cs,
        List<String> row,
        String[] headings,
        float[] widths,
        float x,
        float topY,
        float height
) throws IOException {

    float currentX = x;

    for (int i = 0; i < row.size(); i++) {

        cs.setStrokingColor(220 / 255f, 226 / 255f, 234 / 255f);
        cs.setLineWidth(0.5f);

        cs.addRect(currentX, topY - height, widths[i], height);
        cs.stroke();

        drawPdfCell(
                cs,
                row.get(i),
                currentX,
                topY,
                widths[i],
                height,
                false
        );

        currentX += widths[i];
    }
}


/*
 * Repeat table headings on every new page.
 */
private float drawPdfTableHeader(
        PDPageContentStream cs,
        String[] headings,
        float x,
        float topY,
        float[] widths
) throws IOException {

    float headerHeight = 32f;
    float currentX = x;

    for (int i = 0; i < headings.length; i++) {

        cs.setNonStrokingColor(
                245 / 255f,
                247 / 255f,
                250 / 255f
        );

        cs.addRect(
                currentX,
                topY - headerHeight,
                widths[i],
                headerHeight
        );

        cs.fillAndStroke();

        drawPdfCell(
                cs,
                headings[i],
                currentX,
                topY,
                widths[i],
                headerHeight,
                true
        );

        currentX += widths[i];
    }

    return topY - headerHeight;
}

private void drawCompletePdfTable(
        PDDocument document,
        PDPageContentStream cs,
        String[] headings,
        List<List<String>> rows,
        float[] columnWidths,
        float startX,
        float startY
) throws IOException {

    float pageWidth = PDRectangle.A4.getWidth();
    float pageHeight = PDRectangle.A4.getHeight();

    float tableWidth = 0;

    for (float width : columnWidths) {
        tableWidth += width;
    }

    if (tableWidth > pageWidth - (PDF_MARGIN * 2)) {
        throw new IllegalArgumentException(
                "PDF table width exceeds available page width."
        );
    }

    float y = drawPdfTableHeader(
            cs,
            headings,
            startX,
            startY,
            columnWidths
    );

    for (List<String> row : rows) {

        float rowHeight = calculatePdfRowHeight(
                row,
                columnWidths
        );

        // Start a new page when the next complete row does not fit.
        if (y - rowHeight < PDF_BOTTOM_MARGIN) {

            cs.close();

            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            cs = new PDPageContentStream(document, page);

            /*
             * Keep your existing SAKSHI MESS header design here.
             * Call the same existing header helper used by your
             * current PDF generation methods.
             */

            y = drawPdfTableHeader(
                    cs,
                    headings,
                    startX,
                    pageHeight - PDF_TOP_MARGIN,
                    columnWidths
            );
        }

        drawPdfTableRow(
                cs,
                row,
                headings,
                columnWidths,
                startX,
                y,
                rowHeight
        );

        y -= rowHeight;
    }

    cs.close();
}


    
}
