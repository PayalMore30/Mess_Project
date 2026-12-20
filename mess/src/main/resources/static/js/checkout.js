
document.addEventListener("DOMContentLoaded", () => {

    const $ = (id) => document.getElementById(id);

    const loading = $("cartLoading");
    const itemsContainer = $("cartItems");
    const cartError = $("cartError");
    const checkoutError = $("checkoutError");
    const placeOrderBtn = $("placeOrderBtn");

    const money = (amount) =>
        new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: "INR",
            minimumFractionDigits: 2
        }).format(amount);

    let cartItems = [];
    let cartReady = false;
    let subtotal = 0;
    let deliveryCharge = 0;
    let buyNowMode = false;
    let buyNowItem = null;
    let isSubmitting = false;

    function getValue(item, ...keys) {
        for (const key of keys) {
            if (item && item[key] !== undefined && item[key] !== null) {
                return item[key];
            }
        }
        return null;
    }

    function getPrice(item) {
        const value = Number(getValue(item, "price", "unitPrice"));
        return Number.isFinite(value) && value >= 0 ? value : 0;
    }

    function getQuantity(item) {
        const value = Number(getValue(item, "quantity", "qty"));
        return Number.isInteger(value) && value > 0 ? value : 0;
    }

    function showError(message) {
        checkoutError.textContent = message;
        checkoutError.hidden = false;
    }

    function hideError() {
        checkoutError.textContent = "";
        checkoutError.hidden = true;
    }

    function updateTotals() {
        subtotal = cartItems.reduce((sum, item) => {
            return sum + getPrice(item) * getQuantity(item);
        }, 0);

        // Delivery rule: ₹40 below ₹500; free delivery at ₹500 or above.
        deliveryCharge = subtotal > 0 && subtotal < 500 ? 40 : 0;

        const discount = 0;
        const total = subtotal + deliveryCharge - discount;

        $("mealPrice").textContent = money(subtotal);

        $("deliveryCharge").textContent =
            deliveryCharge === 0 && subtotal >= 500
                ? "FREE"
                : money(deliveryCharge);

        $("discount").textContent = "−" + money(discount);
        $("totalAmount").textContent = money(total);
        $("buttonTotal").textContent = money(total);

        const count = cartItems.reduce(
            (sum, item) => sum + getQuantity(item), 0
        );

        $("itemCount").textContent =
            `${count} item${count === 1 ? "" : "s"}`;

        placeOrderBtn.disabled =
            !cartReady || cartItems.length === 0 || isSubmitting;
    }

    function renderCart() {
        itemsContainer.replaceChildren();

        cartItems.forEach((item) => {

            const name = String(
                getValue(item, "name", "foodName", "title") || "Food item"
            );

            const price = getPrice(item);
            const quantity = getQuantity(item);

            const imageUrl = getValue(
                item, "imageUrl", "image_url", "image", "photoUrl"
            );

            const row = document.createElement("div");
            row.className = "cart-item";

            const image = document.createElement("img");
            image.className = "cart-item-image";
            image.alt = name;
            image.src = imageUrl || "/images/food-placeholder.png";

            image.onerror = () => {
                image.onerror = null;
                image.removeAttribute("src");
                image.alt = "Food image unavailable";
            };

            const info = document.createElement("div");
            info.className = "cart-item-info";

            const title = document.createElement("h3");
            title.textContent = name;

            const quantityText = document.createElement("p");
            quantityText.textContent = `${money(price)} × ${quantity}`;

            const lineTotal = document.createElement("strong");
            lineTotal.className = "cart-item-price";
            lineTotal.textContent = money(price * quantity);

            info.append(title, quantityText);
            row.append(image, info, lineTotal);
            itemsContainer.appendChild(row);
        });

        updateTotals();
    }

    async function loadCart() {

        loading.hidden = false;
        cartError.hidden = true;
        placeOrderBtn.disabled = true;

        // Buy Now checkout: show only the selected food item.
        const savedBuyNow = localStorage.getItem("buyNowItem");

        if (savedBuyNow) {
            try {
                const savedItem = JSON.parse(savedBuyNow);

                if (
                    !savedItem.id ||
                    !Number.isInteger(Number(savedItem.quantity)) ||
                    Number(savedItem.quantity) < 1 ||
                    Number(savedItem.quantity) > 20
                ) {
                    throw new Error("Invalid Buy Now item.");
                }

                // Refresh the food details and price from the database.
                const response = await fetch(
                    "/api/foods/" + encodeURIComponent(savedItem.id),
                    {
                        credentials: "same-origin",
                        headers: { "Accept": "application/json" },
                        cache: "no-store"
                    }
                );

                if (!response.ok) {
                    throw new Error("Unable to load the selected food item.");
                }

                const food = await response.json();

                if (food.available === false) {
                    throw new Error("This food item is currently unavailable.");
                }

                buyNowItem = {
                    ...food,
                    id: food.id,
                    price: Number(food.price),
                    quantity: Number(savedItem.quantity)
                };

                if (
                    !Number.isFinite(buyNowItem.price) ||
                    buyNowItem.price < 0
                ) {
                    throw new Error("Invalid food price.");
                }

                buyNowMode = true;
                cartItems = [buyNowItem];
                cartReady = true;

                loading.hidden = true;
                cartError.hidden = true;

                renderCart();
                return;

            } catch (error) {
                console.error("Buy Now checkout error:", error);

                loading.hidden = true;
                cartReady = false;

                cartError.hidden = false;
                cartError.textContent =
                    error.message || "Unable to load the selected item.";

                updateTotals();
                return;
            }
        }

        // If no Buy Now item exists, continue with the normal database cart.
        buyNowMode = false;
        buyNowItem = null;

        try {

            const response = await fetch("/api/cart", {
                method: "GET",
                credentials: "same-origin",
                headers: { "Accept": "application/json" },
                cache: "no-store"
            });

            if (response.status === 401 || response.status === 403) {
                window.location.href = "/login";
                return;
            }

            if (!response.ok) {
                throw new Error(
                    `Could not load cart (HTTP ${response.status}).`
                );
            }

            const data = await response.json();

            // Support a direct list or common wrapped API responses.
            let rows;

            if (Array.isArray(data)) {
                rows = data;
            } else if (Array.isArray(data.items)) {
                rows = data.items;
            } else if (Array.isArray(data.cartItems)) {
                rows = data.cartItems;
            } else if (Array.isArray(data.content)) {
                rows = data.content;
            } else {
                throw new Error(
                    "Unexpected cart response. Check the GET /api/cart response in your browser."
                );
            }

            cartItems = rows;

            // Do not silently show ₹0 when the API has malformed values.
            const invalidItem = cartItems.find((item) => {
                return (
                    getQuantity(item) < 1 ||
                    getValue(item, "price", "unitPrice") === null ||
                    !Number.isFinite(
                        Number(getValue(item, "price", "unitPrice"))
                    ) ||
                    Number(getValue(item, "price", "unitPrice")) < 0
                );
            });

            if (invalidItem) {
                throw new Error(
                    "A cart item has a missing or invalid price/quantity. Check the cart API data."
                );
            }

            loading.hidden = true;
            cartReady = true;

            if (cartItems.length === 0) {
                cartError.hidden = false;
                cartError.textContent =
                    "Your cart is empty. Add food items before checkout.";
            } else {
                cartError.hidden = true;
            }

            renderCart();

        } catch (error) {

            console.error("Checkout cart error:", error);

            cartReady = false;
            loading.hidden = true;

            cartError.hidden = false;
            cartError.textContent =
                error.message || "Unable to load your cart. Please try again.";

            updateTotals();
        }
    }

    function validateForm() {

        const name = $("fullName").value.trim();
        const phone = $("phone").value.trim();
        const email = $("email").value.trim();
        const address = $("address").value.trim();
        const city = $("city").value.trim();
        const pincode = $("pincode").value.trim();

        const payment = document.querySelector(
            'input[name="paymentMethod"]:checked'
        );

        if (!name || !phone || !address || !city || !pincode) {
            throw new Error("Please fill in all required fields.");
        }

        if (!/^[0-9]{10}$/.test(phone)) {
            throw new Error("Enter a valid 10-digit mobile number.");
        }

        if (!/^[0-9]{6}$/.test(pincode)) {
            throw new Error("Enter a valid 6-digit PIN code.");
        }

        if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            throw new Error("Enter a valid email address.");
        }

        if (!payment) {
            throw new Error("Please select a payment method.");
        }

        return {
            customerName: name,
            phone,
            email,
            address,
            city,
            pincode,
            paymentMethod: payment.value
        };
    }

    // ==========================================
    // CHECKOUT AND RAZORPAY PAYMENT INTEGRATION
    // ==========================================

    function showOrderSuccess(result, paymentMode) {

        const modal = $("orderSuccessModal");

        $("modalOrderId").textContent =
            result.orderId ?? result.localOrderId ?? "—";

        $("modalPaymentMode").textContent = paymentMode;

        $("modalTotalAmount").textContent =
            money(Number(result.totalAmount));

        if (buyNowMode) {
            localStorage.removeItem("buyNowItem");
        }

        modal.style.display = "flex";
    }

    function setButtonLoading(isLoading, text = "Place Secure Order") {

        isSubmitting = isLoading;
        placeOrderBtn.disabled =
            isLoading || !cartReady || cartItems.length === 0;

        if (isLoading) {
            placeOrderBtn.textContent = text;
        } else {
            placeOrderBtn.innerHTML =
                '<span>Place Secure Order</span>' +
                '<span class="button-total" id="buttonTotal">' +
                money(subtotal + deliveryCharge) +
                '</span>';
        }
    }

    async function postCheckoutRequest(url, payload) {

        const headers = {
            "Content-Type": "application/json",
            "Accept": "application/json"
        };

        // Include CSRF token if Spring Security provides one.
        const csrfToken =
            document.querySelector('meta[name="_csrf"]')?.content;

        const csrfHeader =
            document.querySelector('meta[name="_csrf_header"]')?.content;

        if (csrfToken && csrfHeader) {
            headers[csrfHeader] = csrfToken;
        }

        const response = await fetch(url, {
            method: "POST",
            credentials: "same-origin",
            headers,
            body: JSON.stringify(payload)
        });

        const result = await response.json().catch(() => ({}));

        if (response.status === 401 || response.status === 403) {
            throw new Error(
                result.message ||
                "Your session may have expired, or the request was blocked by security. Please log in again."
            );
        }

        if (!response.ok) {
            throw new Error(
                result.message ||
                result.error ||
                "Request failed. Please try again."
            );
        }

        return result;
    }

    // ==========================================
    // PLACE ORDER BUTTON - SINGLE CLICK LISTENER
    // ==========================================

    placeOrderBtn.addEventListener("click", async () => {

        hideError();

        if (isSubmitting) {
            return;
        }

        if (!cartReady || cartItems.length === 0) {
            showError("Your cart is empty or has not loaded.");
            return;
        }

        let orderData;

        try {
            orderData = validateForm();
        } catch (error) {
            showError(error.message);
            return;
        }

        // Disable the button while the order/payment request is running.
        setButtonLoading(true, "Processing Order...");

        try {

            // ==========================================
            // OPTION 1: CASH PAYMENT
            // ==========================================

            if (orderData.paymentMethod === "Cash") {

                const endpoint = buyNowMode
                    ? "/api/orders/buy-now"
                    : "/api/orders/place";

                const payload = buyNowMode
                    ? {
                        ...orderData,
                        foodId: Number(buyNowItem.id),
                        quantity: Number(buyNowItem.quantity)
                    }
                    : orderData;

                const result = await postCheckoutRequest(
                    endpoint,
                    payload
                );

                showOrderSuccess(result, "Pay at the Mess");
                return;
            }

            // ==========================================
            // OPTION 2: ONLINE PAYMENT - RAZORPAY
            // ==========================================

            if (!window.Razorpay) {
                throw new Error(
                    "Razorpay Checkout could not be loaded. Please refresh the page."
                );
            }

            // Your current RazorPayPaymentController creates
            // online payment orders from the user's CART.
            // Buy Now needs its own backend endpoint.

            
            // STEP 1: Create order on your Spring Boot backend.
            const paymentOrder = await postCheckoutRequest(
                "/api/payments/razorpay/create-order",
                orderData
            );

            if (
                !paymentOrder.keyId ||
                !paymentOrder.razorpayOrderId ||
                !paymentOrder.amount
            ) {
                throw new Error(
                    "Invalid Razorpay order response from the server."
                );
            }

            // STEP 2: Open Razorpay Checkout.
            let paymentVerified = false;

            const options = {

                key: paymentOrder.keyId,
                amount: paymentOrder.amount,
                currency: paymentOrder.currency || "INR",

                name: "Sakshi Mess",
                description: "Food Order Payment",

                order_id: paymentOrder.razorpayOrderId,

                prefill: {
                    name: paymentOrder.customerName,
                    email: paymentOrder.email,
                    contact: paymentOrder.phone
                },

                theme: {
                    color: "#e85d04"
                },

                // STEP 3: Razorpay returns payment details.
                handler: async function (response) {

                    try {

                        setButtonLoading(true, "Verifying Payment...");

                        // STEP 4: Verify payment with Spring Boot.
                        const verification = await postCheckoutRequest(
                            "/api/payments/razorpay/verify",
                            {
                                razorpayOrderId:
                                    response.razorpay_order_id,

                                razorpayPaymentId:
                                    response.razorpay_payment_id,

                                razorpaySignature:
                                    response.razorpay_signature
                            }
                        );

                        // STEP 5: Show success only after backend verification.
                        if (
                            verification.paymentStatus !== "PAID" &&
                            verification.paymentStatus !== "paid"
                        ) {
                            throw new Error(
                                "Payment verification is not complete."
                            );
                        }

                        paymentVerified = true;

                        showOrderSuccess(
                            verification,
                            orderData.paymentMethod === "UPI"
                                ? "UPI - Razorpay"
                                : "Card - Razorpay"
                        );

                    } catch (error) {

                        console.error(
                            "Payment verification error:",
                            error
                        );

                        showError(
                            error.message ||
                            "Payment verification failed. Please contact support before trying again."
                        );

                        setButtonLoading(false);
                    }
                },

                modal: {
                    ondismiss: function () {

                        if (!paymentVerified) {
                            setButtonLoading(false);

                            showError(
                                "Payment window closed. Your order has not been confirmed."
                            );
                        }
                    }
                }
            };

            const razorpay = new Razorpay(options);

            razorpay.on("payment.failed", function (response) {

                console.error(
                    "Razorpay payment failed:",
                    response.error
                );

                showError(
                    response.error.description ||
                    "Payment failed. Please try again."
                );

                setButtonLoading(false);
            });

            // Keep the button disabled while the Razorpay window is open.
            // It will be enabled again if the user closes the window
            // or the payment fails.
            setButtonLoading(true, "Complete Payment...");

            // Open Razorpay only after creating its order and options.
            razorpay.open();

        } catch (error) {

            console.error("Checkout error:", error);

            showError(
                error.message ||
                "Something went wrong while placing your order."
            );

            setButtonLoading(false);
        }
    });

    // Load the cart when the checkout page opens.
    loadCart();

});
