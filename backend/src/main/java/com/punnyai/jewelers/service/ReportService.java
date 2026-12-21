package com.punnyai.jewelers.service;

import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {
    private final OrderRepository orderRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final PaymentRepository paymentRepository;
    private final ShipmentRepository shipmentRepository;

    public record ReportTable(String title, String[] headers, List<String[]> rows) {}

    public ReportTable buildReport(String type) {
        return switch (type.toLowerCase()) {
            case "sales" -> {
                List<String[]> rows = orderRepository.findAllByOrderByCreatedAtDesc().stream().map(o -> new String[]{
                        o.getOrderNumber(),
                        o.getCreatedAt().toString(),
                        o.getUser().getEmail(),
                        o.getOrderType().name(),
                        o.getPaymentMethod().name(),
                        o.getStatus().name(),
                        o.getPaymentStatus().name(),
                        o.getSilverRate999Snapshot().toPlainString(),
                        o.getSubtotalAmount().toPlainString(),
                        o.getDiscountAmount().toPlainString(),
                        o.getTaxAmount().toPlainString(),
                        o.getShippingAmount().toPlainString(),
                        o.getTotalAmount().toPlainString()
                }).toList();
                yield new ReportTable("Sales Report",
                        new String[]{"Order #", "Created At", "Customer", "Type", "Payment Method", "Status", "Payment Status", "Rate 999 Snapshot", "Subtotal", "Discount", "Tax", "Shipping", "Total (INR)"},
                        rows);
            }
            case "stock" -> {
                List<String[]> rows = inventoryItemRepository.findAll().stream().map(i -> new String[]{
                        i.getProduct().getSku(),
                        i.getProduct().getName(),
                        i.getVariant() != null ? i.getVariant().getLabel() : "Base",
                        String.valueOf(i.getRawQty()),
                        String.valueOf(i.getWipQty()),
                        String.valueOf(i.getFinishedQty()),
                        String.valueOf(i.getReservedQty()),
                        String.valueOf(i.getAvailableQty()),
                        String.valueOf(i.getDamagedQty()),
                        String.valueOf(i.getProduct().getLowStockThreshold()),
                        i.getAvailableQty() <= i.getProduct().getLowStockThreshold() ? "LOW" : "OK"
                }).toList();
                yield new ReportTable("Stock Report",
                        new String[]{"SKU", "Product", "Variant", "Raw", "WIP", "Finished", "Reserved", "Available", "Damaged", "Threshold", "Alert"},
                        rows);
            }
            case "payments" -> {
                List<String[]> rows = paymentRepository.findAllByOrderByCreatedAtDesc().stream().map(p -> new String[]{
                        String.valueOf(p.getId()),
                        p.getOrder().getOrderNumber(),
                        p.getProvider().name(),
                        p.getMode().name(),
                        p.getProviderOrderId() == null ? "" : p.getProviderOrderId(),
                        p.getProviderPaymentId() == null ? "" : p.getProviderPaymentId(),
                        p.getAmount().toPlainString(),
                        p.getCurrency(),
                        p.getStatus().name(),
                        p.getCreatedAt().toString()
                }).toList();
                yield new ReportTable("Payments Report",
                        new String[]{"Payment ID", "Order #", "Provider", "Mode", "Provider Order ID", "Provider Payment ID", "Amount", "Currency", "Status", "Created At"},
                        rows);
            }
            case "shipping" -> {
                List<String[]> rows = shipmentRepository.findAllByOrderByCreatedAtDesc().stream().map(s -> new String[]{
                        String.valueOf(s.getId()),
                        s.getOrder().getOrderNumber(),
                        s.getProvider(),
                        s.getMode().name(),
                        s.getShiprocketShipmentId() == null ? "" : s.getShiprocketShipmentId(),
                        s.getAwbCode() == null ? "" : s.getAwbCode(),
                        s.getCourierName() == null ? "" : s.getCourierName(),
                        s.getStatus(),
                        Boolean.TRUE.equals(s.getIsRto()) ? "YES" : "NO",
                        s.getCreatedAt().toString()
                }).toList();
                yield new ReportTable("Shipping Report",
                        new String[]{"Shipment ID", "Order #", "Provider", "Mode", "Provider Shipment ID", "AWB", "Courier", "Status", "RTO", "Created At"},
                        rows);
            }
            default -> throw new IllegalArgumentException("Unknown report type: " + type);
        };
    }

    public byte[] toCsv(ReportTable table) {
        StringBuilder sb = new StringBuilder();
        sb.append(joinCsv(table.headers())).append("\n");
        for (String[] row : table.rows()) {
            sb.append(joinCsv(row)).append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] toXlsx(ReportTable table) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(table.title());
            CellStyle headerStyle = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            headerStyle.setFont(font);

            Row header = sheet.createRow(0);
            for (int c = 0; c < table.headers().length; c++) {
                Cell cell = header.createCell(c);
                cell.setCellValue(table.headers()[c]);
                cell.setCellStyle(headerStyle);
            }
            for (int r = 0; r < table.rows().size(); r++) {
                Row row = sheet.createRow(r + 1);
                String[] vals = table.rows().get(r);
                for (int c = 0; c < vals.length; c++) {
                    row.createCell(c).setCellValue(vals[c] == null ? "" : vals[c]);
                }
            }
            for (int c = 0; c < table.headers().length; c++) {
                sheet.autoSizeColumn(c);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Excel export failed", e);
        }
    }

    private String joinCsv(String[] cols) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cols.length; i++) {
            if (i > 0) sb.append(',');
            String v = cols[i] == null ? "" : cols[i];
            sb.append('"').append(v.replace("\"", "\"\"")).append('"');
        }
        return sb.toString();
    }
}
