let cart = [];
const DISCOUNT = 10;
const FEE = 20;

export const getCart = () => cart;
export const getDiscount = () => DISCOUNT;
export const getFee = () => FEE;

export const getCartTotalCount = () => {
  return cart.reduce((total, item) => total + item.quantity, 0);
};
export const findInCart = (targetId) => {
  return cart.find((item) => item.id === parseInt(targetId));
};

export const loadCart = (callback) => {
  const USER_ID = 1;
  const xmlUrl = `/cart/xml?userId=${encodeURIComponent(USER_ID)}`;
  $.ajax({
    url: xmlUrl,
    dataType: "xml",
    success: (result) => {
      parseXML(result);
      notifyCartUpdate();
      if (callback) callback(cart);
    },
    error: (err) => {
      console.log("Error loading cart XML:", err);
      cart = [];
      notifyCartUpdate();
    },
  });
};

const parseXML = (xml) => {
  let xmlCart = $(xml).find("cart_item");
  cart = xmlCart
    .map((_, c) => {
      const $c = $(c);
      let cartItem = {
        id: parseInt($c.find("> id").text()),
        title: $c.find("> title").text() ?? "",
        price: parseFloat($c.find("> price").text() ?? 0) ?? 0,
        quantity: parseInt($c.find("> quantity").text() ?? 1) ?? 1,
        image: $c.find("> image").text(),
      };
      return cartItem;
    })
    .get();
};

export const addToCart = async (product, quantity = 1, userId = 1) => {
  const payload = {
    productId: String(product.id),
    title: product.title ?? "",
    unitPrice: String(product.price ?? "0.00"),
    quantity,
    imageUrl: product.image,
  };

  const url = `/cart/add?userId=${encodeURIComponent(userId)}`;

  const response = await fetch(url, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errorText = await response.text();
    alert(`Errore aggiunta al carrello (${response.status}): ${errorText}`);
  }

  const cartXml = await response.text();
  const xmlDoc = new DOMParser().parseFromString(cartXml, "application/xml");
  parseXML(xmlDoc);

  alert(`${product.title} [${payload.productId}] added to cart`);
  notifyCartUpdate();
};

export const updateItemQuantity = async (
  productId,
  quantity = 1,
  override = false,
  userId = 1,
) => {
  const existingProduct = findInCart(productId);
  if (!existingProduct || !quantity) return;

  if (override) {
    existingProduct.quantity = quantity;
  } else {
    existingProduct.quantity += quantity;
  }

  const url = `/cart/items/${encodeURIComponent(productId)}?userId=${encodeURIComponent(userId)}`;

  const response = await fetch(url, {
    method: "PATCH",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/xml",
    },
    body: JSON.stringify({ quantity: existingProduct.quantity }),
  });

  if (!response.ok) {
    const errorText = await response.text();
    alert(`Errore aggiornamento quantità (${response.status}): ${errorText}`);
  }

  const cartXml = await response.text();
  const xmlDoc = new DOMParser().parseFromString(cartXml, "application/xml");
  parseXML(xmlDoc);

  const removed = existingProduct.quantity <= 0;

  notifyCartUpdate();

  return { existingProduct, removed };
};

export const removeCartItem = async (productId, userId = 1) => {
  const existingProduct = findInCart(productId);
  if (!existingProduct) return;

  const url = `/cart/items/${encodeURIComponent(productId)}?userId=${encodeURIComponent(userId)}`;

  const response = await fetch(url, {
    method: "DELETE",
    headers: {
      Accept: "application/xml",
    },
  });

  if (!response.ok) {
    const errorText = await response.text();
    alert(`Errore rimozione dal carrello (${response.status}): ${errorText}`);
  }

  const cartXml = await response.text();
  const xmlDoc = new DOMParser().parseFromString(cartXml, "application/xml");
  parseXML(xmlDoc);

  notifyCartUpdate();
  return existingProduct;
};

export const handleCheckoutClick = async (userId = 1) => {
  const response = await fetch(
    `/cart/checkout?userId=${encodeURIComponent(userId)}`,
    { method: "POST" },
  );

  if (!response.ok) {
    alert(`Checkout fallito (${response.status})`);
    return false;
  }

  const redirectUrl =
    response.headers.get("X-Redirect-Url") || `/order-confirmation`;
  window.location.assign(redirectUrl);
  return true;
};

const getCartSubtotal = () => {
  return cart.reduce((total, item) => total + item.price * item.quantity, 0);
};

export const calculateTotal = () => {
  const subtotal = getCartSubtotal();
  const discount = (subtotal * DISCOUNT) / 100;
  const total = subtotal - discount + (cart.length > 0 ? FEE : 0);

  return {
    subtotal: subtotal.toFixed(2),
    discount: discount.toFixed(2),
    total: total.toFixed(2),
    discountPercentage: DISCOUNT,
    fee: FEE,
  };
};

export const notifyCartUpdate = () => {
  const count = getCartTotalCount();
  const event = new CustomEvent("cartUpdated", { detail: { count } });
  window.dispatchEvent(event);
};
