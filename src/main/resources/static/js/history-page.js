import { getCartTotalCount, loadCart, addToCart } from "./cart.js";
import { getCartProduct } from "./script.js";

const ORDER_HISTORY_USER_ID = 1;

document.addEventListener("DOMContentLoaded", async () => {
  await loadOrderHistory();
  loadCart();
  loadInfoModal();
  bindOrderItemClicks();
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
            src="${item.image || ""}"
            alt="${item.title || "Product"}"
            class="rounded-3 border border-secondary-subtle object-fit-cover"
            style="width: 52px; height: 52px;"
          />
          <div class="d-flex flex-column">
            <span class="fw-semibold text-truncate ellipsis order-item-title"
            data-item-id="${item.id}"
              role="button"
              tabindex="0"
              style="cursor: pointer;"
            >${item.title ?? ""}</span>
            <span class="small text-muted">
              Qty: ${item.quantity ?? 1} &middot; Unit: $${item.price ?? "0.00"}
            </span>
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

        <ul class="list-unstyled mb-3 ">
          ${itemsHtml}
        </ul>

        <div class="d-flex justify-content-between align-items-center pt-1">
          <span class="text-muted small">
            ${items.length} ${items.length === 1 ? "item" : "items"}
          </span>
          <span class="fw-bold">Total: $${order.total ?? "0.00"}</span>
        </div>
      </article>
    </div>
  `;
};

export const loadOrderHistory = async (userId = ORDER_HISTORY_USER_ID) => {
  const section = document.getElementById("order-history-section");
  const emptySection = document.getElementById("empty-history-section");

  const xmlUrl = `/cart/history?userId=${encodeURIComponent(userId)}`;

  let orders = [];
  try {
    const result = await $.ajax({
      url: xmlUrl,
      dataType: "xml",
    });
    console.log(result);
    orders = parseXML(result);
  } catch (err) {
    console.log("Error loading history XML:", err);
    orders = [];
  }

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

const parseXML = (xml) => {
  const $doc = $(xml);

  return $doc
    .find("orders > order")
    .map((_, orderEl) => {
      const $order = $(orderEl);
      const $cart = $order.find("> cart");

      const items = $cart
        .find("> cart_item")
        .map((_, itemEl) => {
          const $item = $(itemEl);
          const rawPrice = parseFloat($item.find("> price").text());
          const rawQuantity = parseInt($item.find("> quantity").text(), 10);

          return {
            id: parseInt($item.find("> id").text(), 10),
            title: $item.find("> title").text() ?? "",
            price: Number.isNaN(rawPrice) ? 0 : rawPrice,
            quantity: Number.isNaN(rawQuantity) ? 1 : rawQuantity,
            image: $item.find("> image").text() ?? "",
          };
        })
        .get();

      const rawTotal = parseFloat($order.find("> total").text());
      const rawId = parseInt($order.attr("id"), 10);
      const createdAt = $order.find("> created_at").text().trim() || null;
      const checkedOutAt =
        $order.find("> checked_out_at").text().trim() || null;

      return {
        id: Number.isNaN(rawId) ? null : rawId,
        total: Number.isNaN(rawTotal) ? 0 : rawTotal,
        createdAt,
        checkedOutAt,
        items,
      };
    })
    .get();
};

const getOrderItemInfo = async (itemId) => {
  const url = `/api/products/detail?id=${encodeURIComponent(itemId)}`;

  try {
    const response = await fetch(url, {
      headers: {
        Accept: "application/json",
      },
    });

    let data = await response.json();

    if (!response.ok) {
      const msg =
        data?.error || `Errore caricamento prodotto (${response.status})`;
      alert(msg);
    }

    console.log(data);

    data["image"] = data.imagePath;

    buildInfoModal(data);
  } catch (err) {
    console.error("Failed to fetch product detail:", err);
    return null;
  }
};

const bindOrderItemClicks = () => {
  const section = document.getElementById("order-history-section");
  if (!section || section.dataset.itemClickBound === "true") {
    return;
  }

  section.dataset.itemClickBound = "true";

  section.addEventListener("click", (event) => {
    const target = event.target.closest(".order-item-title");
    if (!target || !section.contains(target)) {
      return;
    }

    const itemId = target.dataset.itemId;
    if (itemId) {
      getOrderItemInfo(itemId);
    }
  });
};

const loadInfoModal = () => {
  const $infoModal = $("#info-modal");

  //* Backdrop click listener
  $infoModal.on("click", (e) => {
    if (e.target === $infoModal[0]) {
      closeInfoModal();
    }
  });

  //* Close on Escape key press
  $infoModal.on("keydown", (e) => {
    if (e.key === "Escape") {
      closeInfoModal();
    }
  });

  //* Internal dismiss buttons listener
  $infoModal.find("[data-bs-dismiss='modal']").on("click", () => {
    closeInfoModal();
  });

  const $quantityMinus = $infoModal.find("#quantity-minus");
  const $quantityPlus = $infoModal.find("#quantity-plus");
  const $quantityInput = $infoModal.find("#quantity");

  //* Decrement button
  $quantityMinus.on("click", () => {
    let currentVal = parseInt($quantityInput.val()) || 1;
    if (currentVal <= 1) {
      $quantityMinus.prop("disabled", true);
      return;
    }
    $quantityInput.val(currentVal - 1);
    $quantityMinus.prop("disabled", parseInt($quantityInput.val()) <= 1);
  });

  //* Increment button
  $quantityPlus.on("click", () => {
    let currentVal = parseInt($quantityInput.val()) || 1;
    $quantityInput.val(currentVal + 1);
    $quantityMinus.prop("disabled", parseInt($quantityInput.val()) <= 1);
  });

  //* Manual input field change listener
  $quantityInput.on("change", (e) => {
    const newQuantity = parseInt($(e.currentTarget).val()) || 1;
    const validValue = newQuantity > 0 ? newQuantity : 1;

    $quantityInput.val(validValue);
    $quantityMinus.prop("disabled", validValue <= 1);
  });
};

const buildInfoModal = (product) => {
  const $infoModal = $("#info-modal");

  //* Set modal title
  $infoModal.find(".modal-title").text(product.title);

  //* Set product image
  const $modalImg = $infoModal.find("img");
  $modalImg.attr("src", product.image);
  $modalImg.attr("alt", product.title);

  //* Set description
  const $modalDescription = $infoModal.find(".modal-description > div");
  $modalDescription.empty();

  const $p = $("<p>")
    .addClass("text-muted small mb-3")
    .html(product.description);
  $modalDescription.append($p);

  //* Set product price
  $infoModal.find("#price").text(`${product.price}`);

  //* Handle add to cart action, (it needs product ref so it can't stay in loadInfoModal())
  const $addToCartButton = $infoModal.find("#info-modal-add-to-cart");
  const $quantityInput = $infoModal.find("#quantity");
  $quantityInput.val(1); //* reset counter to 1

  if (product.available) {
    //* .off prevents stacking duplicate listeners each time the modal opens
    $addToCartButton.off("click").on("click", () => {
      const quantity = parseInt($quantityInput.val()) || 1;
      addToCart(getCartProduct(product), quantity);
      closeInfoModal();
    });
  } else {
    $addToCartButton.prop("disabled", true);
  }

  openInfoModal();
};

const openInfoModal = () => {
  const $infoModal = $("#info-modal");

  //* Show modal
  $infoModal
    .css("display", "block")
    .addClass("show")
    .attr({
      "aria-hidden": "false",
      role: "dialog",
    })
    .focus();

  //* Lock body scroll to prevent background scrolling (bootstrap default)
  const $body = $("body");
  $body.addClass("modal-open").css({
    overflow: "hidden",
    paddingRight: "0px",
  });

  //* Create backdrop layer
  if ($(".modal-backdrop").length === 0) {
    $("<div>").addClass("modal-backdrop fade show").appendTo($body);
  }
};

const closeInfoModal = () => {
  const $infoModal = $("#info-modal");

  //* Hide modal
  $infoModal.find(":focus").blur();

  $infoModal
    .css("display", "none")
    .removeClass("show")
    .attr("aria-hidden", "true")
    .removeAttr("role");

  //* Restore body scroll
  const $body = $("body");
  $body.removeClass("modal-open").css({
    overflow: "",
    paddingRight: "",
  });

  //* Remove the backdrop layer
  $(".modal-backdrop").remove();
};
