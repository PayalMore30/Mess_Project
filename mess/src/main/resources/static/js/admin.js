
document.addEventListener("DOMContentLoaded", function () {
    const modal = document.getElementById("adminConfirmModal");
    const title = document.getElementById("adminConfirmTitle");
    const message = document.getElementById("adminConfirmMessage");
    const cancelButton = document.getElementById("adminConfirmCancel");
    const proceedButton = document.getElementById("adminConfirmProceed");

    let pendingForm = null;

    function openModal(form) {
        if (!modal || !title || !message || !cancelButton || !proceedButton) {
            console.error("Confirmation modal elements are missing.");
            return;
        }

        pendingForm = form;

        title.textContent =
            form.dataset.confirmTitle || "Delete food item";

        message.textContent =
            form.dataset.confirmMessage ||
            "Are you sure you want to delete this food item?";

        proceedButton.textContent =
            form.dataset.confirmButton || "Yes, continue";

        modal.classList.add("is-open");
        modal.setAttribute("aria-hidden", "false");
    }

    function closeModal() {
        if (!modal) return;

        modal.classList.remove("is-open");
        modal.setAttribute("aria-hidden", "true");
        pendingForm = null;
    }

    // Open confirmation before submitting a delete form.
    document.addEventListener("submit", function (event) {
        const form = event.target;

        if (!(form instanceof HTMLFormElement)) return;
        if (!form.matches(".js-confirm-form")) return;

        event.preventDefault();
        openModal(form);
    });

    // CANCEL BUTTON
    if (cancelButton) {
        cancelButton.addEventListener("click", function (event) {
            event.preventDefault();
            event.stopPropagation();

            closeModal();
        });
    }

    // YES, CONTINUE BUTTON
    if (proceedButton) {
        proceedButton.addEventListener("click", function (event) {
            event.preventDefault();
            event.stopPropagation();

            if (!pendingForm) {
                console.error("No delete form is waiting for confirmation.");
                return;
            }

            const formToSubmit = pendingForm;

            // Prevent duplicate clicks.
            proceedButton.disabled = true;
            proceedButton.textContent = "Deleting...";

            // Close the modal without losing the saved form.
            pendingForm = null;
            modal.classList.remove("is-open");
            modal.setAttribute("aria-hidden", "true");

            // Submit directly to the form's Spring Boot endpoint.
            // Existing hidden CSRF fields are retained.
            HTMLFormElement.prototype.submit.call(formToSubmit);
        });
    }

    // Close when clicking elements marked for modal dismissal.
    if (modal) {
        modal.querySelectorAll("[data-modal-close]").forEach(function (element) {
            element.addEventListener("click", function (event) {
                event.preventDefault();
                closeModal();
            });
        });

        document.addEventListener("keydown", function (event) {
            if (
                event.key === "Escape" &&
                modal.classList.contains("is-open")
            ) {
                closeModal();
            }
        });
    }

    // Toast notifications for server-side flash messages.
    document.querySelectorAll(".flash-area .flash").forEach(function (toast) {
        toast.classList.add("toast-notification");

        const close = document.createElement("button");
        close.type = "button";
        close.className = "toast-close";
        close.setAttribute("aria-label", "Dismiss notification");
        close.innerHTML = "&times;";

        close.addEventListener("click", function () {
            toast.classList.add("toast-hide");
            window.setTimeout(function () {
                toast.remove();
            }, 250);
        });

        toast.appendChild(close);

        window.setTimeout(function () {
            if (!toast.isConnected) return;

            toast.classList.add("toast-hide");
            window.setTimeout(function () {
                toast.remove();
            }, 250);
        }, 4500);
    });
});
