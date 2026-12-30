package com.apexkeys.service;

import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import com.apexkeys.entity.Cart;
import com.apexkeys.entity.CartItem;

public class CartXMLService {

    private static final String XSI_NS = "http://www.w3.org/2001/XMLSchema-instance";
    private static final String CART_XSD = "cart.xsd";
    private static final String ORDERS_XSD = "orders.xsd";

    public static String generateXML(Cart cart) {
        return transformDocument(buildCartDocument(cart), "Errore durante la generazione dell'XML del carrello");
    }

    public static String generateOrderHistoryXML(List<Cart> orders) {
        try {
            Document doc = createSecureDocument();

            Element rootEl = doc.createElementNS(null, "orders");
            rootEl.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:xsi", XSI_NS);
            rootEl.setAttributeNS(XSI_NS, "xsi:noNamespaceSchemaLocation", ORDERS_XSD);
            doc.appendChild(rootEl);

            if (orders != null) {
                for (int i = 0; i < orders.size(); i++) {
                    Cart cart = orders.get(i);

                    if (cart == null) {
                        continue;
                    }
                    Element orderEl = doc.createElement("order");
                    orderEl.setAttribute("id", cart.getId().toString());

                    appendCartElement(doc, orderEl, cart);
                    appendOrderTotal(doc, orderEl, cart);
                    appendOffsetDateTime(doc, orderEl, "created_at", cart.getCreatedAt());
                    appendOffsetDateTime(doc, orderEl, "checked_out_at", cart.getCheckedOutAt());
                    rootEl.appendChild(orderEl);
                }
            }

            return transformDocument(doc, "Errore durante la generazione dell'XML dello storico ordini");
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Errore durante la generazione dell'XML dello storico ordini", e);
        }
    }

    private static Document buildCartDocument(Cart cart) {
        try {
            Document doc = createSecureDocument();

            Element cartEl = doc.createElementNS(null, "cart");
            cartEl.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:xsi", XSI_NS);
            cartEl.setAttributeNS(XSI_NS, "xsi:noNamespaceSchemaLocation", CART_XSD);
            doc.appendChild(cartEl);

            if (cart != null) {
                populateCartItems(doc, cartEl, cart);
            }
            return doc;
        } catch (Exception e) {
            throw new IllegalStateException("Errore durante la generazione dell'XML del carrello", e);
        }
    }

    private static Element appendCartElement(Document doc, Element parent, Cart cart) {
        Element cartEl = doc.createElement("cart");
        populateCartItems(doc, cartEl, cart);
        parent.appendChild(cartEl);
        return cartEl;
    }

    private static void populateCartItems(Document doc, Element cartEl, Cart cart) {
        for (CartItem item : cart.getItems()) {
            Element itemEl = doc.createElement("cart_item");

            appendTextElement(doc, itemEl, "id", item.getProductId());
            appendTextElement(doc, itemEl, "title", item.getTitle());
            appendTextElement(doc, itemEl, "price", normalizeXmlPrice(item.getUnitPrice()));
            appendTextElement(doc, itemEl, "quantity", String.valueOf(item.getQuantity()));
            appendTextElement(doc, itemEl, "image", item.getImageUrl());

            cartEl.appendChild(itemEl);
        }
    }

    private static void appendOrderTotal(Document doc, Element orderEl, Cart cart) {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            BigDecimal unit = parseAmount(item.getUnitPrice());
            total = total.add(unit.multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        appendTextElement(doc, orderEl, "total", total.setScale(2, RoundingMode.HALF_UP).toPlainString());
    }

    private static void appendOffsetDateTime(Document doc, Element parent, String tagName, OffsetDateTime value) {
        if (value == null) {
            return;
        }
        Element el = doc.createElement(tagName);
        el.setTextContent(value.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        parent.appendChild(el);
    }

    private static Document createSecureDocument() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().newDocument();
    }

    private static String transformDocument(Document doc, String errorMessage) {
        try {
            TransformerFactory tf = TransformerFactory.newInstance();
            Transformer transformer = tf.newTransformer();
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");

            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(writer));
            return writer.toString();
        } catch (Exception e) {
            throw new IllegalStateException(errorMessage, e);
        }
    }

    private static void appendTextElement(Document doc, Element parent, String tagName, String value) {
        Element el = doc.createElement(tagName);
        el.setTextContent(nullToEmpty(value));
        parent.appendChild(el);
    }

    public static BigDecimal parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return BigDecimal.ZERO;
        }
        String cleaned = raw.replace("€", "")
                .replace("\u00A0", "")
                .trim();

        if (cleaned.contains(",") && cleaned.contains(".")) {
            cleaned = cleaned.replace(".", "").replace(",", ".");
        } else if (cleaned.contains(",")) {
            cleaned = cleaned.replace(",", ".");
        }

        return new BigDecimal(cleaned.toLowerCase(Locale.ROOT));
    }

    public static String normalizeXmlPrice(String raw) {
        return parseAmount(raw).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

}
