document.addEventListener("DOMContentLoaded", function () {

    const modal = document.getElementById("customPlanModal");
    const openButton = document.getElementById("openCustomPlan");
    const closeButton = document.getElementById("closeCustomPlan");
    const form = document.getElementById("customPlanForm");

    if (!modal || !openButton || !closeButton || !form) {
        return;
    }

    const startDate = document.getElementById("customStartDate");
    const endDate = document.getElementById("customEndDate");
    const diet = document.getElementById("customDiet");
    const diningType = document.getElementById("customDiningType");

    const addressGroup = document.getElementById("customAddressGroup");
    const addressInput = document.getElementById("customDeliveryAddress");

    const breakfastRate = { veg: 40, nonVeg: 50 };
    const lunchRate = { veg: 70, nonVeg: 85 };
    const dinnerRate = { veg: 70, nonVeg: 85 };

    const deliveryRatePerDay = 20;

    // Set today's date as the minimum date.
    const today = new Date();
    const todayString = [
        today.getFullYear(),
        String(today.getMonth() + 1).padStart(2, "0"),
        String(today.getDate()).padStart(2, "0")
    ].join("-");

    startDate.min = todayString;
    endDate.min = todayString;

    function openModal() {
        modal.classList.add("show");
        document.body.style.overflow = "hidden";
        calculatePrice();
    }

    function closeModal() {
        modal.classList.remove("show");
        document.body.style.overflow = "";
    }

    openButton.addEventListener("click", openModal);
    closeButton.addEventListener("click", closeModal);

    modal.addEventListener("click", function (event) {
        if (event.target === modal) {
            closeModal();
        }
    });

    document.addEventListener("keydown", function (event) {
        if (event.key === "Escape" && modal.classList.contains("show")) {
            closeModal();
        }
    });

    // Update minimum end date when start date changes.
    startDate.addEventListener("change", function () {
        endDate.min = startDate.value || todayString;

        if (endDate.value && endDate.value < startDate.value) {
            endDate.value = "";
        }

        calculatePrice();
    });

    endDate.addEventListener("change", calculatePrice);
    diet.addEventListener("change", calculatePrice);
    diningType.addEventListener("change", function () {
        updateAddressVisibility();
        calculatePrice();
    });

    document.querySelectorAll(
        'input[name="selectedMeals"]'
    ).forEach(function (checkbox) {
        checkbox.addEventListener("change", calculatePrice);
    });

    function updateAddressVisibility() {
        const isHomeDelivery = diningType.value === "Home Delivery";

        addressGroup.style.display = isHomeDelivery ? "block" : "none";
        addressInput.required = isHomeDelivery;

        if (!isHomeDelivery) {
            addressInput.value = "";
        }
    }

    function calculatePrice() {

        const selectedMeals = Array.from(
            document.querySelectorAll(
                'input[name="selectedMeals"]:checked'
            )
        ).map(function (checkbox) {
            return checkbox.value;
        });

        const selectedDiet = diet.value;
        const isVeg = selectedDiet === "Pure Veg";

        let days = 0;

        if (startDate.value && endDate.value) {
            const start = new Date(startDate.value + "T00:00:00");
            const end = new Date(endDate.value + "T00:00:00");

            if (end >= start) {
                days = Math.floor(
                    (end - start) / (1000 * 60 * 60 * 24)
                ) + 1;
            }
        }

        let dailyMealPrice = 0;

        if (selectedMeals.includes("Breakfast")) {
            dailyMealPrice += isVeg
                ? breakfastRate.veg : breakfastRate.nonVeg;
        }

        if (selectedMeals.includes("Lunch")) {
            dailyMealPrice += isVeg
                ? lunchRate.veg : lunchRate.nonVeg;
        }

        if (selectedMeals.includes("Dinner")) {
            dailyMealPrice += isVeg
                ? dinnerRate.veg : dinnerRate.nonVeg;
        }

        const basePrice = dailyMealPrice * days;

        const deliveryCharge =
            diningType.value === "Home Delivery"
                ? deliveryRatePerDay * days
                : 0;

        const totalPrice = basePrice + deliveryCharge;

        const formatPrice = function (amount) {
            return "₹" + amount.toLocaleString("en-IN");
        };

        document.getElementById("customMealSummary").textContent =
            selectedMeals.length > 0
                ? selectedMeals.join(" + ")
                : "None";

        document.getElementById("customDays").textContent =
            days + (days === 1 ? " day" : " days");

        document.getElementById("customBasePrice").textContent =
            formatPrice(basePrice);

        document.getElementById("customDeliveryCharge").textContent =
            formatPrice(deliveryCharge);

        document.getElementById("customTotalPrice").textContent =
            formatPrice(totalPrice);
    }

    form.addEventListener("submit", function (event) {

        const selectedMeals = document.querySelectorAll(
            'input[name="selectedMeals"]:checked'
        );

        if (selectedMeals.length === 0) {
            event.preventDefault();
            alert("Please select at least one meal.");
            return;
        }

        if (!startDate.value || !endDate.value) {
            event.preventDefault();
            alert("Please select the start date and end date.");
            return;
        }

        if (endDate.value < startDate.value) {
            event.preventDefault();
            alert("End date cannot be before start date.");
            return;
        }

        if (diningType.value === "Home Delivery"
                && !addressInput.value.trim()) {
            event.preventDefault();
            alert("Please enter your delivery address.");
            addressInput.focus();
        }
    });

    updateAddressVisibility();
    calculatePrice();
});