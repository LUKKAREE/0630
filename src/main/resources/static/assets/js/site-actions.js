(function () {
    "use strict";

    function showActionToast(message) {
        if (typeof window.showToast === "function") {
            window.showToast(message);
            return;
        }
        const oldToast = document.getElementById("site-action-toast");
        if (oldToast) oldToast.remove();
        const toast = document.createElement("div");
        toast.id = "site-action-toast";
        toast.textContent = message;
        toast.style.cssText = [
            "position:fixed", "left:50%", "bottom:28px", "transform:translateX(-50%)",
            "z-index:1000000", "background:#4a6741", "color:#fff", "padding:12px 24px",
            "border-radius:999px", "font-family:Kanit,sans-serif", "box-shadow:0 8px 24px rgba(0,0,0,0.22)"
        ].join(";");
        document.body.appendChild(toast);
        setTimeout(() => toast.remove(), 2600);
    }

    function clearAuthState() {
        localStorage.removeItem("auth_token");
        localStorage.removeItem("currentUser");
        localStorage.removeItem("currentUserId");
        localStorage.removeItem("currentRole");
        localStorage.removeItem("isAdmin");
        localStorage.removeItem("currentDisplayName");
        localStorage.removeItem("camppa_profile_image");
        localStorage.removeItem("user_name");
        localStorage.removeItem("user_pass");
        sessionStorage.removeItem("camppa_selected_product");
        sessionStorage.removeItem("search_results");
        const guestMenu = document.getElementById("guest-menu");
        const userMenu = document.getElementById("user-menu");
        const displayUser = document.getElementById("display-username");
        if (guestMenu) guestMenu.style.display = "block";
        if (userMenu) userMenu.style.display = "none";
        if (displayUser) displayUser.textContent = "";
    }

    function normalizePageAnchors() {
        const path = window.location.pathname.toLowerCase();
        const onHome = path.endsWith("/home.html") || path === "/" || path === "";
        const routeMap = {
            "#how-to-rent": onHome ? "#how-to-rent" : "Home.html#how-to-rent",
            "#about-us": onHome ? "#about-us" : "Home.html#about-us",
            "#contact-us": onHome ? "#contact-us" : "Home.html#contact-us"
        };
        Object.keys(routeMap).forEach(hash => {
            document.querySelectorAll(`a[href="${hash}"]`).forEach(link => link.setAttribute("href", routeMap[hash]));
        });
    }

    function normalizeText(value) {
        return String(value || "")
            .toLowerCase()
            .normalize("NFKC")
            .replace(/[^\p{L}\p{N}\s]/gu, " ")
            .replace(/\s+/g, " ")
            .trim();
    }

    function levenshtein(a, b) {
        if (!a || !b) return Math.max(a.length, b.length);
        if (b.includes(a)) return 0;
        const target = b.slice(0, Math.max(a.length + 4, a.length));
        const prev = Array.from({ length: target.length + 1 }, (_, i) => i);
        const curr = new Array(target.length + 1);
        for (let i = 1; i <= a.length; i += 1) {
            curr[0] = i;
            for (let j = 1; j <= target.length; j += 1) {
                const cost = a[i - 1] === target[j - 1] ? 0 : 1;
                curr[j] = Math.min(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost);
            }
            for (let j = 0; j < curr.length; j += 1) prev[j] = curr[j];
        }
        return prev[target.length];
    }

    function cardText(card) {
        return normalizeText([
            card.querySelector("h3")?.textContent,
            card.dataset.category,
            card.querySelector(".details-content")?.textContent
        ].join(" "));
    }

    function matchesFuzzy(card, query) {
        const normalized = normalizeText(query);
        if (!normalized) return true;
        const haystack = cardText(card);
        if (haystack.includes(normalized)) return true;
        return haystack.split(" ").some(token => (
            token.length > 2 && levenshtein(normalized, token) <= Math.max(1, Math.floor(normalized.length / 3))
        ));
    }

    function selectedProductFromCard(card) {
        const cards = [...document.querySelectorAll(".product-card")];
        const index = Math.max(0, cards.indexOf(card));
        const title = card.querySelector("h3")?.textContent.trim() || "อุปกรณ์แคมป์ปิ้ง";
        const image = card.querySelector(".product-image img")?.getAttribute("src") || "/icon/TENT.jpg";
        const price = Number(card.dataset.price || card.querySelector(".product-info p")?.textContent.match(/\d+/)?.[0] || 0);
        const stock = Number(card.querySelector(".stock-count")?.textContent.match(/\d+/)?.[0] || 1);
        return {
            equipmentId: Number(card.dataset.equipmentId || index + 1 || 1),
            name: title,
            imageUrl: image,
            pricePerDay: price,
            stock,
            category: card.dataset.category || "all"
        };
    }

    function prepareProductCards() {
        document.querySelectorAll(".product-card").forEach((card, index) => {
            if (!card.dataset.equipmentId) card.dataset.equipmentId = String(index + 1);
            const button = card.querySelector(".btn-rent");
            if (button) button.type = "button";
        });
    }

    function goToBooking(card) {
        const selected = selectedProductFromCard(card);
        sessionStorage.setItem("camppa_selected_product", JSON.stringify(selected));
        window.location.href = `Booking.html?equipmentId=${encodeURIComponent(selected.equipmentId)}#bookings`;
    }

    function applyRentalFiltersFromUrl() {
        const grid = document.getElementById("product-grid");
        if (!grid) return;
        const params = new URLSearchParams(window.location.search);
        const search = params.get("search") || "";
        const category = (params.get("category") || params.get("cat") || "").toLowerCase();
        const priceSlider = document.getElementById("price-slider");
        const maxPrice = priceSlider ? Number(priceSlider.value || 2000) : 2000;

        const checkboxes = [...document.querySelectorAll(".filter-checkbox")];
        if (category) {
            checkboxes.forEach(cb => {
                cb.checked = category === "all" ? cb.value === "all" : cb.value === category;
            });
        }
        let checkedCategories = checkboxes.filter(cb => cb.checked && cb.value !== "all").map(cb => cb.value);
        const allChecked = checkboxes.some(cb => cb.value === "all" && cb.checked) || checkedCategories.length === 0;

        let visible = 0;
        document.querySelectorAll(".product-card").forEach(card => {
            const price = Number(card.dataset.price || 0);
            const categoryMatch = allChecked || checkedCategories.includes(card.dataset.category);
            const searchMatch = matchesFuzzy(card, search);
            const priceMatch = maxPrice >= 2000 || price <= maxPrice;
            const show = categoryMatch && searchMatch && priceMatch;
            card.style.display = show ? "flex" : "none";
            if (show) visible += 1;
        });
        const current = document.getElementById("current-count");
        const total = document.getElementById("total-count");
        if (current) current.textContent = String(visible);
        if (total) total.textContent = String(document.querySelectorAll(".product-card").length);
    }

    function bindDynamicRentalControls() {
        if (currentPageName() !== "rental.html") return;
        const grid = document.getElementById("product-grid");
        if (!grid) return;

        const priceSlider = document.getElementById("price-slider");
        const priceLimit = document.getElementById("price-limit");
        if (priceSlider && !priceSlider.dataset.dynamicBound) {
            priceSlider.dataset.dynamicBound = "1";
            priceSlider.addEventListener("input", event => {
                if (priceLimit) {
                    const value = Number(event.target.value || 2000);
                    priceLimit.textContent = value.toLocaleString("th-TH") + (value >= 2000 ? "+" : "");
                }
                applyRentalFiltersFromUrl();
            }, true);
        }

        document.querySelectorAll(".filter-checkbox").forEach(checkbox => {
            if (checkbox.dataset.dynamicBound) return;
            checkbox.dataset.dynamicBound = "1";
            checkbox.addEventListener("change", event => {
                const all = document.querySelector('.filter-checkbox[value="all"]');
                if (event.target.value === "all" && event.target.checked) {
                    document.querySelectorAll(".filter-checkbox").forEach(item => {
                        if (item !== event.target) item.checked = false;
                    });
                } else if (event.target.checked && all) {
                    all.checked = false;
                }
                if (![...document.querySelectorAll(".filter-checkbox")].some(item => item.checked) && all) all.checked = true;
                applyRentalFiltersFromUrl();
            }, true);
        });

        const sortSelect = document.getElementById("sort-select");
        if (sortSelect && !sortSelect.dataset.dynamicBound) {
            sortSelect.dataset.dynamicBound = "1";
            sortSelect.addEventListener("change", () => {
                const cards = [...document.querySelectorAll(".product-card")];
                cards.sort((a, b) => {
                    const priceA = Number(a.dataset.price || 0);
                    const priceB = Number(b.dataset.price || 0);
                    if (sortSelect.value === "low-to-high") return priceA - priceB;
                    if (sortSelect.value === "high-to-low") return priceB - priceA;
                    return Number(a.dataset.equipmentId || 0) - Number(b.dataset.equipmentId || 0);
                });
                cards.forEach(card => grid.appendChild(card));
                applyRentalFiltersFromUrl();
            }, true);
        }
    }

    function bindHomeSearch() {
        const input = document.getElementById("home-search-input");
        const button = document.getElementById("home-search-btn");
        const select = document.getElementById("home-category-select");
        if (!input && !button && !select) return;
        const run = event => {
            if (event) {
                event.preventDefault();
                event.stopImmediatePropagation();
            }
            const query = input?.value.trim() || "";
            const category = select?.value || "all";
            window.location.href = `rental.html?search=${encodeURIComponent(query)}&category=${encodeURIComponent(category)}`;
        };
        button?.addEventListener("click", run, true);
        input?.addEventListener("keydown", event => {
            if (event.key === "Enter") run(event);
        }, true);
        select?.addEventListener("change", run, true);
    }

    async function syncRoleFromToken() {
        const token = localStorage.getItem("auth_token");
        if (!token) {
            clearAuthState();
            return;
        }
        try {
            const response = await fetch("/api/auth/validate", {
                method: "POST",
                headers: { "Authorization": `Bearer ${token}` }
            });
            if (!response.ok) {
                clearAuthState();
                return;
            }
            const result = await response.json();
            const user = result.user || {};
            const role = String(user.role || result.role || "USER").toUpperCase();
            localStorage.setItem("currentRole", role);
            localStorage.setItem("isAdmin", role === "ADMIN" ? "true" : "false");
            if (user.id) localStorage.setItem("currentUserId", user.id);
            if (user.username) localStorage.setItem("currentUser", user.username);
            if (user.nickname || user.fullName || user.username) {
                localStorage.setItem("currentDisplayName", user.nickname || user.fullName || user.username);
            }
            if (user.profileImage) {
                localStorage.setItem("camppa_profile_image", user.profileImage);
            }
            applyStoredProfileIdentity();
        } catch (error) {
            clearAuthState();
            console.warn("Cannot sync role", error);
        }
    }

    function applyStoredProfileIdentity() {
        if (!localStorage.getItem("currentUser")) return;
        const displayName = localStorage.getItem("currentDisplayName") || localStorage.getItem("currentUser") || "";
        const image = localStorage.getItem("camppa_profile_image") || "";
        if (displayName) {
            const displayUser = document.getElementById("display-username");
            if (displayUser) displayUser.textContent = displayName;
        }
        if (image) {
            document.querySelectorAll(".avatar").forEach(img => { img.src = image; });
        }
    }

    function isAdminAccount() {
        if (!localStorage.getItem("auth_token")) return false;
        return String(localStorage.getItem("currentRole") || "").toUpperCase() === "ADMIN"
            || localStorage.getItem("isAdmin") === "true";
    }

    function isStaffAccount() {
        if (!localStorage.getItem("auth_token")) return false;
        return String(localStorage.getItem("currentRole") || "").toUpperCase() === "STAFF";
    }

    function isAdminPage() {
        return currentPageName() === "admin.html";
    }

    function isStaffPage() {
        return currentPageName() === "staff.html";
    }

    function isCustomerPage() {
        return [
            "",
            "home.html",
            "booking.html",
            "rental.html",
            "fqa.html",
            "policy.html",
            "login.html",
            "register.html"
        ].includes(currentPageName());
    }

    function redirectAdminToConsole() {
        if (!isAdminAccount() || isAdminPage() || !isCustomerPage()) return false;
        window.location.replace("/pages/admin/Admin.html");
        return true;
    }

    function redirectStaffToConsole() {
        if (!isStaffAccount() || isStaffPage() || !isCustomerPage()) return false;
        window.location.replace("/pages/staff/Staff.html");
        return true;
    }

    function applyRoleNavigation() {
        if (!isAdminAccount() && !isStaffAccount()) return;

        const navLinks = document.querySelector(".nav-links");
        if (navLinks && !document.getElementById("admin-nav-link")) {
            const li = document.createElement("li");
            li.id = "admin-nav-link";
            li.innerHTML = isAdminAccount()
                ? `<a href="/pages/admin/Admin.html">แผงผู้ดูแล</a>`
                : `<a href="/pages/staff/Staff.html">แผงพนักงาน</a>`;
            const loginItem = [...navLinks.querySelectorAll("li")].find(item => item.textContent.includes("เข้าสู่ระบบ"));
            if (loginItem) loginItem.replaceWith(li);
            else navLinks.appendChild(li);
        }

        document.querySelectorAll(".btn-rent, .btn-promo").forEach(button => {
            button.textContent = button.classList.contains("btn-rent") ? "จัดการสินค้า" : (isAdminAccount() ? "ไปหน้าแอดมิน" : "ไปหน้าพนักงาน");
        });
    }

    function bindGlobalButtonRouting() {
        document.addEventListener("click", event => {
            const rentButton = event.target.closest(".btn-rent, .btn-rent-again");
            if (rentButton && !rentButton.closest("#section-history")) {
                event.preventDefault();
                event.stopImmediatePropagation();
                if (isAdminAccount() || isStaffAccount()) {
                    window.location.href = isAdminAccount() ? "/pages/admin/Admin.html#stock" : "/pages/staff/Staff.html#stock";
                    return;
                }
                const card = rentButton.closest(".product-card");
                if (card) goToBooking(card);
                else window.location.href = "Booking.html#bookings";
                return;
            }

            const promoButton = event.target.closest(".btn-promo");
            if (promoButton) {
                event.preventDefault();
                window.location.href = isAdminAccount()
                    ? "/pages/admin/Admin.html"
                    : (isStaffAccount() ? "/pages/staff/Staff.html" : "Booking.html#section-notify-promo");
                return;
            }

            if (event.target.closest(".btn-social")) {
                event.preventDefault();
                showActionToast("ระบบเข้าสู่ระบบผ่านบัญชีภายนอกจะเชื่อมต่อในขั้นต่อไป");
            }
        }, true);
    }

    function escapeHtml(value) {
        return String(value ?? "").replace(/[&<>'"]/g, ch => ({
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            "'": "&#39;",
            '"': "&quot;"
        }[ch]));
    }

    function imageUrl(value) {
        const url = String(value || "").trim();
        if (!url) return "/icon/TENT.jpg";
        if (/^(https?:|data:|\/)/i.test(url)) return url;
        return `/${url.replace(/^\.?\//, "")}`;
    }

    function currentPageName() {
        return (window.location.pathname.split("/").pop() || "Home.html").toLowerCase();
    }

    function isCustomerProductPage() {
        const page = currentPageName();
        return page === "home.html" || page === "rental.html" || page === "";
    }

    function productDetailsText(product) {
        const description = product.description || "รายละเอียดอุปกรณ์จะอัปเดตจากระบบแอดมิน";
        return `
            <strong>รายละเอียดสินค้า:</strong><p>${escapeHtml(description)}</p>
            <strong>หมวดหมู่:</strong><p>${escapeHtml(product.category || "-")}</p>
            <strong>สถานะสต็อก:</strong><p>เหลือ ${Number(product.stock || 0).toLocaleString("th-TH")} ชิ้น</p>
        `;
    }

    function productCardHtml(product) {
        const id = Number(product.id || product.equipmentId || 0);
        const stock = Number(product.stock || 0);
        const disabled = stock <= 0 ? "disabled" : "";
        const buttonText = stock <= 0 ? "สินค้าหมด" : "เช่าชิ้นนี้";
        return `
            <div class="product-card" data-equipment-id="${id}" data-category="${escapeHtml(product.category || "all")}" data-price="${Number(product.pricePerDay || 0)}">
                <div class="product-image"><img src="${escapeHtml(imageUrl(product.imageUrl))}" alt="${escapeHtml(product.name || "อุปกรณ์ให้เช่า")}" onerror="this.onerror=null;this.src='/icon/TENT.jpg'"></div>
                <div class="product-info">
                    <h3>${escapeHtml(product.name || "อุปกรณ์ให้เช่า")}</h3>
                    <p>${Number(product.pricePerDay || 0).toLocaleString("th-TH")}บ. / คืน</p>
                    <p class="stock-status">จำนวน <span class="stock-count">${stock.toLocaleString("th-TH")}</span> ชิ้น</p>
                    <button class="btn-rent" ${disabled}>${buttonText}</button>
                </div>
                <div class="details-toggle" onclick="toggleDetails(this)">รายละเอียด ▼</div>
                <div class="details-content"><div class="inner-padding">${productDetailsText(product)}</div></div>
            </div>
        `;
    }

    function uniqueProducts(products) {
        const seenNames = new Set();
        const seenIds = new Set();
        return (Array.isArray(products) ? products : []).filter(product => {
            const idKey = String(product.id || product.equipmentId || "").trim();
            const nameKey = normalizeText(product.name || "");
            if (idKey && seenIds.has(idKey)) return false;
            if (nameKey && seenNames.has(nameKey)) return false;
            if (idKey) seenIds.add(idKey);
            if (nameKey) seenNames.add(nameKey);
            return true;
        });
    }

    async function fetchCustomerProducts() {
        const page = currentPageName();
        const params = new URLSearchParams(window.location.search);
        const url = page === "home.html" || page === ""
            ? "/api/products/featured"
            : params.get("category") && params.get("category") !== "all"
                ? `/api/equipments?category=${encodeURIComponent(params.get("category"))}`
                : "/api/equipments";
        const response = await fetch(url, { cache: "no-store" });
        if (!response.ok) throw new Error("Cannot load products");
        const products = uniqueProducts(await response.json());
        return page === "home.html" || page === "" ? products.slice(0, 3) : products;
    }

    async function renderProductsFromDatabase() {
        if (!isCustomerProductPage()) return;
        const grid = document.getElementById("product-grid") || document.querySelector(".product-grid");
        if (!grid) return;

        grid.dataset.dynamicProducts = "loading";
        try {
            const products = await fetchCustomerProducts();
            grid.innerHTML = products.length
                ? products.map(productCardHtml).join("")
                : `<div style="grid-column:1/-1;text-align:center;padding:40px;color:#777;">ยังไม่มีสินค้าในหมวดนี้</div>`;
            grid.dataset.dynamicProducts = "ready";
            prepareProductCards();
            bindDynamicRentalControls();
            applyRoleNavigation();
            applyRentalFiltersFromUrl();
            await loadProductReviews();
        } catch (error) {
            grid.dataset.dynamicProducts = "error";
            grid.insertAdjacentHTML("afterbegin", `<div style="grid-column:1/-1;text-align:center;padding:14px 18px;background:#fff4e5;color:#875f00;border-radius:8px;margin-bottom:16px;">โหลดข้อมูลสินค้าจากฐานข้อมูลไม่สำเร็จ กำลังแสดงข้อมูลเดิม</div>`);
            prepareProductCards();
            applyRentalFiltersFromUrl();
        }
    }

    window.addEventListener("storage", event => {
        if (event.key === "camppa_equipment_changed") renderProductsFromDatabase();
    });

    document.addEventListener("visibilitychange", () => {
        if (!document.hidden) renderProductsFromDatabase();
    });

    function formatReviewDate(value) {
        if (!value) return "-";
        return new Date(value).toLocaleDateString("th-TH", { day: "numeric", month: "short", year: "numeric" });
    }

    function renderStars(rating) {
        const value = Math.max(0, Math.min(5, Number(rating) || 0));
        return "★".repeat(value) + "☆".repeat(5 - value);
    }

    function renderReviewList(container, reviews) {
        if (!reviews.length) {
            container.innerHTML = `<div class="customer-review-empty">ยังไม่มีรีวิวสำหรับอุปกรณ์นี้</div>`;
            return;
        }
        container.innerHTML = reviews.map(review => `
            <article class="customer-review-card">
                <div class="customer-review-head">
                    <strong>${escapeHtml(review.username || "ลูกค้า CAMP PA")}</strong>
                    <span>${escapeHtml(formatReviewDate(review.createdAt))}</span>
                </div>
                <div class="customer-review-stars">${escapeHtml(renderStars(review.rating))}</div>
                <p>${escapeHtml(review.comment || "-")}</p>
            </article>
        `).join("");
    }

    async function loadProductReviews() {
        const cards = [...document.querySelectorAll(".product-card")];
        if (!cards.length) return;
        cards.forEach((card, index) => {
            if (!card.dataset.equipmentId) card.dataset.equipmentId = String(index + 1);
            const details = card.querySelector(".details-content .inner-padding");
            if (!details || details.querySelector(".customer-reviews")) return;
            details.insertAdjacentHTML("beforeend", `
                <section class="customer-reviews" aria-label="รีวิวจากผู้เช่า">
                    <h4>รีวิวจากผู้เช่า</h4>
                    <div class="customer-review-list" data-review-list>กำลังโหลดรีวิว...</div>
                </section>
            `);
        });

        await Promise.all(cards.map(async card => {
            const list = card.querySelector("[data-review-list]");
            const equipmentId = card.dataset.equipmentId;
            if (!list || !equipmentId) return;
            try {
                const response = await fetch(`/api/reviews/equipment/${encodeURIComponent(equipmentId)}`);
                if (!response.ok) throw new Error("Cannot load equipment reviews");
                renderReviewList(list, await response.json());
            } catch (error) {
                list.innerHTML = `<div class="customer-review-empty">โหลดรีวิวไม่สำเร็จ</div>`;
            }
        }));
    }

    window.addEventListener("DOMContentLoaded", async () => {
        normalizePageAnchors();
        applyStoredProfileIdentity();
        bindHomeSearch();
        bindGlobalButtonRouting();
        await syncRoleFromToken();
        if (redirectAdminToConsole()) return;
        if (redirectStaffToConsole()) return;
        await renderProductsFromDatabase();
        prepareProductCards();
        applyRoleNavigation();
        applyRentalFiltersFromUrl();
        loadProductReviews();
    });
}());
