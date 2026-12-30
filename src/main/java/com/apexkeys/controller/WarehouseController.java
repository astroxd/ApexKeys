package com.apexkeys.controller;

import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@RestController
@RequestMapping("/api/xml")
public class WarehouseController {

    private static final Set<String> PRODUCT_TYPES = Set.of("keyboard", "keycaps", "switches");
    private final RestClient restClient;

    public WarehouseController(@Value("${apexkeys.warehouse-api.base-url}") String apiUrl) {
        this.restClient = RestClient.builder().baseUrl(apiUrl).build();
    }

    @GetMapping(value = "/{category}", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> getCategoryXml(@PathVariable String category) {
        if (!PRODUCT_TYPES.contains(category)) {
            return ResponseEntity.badRequest().build();
        }

        try {
            String xml = restClient.get()
                    .uri(uriBuilder -> uriBuilder.queryParam("category", category).build())
                    .retrieve()
                    .body(String.class);

            if (xml == null || xml.isBlank()) {
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .contentType(MediaType.APPLICATION_XML)
                        .body("<error>Empty XML from catalog service</error>");
            }
            System.err.println(xml);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_XML)
                    .body(xml);
        } catch (ResourceAccessException e) {
            System.err.println("Jakarta unreachable: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .contentType(MediaType.APPLICATION_XML)
                    .body("<error>Catalog service unavailable</error>");
        } catch (Exception e) {
            System.err.println("Unexpected error: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .contentType(MediaType.APPLICATION_XML)
                    .body("<error>Internal error</error>");

        }

    }

}