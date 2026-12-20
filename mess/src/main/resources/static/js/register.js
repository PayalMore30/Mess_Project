document.addEventListener("DOMContentLoaded", function () {

    // =====================================================
    // GET FORM ELEMENTS
    // =====================================================

    const form = document.getElementById("registerForm");

    const fullName = document.getElementById("fullName");
    const email = document.getElementById("email");
    const mobile = document.getElementById("mobile");
    const password = document.getElementById("password");
    const confirmPassword = document.getElementById("confirmPassword");
    const city = document.getElementById("city");
    const pincode = document.getElementById("pincode");
    const terms = document.getElementById("terms");

    const passwordToggle = document.getElementById("passwordToggle");
    const confirmPasswordToggle =
        document.getElementById("confirmPasswordToggle");


    // =====================================================
    // 1. FULL NAME
    // Only letters and spaces
    // =====================================================

    if (fullName) {

        fullName.addEventListener("input", function () {

            // Remove numbers and special characters
            this.value = this.value.replace(/[^A-Za-z ]/g, "");

            // Remove multiple spaces
            this.value = this.value.replace(/\s{2,}/g, " ");

        });

    }


    // =====================================================
    // 2. CITY
    // Only letters and spaces
    // =====================================================

    if (city) {

        city.addEventListener("input", function () {

            this.value = this.value.replace(/[^A-Za-z ]/g, "");

            this.value = this.value.replace(/\s{2,}/g, " ");

        });

    }


    // =====================================================
    // 3. MOBILE NUMBER
    // Only numbers
    // Maximum 10 digits
    // =====================================================

    if (mobile) {

        mobile.addEventListener("input", function () {

            this.value = this.value.replace(/[^0-9]/g, "");

            if (this.value.length > 10) {
                this.value = this.value.substring(0, 10);
            }

        });

    }


    // =====================================================
    // 4. PINCODE
    // Only numbers
    // Maximum 6 digits
    // =====================================================

    if (pincode) {

        pincode.addEventListener("input", function () {

            this.value = this.value.replace(/[^0-9]/g, "");

            if (this.value.length > 6) {
                this.value = this.value.substring(0, 6);
            }

        });

    }


    // =====================================================
    // 5. PASSWORD SHOW / HIDE
    // =====================================================

    if (passwordToggle && password) {

        passwordToggle.addEventListener("click", function () {

            if (password.type === "password") {

                password.type = "text";

                this.innerHTML =
                    '<i class="fa-solid fa-eye-slash"></i>';

            } else {

                password.type = "password";

                this.innerHTML =
                    '<i class="fa-solid fa-eye"></i>';

            }

        });

    }


    // =====================================================
    // 6. CONFIRM PASSWORD SHOW / HIDE
    // =====================================================

    if (confirmPasswordToggle && confirmPassword) {

        confirmPasswordToggle.addEventListener("click", function () {

            if (confirmPassword.type === "password") {

                confirmPassword.type = "text";

                this.innerHTML =
                    '<i class="fa-solid fa-eye-slash"></i>';

            } else {

                confirmPassword.type = "password";

                this.innerHTML =
                    '<i class="fa-solid fa-eye"></i>';

            }

        });

    }


    // =====================================================
    // 7. PASSWORD STRENGTH
    // =====================================================

    if (password) {

        password.addEventListener("input", function () {

            const value = this.value;

            let strength = 0;

            if (value.length >= 8) {
                strength++;
            }

            if (/[A-Z]/.test(value)) {
                strength++;
            }

            if (/[a-z]/.test(value)) {
                strength++;
            }

            if (/[0-9]/.test(value)) {
                strength++;
            }

            if (/[^A-Za-z0-9]/.test(value)) {
                strength++;
            }

            let message = "";

            if (value.length === 0) {
                message = "";
            } else if (strength <= 2) {
                message = "Weak password";
            } else if (strength === 3 || strength === 4) {
                message = "Medium password";
            } else {
                message = "Strong password";
            }

            const strengthElement =
                document.getElementById("passwordStrength");

            if (strengthElement) {
                strengthElement.textContent = message;
            }

        });

    }


    // =====================================================
    // 8. CONFIRM PASSWORD
    // =====================================================

    if (confirmPassword) {

        confirmPassword.addEventListener("input", function () {

            const passwordMatch =
                document.getElementById("passwordMatch");

            if (!passwordMatch) {
                return;
            }

            if (this.value === "") {

                passwordMatch.textContent = "";

            } else if (this.value === password.value) {

                passwordMatch.textContent =
                    "Passwords match";

                passwordMatch.className =
                    "password-match success";

            } else {

                passwordMatch.textContent =
                    "Passwords do not match";

                passwordMatch.className =
                    "password-match error";

            }

        });

    }


    // =====================================================
    // 9. EMAIL VALIDATION
    // =====================================================

    if (email) {

        email.addEventListener("input", function () {

            this.value = this.value.trim();

        });

    }


    // =====================================================
    // 10. FORM SUBMISSION VALIDATION
    // =====================================================

    if (form) {

        form.addEventListener("submit", function (event) {

            let valid = true;


            // ---------------------------------------------
            // Full Name
            // ---------------------------------------------

            const namePattern = /^[A-Za-z ]+$/;

            if (
                !fullName.value.trim() ||
                !namePattern.test(fullName.value.trim())
            ) {

                showError(
                    fullName,
                    "Please enter a valid name using letters only."
                );

                valid = false;

            } else {

                clearError(fullName);

            }


            // ---------------------------------------------
            // Email
            // ---------------------------------------------

            const emailPattern =
                /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

            if (
                !email.value.trim() ||
                !emailPattern.test(email.value.trim())
            ) {

                showError(
                    email,
                    "Please enter a valid email address."
                );

                valid = false;

            } else {

                clearError(email);

            }


            // ---------------------------------------------
            // Mobile
            // ---------------------------------------------

            if (!/^[0-9]{10}$/.test(mobile.value)) {

                showError(
                    mobile,
                    "Mobile number must contain exactly 10 digits."
                );

                valid = false;

            } else {

                clearError(mobile);

            }


            // ---------------------------------------------
            // Password
            // ---------------------------------------------

            if (password.value.length < 8) {

                showError(
                    password,
                    "Password must contain at least 8 characters."
                );

                valid = false;

            } else {

                clearError(password);

            }


            // ---------------------------------------------
            // Confirm Password
            // ---------------------------------------------

            if (
                confirmPassword.value !== password.value ||
                confirmPassword.value === ""
            ) {

                showError(
                    confirmPassword,
                    "Passwords do not match."
                );

                valid = false;

            } else {

                clearError(confirmPassword);

            }


            // ---------------------------------------------
            // City
            // ---------------------------------------------

            if (
                !city.value.trim() ||
                !namePattern.test(city.value.trim())
            ) {

                showError(
                    city,
                    "Please enter a valid city name."
                );

                valid = false;

            } else {

                clearError(city);

            }


            // ---------------------------------------------
            // Pincode
            // ---------------------------------------------

            if (!/^[0-9]{6}$/.test(pincode.value)) {

                showError(
                    pincode,
                    "Pincode must contain exactly 6 digits."
                );

                valid = false;

            } else {

                clearError(pincode);

            }


            // ---------------------------------------------
            // Terms & Conditions
            // ---------------------------------------------

            if (terms && !terms.checked) {

                alert(
                    "Please accept the Terms & Conditions."
                );

                valid = false;

            }


            // ---------------------------------------------
            // STOP FORM IF INVALID
            // ---------------------------------------------

            if (!valid) {

                event.preventDefault();

                return;

            }

        });

    }


    // =====================================================
    // SHOW ERROR
    // =====================================================

    function showError(input, message) {

        input.classList.add("input-error");

        let errorElement =
            input.parentElement.querySelector(".field-error");

        if (!errorElement) {

            errorElement =
                document.createElement("small");

            errorElement.className =
                "field-error";

            input.parentElement.appendChild(
                errorElement
            );

        }

        errorElement.textContent = message;

    }


    // =====================================================
    // CLEAR ERROR
    // =====================================================

    function clearError(input) {

        input.classList.remove("input-error");

        const errorElement =
            input.parentElement.querySelector(".field-error");

        if (errorElement) {

            errorElement.remove();

        }

    }

});