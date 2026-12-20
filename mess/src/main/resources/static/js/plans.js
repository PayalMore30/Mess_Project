// ==========================================
// MEALMATE - PLANS PAGE JAVASCRIPT
// ==========================================

console.log("Plans JavaScript Loaded Successfully!");

let currentDuration = "monthly";
let isNonVeg = false;
let diningType = "mess";


// ==========================================
// PRICE DATA
// ==========================================

const basePrices = {

    monthly: {
        veg: {
            lunch: 2000,
            dual: 3500,
            full: 5000
        },

        nonveg: {
            lunch: 2400,
            dual: 4200,
            full: 5800
        }
    },

    weekly: {
        veg: {
            lunch: 600,
            dual: 1000,
            full: 1450
        },

        nonveg: {
            lunch: 750,
            dual: 1250,
            full: 1700
        }
    }

};


// ==========================================
// DELIVERY CHARGES
// ==========================================

// ==========================================
// SAME DELIVERY CHARGE FOR ALL PLANS
// ==========================================

const deliveryCharges = {
    monthly: 500,
    weekly: 150
};


// ==========================================
// GET PLAN KEY
// ==========================================

function getPlanKey(planName) {

    if (planName === "Daily Lunch") {
        return "lunch";
    }

    if (planName === "Lunch + Dinner") {
        return "dual";
    }

    if (planName === "Full Day Pass") {
        return "full";
    }

    return "lunch";
}


// ==========================================
// DURATION BUTTONS
// ==========================================

document.getElementById("btnMonthly").addEventListener("click", function () {

    currentDuration = "monthly";

    document.getElementById("btnMonthly").classList.add("active");
    document.getElementById("btnWeekly").classList.remove("active");

    updateUI();

});


document.getElementById("btnWeekly").addEventListener("click", function () {

    currentDuration = "weekly";

    document.getElementById("btnWeekly").classList.add("active");
    document.getElementById("btnMonthly").classList.remove("active");

    updateUI();

});


// ==========================================
// DINING TYPE BUTTONS
// ==========================================

document.getElementById("btnMess").addEventListener("click", function () {

    diningType = "mess";

    document.getElementById("btnMess").classList.add("active");
    document.getElementById("btnHome").classList.remove("active");

    updateUI();

});


document.getElementById("btnHome").addEventListener("click", function () {

    diningType = "delivery";

    document.getElementById("btnHome").classList.add("active");
    document.getElementById("btnMess").classList.remove("active");

    updateUI();

});


// ==========================================
// DIET TOGGLE
// ==========================================

document.getElementById("dietToggle").addEventListener("change", function () {

    isNonVeg = this.checked;

    document.getElementById("vegLabel")
        .classList.toggle("active", !isNonVeg);

    document.getElementById("nonVegLabel")
        .classList.toggle("active", isNonVeg);

    updateUI();

});


// ==========================================
// UPDATE UI
// ==========================================

function updateUI() {

    const dietKey = isNonVeg ? "nonveg" : "veg";

    const prices = basePrices[currentDuration][dietKey];

    const delivery = deliveryCharges[currentDuration];


    // Duration label

    const durationLabel =
        currentDuration === "monthly"
            ? "/ month"
            : "/ week";


    // Base plan prices

    let lunchPrice = prices.lunch;
    let dualPrice = prices.dual;
    let fullPrice = prices.full;


    // ==========================================
    // ADD DELIVERY CHARGES
    // ==========================================

	const deliveryCharge = deliveryCharges[currentDuration];

	if (diningType === "delivery") {

	    lunchPrice += deliveryCharge;
	    dualPrice += deliveryCharge;
	    fullPrice += deliveryCharge;

	}

    // ==========================================
    // UPDATE PLAN PRICES
    // ==========================================

    document.getElementById("priceLunch").innerText =
        lunchPrice.toLocaleString("en-IN");

    document.getElementById("priceDual").innerText =
        dualPrice.toLocaleString("en-IN");

    document.getElementById("priceFull").innerText =
        fullPrice.toLocaleString("en-IN");
		// ==========================================
		// UPDATE DELIVERY INFORMATION ON PLAN CARDS
		// ==========================================

		const deliveryInfoLunch =
		    document.getElementById("deliveryInfoLunch");

		const deliveryInfoDual =
		    document.getElementById("deliveryInfoDual");

		const deliveryInfoFull =
		    document.getElementById("deliveryInfoFull");


		if (diningType === "delivery") {

		    // Show delivery information

		    deliveryInfoLunch.style.display = "flex";
		    deliveryInfoDual.style.display = "flex";
		    deliveryInfoFull.style.display = "flex";


		    // Update delivery charges

		    document.getElementById("deliveryChargeLunch").innerText =
		        delivery.lunch.toLocaleString("en-IN");

		    document.getElementById("deliveryChargeDual").innerText =
		        delivery.dual.toLocaleString("en-IN");

		    document.getElementById("deliveryChargeFull").innerText =
		        delivery.full.toLocaleString("en-IN");

		}

		else {

		    // Hide delivery information for dine-in

		    deliveryInfoLunch.style.display = "none";
		    deliveryInfoDual.style.display = "none";
		    deliveryInfoFull.style.display = "none";

		}

    // ==========================================
    // UPDATE DURATION
    // ==========================================

    document.getElementById("durLunch").innerText =
        durationLabel;

    document.getElementById("durDual").innerText =
        durationLabel;

    document.getElementById("durFull").innerText =
        durationLabel;


    // ==========================================
    // UPDATE HOME DELIVERY STATUS
    // ==========================================

    updateDeliveryStatus();


    // ==========================================
    // UPDATE NON-VEG MENU
    // ==========================================

    if (isNonVeg) {

        document.getElementById("lunchMenu")
            .children[1].innerHTML =
            '<i class="fa-solid fa-check"></i> Egg Curry / Chicken Curry (2x Week)';

        document.getElementById("dualMenu")
            .children[2].innerHTML =
            '<i class="fa-solid fa-check"></i> Sunday Non-Veg Special Feast';

    }

    else {

        document.getElementById("lunchMenu")
            .children[1].innerHTML =
            '<i class="fa-solid fa-check"></i> Seasonal Veggie (Paneer/Aloo Gobhi)';

        document.getElementById("dualMenu")
            .children[2].innerHTML =
            '<i class="fa-solid fa-check"></i> Complimentary Sweet every Sunday';

    }

}


// ==========================================
// UPDATE DELIVERY STATUS
// ==========================================

function updateDeliveryStatus() {

    const statusBox =
        document.getElementById("deliveryStatus");

    const statusTitle =
        document.getElementById("deliveryStatusTitle");

    const statusText =
        document.getElementById("deliveryStatusText");

    const statusIcon =
        document.querySelector(".delivery-status-icon i");


    if (diningType === "delivery") {

        statusBox.classList.add("delivery-active");

        statusIcon.className =
            "fa-solid fa-motorcycle";

        statusTitle.innerText =
            "Home Delivery Selected";

        statusText.innerText =
            "Meals will be delivered fresh to your doorstep. Delivery charges are included in the plan price.";

    }

    else {

        statusBox.classList.remove("delivery-active");

        statusIcon.className =
            "fa-solid fa-utensils";

        statusTitle.innerText =
            "Dine-in at Sakshi Mess";

        statusText.innerText =
            "Enjoy fresh meals directly at our mess. No delivery charges.";

    }

}


// ==========================================
// CHOOSE PLAN BUTTON
// ==========================================

const planButtons =
    document.querySelectorAll(".choose-plan-btn");


planButtons.forEach(function (button) {

    button.addEventListener("click", function () {

        const selectedPlan =
            this.getAttribute("data-plan");

        openCheckoutModal(selectedPlan);

    });

});


// ==========================================
// OPEN CHECKOUT MODAL
// ==========================================

function openCheckoutModal(planName) {

    const planKey = getPlanKey(planName);

    const dietKey =
        isNonVeg ? "nonveg" : "veg";


    // Base price

    const basePrice =
        basePrices[currentDuration][dietKey][planKey];


    // Delivery price

    let deliveryPrice = 0;

    if (diningType === "delivery") {

		deliveryPrice =
		    deliveryCharges[currentDuration];

    }


    // Total price

    const totalPrice =
        basePrice + deliveryPrice;


    // ==========================================
    // UPDATE PLAN NAME
    // ==========================================

    document.getElementById("summaryPlanName").innerText =
        planName;


    // ==========================================
    // DURATION TEXT
    // ==========================================

    const durationText =
        currentDuration === "monthly"
            ? "Monthly"
            : "Weekly";


    // ==========================================
    // DIET TEXT
    // ==========================================

    const dietText =
        isNonVeg
            ? "Non-Veg"
            : "Pure Veg";


    // ==========================================
    // UPDATE BADGE
    // ==========================================

    document.getElementById("summaryBadge").innerText =
        durationText + " • " + dietText;


    // ==========================================
    // UPDATE PRICES
    // ==========================================

    document.getElementById("summaryBasePrice").innerText =
        basePrice.toLocaleString("en-IN");

    document.getElementById("summaryDeliveryPrice").innerText =
        deliveryPrice.toLocaleString("en-IN");

    document.getElementById("summaryTotalPrice").innerText =
        totalPrice.toLocaleString("en-IN");


    // ==========================================
    // DELIVERY FEE ROW
    // ==========================================

    const deliveryRow =
        document.getElementById("deliveryFeeRow");


    if (diningType === "delivery") {

        deliveryRow.style.display = "flex";

    }

    else {

        deliveryRow.style.display = "none";

    }


    // ==========================================
    // ADDRESS FIELD
    // ==========================================

    const addressGroup =
        document.getElementById("addressGroup");

    const addressInput =
        document.getElementById("deliveryAddress");


    if (diningType === "delivery") {

        addressGroup.style.display = "block";

        addressInput.required = true;

    }

    else {

        addressGroup.style.display = "none";

        addressInput.required = false;

        addressInput.value = "";

    }


    // ==========================================
    // HIDDEN FORM VALUES
    // ==========================================

    document.getElementById("inputPlanName").value =
        planName;

    document.getElementById("inputDuration").value =
        durationText;

    document.getElementById("inputDiet").value =
        dietText;

    document.getElementById("inputDiningType").value =
        diningType === "delivery"
            ? "Home Delivery"
            : "Dine-in";

    document.getElementById("inputTotalPrice").value =
        totalPrice;


    // ==========================================
    // OPEN MODAL
    // ==========================================

    document.getElementById("checkoutModal")
        .classList.add("active");


    // Prevent background scroll

    document.body.style.overflow = "hidden";

}


// ==========================================
// CLOSE MODAL
// ==========================================

document.getElementById("btnCloseModal")
    .addEventListener("click", function () {

        closeCheckoutModal();

    });


function closeCheckoutModal() {

    document.getElementById("checkoutModal")
        .classList.remove("active");

    document.body.style.overflow = "auto";

}


// ==========================================
// CLOSE MODAL WHEN CLICKING OUTSIDE
// ==========================================

document.getElementById("checkoutModal")
    .addEventListener("click", function (event) {

        if (event.target.id === "checkoutModal") {

            closeCheckoutModal();

        }

    });


// ==========================================
// SET MINIMUM DATE
// ==========================================

const today = new Date();

const formattedDate =
    today.getFullYear()
    + "-"
    + String(today.getMonth() + 1).padStart(2, "0")
    + "-"
    + String(today.getDate()).padStart(2, "0");


document.getElementById("startDate").min =
    formattedDate;


// ==========================================
// INITIAL UI LOAD
// ==========================================

updateUI();


