package com.apexkeys.service;

import com.apexkeys.controller.CartController;
import com.apexkeys.dto.AddCartItemRequest;
import com.apexkeys.entity.Cart;
import com.apexkeys.entity.CartItem;
import com.apexkeys.repository.CartRepository;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

@Service
public class CartService {

    private static final String XSI_NS = "http://www.w3.org/2001/XMLSchema-instance";
    private static final String CART_XSD = "cart.xsd";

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
            BigDecimal unitPrice = parseAmount(item.getUnitPrice());
            int qty = item.getQuantity() != null ? item.getQuantity() : 0;
            if (qty <= 0) {
                throw new IllegalStateException("Quantità non valida per il prodotto " + item.getExternalId());
            }
            total = total.add(unitPrice.multiply(BigDecimal.valueOf(qty)));
        }

        String formattedTotal = total.setScale(2, RoundingMode.HALF_UP).toPlainString();
        cart.markCheckedOut(formattedTotal);

        return cartRepository.save(cart);
    }

    public String toXml(Cart cart) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);

            Document doc = factory.newDocumentBuilder().newDocument();

            Element cartEl = doc.createElementNS(null, "cart");
            cartEl.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:xsi", XSI_NS);
            cartEl.setAttributeNS(XSI_NS, "xsi:noNamespaceSchemaLocation", CART_XSD);
            doc.appendChild(cartEl);

            for (CartItem item : cart.getItems()) {
                System.err.println(item.getImageUrl());
                Element itemEl = doc.createElement("cart_item");

                appendTextElement(doc, itemEl, "id", item.getExternalId());
                appendTextElement(doc, itemEl, "title", item.getTitle());
                appendTextElement(doc, itemEl, "price", normalizeXmlPrice(item.getUnitPrice()));
                appendTextElement(doc, itemEl, "quantity", String.valueOf(item.getQuantity()));
                appendTextElement(doc, itemEl, "image", item.getImageUrl());

                cartEl.appendChild(itemEl);
            }

            TransformerFactory tf = TransformerFactory.newInstance();
            Transformer transformer = tf.newTransformer();
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");

            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(writer));
            return writer.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Errore durante la generazione dell'XML del carrello", ex);
        }
    }

    private void appendTextElement(Document doc, Element parent, String tagName, String value) {
        Element el = doc.createElement(tagName);
        el.setTextContent(nullToEmpty(value));
        parent.appendChild(el);
    }

    private BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return BigDecimal.ZERO;
        }
        String cleaned = raw.replace("€", "")
                .replace("\u00A0", "")
                .trim();

        // Gestisce sia "188.89" sia formati europei come "1.288,89" o "188,89"
        if (cleaned.contains(",") && cleaned.contains(".")) {
            cleaned = cleaned.replace(".", "").replace(",", ".");
        } else if (cleaned.contains(",")) {
            cleaned = cleaned.replace(",", ".");
        }

        return new BigDecimal(cleaned.toLowerCase(Locale.ROOT));
    }

    private String normalizeXmlPrice(String raw) {
        return parseAmount(raw).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    @Transactional
    public Cart addItem(Long userId, AddCartItemRequest request) {
        if (request == null || request.externalId() == null || request.externalId().isBlank()) {
            throw new IllegalArgumentException("externalId obbligatorio");
        }
        int qtyToAdd = request.quantity() != null ? request.quantity() : 0;
        if (qtyToAdd <= 0) {
            throw new IllegalArgumentException("quantity deve essere maggiore di 0");
        }

        Cart cart = getOrCreateActiveCart(userId);
        String normalizedPrice = normalizeXmlPrice(request.unitPrice());

        CartItem existing = cart.getItems().stream()
                .filter(item -> request.externalId().equals(item.getExternalId()))
                .findFirst()
                .orElse(null);

        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + qtyToAdd);
        } else {
            CartItem newItem = new CartItem(
                    request.externalId().trim(),
                    request.title() != null ? request.title().trim() : "",
                    normalizedPrice,
                    qtyToAdd,
                    request.imageUrl() != null ? request.imageUrl().trim() : "");
            cart.addItem(newItem);
        }

        return cartRepository.save(cart);
    }

    @Transactional
    public Cart updateItemQuantity(Long userId, String externalId, Integer quantity) {
        if (externalId == null || externalId.isBlank()) {
            throw new IllegalArgumentException("externalId obbligatorio");
        }
        if (quantity == null || quantity < 0) {
            throw new IllegalArgumentException("quantity deve essere maggiore o uguale a 0");
        }

        Cart cart = getOrCreateActiveCart(userId);

        CartItem target = cart.getItems().stream()
                .filter(item -> externalId.equals(item.getExternalId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Prodotto " + externalId + " non presente nel carrello attivo"));

        if (quantity == 0) {
            cart.removeItem(target);
        } else {
            target.setQuantity(quantity);
        }

        return cartRepository.save(cart);
    }

    @Transactional
    public Cart removeItem(Long userId, String externalId) {
        if (externalId == null || externalId.isBlank()) {
            throw new IllegalArgumentException("externalId obbligatorio");
        }

        Cart cart = getOrCreateActiveCart(userId);

        CartItem target = cart.getItems().stream()
                .filter(item -> externalId.equals(item.getExternalId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Prodotto " + externalId + " non presente nel carrello attivo"));

        cart.removeItem(target);
        return cartRepository.save(cart);
    }

}
