import { getCartTotalCount, loadCart } from "./cart.js";

const ORDER_HISTORY_USER_ID = 1;

document.addEventListener("DOMContentLoaded", async () => {
  await loadOrderHistory();
  loadCart();
  updateNavbarCartCount(getCartTotalCount());
});

//* Navbar cart count
window.addEventListener("cartUpdated", (e) => {
  updateNavbarCartCount(e.detail.count);
});

const updateNavbarCartCount = (count) => {
  const badgeRef = document.getElementById("cart-counter-badge");
  if (badgeRef) {
    if (count > 0) {
      badgeRef.textContent = count;
      badgeRef.classList.remove("d-none");
    } else {
      badgeRef.textContent = "0";
      badgeRef.classList.add("d-none");
    }
  }
};

//* -------------------------------------------------

const formatOrderDate = (isoString) => {
  if (!isoString) return "Date unavailable";
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return isoString;
  return new Intl.DateTimeFormat("it-IT", {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(date);
};

const renderOrderCard = (order) => {
  const items = Array.isArray(order.items) ? order.items : [];
  const itemsHtml = items
    .map(
      (item) => `
        <li class="d-flex align-items-center gap-3 py-2 border-bottom">
          <img
            src="${item.imageUrl || ""}"
            alt="${item.title || "Product"}"
            class="rounded-3 border border-secondary-subtle object-fit-cover"
            style="width: 52px; height: 52px; flex-shrink: 0;"
          />
          <div class="flex-grow-1 min-w-0">
            <div class="fw-semibold text-truncate">${item.title ?? ""}</div>
            <div class="small text-muted">
              Qty: ${item.quantity ?? 1} &middot; Unit: $${item.unitPrice ?? "0.00"}
            </div>
          </div>
        </li>
      `,
    )
    .join("");

  const orderDate = order.checkedOutAt || order.createdAt;

  return `
    <div class="col-12 col-md-6">
      <article class="border border-secondary rounded-4 p-3 h-100 d-flex flex-column">
        <div class="d-flex justify-content-between align-items-start border-bottom pb-2 mb-2">
          <div>
            <div class="small text-muted">Order #${order.id ?? "-"}</div>
            <h5 class="mb-0">${formatOrderDate(orderDate)}</h5>
          </div>
          <span class="badge text-bg-secondary rounded-pill">Completed</span>
        </div>

        <ul class="list-unstyled mb-3 flex-grow-1">
          ${itemsHtml}
        </ul>

        <div class="d-flex justify-content-between align-items-center pt-1">
          <span class="text-muted small">
            ${items.length} ${items.length === 1 ? "item" : "items"}
          </span>
          <span class="fw-bold">Total: $${order.totalAmount ?? "0.00"}</span>
        </div>
      </article>
    </div>
  `;
};

export const loadOrderHistory = async (userId = ORDER_HISTORY_USER_ID) => {
  const section = document.getElementById("order-history-section");
  const emptySection = document.getElementById("empty-history-section");

  const response = await fetch(
    `/cart/history?userId=${encodeURIComponent(userId)}`,
    { headers: { Accept: "application/json" } },
  );

  if (!response.ok) {
    alert(`Errore caricamento storico (${response.status})`);
  }

  const orders = await response.json();

  console.log(orders);

  if (!Array.isArray(orders) || orders.length === 0) {
    section.classList.add("d-none");
    emptySection.classList.remove("d-none");
    section.innerHTML = "";
    return;
  }

  emptySection.classList.add("d-none");
  section.classList.remove("d-none");
  section.innerHTML = orders.map(renderOrderCard).join("");
};
