package com.becommerce.crm.masterdata.catalog.web;

import com.becommerce.crm.masterdata.catalog.application.dto.ProductDetails;
import com.becommerce.crm.masterdata.catalog.application.service.ProductDetailsService;
import com.becommerce.crm.masterdata.catalog.application.service.ProductImportService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/** Tela Produtos: detalhes e variações (V197) e exclusão de produto não usado. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/catalog")
public class ProductDetailsController {

    private static final String OWN_COMPANY = "Você só pode acessar o catálogo da sua própria empresa.";

    private final ProductDetailsService service;
    private final ProductImportService importer;

    public ProductDetailsController(ProductDetailsService service, ProductImportService importer) {
        this.service = service;
        this.importer = importer;
    }

    @GetMapping("/product-details")
    @PreAuthorize("hasAuthority('catalog:read')")
    public List<ProductDetails> list(@CurrentCompanyId(OWN_COMPANY) UUID companyId) {
        return service.list(companyId);
    }

    @GetMapping("/{itemId}/details")
    @PreAuthorize("hasAuthority('catalog:read')")
    public ProductDetails get(@CurrentCompanyId(OWN_COMPANY) UUID companyId, @PathVariable UUID itemId) {
        return service.get(companyId, itemId);
    }

    @PutMapping("/{itemId}/details")
    @PreAuthorize("hasAuthority('catalog:manage')")
    public ProductDetails save(@CurrentCompanyId(OWN_COMPANY) UUID companyId, @PathVariable UUID itemId,
                               @Valid @RequestBody ProductDetails details) {
        return service.save(companyId, itemId, details);
    }

    @PostMapping("/products/import")
    @PreAuthorize("hasAuthority('catalog:manage')")
    public ProductImportService.Result importProducts(@CurrentCompanyId(OWN_COMPANY) UUID companyId,
                                                      @RequestParam("file") MultipartFile file) throws IOException {
        return importer.importFile(companyId, file.getOriginalFilename(), file.getBytes());
    }

    @DeleteMapping("/{itemId}")
    @PreAuthorize("hasAuthority('catalog:manage')")
    public ResponseEntity<Void> delete(@CurrentCompanyId(OWN_COMPANY) UUID companyId, @PathVariable UUID itemId) {
        service.delete(companyId, itemId);
        return ResponseEntity.noContent().build();
    }
}
