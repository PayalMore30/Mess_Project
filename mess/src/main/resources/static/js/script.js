
/* =====================================================
   SAKSHIMESS - HOME PAGE SCRIPT
   Database menu, search, filters and database cart
===================================================== */

document.addEventListener("DOMContentLoaded", () => {
    initializeMobileMenu();
    initializeSearch();
    initializePlanButtons();
    initializeGallery();
    initializeHeroSlider();
    initializeTestimonials();

    loadDatabaseMenu();
});


/* =====================================================
   SAKSHIMESS - HOME PAGE SCRIPT
   Database menu, search, filters and database cart
===================================================== */

// TOAST NOTIFICATION
let toastTimer;

function showToast(message, type = "success") {
    let toast = document.getElementById("mealToast");

    if (!toast) {
        toast = document.createElement("div");
        toast.id = "mealToast";
        toast.className = "meal-toast";
        toast.setAttribute("role", "status");
        toast.setAttribute("aria-live", "polite");

        toast.innerHTML = `
            <span class="meal-toast-icon"></span>
            <span class="meal-toast-message"></span>
        `;

        document.body.appendChild(toast);
    }

    const icon = toast.querySelector(".meal-toast-icon");
    const messageElement = toast.querySelector(".meal-toast-message");

    icon.textContent = type === "success" ? "✓" : "!";
    messageElement.textContent = message;

    toast.style.borderLeftColor =
        type === "success" ? "#269b58" : "#d97706";

    toast.classList.add("show");

    clearTimeout(toastTimer);

    toastTimer = setTimeout(() => {
        toast.classList.remove("show");
    }, 2800);
}

document.addEventListener("DOMContentLoaded", () => {

    initializeMobileMenu();
    initializeSearch();
    initializePlanButtons();
    initializeGallery();
    initializeHeroSlider();
    initializeTestimonials();

    loadDatabaseMenu();

});


/* =====================================================
   1. MOBILE NAVIGATION
===================================================== */
function initializeMobileMenu() {
    const menuToggle = document.getElementById("menuToggle");
    const navMenu = document.querySelector(".nav-menu");

    if (menuToggle && navMenu) {
        menuToggle.addEventListener("click", () => {
            navMenu.classList.toggle("active");
        });
    }
}

/* =====================================================
   2. CSRF HEADERS FOR SPRING SECURITY
===================================================== */
function getCsrfHeaders() {
    const headers = {
        "Content-Type": "application/json"
    };

    const token = document.querySelector('meta[name="_csrf"]')?.content;
    const headerName =
        document.querySelector('meta[name="_csrf_header"]')?.content;

    if (token && headerName) {
        headers[headerName] = token;
    }

    return headers;
}

/* =====================================================
   3. LOGIN CHECK
===================================================== */
async function isUserLoggedIn() {
    try {
        const response = await fetch("/api/auth/status", {
            credentials: "same-origin",
            cache: "no-store"
        });

        if (!response.ok) return false;

        const data = await response.json();
        return data.loggedIn === true;
    } catch (error) {
        console.error("Login check failed:", error);
        return false;
    }
}

/* =====================================================
   4. LOAD MENU FROM DATABASE
===================================================== */
async function loadDatabaseMenu() {
    const grid = document.querySelector(".modern-food-grid");

    if (!grid) return;

    grid.innerHTML = "<p>Loading meals...</p>";

    try {
        const response = await fetch("/api/foods", {
            method: "GET",
            credentials: "same-origin",
            cache: "no-store"
        });

        if (!response.ok) {
            throw new Error("Unable to load meals. Status: " + response.status);
        }

        const foods = await response.json();

        if (!Array.isArray(foods)) {
            throw new Error("The food API did not return a list.");
        }

        // Only display available meals.
        
        // Only display available meals.
        const availableFoods = foods.filter(
            food => food.available !== false
        );

        if (availableFoods.length === 0) {
            grid.innerHTML = "<p>No meals are available right now.</p>";
            return;
        }

        grid.innerHTML = "";

        // Keep all database meals available for searching,
        // but display only the first 4 on the homepage.
        const homeFoods = availableFoods.slice(0, 4);

        homeFoods.forEach(food => {
            grid.appendChild(createFoodCard(food));
        });


        // Apply any search query passed in the page URL.
        const params = new URLSearchParams(window.location.search);
        const initialSearch = params.get("search");

        if (initialSearch) {
            const searchInput = document.getElementById("searchInput");

            if (searchInput) searchInput.value = initialSearch;

            searchDatabaseMenu(initialSearch);
        }

    } catch (error) {
        console.error("Failed to load database menu:", error);
        grid.innerHTML =
            "<p>Unable to load meals. Please refresh the page and try again.</p>";
    }
}

/* =====================================================
   5. CREATE FOOD CARD
===================================================== */
function createFoodCard(food) {
    const card = document.createElement("div");
    card.className = "modern-card";

    const category = String(food.category || "").toLowerCase();
    const foodType = String(food.foodType || "").toLowerCase();

    const isNonVeg =
        category.includes("nonveg") ||
        category.includes("non-veg") ||
        category.includes("non veg") ||
        foodType.includes("nonveg") ||
        foodType.includes("non-veg") ||
        foodType.includes("non veg");

    const isCombo =
        category.includes("combo") ||
        foodType.includes("combo");

    card.classList.add(isNonVeg ? "nonveg" : "veg");

    if (isCombo) card.classList.add("combos");

    const media = document.createElement("div");
    media.className = "card-media";

    const image = document.createElement("img");
    image.src = food.imageUrl || "/images/veg-thali.png";
    image.alt = food.name || "Meal";
    image.loading = "lazy";

    image.onerror = () => {
        image.onerror = null;
        image.src = "/images/veg-thali.png";
    };

    const dietTag = document.createElement("span");
    dietTag.className = "diet-tag " + (isNonVeg ? "nonveg" : "veg");
    dietTag.textContent = isNonVeg ? "Non-Veg" : "Pure Veg";

    const price = document.createElement("div");
    price.className = "floating-price";
    price.textContent = "₹" + Number(food.price || 0).toFixed(2);

    media.append(image, dietTag, price);

    const body = document.createElement("div");
    body.className = "card-body";

    const heading = document.createElement("h3");
    heading.textContent = food.name || "Meal";

    const description = document.createElement("p");
    description.textContent = food.description || "Freshly prepared meal.";

    const action = document.createElement("div");
    action.className = "card-action";

    const button = document.createElement("button");
    button.type = "button";
    button.className = "custom-add-btn";
    button.dataset.foodId = food.id;

    const buttonText = document.createElement("span");
    buttonText.textContent = "Add To Meal Box";

    const icon = document.createElement("i");
    icon.className = "fa-solid fa-plus";

    button.append(buttonText, icon);

    // Each button adds this exact database food ID.
    button.addEventListener("click", () => addFoodToCart(food, button));

    action.appendChild(button);
    body.append(heading, description, action);
    card.append(media, body);

    return card;
}

/* =====================================================
   6. SEARCH DATABASE MENU
===================================================== */
function initializeSearch() {
    const input = document.getElementById("searchInput");
    const button = document.getElementById("searchBtn");

    if (button && input) {
        button.addEventListener("click", () => {
            searchDatabaseMenu(input.value);
        });

        input.addEventListener("input", () => {
            searchDatabaseMenu(input.value);
        });

        input.addEventListener("keydown", event => {
            if (event.key === "Enter") {
                event.preventDefault();
                searchDatabaseMenu(input.value);
            }
        });
    }

    document.querySelectorAll(".search-tag-btn").forEach(tag => {
        tag.addEventListener("click", () => {
            if (!input) return;

            input.value = tag.textContent.trim();
            searchDatabaseMenu(input.value);

            document.getElementById("menu")?.scrollIntoView({
                behavior: "smooth"
            });
        });
    });
}

function searchDatabaseMenu(query) {
    const grid = document.querySelector(".modern-food-grid");
    if (!grid) return;

    const normalizedQuery = query.trim().toLowerCase();
    let visibleCount = 0;

    grid.querySelectorAll(".modern-card").forEach(card => {
        const name = card.querySelector("h3")?.textContent || "";
        const description = card.querySelector(".card-body p")?.textContent || "";

        const matches =
            name.toLowerCase().includes(normalizedQuery) ||
            description.toLowerCase().includes(normalizedQuery);

        card.hidden = !matches;

        if (matches) visibleCount++;
    });

    let message = document.getElementById("noSearchResults");

    if (!message) {
        message = document.createElement("p");
        message.id = "noSearchResults";
        message.style.textAlign = "center";
        message.style.padding = "20px";
        grid.insertAdjacentElement("afterend", message);
    }

    message.textContent = normalizedQuery
        ? `No meals found for "${query.trim()}". Try another search.`
        : "No meals are available right now.";

    message.hidden = visibleCount !== 0;
}

/* =====================================================
   7. CATEGORY FILTERS
===================================================== */
function filterCategory(category) {
    const grid = document.querySelector(".modern-food-grid");
    if (!grid) return;

    const searchInput = document.getElementById("searchInput");
    if (searchInput) searchInput.value = "";

    let visibleCount = 0;

    grid.querySelectorAll(".modern-card").forEach(card => {
        let show = true;

        if (category === "veg") {
            show = card.classList.contains("veg") &&
                   !card.classList.contains("nonveg");
        } else if (category === "nonveg") {
            show = card.classList.contains("nonveg");
        } else if (category === "combos") {
            show = card.classList.contains("combos");
        }

        card.hidden = !show;
        if (show) visibleCount++;
    });

    document.querySelectorAll(".menu-tabs .tab-btn").forEach(button => {
        button.classList.toggle(
            "active",
            button.getAttribute("onclick")?.includes(`'${category}'`)
        );
    });

    const message = document.getElementById("noSearchResults");

    if (message) {
        message.textContent = "No meals found in this category.";
        message.hidden = visibleCount !== 0;
    }
}

window.filterCategory = filterCategory;

/* =====================================================
   8. ADD TO DATABASE CART
===================================================== */

async function addFoodToCart(food, button) {
    if (!food || food.id == null) {
        showToast("Sorry, this meal could not be identified.", "error");
        return;
    }

    const loggedIn = await isUserLoggedIn();

    if (!loggedIn) {
        showToast("Please log in to add meals to your Meal Box.", "error");

        // Give the user time to see the message before redirecting.
        setTimeout(() => {
            window.location.href = "/login";
        }, 1800);

        return;
    }

    const originalHTML = button.innerHTML;
    button.disabled = true;

    const label = button.querySelector("span");
    if (label) label.textContent = "Adding...";

    try {
        const response = await fetch("/api/cart/add", {
            method: "POST",
            credentials: "same-origin",
            headers: getCsrfHeaders(),
            body: JSON.stringify({
                foodId: food.id,
                quantity: 1
            })
        });

        if (!response.ok) {
            const errorText = await response.text();
            console.error(
                "Cart API error:",
                response.status,
                errorText
            );

            if (response.status === 401) {
                showToast(
                    "Your session has expired. Please log in again.",
                    "error"
                );

                setTimeout(() => {
                    window.location.href = "/login";
                }, 1800);

                return;
            }

            if (response.status === 403) {
                showToast(
                    "Request blocked. Please refresh the page and try again.",
                    "error"
                );
                return;
            }

            throw new Error("Could not add meal to cart.");
        }

        // Success notification
        showToast(
            `${food.name || "Meal"} added to your Meal Box!`,
            "success"
        );

        // Refresh the cart count in the navbar.
        window.dispatchEvent(new Event("cartUpdated"));
        await refreshCartCount();

    } catch (error) {
        console.error("Add to cart error:", error);

        showToast(
            "Unable to add this meal. Please try again.",
            "error"
        );

    } finally {
        button.disabled = false;
        button.innerHTML = originalHTML;
    }
}

async function refreshCartCount() {
    const countElement = document.getElementById("cartCount");
    if (!countElement) return;

    try {
        const response = await fetch("/api/cart", {
            credentials: "same-origin",
            cache: "no-store"
        });

        if (!response.ok) return;

        const cart = await response.json();

        if (Array.isArray(cart)) {
            countElement.textContent = cart.reduce(
                (total, item) => total + Number(item.quantity || 0),
                0
            );
        }
    } catch (error) {
        console.error("Could not refresh cart count:", error);
    }
}

/* =====================================================
   9. PLAN BUTTONS
===================================================== */
function initializePlanButtons() {
    document.querySelectorAll(".plan-btn").forEach(button => {
        button.addEventListener("click", event => {
            event.preventDefault();
            window.location.href = "/login";
        });
    });
}

/* =====================================================
   10. GALLERY IMAGE CLICK
===================================================== */
function initializeGallery() {
    document.querySelectorAll(".gallery-item").forEach(item => {
        item.addEventListener("click", () => {
            const image = item.querySelector("img");

            if (image?.src) {
                window.open(image.src, "_blank", "noopener,noreferrer");
            }
        });
    });
}

/* =====================================================
   11. ROTATING HERO IMAGES
===================================================== */
function initializeHeroSlider() {
    const heroImg = document.getElementById("heroThaliImg");
    if (!heroImg) return;

    const images = [
        "/images/veg-thali.png",
        "/images/non-veg-thali.png"
    ];

    let index = 0;

    window.setInterval(() => {
        index = (index + 1) % images.length;

        heroImg.classList.add("fade-out");

        window.setTimeout(() => {
            heroImg.src = images[index];
            heroImg.classList.remove("fade-out");
        }, 600);
    }, 8000);
}

/* =====================================================
   12. TESTIMONIAL SLIDER
===================================================== */

function initializeTestimonials() {
    loadLatestReviews();
}

document.addEventListener("DOMContentLoaded", initializeTestimonials);

async function loadLatestReviews() {

    const track = document.getElementById("customerReviewList");
    if (!track) return;

    try {
        const response = await fetch("/api/reviews/latest", {
            credentials: "same-origin"
        });

        if (!response.ok) {
            throw new Error("Could not load reviews");
        }

        const reviews = await response.json();

        track.replaceChildren();

        if (!reviews || reviews.length === 0) {
            const message = document.createElement("p");
            message.className = "review-text";
            message.textContent =
                "No customer reviews yet. Be the first to share your feedback!";
            track.appendChild(message);
            return;
        }

        reviews.forEach(review => {

            const card = document.createElement("div");
            card.className = "testimonial-card";

            // Customer Avatar
            const avatarRing = document.createElement("div");
            avatarRing.className = "avatar-ring";

            const avatar = document.createElement("div");
            avatar.className = "customer-avatar";

            const userIcon = document.createElement("i");
            userIcon.className = "fa-solid fa-user";

            avatar.appendChild(userIcon);
            avatarRing.appendChild(avatar);

            // Rating Stars
            const rating = document.createElement("div");
            rating.className = "star-rating";

            const ratingValue = Math.max(
                0,
                Math.min(5, Number(review.rating) || 0)
            );

            rating.setAttribute(
                "aria-label",
                `${ratingValue} out of 5 stars`
            );

            for (let i = 1; i <= 5; i++) {
                const star = document.createElement("i");

                star.className = i <= ratingValue
                    ? "fa-solid fa-star"
                    : "fa-regular fa-star";

                rating.appendChild(star);
            }

            // Customer Review Comment
            const comment = document.createElement("p");
            comment.className = "review-text";
            comment.textContent = review.comment || "No written comment.";

            // Customer Information
            const customerInfo = document.createElement("div");
            customerInfo.className = "customer-info";

            const customerName = document.createElement("h4");

customerName.textContent =
    review.customerName || "Customer";

            const customerType = document.createElement("span");
            customerType.textContent = "Verified Customer Review";

            customerInfo.append(customerName, customerType);

            // Append all elements
            card.append(
                avatarRing,
                rating,
                comment,
                customerInfo
            );

            track.appendChild(card);
        });

    } catch (error) {
        console.error("Error loading customer reviews:", error);

        track.replaceChildren();

        const message = document.createElement("p");
        message.className = "review-text";
        message.textContent =
            "Customer reviews are temporarily unavailable.";

        track.appendChild(message);
    }
}
