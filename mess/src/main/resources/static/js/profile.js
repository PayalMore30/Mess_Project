
document.addEventListener("DOMContentLoaded", () => {
    const views = document.querySelectorAll(".view-section");
    const navButtons = document.querySelectorAll("[data-view]");
    const pageTitle = document.getElementById("pageTitle");

    function showView(viewId) {
        views.forEach((view) => {
            view.hidden = view.id !== viewId;
        });

        document.querySelectorAll(".nav-button").forEach((button) => {
            button.classList.toggle(
                "active",
                button.dataset.view === viewId
            );
        });

        if (pageTitle) {
            if (viewId === "profileView") {
                pageTitle.textContent = "My Profile";
            } else if (viewId === "ordersView") {
                pageTitle.textContent = "My Orders";
            } else {
                pageTitle.textContent = "Order Details";
            }
        }

        window.scrollTo({ top: 0, behavior: "smooth" });
    }

    navButtons.forEach((button) => {
        button.addEventListener("click", () => {
            showView(button.dataset.view);
        });
    });

    document.querySelectorAll(".order-open-button").forEach((button) => {
        button.addEventListener("click", () => {
            const orderId = button.dataset.orderId;
            const detailView = document.getElementById(
                `orderDetail-${orderId}`
            );

            if (detailView) {
                showView(detailView.id);
            }
        });
    });

    // Profile editing
    const editButton = document.getElementById("editProfileButton");
    const cancelButton = document.getElementById("cancelEditButton");
    const profileDetails = document.getElementById("profileDetails");
    const editForm = document.getElementById("profileEditForm");

    function toggleProfileEdit(editing) {
        if (!profileDetails || !editForm) return;

        profileDetails.hidden = editing;
        editForm.hidden = !editing;
        editButton.hidden = editing;
    }

    if (editButton) {
        editButton.addEventListener("click", () => {
            toggleProfileEdit(true);
        });
    }

    if (cancelButton) {
        cancelButton.addEventListener("click", () => {
            toggleProfileEdit(false);
        });
    }

    if (editForm) {
        editForm.addEventListener("submit", (event) => {
            const name = editForm.querySelector('[name="fullName"]')
                .value.trim();
            const mobile = editForm.querySelector('[name="mobile"]')
                .value.trim();
            const pincode = editForm.querySelector('[name="pincode"]')
                .value.trim();

            if (!name) {
                event.preventDefault();
                alert("Please enter your name.");
                return;
            }

            if (!/^[0-9]{10}$/.test(mobile)) {
                event.preventDefault();
                alert("Enter a valid 10-digit mobile number.");
                return;
            }

            if (pincode && !/^[0-9]{6}$/.test(pincode)) {
                event.preventDefault();
                alert("PIN code must contain exactly 6 digits.");
            }
        });
    }

    // Feedback validation
    document.querySelectorAll(".feedback-form").forEach((form) => {
        form.addEventListener("submit", (event) => {
            const rating = form.querySelector('[name="rating"]').value;

            if (!rating) {
                event.preventDefault();
                alert("Please select a rating.");
            }
        });
    });

    // Start with the profile only
    showView("profileView");
});

document.querySelectorAll(".cancel-form").forEach((form) => {
    form.addEventListener("submit", (event) => {
        const reason = form
            .querySelector('[name="cancellationReason"]')
            .value;

        if (!reason) {
            event.preventDefault();
            alert("Please select a cancellation reason.");
            return;
        }

        const confirmed = window.confirm(
            "Are you sure you want to cancel this order? " +
            "This action cannot be undone."
        );

        if (!confirmed) {
            event.preventDefault();
        }
    });
});


document.addEventListener("DOMContentLoaded", function () {

    document.querySelectorAll(".cancel-subscription-form")
        .forEach(function (form) {

            form.addEventListener("submit", function (event) {
                const confirmed = window.confirm(
                    "Are you sure you want to cancel this subscription?"
                );

                if (!confirmed) {
                    event.preventDefault();
                }
            });
        });


    document.querySelectorAll(".delete-subscription-form")
        .forEach(function (form) {

            form.addEventListener("submit", function (event) {
                const confirmed = window.confirm(
                    "Are you sure you want to remove this subscription from your profile?"
                );

                if (!confirmed) {
                    event.preventDefault();
                }
            });
        });

});

