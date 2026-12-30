package com.billing.controller;

import com.billing.config.GroupContext;
import com.billing.dto.ApiResponse;
import com.billing.dto.PrintCustomizationRequest;
import com.billing.dto.PrintHeaderDTO;
import com.billing.entity.PrintCustomization;
import com.billing.service.PrintCustomizationService;
import com.billing.service.PrintHeaderProvider;
import com.billing.util.ShopLogoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api")
public class PrintCustomizationController {

    private static final Logger logger = LoggerFactory.getLogger(PrintCustomizationController.class);
    private static final MediaType IMAGE_SVG = MediaType.parseMediaType("image/svg+xml");

    private final PrintCustomizationService service;
    private final PrintHeaderProvider printHeaderProvider;

    @Autowired
    public PrintCustomizationController(PrintCustomizationService service,
                                        PrintHeaderProvider printHeaderProvider) {
        this.service = service;
        this.printHeaderProvider = printHeaderProvider;
    }

    @GetMapping({"/print-customization", "/print-customization/current"})
    public ResponseEntity<ApiResponse<PrintCustomization>> get() {
        try {
            Long groupId = GroupContext.requireGroupId();
            PrintCustomization config = service.getConfig(groupId);
            String message = config != null ? "OK" : "No print customization found";
            return ResponseEntity.ok(ApiResponse.success(message, config));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("Failed to load print customization", e);
            return ResponseEntity.status(500)
                    .body(ApiResponse.error("Failed to load print customization"));
        }
    }

    /**
     * Ready-to-render header for the current group. The group comes from the
     * server-side GroupContext, so a client can never request another group's
     * header. Prints no longer query BLOOMBUDDY_PRINT_CUSTOMIZATION directly.
     */
    @GetMapping("/print-header")
    public ResponseEntity<ApiResponse<PrintHeaderDTO>> header() {
        try {
            Long groupId = GroupContext.requireGroupId();
            PrintHeaderDTO header = printHeaderProvider.getHeader(groupId);
            String message = header.isConfigured()
                    ? "OK"
                    : "No print customization configured for this group";
            return ResponseEntity.ok(ApiResponse.success(message, header));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("Failed to load print header", e);
            return ResponseEntity.status(500)
                    .body(ApiResponse.error("Failed to load print header"));
        }
    }

    @RequestMapping(value = "/print-customization/save", method = {RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<ApiResponse<PrintCustomization>> save(
            @RequestBody PrintCustomizationRequest request) {
        try {
            Long clientId = GroupContext.getClientId();
            Long groupId = GroupContext.requireGroupId();
            String clientUsername = GroupContext.getUsername();
            PrintCustomization saved = service.save(clientId, groupId, clientUsername, request);
            return ResponseEntity.ok(ApiResponse.success("Saved successfully", saved));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            logger.error("Failed to save print customization", e);
            return ResponseEntity.status(500)
                    .body(ApiResponse.error("Failed to save print customization"));
        }
    }

    /**
     * Deterministic circular shop logo. Text is restricted to alphanumerics so
     * the response can never contain injected markup.
     */
    @GetMapping("/logo/{text}")
    public ResponseEntity<String> logo(@PathVariable String text) {
        try {
            if (!ShopLogoUtil.isSafeText(text)) {
                return ResponseEntity.badRequest()
                        .contentType(MediaType.TEXT_PLAIN)
                        .body("Shop logo text must be 1-10 letters or numbers");
            }
            return ResponseEntity.ok()
                    .contentType(IMAGE_SVG)
                    .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
                    .body(ShopLogoUtil.svg(text));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(e.getMessage());
        }
    }
}
