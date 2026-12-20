
document.addEventListener("DOMContentLoaded", () => {
    const contactForm = document.getElementById("contactForm");
    const successMessage = document.getElementById("successMessage");

    if (!contactForm) return;

    contactForm.addEventListener("submit", async (event) => {
        event.preventDefault();

        // Get form values
        const fullName = document.getElementById("name").value.trim();
        const email = document.getElementById("email").value.trim();
        const phone = document.getElementById("phone").value.trim();
        const subject = document.getElementById("subject").value.trim();
        const message = document.getElementById("message").value.trim();

        // Clear previous errors
        ["nameError", "emailError", "phoneError",
         "subjectError", "messageError"].forEach(id => {
            document.getElementById(id).textContent = "";
        });

        successMessage.style.display = "none";

        // Basic validation
        let valid = true;

        if (!fullName) {
            document.getElementById("nameError").textContent =
                "Please enter your full name.";
            valid = false;
        }

        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            document.getElementById("emailError").textContent =
                "Please enter a valid email address.";
            valid = false;
        }

        if (!/^\d{10}$/.test(phone)) {
            document.getElementById("phoneError").textContent =
                "Please enter a valid 10-digit mobile number.";
            valid = false;
        }

        if (!subject) {
            document.getElementById("subjectError").textContent =
                "Please enter a subject.";
            valid = false;
        }

        if (!message) {
            document.getElementById("messageError").textContent =
                "Please enter your message.";
            valid = false;
        }

        if (!valid) return;

        const submitButton =
            contactForm.querySelector(".send-message-btn");

        const originalButtonHTML = submitButton.innerHTML;

        submitButton.disabled = true;
        submitButton.innerHTML =
            '<span>Sending...</span><i class="fa-solid fa-spinner fa-spin"></i>';

        try {
            // Read CSRF token if Spring Security provides one
            const csrfToken = document.querySelector(
                'meta[name="_csrf"]'
            )?.content;

            const csrfHeader = document.querySelector(
                'meta[name="_csrf_header"]'
            )?.content;

            const headers = {
                "Content-Type": "application/json"
            };

            if (csrfToken && csrfHeader) {
                headers[csrfHeader] = csrfToken;
            }

            // Send form data to Spring Boot
            const response = await fetch("/api/contact", {
                method: "POST",
                credentials: "same-origin",
                headers,
                body: JSON.stringify({
                    fullName,
                    email,
                    phone,
                    subject,
                    message
                })
            });

            const responseText = await response.text();

            if (!response.ok) {
                throw new Error(
                    responseText || "Unable to send your message."
                );
            }

            // Show success only after the database save succeeds
            successMessage.textContent =
                "Thank you! Your message has been sent successfully.";
            successMessage.style.display = "block";

            contactForm.reset();

            successMessage.scrollIntoView({
                behavior: "smooth",
                block: "nearest"
            });

        } catch (error) {
            console.error("Contact form error:", error);

            alert(
                error.message ||
                "Unable to send your message. Please try again."
            );
        } finally {
            submitButton.disabled = false;
            submitButton.innerHTML = originalButtonHTML;
        }
    });
});
