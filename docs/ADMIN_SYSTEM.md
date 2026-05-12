# CAMP PA Admin System

## Purpose

The customer site is for browsing, booking, reviewing, and managing a personal rental profile.
The admin console is a separate back-office workspace for operational control: booking queues, stock control, customer access, review moderation, and revenue reporting.

## Front-end structure

- `src/main/resources/static/pages/customer/Home.html`, `rental.html`, `Booking.html`
  Customer-facing screens. They should not expose admin operations.

- `src/main/resources/static/pages/admin/Admin.html`
  Admin-only shell. It loads the admin session from `/api/admin/me`, then shows sections based on permissions.

- `src/main/resources/static/assets/js/admin.js`
  Admin front-end controller. It owns API calls, permission-based UI visibility, queue actions, inventory edits, role changes, review moderation, and reports.

- `src/main/resources/static/assets/css/admin.css`
  Admin-only layout and component styling. It is intentionally separate from the customer CSS so future back-office changes do not disturb the storefront.

## Back-end structure

- `UserRole`
  Defines account role groups. Current roles are `USER`, `STAFF`, and `ADMIN`.

- `Permission`
  Defines task-level capabilities such as `MANAGE_INVENTORY`, `MANAGE_USERS`, and `VIEW_REPORTS`.

- `RolePermissions`
  Maps each role to the permissions it owns. This keeps authorization decisions consistent.

- `AuthorizationService`
  Validates the session token and checks whether the current user has the required permission.

- `AuthController`
  Handles login, register, and session validation. Login responses include `role` and `permissions` so the front-end can route and render appropriately.

- `AdminController`
  Admin-only APIs for overview, operations queues, inventory, customer access, role assignment, notifications, and reports.

- `ReviewController`
  Public review reads remain available for visible reviews. Hidden review access, visibility changes, and deletion require `MANAGE_REVIEWS`.

## Permission model

- `USER`
  No admin permissions. Can use the customer-facing rental system only.

- `STAFF`
  Can operate booking queues, confirm payment/pickup/return, view stock and customer rental history, and reply to chat. It cannot edit stock, change roles, see revenue, or moderate reviews.

- `ADMIN`
  Receives all permissions:
  `VIEW_ADMIN`, `VIEW_OPERATIONS`, `MANAGE_BOOKINGS`, `MANAGE_INVENTORY`, `VIEW_CUSTOMERS`, `MANAGE_USERS`, `VIEW_REPORTS`, `MANAGE_REVIEWS`, `MANAGE_SETTINGS`.

## Why each admin module exists

- Overview
  Gives managers the daily operational picture without opening each module.

- Operations
  Handles pickup, return, upcoming, and overdue work. This is where staff keep rentals moving.

- Inventory
  Controls equipment records, stock, pricing, images, and featured products shown to customers.

- Customers & Access
  Lets staff inspect customer records and assign roles. Role changes are separated from normal customer profile editing.

- Reviews
  Lets admins moderate customer reviews without editing customer-side pages.

- Reports
  Shows revenue and booking counts for business checks.

## Default admin

`AdminBootstrap` creates a default admin only when no admin exists:

- username: `admin`
- password: `admin123`

Change this password or replace this bootstrap before production use.
