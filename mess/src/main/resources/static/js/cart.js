/* =====================================================
   MEALMATE CART JAVASCRIPT
===================================================== */


/* =====================================================
   GET CART FROM LOCAL STORAGE
===================================================== */

function getCart() {

    return JSON.parse(
        localStorage.getItem("mealmateCart")
    ) || [];

}



/* =====================================================
   SAVE CART
===================================================== */

function saveCart(cart) {

    localStorage.setItem(
        "mealmateCart",
        JSON.stringify(cart)
    );

    // Trigger update for current tab
    updateCartCount();

}



/* =====================================================
   LOAD CART
===================================================== */


async function loadCart() {
    const cartContainer = document.getElementById("cartItems");

    if (!cartContainer) {
        return;
    }

    cartContainer.innerHTML = "<p>Loading your cart...</p>";

    try {
        const response = await fetch("/api/cart", {
            method: "GET",
            credentials: "same-origin",
            cache: "no-store"
        });

        if (response.status === 401 || response.status === 403) {
            cartContainer.innerHTML =
                "<p>Please log in to view your cart.</p>";

            const countElement = document.getElementById("cartCount");
            if (countElement) {
                countElement.textContent = "0";
            }

            return;
        }

        if (!response.ok) {
            throw new Error("Cart API returned status " + response.status);
        }

        const cart = await response.json();

        if (!Array.isArray(cart)) {
            throw new Error("The cart API did not return a JSON array.");
        }

        // Display the items returned by the database API
        displayCart(cart);

        // Update the navbar count using database cart items
        const totalQuantity = cart.reduce(
            (total, item) => total + Number(item.quantity || 0),
            0
        );

        const countElement = document.getElementById("cartCount");
        if (countElement) {
            countElement.textContent = totalQuantity;
        }

    } catch (error) {
        console.error("Failed to load database cart:", error);

        cartContainer.innerHTML =
            "<p>Unable to load your cart. Please try again.</p>";
    }
}


async function getCsrfHeaders() {
    const headers = {
        "Content-Type": "application/json"
    };

    const token = document.querySelector('meta[name="_csrf"]')?.content;
    const headerName = document.querySelector('meta[name="_csrf_header"]')?.content;

    if (token && headerName) {
        headers[headerName] = token;
    }

    return headers;
}

async function updateDatabaseCart(url, method, body = null) {
    try {
        const options = {
            method,
            credentials: "same-origin",
            headers: await getCsrfHeaders()
        };

        if (body !== null) {
            options.body = JSON.stringify(body);
        }

        const response = await fetch(url, options);

        if (response.status === 401 || response.status === 403) {
            alert("Your session may have expired. Please log in again.");
            return false;
        }

        if (!response.ok) {
            const message = await response.text();
            console.error("Cart update failed:", response.status, message);
            alert("Unable to update your cart. Please try again.");
            return false;
        }

        window.dispatchEvent(new Event("cartUpdated"));
        await loadCart();
        return true;

    } catch (error) {
        console.error("Cart request failed:", error);
        alert("Unable to connect to the server.");
        return false;
    }
}


/* =====================================================
   DISPLAY CART
===================================================== */

function displayCart(cart) {

    const cartItems =
        document.getElementById("cartItems");

    const cartContent =
        document.getElementById("cartContent");

    const emptyCart =
        document.getElementById("emptyCart");


    /*
     * If cart is empty
     */

    if (cart.length === 0) {

        if (cartContent) cartContent.style.display = "none";

        if (emptyCart) emptyCart.style.display = "block";

        updateSummary([]);

        return;

    }


    /*
     * If cart contains items
     */

    if (cartContent) cartContent.style.display = "grid";

    if (emptyCart) emptyCart.style.display = "none";


    if (cartItems) {
        cartItems.innerHTML = "";

        cart.forEach(item => {

            cartItems.innerHTML += createCartItem(item);

        });
    }


    updateSummary(cart);

}



/* =====================================================
   CREATE CART ITEM
===================================================== */

function createCartItem(item) {

    const image =
        item.imageUrl &&
        item.imageUrl.trim() !== ""
            ? item.imageUrl
            : "https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=500&q=80";


    const itemTotal =
        Number(item.price) *
        Number(item.quantity);


    return `

        <div class="cart-item">


            <!-- IMAGE -->

            <div class="cart-item-image">

                <img
                    src="${image}"
                    alt="${item.name}"
                >

            </div>



            <!-- DETAILS -->

            <div class="cart-item-details">

                <h3>
                    ${item.name}
                </h3>

                <p>
                    MealMate Fresh Food
                </p>

                <div class="cart-item-price">

                    ₹${Number(item.price).toFixed(2)}
                    / item

                </div>


                <!-- QUANTITY -->

                <div class="quantity-box">

                    <button
                        class="quantity-btn"
                        onclick="decreaseQuantity(${item.id})">

                        <i class="fa-solid fa-minus"></i>

                    </button>


                    <span class="quantity-value">

                        ${item.quantity}

                    </span>


                    <button
                        class="quantity-btn"
                        onclick="increaseQuantity(${item.id})">

                        <i class="fa-solid fa-plus"></i>

                    </button>

                </div>

            </div>



            <!-- RIGHT -->

            <div class="cart-item-right">

                <div class="item-total">

                    ₹${itemTotal.toFixed(2)}

                </div>


                <button
                    class="remove-btn"
                    onclick="removeItem(${item.id})">

                    <i class="fa-solid fa-trash"></i>

                    Remove

                </button>

            </div>

        </div>

    `;

}



/* =====================================================
   INCREASE QUANTITY
===================================================== */


async function increaseQuantity(id) {
    // id is the cart row ID returned by GET /api/cart
    const cart = await fetch("/api/cart", {
        credentials: "same-origin",
        cache: "no-store"
    });

    if (!cart.ok) {
        alert("Unable to load your cart.");
        return;
    }

    const items = await cart.json();
    const item = items.find(item => Number(item.id) === Number(id));

    if (!item) {
        alert("Cart item not found.");
        return;
    }

    await updateDatabaseCart(
        `/api/cart/${id}`,
        "PUT",
        { quantity: Number(item.quantity) + 1 }
    );
}

/* =====================================================
   DECREASE QUANTITY
===================================================== */


async function decreaseQuantity(id) {
    const response = await fetch("/api/cart", {
        credentials: "same-origin",
        cache: "no-store"
    });

    if (!response.ok) {
        alert("Unable to load your cart.");
        return;
    }

    const items = await response.json();
    const item = items.find(item => Number(item.id) === Number(id));

    if (!item) {
        alert("Cart item not found.");
        return;
    }

    if (Number(item.quantity) <= 1) {
        await removeItem(id);
        return;
    }

    await updateDatabaseCart(
        `/api/cart/${id}`,
        "PUT",
        { quantity: Number(item.quantity) - 1 }
    );
}

/* =====================================================
   REMOVE ITEM
===================================================== */


async function removeItem(id) {
    const response = await fetch("/api/cart", {
        credentials: "same-origin",
        cache: "no-store"
    });

    if (!response.ok) {
        alert("Unable to load your cart.");
        return;
    }

    const items = await response.json();
    const item = items.find(item => Number(item.id) === Number(id));

    if (!item) {
        alert("Cart item not found.");
        return;
    }

    if (!confirm(`Remove ${item.name} from your cart?`)) {
        return;
    }

    await updateDatabaseCart(`/api/cart/${id}`, "DELETE");
}

/* =====================================================
   CLEAR CART
===================================================== */



async function clearCart() {
    if (!confirm("Are you sure you want to clear your entire cart?")) {
        return;
    }

    const headers = {};
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

    if (csrfToken && csrfHeader) {
        headers[csrfHeader] = csrfToken;
    }

    try {
        const response = await fetch("/api/cart", {
            method: "DELETE",
            credentials: "same-origin",
            headers: headers
        });

        if (!response.ok) {
            const errorText = await response.text();
            console.error("Clear cart failed:", response.status, errorText);

            alert(
                response.status === 401 || response.status === 403
                    ? "Please log in again or check your security token."
                    : "Could not clear the cart. Check the browser console."
            );
            return;
        }

        // Remove old local cart data, if any
        localStorage.removeItem("mealmateCart");

        // Refresh the cart from the database
        await loadCart();

        // Refresh navbar cart count
        const count = document.getElementById("cartCount");
        if (count) count.textContent = "0";

        alert("Your cart has been cleared successfully.");

    } catch (error) {
        console.error("Error clearing cart:", error);
        alert("Unable to connect to the server. Please try again.");
    }
}


/* =====================================================
   UPDATE CART SUMMARY
===================================================== */

function updateSummary(cart) {

    const summaryItems =
        document.getElementById("summaryItems");

    const subtotalElement =
        document.getElementById("subtotal");

    const deliveryElement =
        document.getElementById("deliveryCharge");

    const grandTotalElement =
        document.getElementById("grandTotal");


    if (!summaryItems || !subtotalElement || !deliveryElement || !grandTotalElement) {
        return;
    }


    /*
     * Total quantity
     */

    const totalItems =
        cart.reduce(
            (total, item) =>
                total + Number(item.quantity || 1),
            0
        );


    /*
     * Subtotal
     */

    const subtotal =
        cart.reduce(
            (total, item) =>
                total +
                (
                    Number(item.price) *
                    Number(item.quantity || 1)
                ),
            0
        );


    /*
     * Delivery charge
     *
     * ₹40 if subtotal is below ₹500
     * Free if subtotal >= ₹500
     */

    let deliveryCharge = 0;


    if (
        subtotal > 0 &&
        subtotal < 500
    ) {

        deliveryCharge = 40;

    }


    /*
     * Grand total
     */

    const grandTotal =
        subtotal +
        deliveryCharge;


    /*
     * Display
     */

    summaryItems.textContent =
        totalItems;


    subtotalElement.textContent =
        "₹" + subtotal.toFixed(2);


    deliveryElement.textContent =
        deliveryCharge === 0
            ? "FREE"
            : "₹" + deliveryCharge.toFixed(2);


    grandTotalElement.textContent =
        "₹" + grandTotal.toFixed(2);

}



/* =====================================================
   UPDATE NAVBAR CART COUNT (SUM OF ALL QUANTITIES)
===================================================== */

function updateCartCount() {

    const cartCount =
        document.getElementById("cartCount");


    if (!cartCount) {

        return;

    }


    const cart = getCart();


    const totalQuantity =
        cart.reduce(
            (total, item) =>
                total + Number(item.quantity || 1),
            0
        );


    cartCount.textContent =
        totalQuantity;

}



/* =====================================================
   LISTEN FOR LOCALSTORAGE CHANGES ACROSS TABS
===================================================== */

window.addEventListener("storage", function (event) {

    if (event.key === "mealmateCart") {

        loadCart();

    }

});



/* =====================================================
   INITIALIZE & BUTTON LISTENERS
===================================================== */

document.addEventListener(
    "DOMContentLoaded",
    function () {


        const clearCartBtn =
            document.getElementById(
                "clearCartBtn"
            );


        if (clearCartBtn) {

            clearCartBtn.addEventListener(
                "click",
                clearCart
            );

        }


        /*
         * Checkout button
         */

        const checkoutBtn =
            document.getElementById(
                "checkoutBtn"
            );


        if (checkoutBtn) {

           checkoutBtn.addEventListener("click", async function () {
			    const originalText = checkoutBtn.innerHTML;
			
			    checkoutBtn.disabled = true;
			    checkoutBtn.textContent = "Checking cart...";
			
			    try {
			        // Get the actual cart from the database
			        const response = await fetch("/api/cart", {
			            method: "GET",
			            credentials: "same-origin",
			            cache: "no-store"
			        });
			
			        if (response.status === 401 || response.status === 403) {
			            alert("Please log in to proceed to checkout.");
			            window.location.href = "/login";
			            return;
			        }
			
			        if (!response.ok) {
			            throw new Error("Unable to retrieve your cart.");
			        }
			
			        const cart = await response.json();
			
			        if (!Array.isArray(cart)) {
			            throw new Error("Invalid cart response.");
			        }
			
			        if (cart.length === 0) {
			            alert("Your cart is empty.");
			            return;
			        }
			
			        // Cart contains items: open the checkout page
			        window.location.href = "/checkout";
			
			    } catch (error) {
			        console.error("Checkout error:", error);
			        alert("Unable to proceed to checkout. Please try again.");
			    } finally {
			        checkoutBtn.disabled = false;
			        checkoutBtn.innerHTML = originalText;
			    }
			});

        }


        /*
         * Load cart
         */

        loadCart();

    }
);