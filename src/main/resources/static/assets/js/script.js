(function () {
    "use strict";

    const STORAGE = {
        currentUser: "currentUser",
        points: "camppa_points",
        pointsHistory: "camppa_points_history"
    };

    function authHeaders(extra = {}) {
        const token = localStorage.getItem("auth_token");
        return {
            ...extra,
            ...(token ? { "Authorization": `Bearer ${token}` } : {})
        };
    }

    const SECTION_DEFAULTS = {
        "rent-submenu": ["section-upcoming", "sub-upcoming"],
        "points-submenu": ["section-points-overview", "sub-points-overview"],
        "payment-submenu": ["section-payment", "sub-payment"],
        "notify-submenu": ["section-notify-return-upcoming", "sub-notify-return"],
        "profile-submenu": ["section-profile", "sub-profile-info"]
    };

    const ROUTES = {
        profile: ["profile-submenu", "sidebar-profile-parent", "section-profile", "sub-profile-info"],
        points: ["points-submenu", "sidebar-points-parent", "section-points-overview", "sub-points-overview"],
        redeem: ["points-submenu", "sidebar-points-parent", "section-points-redeem", "sub-points-redeem"],
        privilege: ["points-submenu", "sidebar-points-parent", "section-points-privilege", "sub-points-privilege"],
        rewards: ["points-submenu", "sidebar-points-parent", "section-points-privilege", "sub-points-privilege"],
        reward: ["points-submenu", "sidebar-points-parent", "section-points-privilege", "sub-points-privilege"],
        "special-rewards": ["points-submenu", "sidebar-points-parent", "section-points-privilege", "sub-points-privilege"],
        "points-privilege": ["points-submenu", "sidebar-points-parent", "section-points-privilege", "sub-points-privilege"],
        payment: ["payment-submenu", "sidebar-payment-parent", "section-payment", "sub-payment"],
        notify: ["notify-submenu", "sidebar-notify-parent", "section-notify-return-upcoming", "sub-notify-return"],
        bookings: ["rent-submenu", "sidebar-rent-parent", "section-upcoming", "sub-upcoming"]
    };

    const SECTION_GROUPS = {
        rent: {
            parent: "sidebar-rent-parent",
            label: "sidebar-rent-label",
            sub: "rent-submenu",
            sections: ["section-upcoming", "section-active", "section-history"]
        },
        points: {
            parent: "sidebar-points-parent",
            label: "sidebar-points-label",
            sub: "points-submenu",
            sections: ["section-points-overview", "section-points-history", "section-points-redeem", "section-points-privilege"]
        },
        payment: {
            parent: "sidebar-payment-parent",
            label: "sidebar-payment-label",
            sub: "payment-submenu",
            sections: ["section-payment"]
        },
        notify: {
            parent: "sidebar-notify-parent",
            label: "sidebar-notify-label",
            sub: "notify-submenu",
            sections: ["section-notify-return-upcoming", "section-notify-return-late", "section-notify-promo"]
        },
        profile: {
            parent: "sidebar-profile-parent",
            label: "sidebar-profile-label",
            sub: "profile-submenu",
            sections: ["section-profile"]
        },
        settings: {
            parent: "sidebar-settings-item",
            label: "sidebar-settings-label",
            sub: null,
            sections: ["section-settings"]
        }
    };

    const SECTION_TO_GROUP = Object.keys(SECTION_GROUPS).reduce((acc, key) => {
        SECTION_GROUPS[key].sections.forEach(section => acc[section] = key);
        return acc;
    }, {});

    const SECTION_TO_SUB = {
        "section-upcoming": "sub-upcoming",
        "section-active": "sub-active",
        "section-history": "sub-history",
        "section-points-overview": "sub-points-overview",
        "section-points-history": "sub-points-history",
        "section-points-redeem": "sub-points-redeem",
        "section-points-privilege": "sub-points-privilege",
        "section-payment": "sub-payment",
        "section-notify-return-upcoming": "sub-notify-return",
        "section-notify-return-late": "sub-notify-return",
        "section-notify-promo": "sub-notify-promo",
        "section-profile": "sub-profile-info"
    };

    const BOOKING = {
        pricePerDay: 750,
        deposit: 450,
        discount: 50,
        maxStock: 7
    };

    function $(id) {
        return document.getElementById(id);
    }

    function setText(id, value) {
        const element = $(id);
        if (element) element.textContent = value;
    }

    function formatNumber(value) {
        return Number(value || 0).toLocaleString("th-TH");
    }

    function dateValue(date) {
        return date.toISOString().slice(0, 10);
    }

    function getSelectedProduct() {
        const params = new URLSearchParams(window.location.search);
        const fromSession = sessionStorage.getItem("camppa_selected_product");
        let selected = null;
        if (fromSession) {
            try {
                selected = JSON.parse(fromSession);
            } catch (error) {
                selected = null;
            }
        }
        if (!selected) selected = {};
        if (params.get("equipmentId")) selected.equipmentId = Number(params.get("equipmentId"));
        return {
            equipmentId: Number(selected.equipmentId || 1),
            name: selected.name || "เต็นท์โดม 4 คน - แบรนด์ CampPro",
            imageUrl: selected.imageUrl || "/icon/TENT.jpg",
            pricePerDay: Number(selected.pricePerDay || 750),
            stock: Number(selected.stock || 7),
            category: selected.category || "tent"
        };
    }

    async function fetchSelectedProductFromDatabase() {
        const selected = getSelectedProduct();
        try {
            const response = await fetch("/api/equipments", { cache: "no-store" });
            if (!response.ok) throw new Error("Cannot load equipments");
            const list = await response.json();
            const found = list.find(item => Number(item.id) === Number(selected.equipmentId));
            if (!found) return selected;
            const latest = {
                equipmentId: Number(found.id || selected.equipmentId || 1),
                name: found.name || selected.name,
                imageUrl: found.imageUrl || selected.imageUrl,
                pricePerDay: Number(found.pricePerDay || selected.pricePerDay || 0),
                stock: Number(found.stock || 0),
                category: found.category || selected.category
            };
            sessionStorage.setItem("camppa_selected_product", JSON.stringify(latest));
            return latest;
        } catch (error) {
            console.warn("Cannot sync selected equipment", error);
            return selected;
        }
    }

    async function applySelectedProductToBooking() {
        const selected = await fetchSelectedProductFromDatabase();
        BOOKING.equipmentId = selected.equipmentId;
        BOOKING.pricePerDay = selected.pricePerDay;
        BOOKING.deposit = Math.round(selected.pricePerDay * 0.6);
        BOOKING.discount = selected.pricePerDay >= 500 ? 50 : 0;
        BOOKING.maxStock = Math.max(0, selected.stock);

        const title = document.querySelector("#section-upcoming .checkout-item-title");
        const image = document.querySelector("#section-upcoming .checkout-main-img");
        const stock = document.querySelector("#section-upcoming .stock-left");
        const price = document.querySelector("#section-upcoming .checkout-price");
        const confirmBtn = document.querySelector("#section-upcoming .btn-confirm-booking");
        if (title) title.textContent = selected.name;
        if (image) image.src = selected.imageUrl;
        if (stock) stock.textContent = `เหลือจำนวน ${selected.stock} ชิ้น`;
        if (price) price.textContent = `${formatNumber(selected.pricePerDay)}บ./วัน`;
        if (confirmBtn) {
            confirmBtn.disabled = selected.stock <= 0;
            confirmBtn.textContent = selected.stock <= 0 ? "สินค้าหมด" : "ยืนยันการจอง";
        }
    }

    function showToast(message) {
        const oldToast = $("app-toast");
        if (oldToast) oldToast.remove();

        const toast = document.createElement("div");
        toast.id = "app-toast";
        toast.textContent = message;
        toast.style.cssText = [
            "position:fixed",
            "left:50%",
            "bottom:30px",
            "transform:translateX(-50%)",
            "background:#4a6741",
            "color:#fff",
            "padding:14px 28px",
            "border-radius:999px",
            "font-family:Kanit,sans-serif",
            "font-size:1rem",
            "z-index:100000",
            "box-shadow:0 8px 24px rgba(0,0,0,0.22)"
        ].join(";");
        document.body.appendChild(toast);
        setTimeout(() => toast.remove(), 2800);
    }

    function checkLoginStatus() {
        const token = localStorage.getItem("auth_token");
        const username = token ? (localStorage.getItem("currentDisplayName") || localStorage.getItem(STORAGE.currentUser)) : "";
        const guestMenu = $("guest-menu");
        const userMenu = $("user-menu");
        const displayUsername = $("display-username");

        if (username) {
            if (guestMenu) guestMenu.style.display = "none";
            if (userMenu) userMenu.style.display = "block";
            if (displayUsername) displayUsername.textContent = username;
            const image = localStorage.getItem("camppa_profile_image");
            if (image) document.querySelectorAll(".avatar").forEach(img => { img.src = image; });
        } else {
            if (guestMenu) guestMenu.style.display = "block";
            if (userMenu) userMenu.style.display = "none";
        }
    }

    function handleLogout() {
        if (!confirm("คุณต้องการออกจากระบบใช่หรือไม่?")) return;

        localStorage.removeItem("currentUser");
        localStorage.removeItem("currentUserId");
        localStorage.removeItem("auth_token");
        localStorage.removeItem("currentRole");
        localStorage.removeItem("isAdmin");
        localStorage.removeItem("currentDisplayName");
        localStorage.removeItem("camppa_profile_image");
        alert("ออกจากระบบเรียบร้อย");
        window.location.href = "Home.html";
    }

    async function toggleChat() {
        if (!localStorage.getItem("auth_token")) {
            window.location.href = "login.html";
            return;
        }
        let modal = $("chat-modal");
        if (modal) {
            modal.remove();
            return;
        }
        modal = document.createElement("div");
        modal.id = "chat-modal";
        modal.className = "modal-overlay";
        modal.style.display = "flex";
        modal.innerHTML = `
            <div class="checkout-card" style="width:min(520px,92vw);max-height:82vh;display:flex;flex-direction:column;gap:12px;" onclick="event.stopPropagation()">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                    <h3 class="form-section-title" style="margin:0;">ข้อความถึงพนักงาน</h3>
                    <button id="chat-close" type="button" class="btn-rent-again">ปิด</button>
                </div>
                <div id="chat-messages" style="min-height:260px;max-height:420px;overflow:auto;border:1px solid #eee;border-radius:10px;padding:12px;background:#fffdf8;"></div>
                <div style="display:flex;gap:8px;">
                    <input id="chat-input" type="text" placeholder="พิมพ์ข้อความ..." style="flex:1;padding:12px;border:1px solid #ddd;border-radius:8px;font-family:'Kanit',sans-serif;">
                    <button id="chat-send" type="button" class="btn-confirm-booking" style="width:auto;padding:10px 20px;">ส่ง</button>
                </div>
            </div>`;
        document.body.appendChild(modal);
        modal.addEventListener("click", () => modal.remove());
        $("chat-close")?.addEventListener("click", () => modal.remove());
        await loadCustomerChat();
    }

    async function loadCustomerChat() {
        const box = $("chat-messages");
        if (!box) return;
        box.innerHTML = `<p style="color:#888;">กำลังโหลดข้อความ...</p>`;
        try {
            const roomResponse = await fetch("/api/chat/my-room", { headers: authHeaders() });
            const room = await roomResponse.json();
            if (!roomResponse.ok) throw new Error(room.message || "โหลดห้องแชทไม่ได้");
            const roomId = Array.isArray(room) ? room[0]?.id : room.id;
            if (!roomId) {
                box.innerHTML = `<p style="color:#888;">ยังไม่มีห้องแชท</p>`;
                return;
            }
            await renderChatMessages(roomId);
            $("chat-send")?.addEventListener("click", () => sendChatMessage(roomId));
            $("chat-input")?.addEventListener("keyup", event => {
                if (event.key === "Enter") sendChatMessage(roomId);
            });
        } catch (error) {
            box.innerHTML = `<p style="color:#c62828;">${escapeHtml(error.message)}</p>`;
        }
    }

    async function renderChatMessages(roomId) {
        const box = $("chat-messages");
        const response = await fetch(`/api/chat/rooms/${roomId}/messages`, { headers: authHeaders() });
        const messages = await response.json();
        if (!response.ok) throw new Error(messages.message || "โหลดข้อความไม่ได้");
        const currentUserId = Number(localStorage.getItem("currentUserId") || 0);
        box.innerHTML = messages.length ? messages.map(message => {
            const mine = Number(message.senderId) === currentUserId;
            return `<div style="margin:8px 0;text-align:${mine ? "right" : "left"};">
                <div style="display:inline-block;max-width:78%;padding:10px 12px;border-radius:12px;background:${mine ? "#8ba53e" : "#fff"};color:${mine ? "#fff" : "#333"};border:1px solid #eee;">
                    <div>${escapeHtml(message.message)}</div>
                    <small style="opacity:.75;">${escapeHtml(message.senderName || "-")}</small>
                </div>
            </div>`;
        }).join("") : `<p style="color:#888;">ยังไม่มีข้อความ เริ่มถามพนักงานได้เลย</p>`;
        box.scrollTop = box.scrollHeight;
        fetch(`/api/chat/rooms/${roomId}/read`, { method: "POST", headers: authHeaders() }).catch(() => {});
    }

    async function sendChatMessage(roomId) {
        const input = $("chat-input");
        const message = input?.value.trim();
        if (!message) return;
        input.value = "";
        const response = await fetch(`/api/chat/rooms/${roomId}/messages`, {
            method: "POST",
            headers: authHeaders({ "Content-Type": "application/json" }),
            body: JSON.stringify({ message })
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok) {
            showToast(result.message || "ส่งข้อความไม่สำเร็จ");
            return;
        }
        await renderChatMessages(roomId);
    }

    function openSubmenu(submenuId, parentElement) {
        const submenu = $(submenuId);
        if (!submenu) return;

        submenu.classList.add("show");
        submenu.style.maxHeight = `${submenu.scrollHeight || 300}px`;

        const parent = parentElement || submenu.previousElementSibling;
        if (parent) {
            parent.classList.add("open", "active-group");
            const arrow = parent.querySelector(".dropdown-arrow");
            if (arrow) arrow.textContent = "▲";
        }
    }

    function closeSubmenu(submenu) {
        submenu.classList.remove("show");
        submenu.style.maxHeight = "0";
        const parent = submenu.previousElementSibling;
        if (parent) {
            parent.classList.remove("open", "active-group");
            const arrow = parent.querySelector(".dropdown-arrow");
            if (arrow) arrow.textContent = "▼";
        }
    }

    function dashToggleSub(submenuId, element) {
        const submenu = $(submenuId);
        if (!submenu) return;

        const isOpening = !submenu.classList.contains("show");
        document.querySelectorAll(".sub-menu").forEach(menu => {
            if (menu.id !== submenuId) closeSubmenu(menu);
        });
        document.querySelectorAll(".menu-parent").forEach(item => {
            if (item !== element) item.classList.remove("open", "active-group");
        });

        if (isOpening) {
            openSubmenu(submenuId, element);
            const target = SECTION_DEFAULTS[submenuId];
            if (target) {
                dashOpenSection(target[0]);
                dashSetSubActive(target[1]);
            }
        } else {
            closeSubmenu(submenu);
        }
    }

    function dashOpenSection(sectionId) {
        const target = $(sectionId);
        if (!target) return;

        document.querySelectorAll(".dash-section").forEach(section => {
            section.style.display = section.id === sectionId ? "block" : "none";
        });

        Object.keys(SECTION_GROUPS).forEach(groupName => {
            const group = SECTION_GROUPS[groupName];
            const label = $(group.label);
            const parent = $(group.parent);
            const isActive = groupName === SECTION_TO_GROUP[sectionId];

            if (label) {
                label.style.color = isActive ? "var(--green-dark)" : "#555";
                label.style.fontWeight = isActive ? "700" : "500";
            }
            if (parent) parent.classList.toggle("active-group", isActive);

            if (group.sub) {
                const submenu = $(group.sub);
                if (submenu && isActive) openSubmenu(group.sub, parent);
            }
        });

        const subId = SECTION_TO_SUB[sectionId];
        if (subId) dashSetSubActive(subId);

        history.replaceState(null, "", `#${sectionId}`);
        if (sectionId === "section-points-history") renderPointsHistoryTable();
        refreshPointsUI();
    }

    function dashSetSubActive(itemId) {
        document.querySelectorAll(".sub-item").forEach(item => item.classList.remove("active"));
        const activeItem = $(itemId);
        if (!activeItem) return;

        activeItem.classList.add("active");
        const submenu = activeItem.closest(".sub-menu");
        if (submenu) openSubmenu(submenu.id, submenu.previousElementSibling);

        const currentSection = [...document.querySelectorAll(".dash-section")].find(section => section.style.display !== "none");
        const currentId = currentSection ? currentSection.id : "";
        document.querySelectorAll(".tab-btn").forEach(btn => {
            const clickCode = btn.getAttribute("onclick") || "";
            btn.classList.toggle("active", Boolean(currentId && clickCode.includes(currentId)));
        });
    }

    function openDashboardFromHash() {
        const rawHash = (window.location.hash || "").replace("#", "");
        const lowerHash = rawHash.toLowerCase();

        if (rawHash && $(rawHash)) {
            dashOpenSection(rawHash);
            return;
        }

        const route = ROUTES[lowerHash] || ROUTES.bookings;
        if (route[0]) openSubmenu(route[0], $(route[1]));
        dashOpenSection(route[2]);
        if (route[3]) dashSetSubActive(route[3]);
    }

    function buildDateSelects() {
        const pickDateEl = $("pick-date");
        const returnDateEl = $("return-date");
        if (!pickDateEl || !returnDateEl) return;

        const today = new Date();
        const maxDate = new Date(today);
        maxDate.setDate(today.getDate() + 60);

        if (pickDateEl.type === "date" || returnDateEl.type === "date") {
            pickDateEl.min = dateValue(today);
            pickDateEl.max = dateValue(maxDate);
            returnDateEl.min = dateValue(today);
            returnDateEl.max = dateValue(maxDate);
            if (!pickDateEl.value) pickDateEl.value = dateValue(today);
            if (!returnDateEl.value) {
                const defaultReturn = new Date(today);
                defaultReturn.setDate(today.getDate() + 3);
                returnDateEl.value = dateValue(defaultReturn);
            }
            return;
        }

        if (pickDateEl.options.length > 0) return;
        for (let i = 0; i <= 60; i += 1) {
            const date = new Date(today);
            date.setDate(today.getDate() + i);
            const label = date.toLocaleDateString("th-TH", { day: "numeric", month: "long", year: "numeric" });
            const value = dateValue(date);
            const pickOption = new Option(label, value);
            const returnOption = new Option(label, value);
            pickDateEl.appendChild(pickOption);
            returnDateEl.appendChild(returnOption);
        }
        pickDateEl.selectedIndex = 0;
        returnDateEl.selectedIndex = Math.min(3, returnDateEl.options.length - 1);
    }

    function getBookingDays() {
        const pickEl = $("pick-date");
        const returnEl = $("return-date");
        if (!pickEl || !returnEl || !pickEl.value || !returnEl.value) return 1;

        let days = Math.round((new Date(returnEl.value) - new Date(pickEl.value)) / 86400000);
        if (days < 1) days = 1;
        return days;
    }

    function updateBookingSummary(quantity) {
        const qty = BOOKING.maxStock <= 0 ? 0 : Math.max(1, parseInt(quantity || $("qty-input")?.value || "1", 10));
        const days = getBookingDays();
        const subtotal = BOOKING.pricePerDay * days * qty;
        const deposit = BOOKING.deposit * qty;
        const total = subtotal + deposit;
        const net = total - BOOKING.discount;
        const points = Math.floor(net / 10);

        setText("sum-price", formatNumber(BOOKING.pricePerDay));
        setText("sum-days", `${days} วัน × ${qty} ชิ้น`);
        setText("sum-deposit", formatNumber(deposit));
        setText("sum-total", `${formatNumber(total)} บาท`);
        setText("sum-sub", formatNumber(total));
        setText("sum-discount", formatNumber(BOOKING.discount));
        setText("sum-net", formatNumber(net));
        setText("sum-points", `แต้มสะสม ${formatNumber(points)} แต้ม`);
    }

    function changeQty(delta) {
        const input = $("qty-input");
        if (!input) return;

        let nextQty = (parseInt(input.value, 10) || 1) + delta;
        if (nextQty < 1) nextQty = 1;
        if (nextQty > BOOKING.maxStock) {
            alert(`มีอุปกรณ์เหลือเพียง ${BOOKING.maxStock} ชิ้น`);
            nextQty = BOOKING.maxStock;
        }
        if (BOOKING.maxStock <= 0) nextQty = 0;
        input.value = nextQty;
        updateBookingSummary(nextQty);
    }

    function syncReturnDate() {
        const pick = $("pick-date");
        const ret = $("return-date");
        if (!pick || !ret || !pick.value || !ret.value) return;

        const minReturn = new Date(pick.value);
        minReturn.setDate(minReturn.getDate() + 1);
        if (ret.type === "date") ret.min = dateValue(minReturn);

        if (new Date(ret.value) <= new Date(pick.value)) {
            ret.value = dateValue(minReturn);
        }
        updateBookingSummary();
    }

    async function initBookingForm() {
        if (!document.querySelector(".checkout-grid")) return;

        await applySelectedProductToBooking();
        buildDateSelects();
        updateBookingSummary();
        updatePaymentPanels();

        ["pick-date", "return-date"].forEach(id => {
            const el = $(id);
            if (el) el.addEventListener("change", syncReturnDate);
        });

        document.querySelectorAll('input[name="receive"]').forEach(radio => {
            radio.addEventListener("change", function () {
                const addrInput = document.querySelector(".inline-address");
                if (!addrInput) return;
                addrInput.disabled = this.value !== "delivery";
                addrInput.style.background = addrInput.disabled ? "#f0f0f0" : "#fff";
            });
        });
        document.querySelectorAll('input[name="payment"]').forEach(radio => {
            radio.addEventListener("change", updatePaymentPanels);
        });
        $("bank-type")?.addEventListener("change", updateBankPanel);

        const confirmBtn = document.querySelector("#section-upcoming .btn-confirm-booking");
        if (confirmBtn) {
            confirmBtn.addEventListener("click", async () => {
                const name = $("renter-name")?.value.trim();
                const phone = $("renter-phone")?.value.trim();
                const email = $("renter-email")?.value.trim();
                const terms = document.querySelector(".terms-checkbox input")?.checked;
                const delivery = document.querySelector('input[name="receive"]:checked')?.value === "delivery";
                const address = document.querySelector(".radio-group .inline-address")?.value.trim();

                if (!name) { alert("กรุณากรอกชื่อ-นามสกุล"); return; }
                if (!phone || !/^[0-9]{9,10}$/.test(phone)) { alert("กรุณากรอกเบอร์โทรศัพท์ให้ถูกต้อง 9-10 หลัก"); return; }
                if (!email || !email.includes("@")) { alert("กรุณากรอกอีเมลให้ถูกต้อง"); return; }
                if (delivery && !address) { alert("กรุณากรอกที่อยู่สำหรับจัดส่ง"); return; }
                if (!terms) { alert("กรุณายอมรับเงื่อนไขการเช่าก่อน"); return; }

                confirmBtn.disabled = true;
                confirmBtn.textContent = "กำลังบันทึกการจอง...";
                try {
                    await createBookingFromForm(name);
                } finally {
                    confirmBtn.disabled = false;
                    confirmBtn.textContent = "ยืนยันการจอง";
                }
            });
        }
    }

    function updatePaymentPanels() {
        const method = document.querySelector('input[name="payment"]:checked')?.value || "QR_CODE";
        const qrPanel = $("payment-qr-panel");
        const bankPanel = $("payment-bank-panel");
        if (qrPanel) qrPanel.style.display = method === "QR_CODE" ? "block" : "none";
        if (bankPanel) bankPanel.style.display = method === "BANK_TRANSFER" ? "block" : "none";
        updateBankPanel();
    }

    function updateBankPanel() {
        const bank = $("bank-type")?.value || "KBANK";
        const logo = $("bank-logo");
        const name = $("bank-name");
        const account = $("bank-account");
        const owner = $("bank-owner");
        const data = {
            KBANK: { logo: "/icon/kbank.jpg", name: "ธนาคารกสิกรไทย", account: "0683780596", owner: "นางสาวพัชรินทร์ ธาระบุญ" },
            SCB: { logo: "/icon/SCB.jpg", name: "ธนาคารไทยพาณิชย์", account: "0683780596", owner: "นางสาวพัชรินทร์ ธาระบุญ" }
        }[bank] || { logo: "/icon/kbank.jpg", name: "ธนาคารกสิกรไทย", account: "0683780596", owner: "นางสาวพัชรินทร์ ธาระบุญ" };
        if (logo) logo.src = data.logo;
        if (name) name.textContent = data.name;
        if (account) account.textContent = data.account;
        if (owner) owner.textContent = data.owner;
    }

    async function createBookingFromForm(name) {
        const userId = localStorage.getItem("currentUserId");
        if (!userId) {
            alert("กรุณาเข้าสู่ระบบก่อนทำการจอง");
            window.location.href = "login.html";
            return;
        }

        const payload = {
            userId: Number(userId),
            equipmentId: Number(BOOKING.equipmentId || getSelectedProduct().equipmentId || 1),
            startDate: $("pick-date")?.value,
            endDate: $("return-date")?.value,
            quantity: parseInt($("qty-input")?.value || "1", 10)
        };

        const response = await fetch("/api/bookings", {
            method: "POST",
            headers: authHeaders({ "Content-Type": "application/json" }),
            body: JSON.stringify(payload)
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok) {
            alert(result.message || "บันทึกการจองไม่สำเร็จ กรุณาลองใหม่");
            await applySelectedProductToBooking();
            updateBookingSummary();
            return;
        }

        if (typeof result.points === "number") {
            savePoints(result.points);
            refreshPointsUI();
        }

        await loadUserBookings();
        if (typeof result.stock === "number") {
            const selected = getSelectedProduct();
            selected.stock = result.stock;
            sessionStorage.setItem("camppa_selected_product", JSON.stringify(selected));
            localStorage.setItem("camppa_equipment_changed", String(Date.now()));
        }
        await applySelectedProductToBooking();
        updateBookingSummary();
        showBookingConfirmModal(name, result.booking);
    }

    function showBookingConfirmModal(name, booking) {
        const existing = $("booking-modal");
        if (existing) existing.remove();

        const modal = document.createElement("div");
        modal.id = "booking-modal";
        modal.className = "modal-overlay";
        modal.style.display = "flex";
        modal.innerHTML = `
            <div style="background:#fff;border-radius:20px;padding:36px;max-width:450px;width:90%;text-align:center;box-shadow:0 20px 60px rgba(0,0,0,0.3);font-family:Kanit,sans-serif;" onclick="event.stopPropagation()">
                <div style="font-size:3rem;margin-bottom:15px;">✓</div>
                <h2 style="color:#4a6741;margin-bottom:10px;">จองเรียบร้อยแล้ว</h2>
                <p style="color:#666;margin-bottom:5px;">ขอบคุณ <strong>${escapeHtml(name)}</strong></p>
                ${booking ? `<p style="color:#4a6741;font-weight:700;margin-bottom:8px;">${escapeHtml(booking.bookingNo)}</p>` : ""}
                <p style="color:#666;margin-bottom:25px;font-size:0.9rem;">ทีมงาน CAMP PA จะติดต่อยืนยันภายใน 24 ชั่วโมง</p>
                <div style="display:flex;gap:15px;justify-content:center;">
                    <button id="close-booking-modal" style="padding:12px 30px;border-radius:25px;border:1px solid #ccc;background:#fff;cursor:pointer;font-family:Kanit,sans-serif;font-size:1rem;">ปิด</button>
                    <button id="goto-active-booking" style="padding:12px 30px;border-radius:25px;border:none;background:#8ba53e;color:#fff;cursor:pointer;font-family:Kanit,sans-serif;font-size:1rem;">ดูการจองของฉัน</button>
                </div>
            </div>
        `;
        document.body.appendChild(modal);
        modal.addEventListener("click", () => modal.remove());
        $("close-booking-modal")?.addEventListener("click", () => modal.remove());
        $("goto-active-booking")?.addEventListener("click", () => {
            modal.remove();
            dashOpenSection("section-active");
        });
    }

    function escapeHtml(value) {
        return String(value).replace(/[&<>'"]/g, ch => ({
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            "'": "&#39;",
            '"': "&quot;"
        }[ch]));
    }

    function formatThaiDate(value) {
        if (!value) return "-";
        return new Date(value).toLocaleDateString("th-TH", {
            day: "numeric",
            month: "short",
            year: "2-digit"
        });
    }

    function formatReviewDate(value) {
        if (!value) return "-";
        return new Date(value).toLocaleDateString("th-TH", {
            day: "numeric",
            month: "short",
            year: "numeric"
        });
    }

    function renderStarText(rating) {
        const value = Math.max(0, Math.min(5, Number(rating) || 0));
        return "★".repeat(value) + "☆".repeat(5 - value);
    }

    async function loadUserBookings() {
        const userId = localStorage.getItem("currentUserId");
        if (!userId) return;

        try {
            const response = await fetch(`/api/bookings/user/${encodeURIComponent(userId)}`, {
                headers: authHeaders()
            });
            if (!response.ok) throw new Error("Cannot load bookings");
            const bookings = await response.json();
            renderUserBookings(bookings);
        } catch (error) {
            console.error("Load bookings failed:", error);
        }
    }

    function renderUserBookings(bookings) {
        const today = dateValue(new Date());
        const activeStatuses = ["RENTING", "OVERDUE"];
        const upcomingStatuses = ["PENDING_PAYMENT", "PAYMENT_SUBMITTED", "PAYMENT_REJECTED", "READY_TO_PICKUP", "PAYMENT_APPROVED"];
        const active = bookings.filter(item => activeStatuses.includes(item.status));
        const upcoming = bookings.filter(item => upcomingStatuses.includes(item.status));
        const history = bookings.filter(item => !activeStatuses.includes(item.status) && !upcomingStatuses.includes(item.status));
        renderUpcomingBookings(upcoming);
        renderActiveBookings(active);
        renderHistoryBookings(history);
        renderPaymentBookings(bookings);
        renderBookingNotifications(active);
        renderPointsFromBookings(bookings);
        renderProfileStats(bookings);
    }

    function renderUpcomingBookings(bookings) {
        const section = $("section-upcoming");
        if (!section) return;
        let container = $("backend-upcoming-list");
        if (!container) {
            container = document.createElement("div");
            container.id = "backend-upcoming-list";
            container.className = "checkout-card";
            container.style.marginTop = "24px";
            section.querySelector(".checkout-grid")?.insertAdjacentElement("afterend", container);
        }

        container.innerHTML = `
            <h4 class="form-section-title">รายการจองล่วงหน้าจากฐานข้อมูล</h4>
            ${bookings.length ? bookings.map(booking => `
                <div class="booking-item" data-backend-booking="1">
                    <img src="${escapeHtml(booking.imageUrl || "/icon/TENT.jpg")}" alt="" class="booking-img">
                    <div class="booking-details">
                        <h4>${escapeHtml(booking.equipmentName)}</h4>
                        <p>รหัส: ${escapeHtml(booking.bookingNo)} | รับ: ${formatThaiDate(booking.startDate)} - คืน: ${formatThaiDate(booking.endDate)} | ${booking.quantity} ชิ้น</p>
                        <p>ยอดรวม: ${formatNumber(booking.totalPrice)} บาท</p>
                    </div>
                    <div class="booking-status">
                        <span class="badge badge-blue">${escapeHtml(booking.statusLabel || "รอดำเนินการ")}</span>
                        ${["PENDING_PAYMENT","PAYMENT_REJECTED"].includes(booking.status) ? `<button class="btn-review-filled" style="margin-top:8px;padding:6px 16px;" onclick="confirmBookingPayment(${booking.id})">แจ้งชำระเงิน</button>` : ""}
                    </div>
                </div>
            `).join("") : `<p style="color:#888;">ยังไม่มีรายการจองล่วงหน้า</p>`}
        `;
    }

    function renderActiveBookings(bookings) {
        const section = $("section-active");
        if (!section) return;
        section.querySelectorAll(".booking-item:not([data-backend-booking])").forEach(item => { item.style.display = "none"; });

        let container = $("backend-booking-list");
        if (!container) {
            container = document.createElement("div");
            container.id = "backend-booking-list";
            const search = section.querySelector(".booking-search-container");
            search ? search.insertAdjacentElement("afterend", container) : section.appendChild(container);
        }

        if (bookings.length === 0) {
            container.innerHTML = `
                <div class="booking-item" style="background:#fffdf8;border-left:5px solid var(--gold);">
                    <div class="booking-details">
                        <h4>ยังไม่มีรายการจองจากระบบ</h4>
                        <p>เมื่อยืนยันการจอง รายการใหม่จะแสดงตรงนี้ทันที</p>
                    </div>
                </div>
            `;
            return;
        }

        const today = new Date(dateValue(new Date()));
        const stats = {
            active: bookings.filter(item => item.statusGroup === "ACTIVE" || (!item.statusGroup && new Date(item.endDate) > today)).length,
            overdue: bookings.filter(item => item.statusGroup === "OVERDUE" || new Date(item.endDate) < today).length,
            dueSoon: bookings.filter(item => item.statusGroup === "DUE_SOON").length
        };
        const numbers = section.querySelectorAll(".status-number");
        if (numbers[0]) numbers[0].textContent = String(stats.active);
        if (numbers[1]) numbers[1].textContent = String(stats.overdue);
        if (numbers[2]) numbers[2].textContent = String(stats.dueSoon);

        container.innerHTML = bookings.map(booking => `
            <div class="booking-item" data-backend-booking="1">
                <img src="${escapeHtml(booking.imageUrl || "/icon/TENT.jpg")}" alt="" class="booking-img">
                <div class="booking-details">
                    <h4>${escapeHtml(booking.equipmentName)}</h4>
                    <p>รหัส: ${escapeHtml(booking.bookingNo)} | รับ: ${formatThaiDate(booking.startDate)} - คืน: ${formatThaiDate(booking.endDate)} | ${booking.quantity} ชิ้น</p>
                    <p>ยอดรวม: ${formatNumber(booking.totalPrice)} บาท</p>
                </div>
                <div class="booking-status">
                    <span class="badge ${booking.statusGroup === "OVERDUE" ? "" : booking.statusGroup === "DUE_SOON" ? "badge-blue" : "badge-green"}">${escapeHtml(booking.statusLabel || "กำลังเช่า")}</span>
                    <button class="btn-rent-again" style="margin-top:8px;padding:6px 16px;" onclick="markBookingReturned(${booking.id})">แจ้งคืนอุปกรณ์</button>
                </div>
            </div>
        `).join("");
    }

    function renderHistoryBookings(bookings) {
        const section = $("section-history");
        if (!section) return;
        section.querySelectorAll(".history-list").forEach(list => { list.style.display = "none"; });
        let container = $("backend-history-list");
        if (!container) {
            container = document.createElement("div");
            container.id = "backend-history-list";
            section.insertBefore(container, section.children[2] || null);
        }

        if (bookings.length === 0) {
            container.innerHTML = `
                <div class="checkout-card" style="background:#fffdf8;border-left:5px solid var(--gold);">
                    <h4 class="form-section-title">ยังไม่มีประวัติการเช่าจากฐานข้อมูล</h4>
                    <p style="color:#888;">เมื่อคืนหรือยกเลิกรายการแล้ว ประวัติจะมาแสดงที่นี่</p>
                </div>
            `;
            return;
        }

        container.innerHTML = bookings.map(booking => `
            <div class="history-card" data-booking-id="${booking.id}" data-equipment-id="${booking.equipmentId}">
                <div class="h-item-info">
                    <span class="h-label">อุปกรณ์</span>
                    <strong class="h-value">${escapeHtml(booking.equipmentName)}</strong>
                    <span class="h-label">รหัส ${escapeHtml(booking.bookingNo)} | ${formatThaiDate(booking.startDate)} - ${formatThaiDate(booking.endDate)}</span>
                </div>
                <div class="h-item-info">
                    <span class="h-label">ยอดชำระ</span>
                    <strong class="h-value">${formatNumber(booking.totalPrice)} บาท</strong>
                    <span class="badge ${booking.status === "COMPLETED" || booking.status === "RETURNED" ? "badge-blue" : "badge"}">${escapeHtml(booking.statusLabel || booking.status)}</span>
                </div>
                <div class="h-actions">
                    <div class="h-rating" data-rating="${Number(booking.reviewRating || 0)}"></div>
                    ${booking.status === "COMPLETED" || booking.status === "RETURNED" ? `<button class="btn-rent-again" type="button" disabled>คืนแล้ว</button>` : ""}
                    ${booking.status === "COMPLETED" || booking.status === "RETURNED" ? `<button class="btn-review-filled">${booking.reviewComment ? "ดู/แก้ไขรีวิว" : "เขียนรีวิว"}</button>` : ""}
                    <button class="btn-rent-again" type="button" data-rent-again-equipment-id="${booking.equipmentId}">เช่าอีกครั้ง</button>
                </div>
                ${booking.reviewComment ? `<div class="checkout-card" style="margin-top:12px;background:#fffdf8;"><strong>รีวิวของคุณ</strong><p data-review-comment style="margin:8px 0 0;color:#555;">${escapeHtml(booking.reviewComment)}</p></div>` : ""}
            </div>
        `).join("");
        initHistoryInteractions();
    }

    function renderPaymentBookings(bookings) {
        const tbody = document.querySelector("#section-payment .history-table tbody");
        if (!tbody) return;

        tbody.innerHTML = "";
        const paidBookings = bookings.filter(booking => booking.status !== "CANCELLED");
        const rows = paidBookings.map(booking => `
            <tr data-backend-payment="1">
                <td style="text-align:left; padding-left:25px;">${formatThaiDate(booking.createdAt || booking.startDate)}</td>
                <td style="text-align:left;"><strong style="color:var(--green-dark);">${escapeHtml(booking.bookingNo)}</strong><br>${escapeHtml(booking.equipmentName)} ${booking.days} คืน</td>
                <td style="color:#444; font-weight:500;">${formatNumber(booking.totalPrice)}</td>
                <td><span class="badge ${["PENDING_PAYMENT","PAYMENT_SUBMITTED","PAYMENT_REJECTED"].includes(booking.status) ? "badge-blue" : "badge-green"}">${escapeHtml(booking.statusLabel || booking.status)}</span></td>
                <td>${["PENDING_PAYMENT","PAYMENT_REJECTED"].includes(booking.status) ? `<button class="btn-view-receipt" onclick="confirmBookingPayment(${booking.id})">แจ้งชำระ</button>` : `<button class="btn-view-receipt" onclick="showReceiptModal('${escapeHtml(booking.bookingNo)}','${escapeHtml(booking.equipmentName)}','${formatNumber(booking.totalPrice)}','0','${formatNumber(booking.totalPrice)}','${formatThaiDate(booking.paidAt || booking.createdAt || booking.startDate)}','${escapeHtml(booking.paymentMethod || "QR Code")}')">ดูรายละเอียด</button>`}</td>
            </tr>
        `).join("");

        tbody.insertAdjacentHTML("afterbegin", rows || `<tr><td colspan="5" style="text-align:center;color:#888;">ยังไม่มีข้อมูลชำระเงินจากฐานข้อมูล</td></tr>`);

        const total = paidBookings.filter(item => ["READY_TO_PICKUP","RENTING","OVERDUE","RETURN_REQUESTED","COMPLETED","RETURNED"].includes(item.status)).reduce((sum, item) => sum + Number(item.totalPrice || 0), 0);
        const boxes = $("section-payment")?.querySelectorAll(".status-number");
        if (boxes?.[0]) boxes[0].textContent = formatNumber(total);
        if (boxes?.[1]) boxes[1].textContent = formatNumber(total);
        if (boxes?.[2]) boxes[2].textContent = "0";
    }

    function renderBookingNotifications(bookings) {
        const today = new Date(dateValue(new Date()));
        const upcomingReturn = bookings.filter(booking => {
            const end = new Date(booking.endDate);
            const daysLeft = Math.ceil((end - today) / 86400000);
            return daysLeft >= 0 && daysLeft <= 2;
        });
        const late = bookings.filter(booking => new Date(booking.endDate) < today);

        const upcomingSection = $("section-notify-return-upcoming");
        const lateSection = $("section-notify-return-late");
        if (upcomingSection) {
            upcomingSection.querySelectorAll(".checkout-card:not(#backend-notify-upcoming .checkout-card)").forEach(card => {
                if (!card.closest("#backend-notify-upcoming")) card.style.display = "none";
            });
            let box = $("backend-notify-upcoming");
            if (!box) {
                box = document.createElement("div");
                box.id = "backend-notify-upcoming";
                upcomingSection.appendChild(box);
            }
            box.innerHTML = upcomingReturn.length ? upcomingReturn.map(booking => `
                <div class="checkout-card" style="border-left:5px solid var(--gold);">
                    <h4>${escapeHtml(booking.equipmentName)}</h4>
                    <p style="color:#666;">ครบกำหนดคืนวันที่ ${formatThaiDate(booking.endDate)} | รหัส ${escapeHtml(booking.bookingNo)}</p>
                </div>
            `).join("") : `<div class="checkout-card"><p style="color:#888;">ยังไม่มีรายการที่ใกล้ถึงวันคืน</p></div>`;
        }
        if (lateSection) {
            lateSection.querySelectorAll(".checkout-card:not(#backend-notify-late .checkout-card)").forEach(card => {
                if (!card.closest("#backend-notify-late")) card.style.display = "none";
            });
            let box = $("backend-notify-late");
            if (!box) {
                box = document.createElement("div");
                box.id = "backend-notify-late";
                lateSection.appendChild(box);
            }
            box.innerHTML = late.length ? late.map(booking => `
                <div class="checkout-card" style="border-left:5px solid #ff4d4d;">
                    <h4>${escapeHtml(booking.equipmentName)}</h4>
                    <p style="color:#666;">เลยกำหนดคืน ${formatThaiDate(booking.endDate)} | รหัส ${escapeHtml(booking.bookingNo)}</p>
                </div>
            `).join("") : `<div class="checkout-card"><p style="color:#888;">ไม่มีรายการคืนล่าช้า</p></div>`;
        }
    }

    function renderPointsFromBookings(bookings) {
        const calculatedPoints = bookings
            .filter(item => ["READY_TO_PICKUP","RENTING","OVERDUE","RETURN_REQUESTED","COMPLETED","RETURNED"].includes(item.status))
            .reduce((sum, item) => sum + Number(item.pointsEarned || Math.floor(Number(item.totalPrice || 0) / 100) * 10), 0);
        savePoints(calculatedPoints);
        refreshPointsUI();
    }

    function renderProfileStats(bookings) {
        const completed = bookings.filter(item => item.status === "COMPLETED" || item.status === "RETURNED");
        const points = getPoints();
        setText("profile-rental-summary", `สมาชิก CAMP PA • เช่าแล้ว ${formatNumber(completed.length)} ครั้ง`);
        setText("profile-points-badge", `⭐ ${formatNumber(points)} แต้ม`);
        const card = $("profile-card-points");
        if (card) card.innerHTML = `${formatNumber(points)} <span style="font-size: 1rem; font-weight: 400; opacity: 0.8;">แต้มสะสม</span>`;
    }

    async function confirmBookingPayment(bookingId) {
        const method = document.querySelector('input[name="payment"]:checked')?.value || "QR_CODE";
        const reference = $("payment-reference")?.value || "";
        const bankType = method === "BANK_TRANSFER" ? ($("bank-type")?.value || "KBANK") : "";
        try {
            const response = await fetch(`/api/bookings/${bookingId}/pay`, {
                method: "PATCH",
                headers: authHeaders({ "Content-Type": "application/json" }),
                body: JSON.stringify({ paymentMethod: method, bankType, paymentReference: reference })
            });
            const result = await response.json().catch(() => ({}));
            if (!response.ok) {
                alert(result.message || "แจ้งชำระเงินไม่สำเร็จ");
                return;
            }
            if (typeof result.points === "number") savePoints(result.points);
            showToast(result.message || "แจ้งชำระเงินเรียบร้อยแล้ว");
            await loadUserBookings();
        } catch (error) {
            console.error("Confirm payment failed:", error);
            alert("เชื่อมต่อระบบชำระเงินไม่ได้");
        }
    }

    async function cancelBooking(bookingId) {
        if (!confirm("ต้องการยกเลิกรายการนี้ใช่หรือไม่?")) return;
        try {
            const response = await fetch(`/api/bookings/${bookingId}/cancel`, {
                method: "PATCH",
                headers: authHeaders()
            });
            const result = await response.json().catch(() => ({}));
            if (!response.ok) {
                alert(result.message || "ยกเลิกรายการไม่สำเร็จ");
                return;
            }
            showToast("ยกเลิกรายการแล้ว");
            await loadUserBookings();
            localStorage.setItem("camppa_equipment_changed", String(Date.now()));
        } catch (error) {
            console.error("Cancel booking failed:", error);
            alert("เชื่อมต่อระบบไม่ได้ กรุณาลองใหม่");
        }
    }

    async function markBookingReturned(bookingId) {
        try {
            const response = await fetch(`/api/bookings/${bookingId}/return`, {
                method: "PATCH",
                headers: authHeaders()
            });
            const result = await response.json().catch(() => ({}));
            if (!response.ok) {
                alert(result.message || "อัปเดตสถานะไม่สำเร็จ");
                return;
            }
            showToast(result.message || "แจ้งคืนอุปกรณ์แล้ว");
            await loadUserBookings();
        } catch (error) {
            console.error("Return booking failed:", error);
            alert("เชื่อมต่อระบบไม่ได้ กรุณาลองใหม่");
        }
    }

    function showReceiptModal(bookingNo, itemName, subtotal, discount, total, paidDate, paymentMethod) {
        const existing = $("receipt-modal");
        if (existing) existing.remove();

        const modal = document.createElement("div");
        modal.id = "receipt-modal";
        modal.className = "modal-overlay";
        modal.style.display = "flex";
        modal.innerHTML = `
            <div class="receipt-paper" onclick="event.stopPropagation()">
                <div style="text-align:center;margin-bottom:25px;">
                    <h2 style="color:var(--green-dark);font-family:'Kanit',sans-serif;">ใบเสร็จรับเงิน</h2>
                    <p style="color:#888;font-size:0.9rem;">CAMP PA แคมป์ปิ้ง</p>
                </div>
                <div style="margin-bottom:25px;">
                    <div class="receipt-row"><span>รหัสการจอง</span><strong style="color:#333;">${escapeHtml(bookingNo)}</strong></div>
                    <div class="receipt-row"><span>วันที่ชำระ</span><span>${escapeHtml(paidDate)}</span></div>
                    <div class="receipt-row"><span>ช่องทาง</span><span>${escapeHtml(paymentMethod)}</span></div>
                    <div class="receipt-row"><span>ชื่อผู้เช่า</span><span>${escapeHtml(localStorage.getItem(STORAGE.currentUser) || "ลูกค้า CAMP PA")}</span></div>
                </div>
                <div style="background:#fdfcf9;padding:15px;border-radius:10px;margin-bottom:20px;">
                    <div class="receipt-row"><span style="color:#333;">${escapeHtml(itemName)}</span></div>
                    <div class="receipt-row"><span>ราคา</span><span>฿ ${escapeHtml(subtotal)}</span></div>
                    <div class="receipt-row"><span>ส่วนลดแต้มสะสม</span><span style="color:#ff4d4d;">-฿ ${escapeHtml(discount)}</span></div>
                    <div class="receipt-row total"><span>ยอดสุทธิ</span><span>฿ ${escapeHtml(total)}</span></div>
                </div>
                <div style="display:flex;gap:10px;margin-top:30px;">
                    <button id="close-receipt-modal" style="flex:1;padding:10px;border-radius:20px;border:1px solid #ddd;background:#fff;cursor:pointer;font-family:'Kanit';">ปิดหน้าต่าง</button>
                    <button id="download-receipt" style="flex:1;padding:10px;border-radius:20px;border:none;background:var(--green-primary);color:white;font-weight:bold;cursor:pointer;font-family:'Kanit';">ดาวน์โหลด PDF</button>
                </div>
            </div>
        `;
        document.body.appendChild(modal);
        modal.addEventListener("click", () => modal.remove());
        $("close-receipt-modal")?.addEventListener("click", () => modal.remove());
        $("download-receipt")?.addEventListener("click", () => {
            showToast("ดาวน์โหลด PDF สำเร็จ");
            modal.remove();
        });
    }

    function getPoints() {
        return parseInt(localStorage.getItem(STORAGE.points) || "0", 10);
    }

    function savePoints(points) {
        localStorage.setItem(STORAGE.points, String(points));
    }

    function getPointsHistory() {
        try {
            return JSON.parse(localStorage.getItem(STORAGE.pointsHistory) || "[]");
        } catch (_) {
            return [];
        }
    }

    function savePointsHistory(history) {
        localStorage.setItem(STORAGE.pointsHistory, JSON.stringify(history));
    }

    function addPointsHistoryEntry(label, delta) {
        const history = getPointsHistory();
        const date = new Date().toLocaleDateString("th-TH", { day: "numeric", month: "short" });
        history.unshift({ date, label, delta });
        savePointsHistory(history);
    }

    function refreshPointsUI() {
        const points = getPoints();
        const main = $("points-display-main");
        if (main) main.innerHTML = `${formatNumber(points)} <span>คะแนน</span>`;
        setText("points-display-redeem", `${formatNumber(points)} แต้ม`);
        setText("points-display-priv", `${formatNumber(points)} แต้ม`);

        document.querySelectorAll(".btn-review-filled[data-redeem-cost]").forEach(btn => {
            const cost = parseInt(btn.dataset.redeemCost || "0", 10);
            const disabled = points < cost;
            btn.disabled = disabled;
            btn.style.opacity = disabled ? "0.4" : "1";
            btn.title = disabled ? `ต้องการ ${formatNumber(cost)} แต้ม` : "";
        });
    }

    function renderPointsHistoryTable() {
        const tbody = $("points-history-tbody");
        if (!tbody) return;

        const baseRows = tbody.dataset.baseRows || tbody.innerHTML;
        tbody.dataset.baseRows = baseRows;

        const rows = getPointsHistory().map(item => {
            const className = item.delta > 0 ? "point-plus" : "point-minus";
            const sign = item.delta > 0 ? "+" : "";
            return `<tr><td>${escapeHtml(item.date)}</td><td>${escapeHtml(item.label)}</td><td>-</td><td class="${className}">${sign}${formatNumber(item.delta)}</td></tr>`;
        }).join("");

        tbody.innerHTML = rows + baseRows;
    }

    function redeemPoints(cost, label) {
        const points = getPoints();
        if (points < cost) {
            showToast(`แต้มไม่พอ คุณมี ${formatNumber(points)} แต้ม`);
            return;
        }

        const overlay = document.createElement("div");
        overlay.className = "redeem-modal-overlay";
        overlay.innerHTML = `
            <div class="redeem-modal-box" onclick="event.stopPropagation()">
                <div class="redeem-modal-icon">🎟️</div>
                <h2 class="redeem-modal-title">ยืนยันการแลกแต้ม</h2>
                <p class="redeem-modal-label">${escapeHtml(label)}</p>
                <p class="redeem-modal-cost">ใช้ ${formatNumber(cost)} แต้ม</p>
                <p class="redeem-modal-remaining">แต้มคงเหลือหลังแลก: <strong>${formatNumber(points - cost)} แต้ม</strong></p>
                <div class="redeem-modal-actions">
                    <button class="redeem-btn-cancel" id="cancel-redeem">ยกเลิก</button>
                    <button class="redeem-btn-confirm" id="confirm-redeem">ยืนยัน</button>
                </div>
            </div>
        `;
        document.body.appendChild(overlay);
        overlay.addEventListener("click", () => overlay.remove());
        $("cancel-redeem")?.addEventListener("click", () => overlay.remove());
        $("confirm-redeem")?.addEventListener("click", () => {
            const nextPoints = points - cost;
            savePoints(nextPoints);
            addPointsHistoryEntry(label, -cost);
            overlay.remove();
            refreshPointsUI();
            renderPointsHistoryTable();
            showToast(`แลกสำเร็จ เหลือ ${formatNumber(nextPoints)} แต้ม`);
        });
    }

    function initRedeemButtons() {
        const definitions = [
            { id: "btn-redeem-discount-20", cost: 200, label: "ส่วนลดค่าเช่า 20 บาท" },
            { id: "btn-priv-nodeposit", cost: 300, label: "สิทธิ์เช่าโดยไม่วางเงินมัดจำ" },
            { id: "btn-priv-lateret", cost: 150, label: "ยืดเวลาส่งคืนถึง 20:00 น." },
            { id: "btn-priv-coffee", cost: 250, label: "ฟรีเซ็ตอุปกรณ์ดริปกาแฟพรีเมียม" },
            { id: "btn-priv-insurance", cost: 200, label: "ประกันความเสียหายเบื้องต้นฟรี" },
            { id: "btn-priv-tent", cost: 800, label: "แลกสิทธิ์เช่าเต็นท์ฟรี 1 คืน" }
        ];

        definitions.forEach(def => {
            const btn = $(def.id);
            if (!btn || btn.dataset.bound === "1") return;
            btn.dataset.bound = "1";
            btn.dataset.redeemCost = String(def.cost);
            btn.addEventListener("click", () => redeemPoints(def.cost, def.label));
        });

        const birthday = $("btn-priv-birthday");
        if (birthday && birthday.dataset.bound !== "1") {
            birthday.dataset.bound = "1";
            birthday.addEventListener("click", () => {
                const active = birthday.dataset.active === "1";
                birthday.dataset.active = active ? "0" : "1";
                birthday.textContent = active ? "เปิดใช้สิทธิ์" : "ปิดใช้สิทธิ์ ✓";
                birthday.style.background = active ? "var(--gold)" : "var(--green-dark)";
                showToast(active ? "ปิด Birthday Privilege แล้ว" : "เปิดใช้ Birthday Privilege แล้ว");
            });
        }
    }

    async function profileLoadInfo() {
        const fields = [
            "profile-firstname", "profile-lastname", "profile-nickname", "profile-phone",
            "profile-email", "profile-birthday", "profile-gender", "profile-address",
            "profile-ec-name", "profile-ec-relation", "profile-ec-phone"
        ];

        fields.forEach(id => {
            const el = $(id);
            if (!el) return;
            const saved = localStorage.getItem(`camppa_${id}`);
            if (saved !== null) el.value = saved;
        });
        await profileLoadFromApi();
        profileBindImageUpload();
        profileUpdateHeader();
    }

    async function profileLoadFromApi() {
        const userId = localStorage.getItem("currentUserId");
        const token = localStorage.getItem("auth_token");
        if (!userId || !token) return;
        try {
            const response = await fetch(`/api/users/${encodeURIComponent(userId)}/profile`, {
                headers: { "Authorization": `Bearer ${token}` }
            });
            if (!response.ok) return;
            const user = await response.json();
            const [firstName, ...lastName] = String(user.fullName || user.username || "").split(" ");
            setValue("profile-firstname", firstName || user.username || "");
            setValue("profile-lastname", lastName.join(" "));
            setValue("profile-nickname", user.nickname || user.username || "");
            setValue("profile-phone", user.phone || "");
            setValue("profile-email", user.email || "");
            setValue("profile-birthday", user.birthday || "");
            setValue("profile-gender", user.gender || "ไม่ระบุ");
            setValue("profile-address", user.address || "");
            setValue("profile-ec-name", user.emergencyContactName || "");
            setValue("profile-ec-relation", user.emergencyContactRelation || "");
            setValue("profile-ec-phone", user.emergencyContactPhone || "");
            if (user.profileImage) {
                localStorage.setItem("camppa_profile_image", user.profileImage);
                document.querySelectorAll(".avatar").forEach(img => { img.src = user.profileImage; });
            }
            const displayName = user.nickname || user.fullName || user.username || "";
            if (displayName) localStorage.setItem("currentDisplayName", displayName);
            if (typeof user.points === "number") savePoints(user.points);
        } catch (error) {
            console.error("Load profile failed:", error);
        }
    }

    function setValue(id, value) {
        const el = $(id);
        if (el) el.value = value;
    }

    function profileUpdateHeader() {
        const nickname = $("profile-nickname")?.value || $("profile-firstname")?.value || localStorage.getItem(STORAGE.currentUser) || "ลูกค้า CAMP PA";
        localStorage.setItem("currentDisplayName", nickname);
        setText("profile-header-name", nickname);
        setText("profile-card-name", nickname);
        const navName = $("display-username");
        if (navName) navName.textContent = nickname;
    }

    async function profileSaveInfo() {
        const fields = ["profile-firstname", "profile-lastname", "profile-nickname", "profile-phone", "profile-email", "profile-birthday", "profile-gender", "profile-address"];
        fields.forEach(id => {
            const el = $(id);
            if (el) localStorage.setItem(`camppa_${id}`, el.value);
        });
        const saved = await profileSaveToApi({
            fullName: `${$("profile-firstname")?.value || ""} ${$("profile-lastname")?.value || ""}`.trim(),
            nickname: $("profile-nickname")?.value || "",
            phone: $("profile-phone")?.value || "",
            email: $("profile-email")?.value || "",
            birthday: $("profile-birthday")?.value || "",
            gender: $("profile-gender")?.value || "",
            address: $("profile-address")?.value || "",
            profileImage: localStorage.getItem("camppa_profile_image") || ""
        });
        if (!saved) return;
        profileUpdateHeader();
        showToast("บันทึกข้อมูลส่วนตัวเรียบร้อยแล้ว");
    }

    function profileCancelInfo() {
        profileLoadInfo();
        showToast("ยกเลิกการแก้ไขแล้ว");
    }

    function profileOpenTab(tabId) {
        const panels = document.querySelectorAll("[data-profile-tab]");
        if (!panels.length) return;

        document.querySelectorAll(".profile-tab-btn").forEach(btn => {
            btn.classList.toggle("active", btn.dataset.profileTarget === tabId);
        });

        panels.forEach(panel => {
            panel.style.display = panel.dataset.profileTab === tabId ? "block" : "none";
        });

        document.querySelectorAll(".profile-tab-layout > .checkout-left, .profile-tab-layout > .checkout-right").forEach(column => {
            const hasVisiblePanel = [...column.querySelectorAll("[data-profile-tab]")].some(panel => panel.style.display !== "none");
            column.style.display = hasVisiblePanel ? "block" : "none";
        });

        const layout = document.querySelector(".profile-tab-layout");
        if (layout) {
            const visibleColumns = [...layout.querySelectorAll(":scope > .checkout-left, :scope > .checkout-right")]
                .filter(column => column.style.display !== "none").length;
            layout.style.gridTemplateColumns = visibleColumns > 1 ? "" : "1fr";
        }
    }

    async function profileSaveEmergency() {
        ["profile-ec-name", "profile-ec-relation", "profile-ec-phone"].forEach(id => {
            const el = $(id);
            if (el) localStorage.setItem(`camppa_${id}`, el.value);
        });
        const saved = await profileSaveToApi({
            emergencyContactName: $("profile-ec-name")?.value || "",
            emergencyContactRelation: $("profile-ec-relation")?.value || "",
            emergencyContactPhone: $("profile-ec-phone")?.value || ""
        });
        if (!saved) return;
        showToast("บันทึกข้อมูลผู้ติดต่อฉุกเฉินแล้ว");
    }

    async function profileSaveToApi(payload) {
        const userId = localStorage.getItem("currentUserId");
        const token = localStorage.getItem("auth_token");
        if (!userId || !token) {
            showToast("กรุณาเข้าสู่ระบบก่อนบันทึกข้อมูล");
            return false;
        }
        const response = await fetch(`/api/users/${encodeURIComponent(userId)}/profile`, {
            method: "PUT",
            headers: {
                "Content-Type": "application/json",
                "Authorization": `Bearer ${token}`
            },
            body: JSON.stringify(payload)
        });
        if (!response.ok) {
            const result = await response.json().catch(() => ({}));
            showToast(result.message || "บันทึกข้อมูลลงฐานข้อมูลไม่สำเร็จ");
            return false;
        }
        const result = await response.json().catch(() => ({}));
        const user = result.user || {};
        if (user.profileImage) localStorage.setItem("camppa_profile_image", user.profileImage);
        if (user.nickname || user.fullName || user.username) {
            localStorage.setItem("currentDisplayName", user.nickname || user.fullName || user.username);
        }
        return true;
    }

    function resizeProfileImage(file) {
        return new Promise((resolve, reject) => {
            const reader = new FileReader();
            reader.onerror = reject;
            reader.onload = () => {
                const img = new Image();
                img.onerror = reject;
                img.onload = () => {
                    const maxSize = 320;
                    const scale = Math.min(1, maxSize / Math.max(img.width, img.height));
                    const canvas = document.createElement("canvas");
                    canvas.width = Math.max(1, Math.round(img.width * scale));
                    canvas.height = Math.max(1, Math.round(img.height * scale));
                    const ctx = canvas.getContext("2d");
                    ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
                    resolve(canvas.toDataURL("image/jpeg", 0.78));
                };
                img.src = String(reader.result || "");
            };
            reader.readAsDataURL(file);
        });
    }

    function profileBindImageUpload() {
        if ($("profile-image-input")) return;
        const input = document.createElement("input");
        input.id = "profile-image-input";
        input.type = "file";
        input.accept = "image/*";
        input.style.display = "none";
        document.body.appendChild(input);
        $("profile-image-button")?.addEventListener("click", () => input.click());
        input.addEventListener("change", async () => {
            const file = input.files?.[0];
            if (!file) return;
            if (!file.type.startsWith("image/")) {
                showToast("กรุณาเลือกไฟล์รูปภาพ");
                return;
            }
            try {
                const image = await resizeProfileImage(file);
                localStorage.setItem("camppa_profile_image", image);
                document.querySelectorAll(".avatar").forEach(img => { img.src = image; });
                const saved = await profileSaveToApi({ profileImage: image });
                if (saved) showToast("เปลี่ยนรูปโปรไฟล์แล้ว");
            } catch (error) {
                console.error("Profile image upload failed:", error);
                showToast("อ่านไฟล์รูปภาพไม่สำเร็จ");
            } finally {
                input.value = "";
            }
        });
    }

    async function profileChangePassword() {
        const current = $("profile-pw-current");
        const next = $("profile-pw-new");
        const confirmPw = $("profile-pw-confirm");
        if (!current || !next || !confirmPw) return;

        if (!current.value) { showToast("กรุณากรอกรหัสผ่านปัจจุบัน"); return; }
        if (next.value.length < 8) { showToast("รหัสผ่านใหม่ต้องมีอย่างน้อย 8 ตัวอักษร"); return; }
        if (next.value !== confirmPw.value) { showToast("รหัสผ่านใหม่ไม่ตรงกัน"); return; }

        const userId = localStorage.getItem("currentUserId");
        if (!userId || !localStorage.getItem("auth_token")) {
            showToast("กรุณาเข้าสู่ระบบก่อนเปลี่ยนรหัสผ่าน");
            window.location.href = "login.html";
            return;
        }

        try {
            const response = await fetch(`/api/users/${encodeURIComponent(userId)}/password`, {
                method: "PUT",
                headers: authHeaders({ "Content-Type": "application/json" }),
                body: JSON.stringify({
                    currentPassword: current.value,
                    newPassword: next.value
                })
            });
            const result = await response.json().catch(() => ({}));
            if (!response.ok) {
                showToast(result.message || "เปลี่ยนรหัสผ่านไม่สำเร็จ");
                return;
            }
            current.value = "";
            next.value = "";
            confirmPw.value = "";
            showToast(result.message || "เปลี่ยนรหัสผ่านสำเร็จแล้ว");
        } catch (error) {
            console.error("Change password failed:", error);
            showToast("เชื่อมต่อระบบเปลี่ยนรหัสผ่านไม่ได้");
        }
    }

    function renderStars(container, rating) {
        if (!container) return;
        const current = Math.max(0, Math.min(5, Number(rating) || 0));
        container.dataset.rating = String(current);
        container.innerHTML = [1, 2, 3, 4, 5].map(value => (
            `<span class="star ${value <= current ? "filled" : ""}" data-rating-value="${value}" role="button" tabindex="0" aria-label="${value} ดาว">${value <= current ? "★" : "☆"}</span>`
        )).join("");
    }

    function getHistoryCardTitle(card) {
        return card?.querySelector(".h-item-info .h-value")?.textContent.replace(/\s+/g, " ").trim() || "รายการเช่า";
    }

    function openReviewModal(card) {
        if (!card) return;
        const existing = $("review-modal");
        if (existing) existing.remove();

        const itemName = getHistoryCardTitle(card);
        const equipmentId = Number(card.dataset.equipmentId || "1");
        const bookingId = card.dataset.bookingId ? Number(card.dataset.bookingId) : null;
        const cardRating = Number(card.querySelector(".h-rating")?.dataset.rating || 0) || 0;
        const existingComment = card.dataset.reviewComment || card.querySelector("[data-review-comment]")?.textContent?.trim() || "";
        const modal = document.createElement("div");
        modal.id = "review-modal";
        modal.className = "modal-overlay";
        modal.innerHTML = `
            <div class="modal-box" onclick="event.stopPropagation()">
                <h2 class="modal-title">เขียนรีวิว</h2>
                <p class="modal-subtitle">${escapeHtml(itemName)}</p>
                <div class="modal-star-row" id="review-modal-stars"></div>
                <label class="review-label" for="review-text">ความคิดเห็นของคุณ</label>
                <textarea id="review-text" class="review-textarea" rows="5" placeholder="เล่าประสบการณ์การใช้งานอุปกรณ์ชิ้นนี้...">${escapeHtml(existingComment)}</textarea>
                <div class="modal-actions">
                    <button class="modal-btn-cancel" id="cancel-review">ยกเลิก</button>
                    <button class="modal-btn-confirm" id="submit-review">บันทึกรีวิว</button>
                </div>
            </div>
        `;
        document.body.appendChild(modal);

        const modalStars = $("review-modal-stars");
        modalStars.dataset.rating = String(cardRating || 5);
        modalStars.innerHTML = [1, 2, 3, 4, 5].map(value => (
            `<span class="modal-star ${value <= (cardRating || 5) ? "filled" : ""}" data-rating-value="${value}" role="button" tabindex="0" aria-label="${value} ดาว">★</span>`
        )).join("");

        const setModalRating = rating => {
            modalStars.dataset.rating = String(rating);
            modalStars.querySelectorAll(".modal-star").forEach(star => {
                const value = Number(star.dataset.ratingValue);
                star.classList.toggle("filled", value <= rating);
                star.textContent = value <= rating ? "★" : "☆";
            });
        };

        modalStars.addEventListener("click", event => {
            const star = event.target.closest(".modal-star");
            if (star) setModalRating(Number(star.dataset.ratingValue));
        });
        modal.addEventListener("click", () => modal.remove());
        $("cancel-review")?.addEventListener("click", () => modal.remove());
        $("submit-review")?.addEventListener("click", async () => {
            const rating = Number(modalStars.dataset.rating || 0);
            const text = $("review-text")?.value.trim() || "";
            if (!rating) { showToast("กรุณาให้คะแนนดาวก่อนบันทึก"); return; }
            if (!text) { showToast("กรุณาเขียนรีวิวสั้น ๆ ก่อนบันทึก"); return; }

            const userId = localStorage.getItem("currentUserId");
            if (!userId) {
                alert("กรุณาเข้าสู่ระบบก่อนเขียนรีวิว");
                window.location.href = "login.html";
                return;
            }

            const submitButton = $("submit-review");
            submitButton.disabled = true;
            submitButton.textContent = "กำลังบันทึก...";
            try {
                const response = await fetch("/api/reviews", {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        userId: Number(userId),
                        equipmentId,
                        bookingId,
                        rating,
                        comment: text
                    })
                });
                const result = await response.json().catch(() => ({}));
                if (!response.ok) {
                    showToast(result.message || "บันทึกรีวิวไม่สำเร็จ");
                    return;
                }
            } catch (error) {
                console.error("Create review failed:", error);
                showToast("เชื่อมต่อระบบรีวิวไม่ได้");
                return;
            } finally {
                submitButton.disabled = false;
                submitButton.textContent = "บันทึกรีวิว";
            }

            const ratingBox = card.querySelector(".h-rating");
            renderStars(ratingBox, rating);
            card.dataset.reviewComment = text;
            const reviewButton = card.querySelector(".h-actions .btn-review-filled");
            if (reviewButton) reviewButton.textContent = "แก้ไขรีวิว";
            let commentBox = card.querySelector("[data-review-comment]");
            if (!commentBox) {
                card.insertAdjacentHTML("beforeend", `<div class="checkout-card" style="margin-top:12px;background:#fffdf8;"><strong>รีวิวของคุณ</strong><p data-review-comment style="margin:8px 0 0;color:#555;"></p></div>`);
                commentBox = card.querySelector("[data-review-comment]");
            }
            if (commentBox) commentBox.textContent = text;
            if (!card.querySelector(".reviewed-badge")) {
                card.querySelector(".h-actions")?.insertAdjacentHTML("beforeend", `<span class="reviewed-badge">รีวิวแล้ว</span>`);
            }
            modal.remove();
            showToast("บันทึกรีวิวเรียบร้อยแล้ว");
            loadAdminReviews();
        });
    }

    function initHistoryInteractions() {
        const history = $("section-history");
        if (!history || history.dataset.bound === "1") return;
        history.dataset.bound = "1";

        history.querySelectorAll(".h-rating").forEach(ratingBox => {
            const card = ratingBox.closest(".history-card");
            if (card && !card.dataset.equipmentId) card.dataset.equipmentId = "1";
            const filledStars = [...ratingBox.querySelectorAll(".star")].filter(star => star.textContent.trim() === "★").length;
            renderStars(ratingBox, filledStars || Number(ratingBox.dataset.rating || 0));
        });

        history.addEventListener("click", event => {
            const ratingStar = event.target.closest(".h-rating .star");
            if (ratingStar) {
                renderStars(ratingStar.closest(".h-rating"), Number(ratingStar.dataset.ratingValue));
                showToast("อัปเดตคะแนนดาวแล้ว");
                return;
            }

            const reviewButton = event.target.closest(".history-card .h-actions .btn-review-filled");
            if (reviewButton) {
                openReviewModal(reviewButton.closest(".history-card"));
                return;
            }

            const rentAgainButton = event.target.closest(".history-card .h-actions .btn-rent-again");
            if (rentAgainButton && !rentAgainButton.disabled) {
                const equipmentId = rentAgainButton.dataset.rentAgainEquipmentId;
                if (equipmentId) {
                    window.location.href = `Booking.html?equipmentId=${encodeURIComponent(equipmentId)}#section-upcoming`;
                    return;
                }

                dashOpenSection("section-upcoming");
                dashSetSubActive("sub-upcoming");
                showToast("เปิดหน้าจองล่วงหน้าแล้ว");
            }
        });
    }

    async function loadAdminReviews() {
        const tbody = $("admin-review-tbody");
        if (!tbody) return;

        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;color:#888;">กำลังโหลดรีวิว...</td></tr>`;
        try {
            const response = await fetch("/api/reviews?includeHidden=true");
            if (!response.ok) throw new Error("Cannot load reviews");
            const reviews = await response.json();
            if (!reviews.length) {
                tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;color:#888;">ยังไม่มีรีวิวจากลูกค้า</td></tr>`;
                return;
            }

            tbody.innerHTML = reviews.map(review => `
                <tr data-review-id="${review.id}">
                    <td>${escapeHtml(formatReviewDate(review.createdAt))}</td>
                    <td>${escapeHtml(review.username || "ลูกค้า CAMP PA")}</td>
                    <td style="text-align:left;">${escapeHtml(review.equipmentName || "-")}</td>
                    <td><span class="review-stars">${escapeHtml(renderStarText(review.rating))}</span></td>
                    <td style="text-align:left;max-width:280px;">${escapeHtml(review.comment || "-")}</td>
                    <td><span class="badge ${review.status === "VISIBLE" ? "badge-green" : "badge-blue"}">${review.status === "VISIBLE" ? "แสดงอยู่" : "ซ่อนแล้ว"}</span></td>
                    <td>
                        <button class="btn-review-toggle" data-visible="${review.status !== "VISIBLE"}">${review.status === "VISIBLE" ? "ซ่อน" : "แสดง"}</button>
                        <button class="btn-review-delete">ลบ</button>
                    </td>
                </tr>
            `).join("");
        } catch (error) {
            console.error("Load admin reviews failed:", error);
            tbody.innerHTML = `<tr><td colspan="7" style="text-align:center;color:#c62828;">โหลดรีวิวไม่สำเร็จ</td></tr>`;
        }
    }

    function initAdminReviewManagement() {
        const tbody = $("admin-review-tbody");
        if (!tbody || tbody.dataset.bound === "1") return;
        tbody.dataset.bound = "1";

        $("refresh-admin-reviews")?.addEventListener("click", loadAdminReviews);
        tbody.addEventListener("click", async event => {
            const row = event.target.closest("tr[data-review-id]");
            if (!row) return;
            const reviewId = row.dataset.reviewId;

            if (event.target.closest(".btn-review-toggle")) {
                const button = event.target.closest(".btn-review-toggle");
                const visible = button.dataset.visible === "true";
                const response = await fetch(`/api/reviews/${reviewId}/visibility`, {
                    method: "PATCH",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ visible })
                });
                const result = await response.json().catch(() => ({}));
                showToast(result.message || "อัปเดตสถานะรีวิวแล้ว");
                await loadAdminReviews();
                return;
            }

            if (event.target.closest(".btn-review-delete")) {
                if (!confirm("ต้องการลบรีวิวนี้ใช่หรือไม่?")) return;
                const response = await fetch(`/api/reviews/${reviewId}`, { method: "DELETE" });
                const result = await response.json().catch(() => ({}));
                showToast(result.message || "ลบรีวิวแล้ว");
                await loadAdminReviews();
            }
        });
    }

    function initDashboardActionButtons() {
        const promoSection = $("section-notify-promo");
        if (promoSection && promoSection.dataset.bound !== "1") {
            promoSection.dataset.bound = "1";
            promoSection.querySelector(".promo-list .btn-review-filled")?.addEventListener("click", () => {
                dashOpenSection("section-upcoming");
                dashSetSubActive("sub-upcoming");
                showToast("ใช้โปรโมชันกับการจองใหม่ได้เลย");
            });
            promoSection.querySelector(".summary-card .btn-confirm-booking")?.addEventListener("click", () => {
                const settings = [...promoSection.querySelectorAll(".summary-card input[type='checkbox']")].map(input => input.checked);
                localStorage.setItem("camppa_promo_notification_settings", JSON.stringify(settings));
                showToast("บันทึกการตั้งค่าการแจ้งเตือนแล้ว");
            });
        }

        document.querySelectorAll("[data-profile-tab='profile-tab-connected'] .btn-review-filled").forEach(button => {
            if (button.dataset.bound === "1") return;
            button.dataset.bound = "1";
            button.addEventListener("click", () => {
                const row = button.closest("div[style*='justify-content:space-between']");
                const status = row?.querySelector("span");
                if (status) status.textContent = "เชื่อมต่อแล้ว";
                button.textContent = "เชื่อมต่อแล้ว";
                button.disabled = true;
                button.style.opacity = "0.75";
                showToast("เชื่อมต่อบัญชีเรียบร้อยแล้ว");
            });
        });

        const settingButtons = [...document.querySelectorAll("#section-settings button")].filter(button => !button.hasAttribute("onclick"));
        settingButtons.forEach((button, index) => {
            if (button.dataset.bound === "1") return;
            button.dataset.bound = "1";
            button.addEventListener("click", () => {
                if (index === 0) {
                    dashOpenSection("section-profile");
                    profileOpenTab("profile-tab-security");
                } else if (index === 1) {
                    dashOpenSection("section-payment");
                } else {
                    showToast("บันทึกการจัดการบัตรในเครื่องนี้แล้ว");
                }
            });
        });
    }

    function bindBookingSearch() {
        const searchBtn = document.querySelector(".btn-booking-search");
        const searchInput = document.querySelector(".booking-search-input-wrapper input");
        if (!searchBtn || !searchInput) return;

        const doSearch = () => {
            const query = searchInput.value.trim().toLowerCase();
            document.querySelectorAll("#section-active .booking-item").forEach(item => {
                const title = item.querySelector("h4")?.textContent.toLowerCase() || "";
                item.style.display = !query || title.includes(query) ? "flex" : "none";
            });
        };
        searchBtn.addEventListener("click", doSearch);
        searchInput.addEventListener("keyup", event => {
            if (event.key === "Enter") doSearch();
        });
    }

    function init() {
        if (document.querySelector(".dashboard-wrapper") && !localStorage.getItem("auth_token")) {
            document.querySelector(".dashboard-content")?.replaceChildren();
            const content = document.querySelector(".dashboard-content");
            if (content) {
                content.innerHTML = `<div class="checkout-card" style="margin:40px;"><h2 class="dashboard-title">กรุณาเข้าสู่ระบบก่อน</h2><p style="color:#666;">หน้านี้เป็นข้อมูลส่วนตัวของลูกค้า จึงต้องเข้าสู่ระบบก่อนใช้งาน</p><button class="btn-confirm-booking" onclick="window.location.href='login.html'">เข้าสู่ระบบ</button></div>`;
            }
            checkLoginStatus();
            return;
        }
        if (localStorage.getItem(STORAGE.points) === null) savePoints(0);
        checkLoginStatus();
        initBookingForm();
        initRedeemButtons();
        initHistoryInteractions();
        initAdminReviewManagement();
        initDashboardActionButtons();
        bindBookingSearch();
        profileLoadInfo();
        profileOpenTab("profile-tab-info");
        refreshPointsUI();
        renderPointsHistoryTable();
        loadUserBookings();
        openDashboardFromHash();
    }

    window.setText = setText;
    window.showToast = showToast;
    window.checkLoginStatus = checkLoginStatus;
    window.handleLogout = handleLogout;
    window.toggleChat = toggleChat;
    window.dashToggleSub = dashToggleSub;
    window.dashOpenSection = dashOpenSection;
    window.dashSetSubActive = dashSetSubActive;
    window.changeQty = changeQty;
    window.updateBookingSummary = updateBookingSummary;
    window.showReceiptModal = showReceiptModal;
    window.profileLoadInfo = profileLoadInfo;
    window.profileOpenTab = profileOpenTab;
    window.profileSaveInfo = profileSaveInfo;
    window.profileCancelInfo = profileCancelInfo;
    window.profileSaveEmergency = profileSaveEmergency;
    window.profileChangePassword = profileChangePassword;
    window.markBookingReturned = markBookingReturned;
    window.confirmBookingPayment = confirmBookingPayment;
    window.cancelBooking = cancelBooking;

    window.addEventListener("DOMContentLoaded", init);
    window.addEventListener("hashchange", openDashboardFromHash);
}());
