(function () {
    "use strict";

    const state = { section: "home", stock: [], role: "USER", rooms: [], activeRoomId: null };
    const $ = id => document.getElementById(id);
    const token = () => localStorage.getItem("auth_token") || "";
    const headers = () => ({ "Content-Type": "application/json", "Authorization": `Bearer ${token()}` });
    const money = value => `${Number(value || 0).toLocaleString("th-TH")} บาท`;

    function escapeHtml(value) {
        return String(value ?? "").replace(/[&<>"']/g, ch => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[ch]));
    }

    function imageUrl(value) {
        const url = String(value || "").trim();
        if (!url) return "/icon/TENT.jpg";
        if (/^(https?:|data:|\/)/i.test(url)) return url;
        return `/${url.replace(/^\.?\//, "")}`;
    }

    async function api(path, options = {}) {
        const response = await fetch(path, { ...options, headers: { ...headers(), ...(options.headers || {}) } });
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || response.statusText);
        return body;
    }

    async function uploadStockImage(file) {
        const formData = new FormData();
        formData.append("file", file);
        const response = await fetch("/api/admin/stock/images", {
            method: "POST",
            headers: { "Authorization": `Bearer ${token()}` },
            body: formData
        });
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || response.statusText);
        return body.imageUrl;
    }

    function showToast(message) {
        document.querySelector(".toast")?.remove();
        const toast = document.createElement("div");
        toast.className = "toast";
        toast.textContent = message;
        document.body.appendChild(toast);
        setTimeout(() => toast.remove(), 2800);
    }

    function currentPageName() {
        return (window.location.pathname.split("/").pop() || "").toLowerCase();
    }

    function clearAuthState() {
        [
            "auth_token",
            "currentUser",
            "currentUserId",
            "currentRole",
            "isAdmin",
            "currentDisplayName",
            "camppa_profile_image",
            "user_name",
            "user_pass"
        ].forEach(key => localStorage.removeItem(key));
        sessionStorage.removeItem("camppa_selected_product");
        sessionStorage.removeItem("search_results");
    }

    async function checkAuth() {
        if (!token()) {
            clearAuthState();
            window.location.replace("/pages/customer/login.html");
            return false;
        }
        try {
            const result = await api("/api/auth/validate", { method: "POST" });
            const user = result.user || {};
            state.role = String(user.role || result.role || "USER").toUpperCase();
            if (!["ADMIN", "STAFF"].includes(state.role)) {
                document.body.innerHTML = `<main class="content"><div class="table-card"><div class="error">ไม่มีสิทธิ์เข้าหน้าจัดการระบบ</div></div></main>`;
                return false;
            }
            if (state.role === "STAFF" && currentPageName() === "admin.html") {
                window.location.replace("/pages/staff/Staff.html");
                return false;
            }
            localStorage.setItem("currentRole", state.role);
            localStorage.setItem("isAdmin", state.role === "ADMIN" ? "true" : "false");
            setText("adminName", `${user.username || result.username || "Staff"} (${state.role})`);
            setText("adminTopName", user.username || result.username || "Staff");
            applyRoleUi();
            return true;
        } catch (error) {
            clearAuthState();
            window.location.replace("/pages/customer/login.html");
            return false;
        }
    }

    function setText(id, value) {
        const element = $(id);
        if (element) element.textContent = value;
    }

    function applyRoleUi() {
        const adminOnly = ["revenue", "reviews"];
        adminOnly.forEach(section => {
            document.querySelectorAll(`[data-section="${section}"]`).forEach(item => { item.style.display = state.role === "ADMIN" ? "" : "none"; });
            if (state.role !== "ADMIN") $(section)?.remove();
        });
        if (state.role !== "ADMIN") $("newStockBtn")?.remove();
    }

    function setSection(section) {
        if (!$(section)) section = "home";
        state.section = section;
        document.querySelectorAll(".panel-section").forEach(el => el.classList.toggle("active", el.id === section));
        document.querySelectorAll(".side-item").forEach(el => el.classList.toggle("active", el.dataset.section === section));
        history.replaceState(null, "", `#${section}`);
        loadSection(section);
    }

    async function loadSection(section) {
        if (section === "home") return loadHome();
        if (section === "queueToday") return loadQueue("/api/admin/queue/today", "queueTodayList");
        if (section === "queueUpcoming") return loadQueue("/api/admin/queue/upcoming", "queueUpcomingList");
        if (section === "queueOverdue") return loadQueue("/api/admin/queue/overdue", "queueOverdueList");
        if (section === "stock") return loadStock();
        if (section === "customers") return loadCustomers();
        if (section === "revenue") return loadRevenue();
        if (section === "reviews") return loadReviews();
        if (section === "notifications") return loadNotifications();
        if (section === "chat") return loadChatRooms();
    }

    async function loadHome() {
        setText("todayText", new Date().toLocaleDateString("th-TH", { weekday: "long", day: "numeric", month: "long", year: "numeric" }));
        try {
            const data = await api("/api/admin/dashboard");
            setText("statToday", data.todayBookings || 0);
            setText("statSend", data.sendToday || 0);
            setText("statReturn", data.returnToday || 0);
            setText("statOverdue", data.overdue || 0);
            await loadQueue("/api/admin/queue/today", "homeQueue", true);
        } catch (error) {
            $("homeQueue").innerHTML = errorBlock(error.message);
        }
    }

    async function loadQueue(path, targetId, compact = false) {
        const target = $(targetId);
        target.innerHTML = `<div class="loading">กำลังโหลดข้อมูล...</div>`;
        try {
            const list = await api(path);
            if (targetId === "homeQueue") setText("homeQueueCount", `${list.length} รายการ`);
            target.innerHTML = list.length ? list.map(item => queueRow(item, compact)).join("") : `<div class="empty">ยังไม่มีรายการ</div>`;
        } catch (error) {
            target.innerHTML = errorBlock(error.message);
        }
    }

    function queueRow(item, compact) {
        const actions = [];
        if (item.status === "PAYMENT_SUBMITTED") {
            actions.push(`<button class="small-btn" data-action="approve-payment" data-id="${item.id}">อนุมัติชำระ</button>`);
            actions.push(`<button class="small-btn danger" data-action="reject-payment" data-id="${item.id}">ปฏิเสธ</button>`);
        }
        if (item.status === "READY_TO_PICKUP") actions.push(`<button class="small-btn" data-action="pickup" data-id="${item.id}">ยืนยันรับของ</button>`);
        if (["RETURN_REQUESTED", "RENTING", "OVERDUE"].includes(item.status)) actions.push(`<button class="small-btn" data-action="return" data-id="${item.id}">ยืนยันรับคืน</button>`);
        return `
            <div class="queue-row">
                <div>
                    <div class="queue-title">${escapeHtml(item.username || "ลูกค้า")} - ${escapeHtml(item.equipmentName || "อุปกรณ์")}</div>
                    <div class="queue-meta">${escapeHtml(item.bookingNo)} · ${item.quantity || 1} ชิ้น · ${item.startDate || "-"} ถึง ${item.endDate || "-"} · ${escapeHtml(item.paymentMethod || "-")} ${escapeHtml(item.bankType || "")}</div>
                </div>
                <div class="row-actions">
                    <span class="badge ${String(item.status || "").toLowerCase()}">${escapeHtml(item.statusLabel || item.status || "-")}</span>
                    ${compact ? "" : actions.join("")}
                </div>
            </div>`;
    }

    async function bookingAction(id, action) {
        const labels = {
            "approve-payment": "อนุมัติการชำระเงินรายการนี้?",
            "reject-payment": "ปฏิเสธการชำระเงินรายการนี้?",
            pickup: "ยืนยันว่าลูกค้ารับอุปกรณ์แล้ว?",
            return: "ยืนยันรับคืนและปิดรายการ?"
        };
        if (!confirm(labels[action] || "ยืนยันการดำเนินการ?")) return;
        try {
            await api(`/api/bookings/${id}/${action}`, { method: "PATCH" });
            localStorage.setItem("camppa_equipment_changed", String(Date.now()));
            showToast("อัปเดตสถานะแล้ว");
            loadSection(state.section);
        } catch (error) {
            showToast(error.message);
        }
    }

    async function loadStock() {
        const body = $("stockBody");
        body.innerHTML = `<tr><td colspan="6" class="loading">กำลังโหลดข้อมูล...</td></tr>`;
        try {
            state.stock = await api("/api/admin/stock");
            body.innerHTML = state.stock.length ? state.stock.map(item => `
                <tr>
                    <td><div class="stock-cell"><img src="${escapeHtml(imageUrl(item.imageUrl))}" alt="" onerror="this.onerror=null;this.src='/icon/TENT.jpg'"><span>${escapeHtml(item.name)}</span></div></td>
                    <td>${escapeHtml(item.category || "-")}</td>
                    <td>${money(item.pricePerDay)}</td>
                    <td><span class="badge ${(item.stock || 0) <= 2 ? "lowstock" : ""}">${item.stock ?? 0}</span></td>
                    <td>${item.featured ? "ใช่" : "ไม่"}</td>
                    <td>${state.role === "ADMIN" ? `<button class="small-btn" data-edit-stock="${item.id}">แก้ไข</button><button class="small-btn danger" data-delete-stock="${item.id}">ลบ</button>` : `<span class="badge">ดูได้เท่านั้น</span>`}</td>
                </tr>`).join("") : `<tr><td colspan="6" class="empty">ยังไม่มีอุปกรณ์</td></tr>`;
        } catch (error) {
            body.innerHTML = `<tr><td colspan="6" class="error">${escapeHtml(error.message)}</td></tr>`;
        }
    }

    function openStockDialog(item = null) {
        $("stockDialogTitle").textContent = item ? "แก้ไขอุปกรณ์" : "เพิ่มอุปกรณ์";
        $("stockId").value = item?.id || "";
        $("stockName").value = item?.name || "";
        $("stockCategory").value = item?.category || "";
        $("stockPrice").value = item?.pricePerDay || 0;
        $("stockQty").value = item?.stock ?? 0;
        $("stockImage").value = imageUrl(item?.imageUrl || "");
        if ($("stockImageFile")) $("stockImageFile").value = "";
        if ($("stockImagePreview")) $("stockImagePreview").src = imageUrl(item?.imageUrl || "");
        $("stockDescription").value = item?.description || "";
        $("stockFeatured").checked = Boolean(item?.featured);
        $("stockDialog").showModal();
    }

    async function saveStock(event) {
        event.preventDefault();
        if (state.role !== "ADMIN") return showToast("Staff ไม่มีสิทธิ์แก้ไขอุปกรณ์");
        const id = $("stockId").value;
        const file = $("stockImageFile")?.files?.[0];
        let uploadedImageUrl = "";
        if (file) uploadedImageUrl = await uploadStockImage(file);
        const payload = {
            name: $("stockName").value.trim(),
            category: $("stockCategory").value.trim(),
            pricePerDay: Number($("stockPrice").value || 0),
            stock: Number($("stockQty").value || 0),
            imageUrl: uploadedImageUrl || imageUrl($("stockImage").value),
            description: $("stockDescription").value.trim(),
            featured: $("stockFeatured").checked
        };
        await api(id ? `/api/admin/stock/${id}` : "/api/admin/stock", { method: id ? "PUT" : "POST", body: JSON.stringify(payload) });
        $("stockDialog").close();
        showToast("บันทึกอุปกรณ์แล้ว");
        loadStock();
    }

    async function deleteStock(id) {
        if (state.role !== "ADMIN") return showToast("Staff ไม่มีสิทธิ์ลบอุปกรณ์");
        if (!confirm("ต้องการลบอุปกรณ์นี้ใช่หรือไม่?")) return;
        await api(`/api/admin/stock/${id}`, { method: "DELETE" });
        showToast("ลบอุปกรณ์แล้ว");
        loadStock();
    }

    async function loadCustomers() {
        const body = $("customerBody");
        body.innerHTML = `<tr><td colspan="6" class="loading">กำลังโหลดข้อมูล...</td></tr>`;
        try {
            const list = await api("/api/admin/customers");
            body.innerHTML = list.length ? list.map(user => `
                <tr>
                    <td>${escapeHtml(user.username)}</td><td>${escapeHtml(user.email || "-")}</td><td>${escapeHtml(user.phone || "-")}</td><td>${user.points || 0}</td>
                    <td>${state.role === "ADMIN" ? `<select class="role-select" data-role-user="${user.id}"><option value="USER" ${selected(user.role, "USER")}>USER</option><option value="STAFF" ${selected(user.role, "STAFF")}>STAFF</option><option value="ADMIN" ${selected(user.role, "ADMIN")}>ADMIN</option></select>` : escapeHtml(user.role || "USER")}</td>
                    <td><button class="small-btn" data-history="${user.id}" data-name="${escapeHtml(user.username)}">ประวัติ</button></td>
                </tr>`).join("") : `<tr><td colspan="6" class="empty">ยังไม่มีลูกค้า</td></tr>`;
        } catch (error) {
            body.innerHTML = `<tr><td colspan="6" class="error">${escapeHtml(error.message)}</td></tr>`;
        }
    }

    function selected(role, value) {
        return String(role || "USER").toUpperCase() === value ? "selected" : "";
    }

    async function loadHistory(userId, username) {
        $("historyCard").hidden = false;
        $("historyTitle").textContent = `ประวัติการเช่า: ${username}`;
        $("historyBody").innerHTML = `<tr><td colspan="6" class="loading">กำลังโหลดข้อมูล...</td></tr>`;
        try {
            const list = await api(`/api/admin/customers/${userId}/bookings`);
            $("historyBody").innerHTML = list.length ? list.map(item => `<tr><td>${escapeHtml(item.bookingNo)}</td><td>${escapeHtml(item.equipmentName)}</td><td>${item.startDate || "-"}</td><td>${item.endDate || "-"}</td><td>${money(item.totalPrice)}</td><td><span class="badge ${String(item.status).toLowerCase()}">${escapeHtml(item.statusLabel || item.status)}</span></td></tr>`).join("") : `<tr><td colspan="6" class="empty">ยังไม่มีประวัติ</td></tr>`;
        } catch (error) {
            $("historyBody").innerHTML = `<tr><td colspan="6" class="error">${escapeHtml(error.message)}</td></tr>`;
        }
    }

    async function updateUserRole(userId, role) {
        if (state.role !== "ADMIN") return showToast("Staff ไม่มีสิทธิ์เปลี่ยน role");
        await api(`/api/admin/users/${userId}/role`, { method: "PATCH", body: JSON.stringify({ role }) });
        showToast(`เปลี่ยนสิทธิ์เป็น ${role} แล้ว`);
        loadCustomers();
    }

    async function loadRevenue() {
        try {
            const summary = await api("/api/admin/revenue/summary");
            setText("revTotal", money(summary.totalRevenue));
            setText("revMonth", money(summary.thisMonth));
            setText("revBookings", summary.totalBookings || 0);
            setText("revActive", summary.activeBookings || 0);
            const monthly = await api("/api/admin/revenue/monthly");
            const max = Math.max(...monthly.map(row => row.revenue), 1);
            $("monthlyChart").innerHTML = monthly.map(row => `<div class="bar" title="${money(row.revenue)}"><span style="height:${Math.max(4, Math.round((row.revenue / max) * 170))}px"></span><span>${row.month}</span></div>`).join("");
        } catch (error) {
            $("monthlyChart").innerHTML = errorBlock(error.message);
        }
    }

    async function loadReviews() {
        const target = $("reviewBody");
        target.innerHTML = `<tr><td colspan="7" class="loading">กำลังโหลดรีวิว...</td></tr>`;
        try {
            const reviews = await api("/api/reviews?includeHidden=true");
            target.innerHTML = reviews.length ? reviews.map(review => `<tr data-review-id="${review.id}"><td>${formatDate(review.createdAt)}</td><td>${escapeHtml(review.username || "-")}</td><td>${escapeHtml(review.equipmentName || "-")}</td><td>${"★".repeat(Number(review.rating || 0))}</td><td>${escapeHtml(review.comment || "-")}</td><td>${escapeHtml(review.status || "VISIBLE")}</td><td><button data-review-visible="${review.status !== "VISIBLE"}">${review.status === "VISIBLE" ? "ซ่อน" : "แสดง"}</button><button data-review-delete>ลบ</button></td></tr>`).join("") : `<tr><td colspan="7" class="empty">ยังไม่มีรีวิว</td></tr>`;
        } catch (error) {
            target.innerHTML = `<tr><td colspan="7" class="error">${escapeHtml(error.message)}</td></tr>`;
        }
    }

    async function loadNotifications() {
        const target = $("notificationList");
        target.innerHTML = `<div class="loading">กำลังโหลดข้อมูล...</div>`;
        try {
            const list = await api("/api/admin/notifications");
            target.innerHTML = list.length ? list.map(item => `<div class="notify-row"><div><div class="queue-title">${escapeHtml(item.message)}</div><div class="queue-meta">${escapeHtml(item.date)}</div></div><span class="badge ${escapeHtml(item.type)}">${escapeHtml(item.type)}</span></div>`).join("") : `<div class="empty">ไม่มีแจ้งเตือน</div>`;
        } catch (error) {
            target.innerHTML = errorBlock(error.message);
        }
    }

    async function loadChatRooms() {
        const target = $("chatRoomList");
        const messages = $("chatMessageList");
        if (!target || !messages) return;
        target.innerHTML = `<div class="loading">กำลังโหลดห้องแชท...</div>`;
        try {
            state.rooms = await api("/api/chat/rooms");
            target.innerHTML = state.rooms.length ? state.rooms.map(room => `<button class="side-item" data-chat-room="${room.id}">${escapeHtml(room.customerName)} (${room.unreadCount || 0})</button>`).join("") : `<div class="empty">ยังไม่มีห้องแชท</div>`;
            messages.innerHTML = `<div class="empty">เลือกห้องแชทเพื่อดูข้อความ</div>`;
        } catch (error) {
            target.innerHTML = errorBlock(error.message);
        }
    }

    async function openChatRoom(roomId) {
        state.activeRoomId = roomId;
        const messages = $("chatMessageList");
        messages.innerHTML = `<div class="loading">กำลังโหลดข้อความ...</div>`;
        const list = await api(`/api/chat/rooms/${roomId}/messages`);
        messages.innerHTML = list.length ? list.map(message => `<div class="notify-row"><div><div class="queue-title">${escapeHtml(message.senderName)}: ${escapeHtml(message.message)}</div><div class="queue-meta">${formatDate(message.createdAt)}</div></div></div>`).join("") : `<div class="empty">ยังไม่มีข้อความ</div>`;
        await api(`/api/chat/rooms/${roomId}/read`, { method: "POST" }).catch(() => {});
    }

    async function sendChatReply() {
        const input = $("chatReplyInput");
        const message = input?.value.trim();
        if (!state.activeRoomId || !message) return;
        input.value = "";
        await api(`/api/chat/rooms/${state.activeRoomId}/messages`, { method: "POST", body: JSON.stringify({ message }) });
        await openChatRoom(state.activeRoomId);
    }

    function formatDate(value) {
        if (!value) return "-";
        return new Date(value).toLocaleString("th-TH", { day: "numeric", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit" });
    }

    function errorBlock(message) {
        return `<div class="error">${escapeHtml(message)}</div>`;
    }

    function bindEvents() {
        document.querySelectorAll(".side-item").forEach(button => button.addEventListener("click", () => setSection(button.dataset.section)));
        document.querySelectorAll("[data-refresh]").forEach(button => button.addEventListener("click", () => loadSection(state.section)));
        document.body.addEventListener("click", event => {
            const action = event.target.closest("[data-action]");
            if (action) bookingAction(action.dataset.id, action.dataset.action);
            const edit = event.target.closest("[data-edit-stock]");
            if (edit) openStockDialog(state.stock.find(item => String(item.id) === String(edit.dataset.editStock)));
            const del = event.target.closest("[data-delete-stock]");
            if (del) deleteStock(del.dataset.deleteStock);
            const history = event.target.closest("[data-history]");
            if (history) loadHistory(history.dataset.history, history.dataset.name);
            const chatRoom = event.target.closest("[data-chat-room]");
            if (chatRoom) openChatRoom(chatRoom.dataset.chatRoom);
            const reviewVisibility = event.target.closest("[data-review-visible]");
            if (reviewVisibility) updateReviewVisibility(reviewVisibility);
            const reviewDelete = event.target.closest("[data-review-delete]");
            if (reviewDelete) deleteReview(reviewDelete);
        });
        document.body.addEventListener("change", event => {
            const roleSelect = event.target.closest("[data-role-user]");
            if (roleSelect) updateUserRole(roleSelect.dataset.roleUser, roleSelect.value);
            if (event.target.id === "stockImageFile" && event.target.files?.[0] && $("stockImagePreview")) {
                $("stockImagePreview").src = URL.createObjectURL(event.target.files[0]);
            }
        });
        $("stockImage")?.addEventListener("input", () => {
            if ($("stockImagePreview")) $("stockImagePreview").src = imageUrl($("stockImage").value);
        });
        $("newStockBtn")?.addEventListener("click", () => openStockDialog());
        $("cancelStockBtn")?.addEventListener("click", () => $("stockDialog").close());
        $("stockForm")?.addEventListener("submit", saveStock);
        $("chatSendBtn")?.addEventListener("click", sendChatReply);
        $("logoutBtn")?.addEventListener("click", () => {
            clearAuthState();
            window.location.replace("/pages/customer/login.html");
        });
    }

    async function updateReviewVisibility(button) {
        const row = button.closest("tr[data-review-id]");
        if (!row) return;
        await api(`/api/reviews/${row.dataset.reviewId}/visibility`, { method: "PATCH", body: JSON.stringify({ visible: button.dataset.reviewVisible === "true" }) });
        await loadReviews();
    }

    async function deleteReview(button) {
        const row = button.closest("tr[data-review-id]");
        if (!row || !confirm("ต้องการลบรีวิวนี้ใช่หรือไม่?")) return;
        await api(`/api/reviews/${row.dataset.reviewId}`, { method: "DELETE" });
        await loadReviews();
    }

    window.addEventListener("DOMContentLoaded", async () => {
        bindEvents();
        if (await checkAuth()) {
            const section = (window.location.hash || "").replace("#", "");
            setSection(section || "home");
        }
    });

    window.addEventListener("pageshow", event => {
        if (event.persisted && !token()) {
            clearAuthState();
            window.location.replace("/pages/customer/login.html");
        }
    });
}());
