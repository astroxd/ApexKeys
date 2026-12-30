package com.apexkeys.service;

import com.apexkeys.dto.AddCartItemRequest;
import com.apexkeys.entity.Cart;
import com.apexkeys.entity.CartItem;
import com.apexkeys.repository.CartRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {

    private final CartRepository cartRepository;

    public CartService(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    @Transactional
    public Cart getOrCreateActiveCart(Long userId) {
        return cartRepository.findByUserIdAndIsCheckedOutFalse(userId)
                .orElseGet(() -> cartRepository.save(new Cart(userId)));
    }

    @Transactional(readOnly = true)
    public List<Cart> getOrderHistory(Long userId) {
        return cartRepository.findCheckedOutHistoryWithItems(userId);
    }

    @Transactional
    public Cart checkout(Long userId) {
        Cart cart = cartRepository.findByUserIdAndIsCheckedOutFalse(userId)
                .orElseThrow(() -> new IllegalStateException("Nessun carrello attivo per l'utente " + userId));

        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("Impossibile completare il checkout: il carrello è vuoto.");
        }

        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            BigDecimal unitPrice = CartXMLService.parseAmount(item.getUnitPrice());
            int qty = item.getQuantity() != null ? item.getQuantity() : 0;
            if (qty <= 0) {
                throw new IllegalStateException("Quantità non valida per il prodotto " + item.getProductId());
            }
            total = total.add(unitPrice.multiply(BigDecimal.valueOf(qty)));
        }

        String formattedTotal = total.setScale(2, RoundingMode.HALF_UP).toPlainString();
        cart.markCheckedOut(formattedTotal);

        return cartRepository.save(cart);
    }

    public String toXml(Cart cart) throws IllegalStateException {
        return CartXMLService.generateXML(cart);

    }

    public String toXml(List<Cart> carts) throws IllegalStateException {
        return CartXMLService.generateOrderHistoryXML(carts);

    }

    @Transactional
    public Cart addItem(Long userId, AddCartItemRequest request) {
        if (request == null || request.productId() == null || request.productId().isBlank()) {
            throw new IllegalArgumentException("productId obbligatorio");
        }
        int qtyToAdd = request.quantity() != null ? request.quantity() : 0;
        if (qtyToAdd <= 0) {
            throw new IllegalArgumentException("quantity deve essere maggiore di 0");
        }

        Cart cart = getOrCreateActiveCart(userId);
        String normalizedPrice = CartXMLService.normalizeXmlPrice(request.unitPrice());

        CartItem existing = cart.getItems().stream()
                .filter(item -> request.productId().equals(item.getProductId()))
                .findFirst()
                .orElse(null);

        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + qtyToAdd);
        } else {
            CartItem newItem = new CartItem(
                    request.productId().trim(),
                    request.title() != null ? request.title().trim() : "",
                    normalizedPrice,
                    qtyToAdd,
                    request.imageUrl() != null ? request.imageUrl().trim() : null);
            cart.addItem(newItem);
        }

        return cartRepository.save(cart);
    }

    @Transactional
    public Cart updateItemQuantity(Long userId, String productId, Integer quantity) {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId obbligatorio");
        }
        if (quantity == null || quantity < 0) {
            throw new IllegalArgumentException("quantity deve essere maggiore o uguale a 0");
        }

        Cart cart = getOrCreateActiveCart(userId);

        CartItem target = cart.getItems().stream()
                .filter(item -> productId.equals(item.getProductId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Prodotto " + productId + " non presente nel carrello attivo"));

        if (quantity == 0) {
            cart.removeItem(target);
        } else {
            target.setQuantity(quantity);
        }

        return cartRepository.save(cart);
    }

    @Transactional
    public Cart removeItem(Long userId, String productId) {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId obbligatorio");
        }

        Cart cart = getOrCreateActiveCart(userId);

        CartItem target = cart.getItems().stream()
                .filter(item -> productId.equals(item.getProductId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Prodotto " + productId + " non presente nel carrello attivo"));

        cart.removeItem(target);
        return cartRepository.save(cart);
    }

}
