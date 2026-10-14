package pe.edu.vallegrande.losQueensAgro.service.supplier;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;
import org.springframework.stereotype.Service;
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.SupplierRepository;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Servicio para exportacion de proveedores a Excel (.xlsx) y PDF.
 * El trabajo bloqueante se ejecuta en Schedulers.boundedElastic().
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SupplierExportService {

    private static final String[] HEADERS_ES = {
            "ID", "Nombre comercial", "RUC", "Telefono",
            "Email", "Direccion", "Ubigeo", "Estado", "Fecha de creacion"
    };

    // Verde oscuro corporativo
    private static final short HEADER_COLOR_INDEX = IndexedColors.DARK_GREEN.getIndex();
    private static final Color HEADER_BG   = new Color(15, 61, 46);   // #0F3D2E
    private static final Color HEADER_FG   = Color.WHITE;
    private static final Color ROW_ODD_BG  = new Color(232, 245, 240);
    private static final Color ROW_EVEN_BG = Color.WHITE;

    private final SupplierRepository supplierRepository;

    // =========================================================================
    // EXCEL
    // =========================================================================

    public Mono<byte[]> exportToExcel(String state) {
        return collectSuppliers(state)
                .flatMap(suppliers -> Mono.fromCallable(() -> buildExcel(suppliers))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildExcel(List<Supplier> suppliers) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = wb.createSheet("Proveedores");

            // --- Estilos ---
            XSSFCellStyle headerStyle = createExcelHeaderStyle(wb);
            XSSFCellStyle dataStyle   = createExcelDataStyle(wb);

            // --- Fila de encabezado ---
            XSSFRow headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS_ES.length; i++) {
                XSSFCell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS_ES[i]);
                cell.setCellStyle(headerStyle);
            }

            // --- Filas de datos ---
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
            int rowIdx = 1;
            for (Supplier s : suppliers) {
                XSSFRow row = sheet.createRow(rowIdx++);
                createCell(row, 0, s.getId(),            dataStyle);
                createCell(row, 1, s.getCommercialName(), dataStyle);
                createCell(row, 2, s.getRuc(),           dataStyle);
                createCell(row, 3, s.getPhone(),         dataStyle);
                createCell(row, 4, s.getEmail(),         dataStyle);
                createCell(row, 5, s.getAddress(),       dataStyle);
                createCell(row, 6, s.getUbigeoCode(),    dataStyle);
                createCell(row, 7, s.getState(),         dataStyle);
                createCell(row, 8,
                        s.getCreatedDate() != null ? s.getCreatedDate().format(fmt) : "",
                        dataStyle);
            }

            // --- Autoajuste de columnas ---
            for (int i = 0; i < HEADERS_ES.length; i++) {
                sheet.autoSizeColumn(i);
                // Agregar un poco de margen extra
                sheet.setColumnWidth(i, sheet.getColumnWidth(i) + 512);
            }

            // --- Filtros AutoFilter ---
            sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, HEADERS_ES.length - 1));

            wb.write(out);
            return out.toByteArray();
        }
    }

    private XSSFCellStyle createExcelHeaderStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        XSSFFont font = wb.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(HEADER_FG, new DefaultIndexedColorMap()));
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(HEADER_BG, new DefaultIndexedColorMap()));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    private XSSFCellStyle createExcelDataStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setBorderBottom(BorderStyle.HAIR);
        style.setBorderRight(BorderStyle.HAIR);
        return style;
    }

    private void createCell(XSSFRow row, int col, String value, XSSFCellStyle style) {
        XSSFCell cell = row.createCell(col);
        cell.setCellValue(value != null ? value : "");
        cell.setCellStyle(style);
    }

    // =========================================================================
    // PDF
    // =========================================================================

    public Mono<byte[]> exportToPdf(String state) {
        return collectSuppliers(state)
                .flatMap(suppliers -> Mono.fromCallable(() -> buildPdf(suppliers))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildPdf(List<Supplier> suppliers) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        // A4 landscape
        Rectangle pageSize = PageSize.A4.rotate();
        Document doc = new Document(pageSize, 36, 36, 54, 36);
        PdfWriter writer = PdfWriter.getInstance(doc, out);

        // Pie de pagina con numero de pagina
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter w, Document d) {
                PdfContentByte cb = w.getDirectContent();
                Font footerFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);
                Phrase footer = new Phrase("Pagina " + w.getPageNumber(), footerFont);
                ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, footer,
                        d.right(), d.bottom() - 20, 0);
            }
        });

        doc.open();

        // --- Titulo ---
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, HEADER_BG);
        Paragraph title = new Paragraph(
                "Los Queens Agro S.A.C. - Reporte de Proveedores", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(4);
        doc.add(title);

        // --- Fecha y hora de generacion ---
        Font dateFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        Paragraph dateP = new Paragraph(
                "Generado: " + LocalDateTime.now().format(fmt), dateFont);
        dateP.setAlignment(Element.ALIGN_CENTER);
        dateP.setSpacingAfter(12);
        doc.add(dateP);

        // --- Tabla (sin columna ID para no ocupar espacio) ---
        String[] pdfHeaders = {
                "Nombre comercial", "RUC", "Telefono",
                "Email", "Direccion", "Ubigeo", "Estado", "Fecha de creacion"
        };
        float[] columnWidths = {3.5f, 1.5f, 1.3f, 3f, 3.5f, 1.3f, 1f, 2f};

        PdfPTable table = new PdfPTable(pdfHeaders.length);
        table.setWidthPercentage(100);
        table.setWidths(columnWidths);
        table.setHeaderRows(1);

        // Encabezado de tabla
        Font thFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, HEADER_FG);
        for (String h : pdfHeaders) {
            PdfPCell cell = new PdfPCell(new Phrase(h, thFont));
            cell.setBackgroundColor(HEADER_BG);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(5);
            table.addCell(cell);
        }

        // Filas de datos
        Font tdFont = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Color.BLACK);
        DateTimeFormatter fmtDate = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        int idx = 0;
        for (Supplier s : suppliers) {
            Color rowBg = (idx % 2 == 0) ? ROW_ODD_BG : ROW_EVEN_BG;
            String[] values = {
                    s.getCommercialName(),
                    s.getRuc(),
                    s.getPhone(),
                    s.getEmail(),
                    s.getAddress(),
                    s.getUbigeoCode(),
                    s.getState(),
                    s.getCreatedDate() != null ? s.getCreatedDate().format(fmtDate) : ""
            };
            for (String v : values) {
                PdfPCell cell = new PdfPCell(new Phrase(v != null ? v : "", tdFont));
                cell.setBackgroundColor(rowBg);
                cell.setPadding(4);
                table.addCell(cell);
            }
            idx++;
        }

        doc.add(table);

        // --- Total de registros ---
        Font totalFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.DARK_GRAY);
        Paragraph total = new Paragraph(
                "\nTotal de registros: " + suppliers.size(), totalFont);
        total.setAlignment(Element.ALIGN_RIGHT);
        doc.add(total);

        doc.close();
        return out.toByteArray();
    }

    // =========================================================================
    // Utilidad comun
    // =========================================================================

    private Mono<List<Supplier>> collectSuppliers(String state) {
        if (state != null && !state.isBlank()) {
            return supplierRepository.findByState(state.toUpperCase()).collectList();
        }
        return supplierRepository.findAll().collectList();
    }
}
