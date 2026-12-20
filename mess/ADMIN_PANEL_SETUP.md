# Sakshi Mess Admin Panel Setup

This integration adds a Spring MVC/Thymeleaf admin console to the existing `com.mess` Spring Boot project.

## Included admin features
- Dashboard metrics and recent orders.
- Food menu create, edit, availability toggle, search, and delete.
- Order search/filter and order status updates.
- Customer/account listing and search (passwords are never shown).
- Food review moderation (view/delete).
- Contact inbox (view, email reply link, delete).
- Admin-only access for `/admin/**` and write operations on `/api/foods/**`.
- Admin login redirects to `/admin`; regular users still redirect to `/dashboard`.

## 1. Import into Eclipse
1. Back up your current project folder and database.
2. Extract this ZIP.
3. In Eclipse, use **File → Import → Existing Projects into Workspace** and select the extracted `mess` folder, or copy the changed files into your current project while keeping your existing configuration.
4. If Eclipse asks, choose **Maven → Update Project**, then **Project → Clean**.
5. Run `MessApplication.java`.

## 2. Create an admin account
For safety, public registration continues to assign the `USER` role. Register through the normal website first, then promote only your own account using MySQL Workbench or the MySQL command line:

```sql
USE mess;
UPDATE users
SET role = 'ADMIN'
WHERE email = 'your-registered-email@example.com';

SELECT id, full_name, email, role
FROM users
WHERE email = 'your-registered-email@example.com';
```

The returned role must be exactly `ADMIN` (not `ROLE_ADMIN`). The existing password remains hashed and unchanged. Log out and log back in so Spring Security reloads the role. The admin should be redirected to `http://localhost:8080/admin`.

If no account exists, register one first. Do not make public registration accept a role from the browser.

## 3. Routes
- `/admin` — Dashboard
- `/admin/foods` — Food menu
- `/admin/orders` — Orders
- `/admin/customers` — Customers
- `/admin/reviews` — Reviews
- `/admin/messages` — Contact messages

## Important notes
- Food image fields accept a URL or a path such as `/images/menu/chapati.jpg` under `src/main/resources/static`.
- Order value on the dashboard excludes cancelled orders; it is an order-value summary, not a verified payment/revenue report.
- Payment status is not automatically changed when an order is cancelled. Refunds must only be marked after a real refund has been processed with the payment provider.
- The existing project disables CSRF. This preserves current form behavior, but before production deployment enable CSRF protection and update every state-changing form accordingly.
- The build could not be run in this environment because Maven is not installed here. After importing into Eclipse, run **Maven → Update Project** and check the Problems/Console view. The uploaded project's original files are included along with the integration.
