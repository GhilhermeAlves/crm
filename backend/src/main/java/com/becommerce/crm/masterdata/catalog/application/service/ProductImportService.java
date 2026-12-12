package com.becommerce.crm.masterdata.catalog.application.service;

import com.becommerce.crm.masterdata.catalog.application.dto.CatalogItemRequest;
import com.becommerce.crm.masterdata.catalog.application.dto.CatalogItemResponse;
import com.becommerce.crm.masterdata.catalog.application.dto.ProductDetails;
import com.becommerce.crm.masterdata.catalog.application.port.output.ProductDetailsRepository;
import com.becommerce.crm.masterdata.catalog.domain.CatalogItemType;
import com.becommerce.crm.masterdata.catalog.domain.exception.InvalidCatalogItemException;
import com.becommerce.crm.masterdata.inventory.application.dto.RegisterMovementRequest;
import com.becommerce.crm.masterdata.inventory.application.service.InventoryService;
import com.becommerce.crm.masterdata.inventory.domain.StockMovementType;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Importa produtos de uma planilha (.csv com vírgula ou ponto e vírgula, ou .xlsx), até 500 por vez.
 * Colunas: nome, descricao, categoria, preco, codigo, codigo_de_barras, estoque. Cada linha é salva
 * sozinha: uma linha com erro não desfaz as outras.
 */
@Service
public class ProductImportService {

    public static final int MAX_ROWS = 500;

    public record RowError(int line, String message) {}

    public record Result(int created, List<RowError> errors) {}

    private final CatalogService catalog;
    private final ProductDetailsRepository details;
    private final InventoryService inventory;

    public ProductImportService(CatalogService catalog, ProductDetailsRepository details,
                                InventoryService inventory) {
        this.catalog = catalog;
        this.details = details;
        this.inventory = inventory;
    }

    public Result importFile(UUID companyId, String fileName, byte[] data) {
        List<Map<String, String>> rows = read(fileName, data);
        if (rows.size() > MAX_ROWS) {
            throw new InvalidCatalogItemException("A planilha tem " + rows.size() + " produtos; o máximo é "
                    + MAX_ROWS + " por vez.");
        }
        int created = 0;
        List<RowError> errors = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            int line = i + 2;
            try {
                importRow(companyId, rows.get(i));
                created++;
            } catch (RuntimeException e) {
                errors.add(new RowError(line, e.getMessage()));
            }
        }
        return new Result(created, errors);
    }

    private void importRow(UUID companyId, Map<String, String> row) {
        String name = row.get("nome");
        if (name == null) throw new IllegalArgumentException("Sem nome.");
        if (name.length() > 160) throw new IllegalArgumentException("Nome com mais de 160 caracteres.");
        BigDecimal price = number(row.get("preco"), "Preço");
        Integer stock = row.get("estoque") == null ? null : number(row.get("estoque"), "Estoque").intValueExact();
        if (stock != null && stock < 0) throw new IllegalArgumentException("Estoque negativo.");

        CatalogItemResponse item = catalog.create(companyId, new CatalogItemRequest(CatalogItemType.PRODUCT,
                name, row.get("descricao"), row.get("categoria"), price, "BRL", row.get("codigo"), null, 0));
        try {
            TenantContext.setCompanyId(companyId);
            details.save(companyId, new ProductDetails(item.id(), null, row.get("codigo_de_barras"),
                    stock != null, true, List.of(), List.of()));
        } finally {
            TenantContext.clear();
        }
        if (stock != null && stock > 0) {
            inventory.registerMovement(companyId, item.id(),
                    new RegisterMovementRequest(StockMovementType.ENTRADA, stock, "Importação de planilha"));
        }
    }

    /** "49,90", "49.90", "1.234,56" e "R$ 10" viram número. */
    static BigDecimal number(String raw, String field) {
        if (raw == null) return null;
        String v = raw.replace("R$", "").replace(" ", "").trim();
        if (v.contains(",")) v = v.replace(".", "").replace(",", ".");
        try {
            return new BigDecimal(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " \"" + raw + "\" inválido.");
        }
    }

    static List<Map<String, String>> read(String fileName, byte[] data) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        List<List<String>> records = lower.endsWith(".xlsx") || lower.endsWith(".xls")
                ? readWorkbook(data) : readCsv(new String(data, StandardCharsets.UTF_8));
        if (records.isEmpty()) return List.of();
        List<String> header = records.get(0).stream().map(ProductImportService::key).toList();
        if (!header.contains("nome")) {
            throw new InvalidCatalogItemException("A planilha precisa de uma coluna \"nome\". Use o modelo.");
        }
        List<Map<String, String>> rows = new ArrayList<>();
        for (List<String> record : records.subList(1, records.size())) {
            Map<String, String> row = new HashMap<>();
            for (int c = 0; c < header.size() && c < record.size(); c++) {
                String value = record.get(c) == null ? "" : record.get(c).trim();
                if (!value.isEmpty()) row.put(header.get(c), value);
            }
            if (!row.isEmpty()) rows.add(row);
        }
        return rows;
    }

    /** "Código de barras" -> "codigo_de_barras"; "Preço (R$)" -> "preco". */
    static String key(String header) {
        String plain = Normalizer.normalize(header == null ? "" : header, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)", "").trim();
        return plain.replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    static List<List<String>> readCsv(String text) {
        if (text.startsWith("﻿")) text = text.substring(1);
        int firstLine = text.indexOf('\n') < 0 ? text.length() : text.indexOf('\n');
        String head = text.substring(0, firstLine);
        char sep = head.chars().filter(c -> c == ';').count() > head.chars().filter(c -> c == ',').count()
                ? ';' : ',';
        List<List<String>> records = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == sep) {
                current.add(field.toString());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                current.add(field.toString());
                field.setLength(0);
                records.add(current);
                current = new ArrayList<>();
            } else {
                field.append(c);
            }
        }
        if (field.length() > 0 || !current.isEmpty()) {
            current.add(field.toString());
            records.add(current);
        }
        records.removeIf(r -> r.stream().allMatch(String::isBlank));
        return records;
    }

    private static List<List<String>> readWorkbook(byte[] data) {
        try (Workbook book = WorkbookFactory.create(new ByteArrayInputStream(data))) {
            Sheet sheet = book.getSheetAt(0);
            DataFormatter format = new DataFormatter(new Locale("pt", "BR"));
            List<List<String>> records = new ArrayList<>();
            for (Row row : sheet) {
                List<String> values = new ArrayList<>();
                for (int c = 0; c < row.getLastCellNum(); c++) {
                    Cell cell = row.getCell(c);
                    values.add(cell == null ? "" : format.formatCellValue(cell));
                }
                if (values.stream().anyMatch(v -> !v.isBlank())) records.add(values);
            }
            return records;
        } catch (IOException | RuntimeException e) {
            throw new InvalidCatalogItemException("Não deu para ler a planilha. Envie .csv ou .xlsx.");
        }
    }
}
