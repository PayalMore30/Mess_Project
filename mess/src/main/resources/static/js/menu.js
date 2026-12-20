// ==========================================
// MEALMATE MENU JAVASCRIPT
// ==========================================


// API URL

const API_URL = "/api/foods";


// Get HTML elements

const foodContainer =
    document.getElementById("foodContainer");

const loadingMessage =
    document.getElementById("loadingMessage");

const errorMessage =
    document.getElementById("errorMessage");

const noFoodMessage =
    document.getElementById("noFoodMessage");

const foodSearch =
    document.getElementById("foodSearch");

const searchButton =
    document.getElementById("searchButton");

const categoryButtons =
    document.querySelectorAll(".category-btn");


// Store all foods

let allFoods = [];


// Current category

let selectedCategory = "All";


// ==========================================
// LOAD FOOD FROM SPRING BOOT
// ==========================================

async function loadFoods() {

    try {

        loadingMessage.style.display = "block";

        errorMessage.style.display = "none";

        const response =
            await fetch(API_URL);


        if (!response.ok) {

            throw new Error(
                "Failed to load food items"
            );

        }


        allFoods =
            await response.json();


        loadingMessage.style.display = "none";


        displayFoods(allFoods);


    } catch (error) {

        console.error(error);


        loadingMessage.style.display = "none";

        errorMessage.style.display = "block";

    }

}



// ==========================================
// DISPLAY FOOD ITEMS
// ==========================================

function displayFoods(foods) {

    foodContainer.innerHTML = "";

    if (foods.length === 0) {

        noFoodMessage.style.display = "block";

        return;
    }

    noFoodMessage.style.display = "none";


    foods.forEach(function (food) {

        const foodCard =
            document.createElement("div");


        // Card class
        foodCard.className =
            "food-card-item";


        // Make entire card clickable
        foodCard.style.cursor = "pointer";


        // Open food details page
        foodCard.addEventListener("click", function () {

            window.location.href =
                "/food/" + food.id;

        });


        foodCard.innerHTML = `

            <div class="food-image">

                <img
                    src="${food.imageUrl}"
                    alt="${food.name}"
                >

                


                ${
                    food.foodType === "Veg"

                    ? `
                        <span class="veg-badge">
                            <i class="fa-solid fa-leaf"></i>
                            Veg
                        </span>
                    `

                    : `
                        <span class="nonveg-badge">
                            <i class="fa-solid fa-drumstick-bite"></i>
                            Non-Veg
                        </span>
                    `
                }


                ${
                    food.available === false

                    ? `
                        <div class="unavailable-overlay">
                            Currently Unavailable
                        </div>
                    `

                    : ""
                }

            </div>


            <div class="food-info">

                <h3>
                    ${food.name}
                </h3>


                <p>
                    ${food.description || ""}
                </p>


                <div class="food-bottom">

                    <div class="price-box">

                        <span class="currency">
                            ₹
                        </span>

                        <span class="amount">
                            ${food.price}
                        </span>

                    </div>


                    <button
                        type="button"
                        class="add-cart-btn"
                        onclick="addToCart(event, ${food.id})"
                        ${food.available === false ? "disabled" : ""}
                    >

                        <i class="fa-solid fa-cart-plus"></i>

                        Add to Cart

                    </button>

                </div>

            </div>
        `;


        foodContainer.appendChild(foodCard);

    });
}



// ==========================================
// SEARCH FOOD
// ==========================================

// ==========================================
// SEARCH FOOD & CATEGORY FILTER
// ==========================================

// ==========================================
// SEARCH FOOD & CATEGORY FILTER
// ==========================================

function searchFoods() {

    const searchText =
        foodSearch.value
            .toLowerCase()
            .trim();

    const filteredFoods =
        allFoods.filter(function(food) {

            // Match text search across name and description
            const matchesSearch =
                food.name.toLowerCase().includes(searchText) ||
                (food.description && food.description.toLowerCase().includes(searchText));

            // Helper check for non-veg indicator
            const categoryLower = (food.category || "").toLowerCase();
            const nameLower = (food.name || "").toLowerCase();

            const isExplicitlyNonVeg =
                food.isVeg === false ||
                food.veg === false ||
                food.type === "NON_VEG" ||
                categoryLower.includes("non-veg") ||
                categoryLower.includes("nonveg") ||
                nameLower.includes("chicken") ||
                nameLower.includes("mutton") ||
                nameLower.includes("egg") ||
                nameLower.includes("fish");

            let matchesCategory = false;

            if (selectedCategory === "All") {
                matchesCategory = true;
            } else if (selectedCategory === "Veg") {
                matchesCategory = !isExplicitlyNonVeg;
            } else if (selectedCategory === "Non-Veg") {
                matchesCategory = isExplicitlyNonVeg;
            }

            return matchesSearch && matchesCategory;
        });

    displayFoods(filteredFoods);
}

// Search button

searchButton.addEventListener(
    "click",
    searchFoods
);



// Search while typing

foodSearch.addEventListener(
    "input",
    searchFoods
);



// ==========================================
// CATEGORY FILTER
// ==========================================

categoryButtons.forEach(
    function(button) {


        button.addEventListener(
            "click",
            function() {


                categoryButtons.forEach(
                    function(btn) {

                        btn.classList.remove(
                            "active"
                        );

                    }
                );


                button.classList.add(
                    "active"
                );


                selectedCategory =
                    button.dataset.category;


                searchFoods();

            }
        );

    }
);



// ==========================================
// ADD TO CART
// ==========================================

// ==========================================
// 5. ADD TO CART
// ==========================================

// ==========================================
// ADD TO CART
// ==========================================

// ==========================================
// ADD TO CART
// ==========================================

// ==========================================
// ADD TO CART (PERMANENT TOAST UNTIL CLOSED)
// ==========================================


async function addFoodToDatabaseCart(foodId, quantity = 1) {
    const headers = {
        "Content-Type": "application/json"
    };

    // Include CSRF token if Spring Security provides one in the page
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

    if (csrfToken && csrfHeader) {
        headers[csrfHeader] = csrfToken;
    }

    const response = await fetch("/api/cart/add", {
        method: "POST",
        credentials: "same-origin",
        headers: headers,
        body: JSON.stringify({
            foodId: Number(foodId),
            quantity: Number(quantity)
        })
    });

    if (response.status === 401) {
        showToast("Please login to add items to your cart.", "warning");
        return false;
    }

    if (!response.ok) {
        showToast("Unable to add item to your cart.", "error");
        return false;
    }

    window.dispatchEvent(new Event("cartUpdated"));
    return true;
}


async function addToCart(event, foodId) {
    if (event) {
        event.preventDefault();
        event.stopPropagation(); // Prevents parent click events from triggering page navigation
    }

    // Check login status
    const loggedIn = await isUserLoggedIn();

    if (!loggedIn) {
        showToast(
            "🔐 Please login or create an account to add items to your cart.",
            "warning",
            true
        );
        return; // Stops here completely so no redirect happens automatically
    }

    // ... Rest of your addToCart logic ..

    // ==========================================
    // FIND FOOD
    // ==========================================
    const selectedFood = allFoods.find(food => food.id === foodId);

    if (!selectedFood) {

        showToast(
            "❌ Item could not be found.",
            "error"
        );

        return;
    }


    // ==========================================
    // CHECK AVAILABILITY
    // ==========================================
    if (selectedFood.available === false) {

        showToast(
            "⚠️ This item is currently out of stock.",
            "warning"
        );

        return;
    }


    // ==========================================
    // GET CART & SAVE
    // ==========================================
    
const added = await addFoodToDatabaseCart(selectedFood.id, 1);

if (!added) {
    return;
}



    // ==========================================
    // SUCCESS MESSAGE (PERMANENT)
    // ==========================================
    showToast(
        "🛒 " + selectedFood.name + " added to your cart!",
        "success"
    );
}


// ==========================================
// SHOW TOAST MESSAGE (NO AUTO-REMOVE TIMEOUT)
// ==========================================

function showToast(message, type = "success", showLoginBtn = false) {

    // Remove any existing toast
    const oldToast = document.querySelector(".custom-toast");

    if (oldToast) {
        oldToast.remove();
    }

    // Create toast
    const toast = document.createElement("div");

    toast.className = "custom-toast " + type;

    let actionButtonHtml = "";

    if (type === "success") {
        actionButtonHtml = `
            <button class="toast-cart-btn" onclick="window.location.href='/cart'">
                View Cart
            </button>
        `;
    } else if (showLoginBtn) {
        const currentPage = window.location.pathname;
        actionButtonHtml = `
            <button class="toast-cart-btn" onclick="window.location.href='/login?redirect=${encodeURIComponent(currentPage)}'">
                Login Now
            </button>
        `;
    }

    toast.innerHTML = `
        <div class="toast-icon">
            ${
                type === "success"
                    ? '<i class="fa-solid fa-circle-check"></i>'
                    : type === "warning"
                    ? '<i class="fa-solid fa-circle-exclamation"></i>'
                    : '<i class="fa-solid fa-circle-xmark"></i>'
            }
        </div>

        <div class="toast-message">
            ${message}
        </div>

        ${actionButtonHtml}

        <button class="toast-close" onclick="closeToast()">
            <i class="fa-solid fa-xmark"></i>
        </button>
    `;

    document.body.appendChild(toast);

    // NO setTimeout(...) HERE - Toast will stay visible indefinitely until manually closed!
}


// ==========================================
// CLOSE TOAST MANUALLY
// ==========================================

function closeToast() {

    const toast = document.querySelector(".custom-toast");

    if (toast) {

        toast.classList.add("hide");

        setTimeout(function () {
            if (document.body.contains(toast)) {
                toast.remove();
            }
        }, 300);
    }
}
async function isUserLoggedIn() {

    try {

        const response = await fetch("/api/auth/status", {
            method: "GET",
            credentials: "same-origin"
        });

        if (!response.ok) {
            return false;
        }

        const data = await response.json();

        return data.loggedIn === true;

    } catch (error) {

        console.error("Authentication check failed:", error);

        return false;
    }
}

 
// ==========================================
// UPDATE CART COUNT
// ==========================================

function updateCartCount() {


    const cart =
        JSON.parse(

            localStorage.getItem(
                "mealmateCart"
            )

        ) || [];


    const cartCount =
        document.getElementById(
            "cartCount"
        );


    if (cartCount) {

        cartCount.textContent =
            cart.length;

    }

}



// ==========================================
// INITIALIZE PAGE
// ==========================================

loadFoods();

updateCartCount();