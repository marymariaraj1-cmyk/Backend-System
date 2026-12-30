package com.billing.btprint;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartHttpServletRequest;

@RestController
@RequestMapping("/api/bt-print")
public class BtPrintController {

    private static final Logger logger = LoggerFactory.getLogger(BtPrintController.class);

    private final BtPrintService service;

    public BtPrintController(BtPrintService service) {
        this.service = service;
    }

    @PostMapping(value = "/jobs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> create(MultipartHttpServletRequest request) {
        try {
            BtPrintModels.CreateResponse resp = service.create(request);
            return ResponseEntity.ok(resp);
        } catch (BtPrintService.RateLimitException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(java.util.Map.of("error", "Too many requests"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", "Invalid print job"));
        } catch (Exception e) {
            logger.warn("bt-print job create failed: {}", e.getClass().getSimpleName());
            return ResponseEntity.badRequest().body(java.util.Map.of("error", "Invalid print job"));
        }
    }

    @GetMapping(value = "/{token}", produces = "application/json; charset=UTF-8")
    public ResponseEntity<byte[]> getJob(@PathVariable("token") String token, HttpServletRequest request) {
        try {
            byte[] json = service.getJobJson(token, request);
            if (json == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .cacheControl(CacheControl.noStore())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new byte[0]);
            }
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .contentType(MediaType.parseMediaType("application/json; charset=UTF-8"))
                    .body(json);
        } catch (BtPrintService.RateLimitException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .cacheControl(CacheControl.noStore())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new byte[0]);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .cacheControl(CacheControl.noStore())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new byte[0]);
        }
    }

    @GetMapping(value = "/{token}/img/{n}")
    public ResponseEntity<byte[]> getImage(@PathVariable("token") String token,
                                           @PathVariable("n") String n,
                                           HttpServletRequest request) {
        try {
            byte[] png = service.getJobImage(token, n, request);
            if (png == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .cacheControl(CacheControl.noStore())
                        .build();
            }
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .contentType(MediaType.IMAGE_PNG)
                    .body(png);
        } catch (BtPrintService.RateLimitException e) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .cacheControl(CacheControl.noStore())
                    .build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .cacheControl(CacheControl.noStore())
                    .build();
        }
    }
}
