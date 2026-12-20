/* =====================================================
   NAVBAR CART COUNT
===================================================== */


async function updateNavbarCartCount() {
    const countElement = document.getElementById("cartCount");

    if (!countElement) return;

    // Default count when no user is logged in
    countElement.textContent = "0";

    try {
        const response = await fetch("/api/cart", {
            method: "GET",
            credentials: "same-origin",
            cache: "no-store"
        });

        if (!response.ok) return;

        const cart = await response.json();

        const totalQuantity = cart.reduce(
            (total, item) =>
                total + Number(item.quantity || 0),
            0
        );

        countElement.textContent = totalQuantity;

    } catch (error) {
        console.error("Unable to load cart count:", error);
        countElement.textContent = "0";
    }
}

document.addEventListener("DOMContentLoaded", () => {
    updateNavbarCartCount();
});

// Call this event after adding, updating or removing cart items.
window.addEventListener("cartUpdated", updateNavbarCartCount);



/* =====================================================
   UPDATE WHEN PAGE LOADS
===================================================== */

document.addEventListener(
    "DOMContentLoaded",
    function () {

        updateNavbarCartCount();

    }
);


/* =====================================================
   UPDATE WHEN CART CHANGES IN ANOTHER TAB
===================================================== */

window.addEventListener(
    "storage",
    function (event) {

        if (event.key === "mealmateCart") {

            updateNavbarCartCount();

        }

    }
);