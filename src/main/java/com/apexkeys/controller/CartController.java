package com.apexkeys.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.apexkeys.dto.AddCartItemRequest;
import com.apexkeys.dto.OrderHistoryDto;
import com.apexkeys.entity.Cart;
import com.apexkeys.service.CartService;

import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping(value = "/xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> getActiveCartXml(@RequestParam Long userId) {
        Cart cart = cartService.getOrCreateActiveCart(userId);
        return ResponseEntity.ok(cartService.toXml(cart));
    }

    @PostMapping(value = "/add", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> addItem(
            @RequestParam Long userId,
            @Valid @RequestBody AddCartItemRequest request) {
        try {
            Cart updatedCart = cartService.addItem(userId, request);
            return ResponseEntity.ok(cartService.toXml(updatedCart));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }

    @PatchMapping(value = "/items/{externalId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> updateItemQuantity(
            @PathVariable String externalId,
            @RequestParam Long userId,
            @RequestBody Map<String, Integer> body) {
        try {
            Cart updatedCart = cartService.updateItemQuantity(userId, externalId, body.get("quantity"));
            return ResponseEntity.ok(cartService.toXml(updatedCart));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        }
    }

    @DeleteMapping(value = "/items/{externalId}", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> removeItem(
            @PathVariable String externalId,
            @RequestParam Long userId) {
        try {
            Cart updatedCart = cartService.removeItem(userId, externalId);
            return ResponseEntity.ok(cartService.toXml(updatedCart));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        }
    }

    // TODO deve essere in XML
    // 2. Storico ordini (checked out) dell'utente in JSON
    @GetMapping(value = "/history", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<OrderHistoryDto> getHistory(@RequestParam Long userId) {
        return cartService.getOrderHistory(userId).stream()
                .map(OrderHistoryDto::fromEntity)
                .toList();
    }

    // 4. Checkout del carrello attivo (ritorna l'XML finale dell'ordine completato)
    @PostMapping(value = "/checkout", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> checkout(@RequestParam Long userId) {
        try {
            Cart checkedOut = cartService.checkout(userId);
            return ResponseEntity.ok(cartService.toXml(checkedOut));
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage(), ex);
        }
    }

}
