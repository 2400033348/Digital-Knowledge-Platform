package com.ps029.contentservice.controller;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/content")
public class PdfController {

    @Value("${app.pdf-dir}")
    private String pdfDir;

    @Value("${app.gateway-url}")
    private String gatewayUrl;

    private final RestTemplate rest = new RestTemplate();

    // ADMIN: upload or replace the PDF of a book
    @PostMapping("/{id}/pdf")
    public Map<String, Object> upload(@PathVariable long id,
                                      @RequestParam("file") MultipartFile file,
                                      Authentication auth) throws IOException {
        boolean admin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!admin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin only");
        }
        byte[] bytes = file.getBytes();
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P'
                || bytes[2] != 'D' || bytes[3] != 'F') {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a PDF file");
        }
        int pages;
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            pages = doc.getNumberOfPages();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unreadable PDF");
        }
        Files.createDirectories(Paths.get(pdfDir));
        Files.write(file(id), bytes);
        return Map.of("pages", pages);
    }

    // Page count, only for users allowed to read the book
    @GetMapping("/{id}/pdf/info")
    public Map<String, Object> info(@PathVariable long id,
                                    @org.springframework.web.bind.annotation.RequestHeader("Authorization") String authHeader)
            throws IOException {
        requireReadAccess(id, authHeader);
        Path f = file(id);
        if (!Files.exists(f)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No PDF");
        }
        try (PDDocument doc = Loader.loadPDF(f.toFile())) {
            return Map.of("pages", doc.getNumberOfPages());
        }
    }

    // One watermarked page as a PNG image
    @GetMapping("/{id}/pdf/page/{n}")
    public ResponseEntity<byte[]> page(@PathVariable long id, @PathVariable int n,
                                       Authentication auth,
                                       @org.springframework.web.bind.annotation.RequestHeader("Authorization") String authHeader)
            throws IOException {
        requireReadAccess(id, authHeader);
        Path f = file(id);
        if (!Files.exists(f)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No PDF");
        }
        try (PDDocument doc = Loader.loadPDF(f.toFile())) {
            if (n < 1 || n > doc.getNumberOfPages()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No such page");
            }
            BufferedImage img = new PDFRenderer(doc).renderImageWithDPI(n - 1, 110);
            watermark(img, auth.getName() + "  " + LocalDateTime.now()
                    .format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return ResponseEntity.ok()
                    .contentType(MediaType.IMAGE_PNG)
                    .cacheControl(CacheControl.noStore())
                    .header("Content-Disposition", "inline")
                    .body(out.toByteArray());
        }
    }

    private Path file(long id) {
        return Paths.get(pdfDir, id + ".pdf");
    }

    private void watermark(BufferedImage img, String text) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.16f));
        g.setColor(new Color(15, 23, 42));
        g.setFont(new Font("SansSerif", Font.BOLD, Math.max(18, img.getWidth() / 28)));
        g.rotate(Math.toRadians(-30), img.getWidth() / 2.0, img.getHeight() / 2.0);
        int stepY = Math.max(120, img.getHeight() / 7);
        int stepX = Math.max(360, img.getWidth() / 2);
        for (int y = -img.getHeight(); y < img.getHeight() * 2; y += stepY) {
            for (int x = -img.getWidth(); x < img.getWidth() * 2; x += stepX) {
                g.drawString(text, x, y);
            }
        }
        g.dispose();
    }

    // Asks access-service (through the gateway) with the user's own token
    @SuppressWarnings("rawtypes")
    private void requireReadAccess(long id, String authHeader) {
        try {
            HttpHeaders h = new HttpHeaders();
            h.set(HttpHeaders.AUTHORIZATION, authHeader);
            ResponseEntity<Map> r = rest.exchange(
                    gatewayUrl + "/access/check?contentId=" + id,
                    HttpMethod.GET, new HttpEntity<>(h), Map.class);
            Map body = r.getBody();
            if (body != null && Boolean.FALSE.equals(body.get("accessGranted"))) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No permission");
            }
        } catch (HttpStatusCodeException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No permission");
        }
    }
}