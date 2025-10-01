package istad.co.billingservice.app.pdf.service;

import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import istad.co.billingservice.app.invoice.repository.InvoiceLineItemRepository;
import istad.co.billingservice.domain.Invoice;
import istad.co.billingservice.domain.InvoiceLineItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfGeneratorService {

    private final InvoiceLineItemRepository lineItemRepository;

    @Value("${invoice.pdf.storage-path:/tmp/invoices}")
    private String pdfStoragePath;

    public String generateInvoicePdf(Invoice invoice) {
        try {
            // Create storage directory if not exists
            File storageDir = new File(pdfStoragePath);
            if (!storageDir.exists()) {
                storageDir.mkdirs();
            }

            String fileName = String.format("%s/%s.pdf", pdfStoragePath, invoice.getInvoiceNumber());

            PdfWriter writer = new PdfWriter(new FileOutputStream(fileName));
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf);

            // Add title
            Paragraph title = new Paragraph("INVOICE")
                    .setFontSize(20)
                    .setBold()
                    .setTextAlignment(TextAlignment.CENTER);
            document.add(title);

            // Add invoice details
            document.add(new Paragraph("\n"));
            document.add(new Paragraph("Invoice Number: " + invoice.getInvoiceNumber()));
            document.add(new Paragraph("Date: " + invoice.getIssuedDate().format(DateTimeFormatter.ISO_LOCAL_DATE)));
            document.add(new Paragraph("Due Date: " + invoice.getDueDate().format(DateTimeFormatter.ISO_LOCAL_DATE)));
            document.add(new Paragraph("\n"));

            // Add line items table
            List<InvoiceLineItem> lineItems = lineItemRepository.findByInvoiceId(invoice.getId());

            float[] columnWidths = {4, 1, 2, 2};
            Table table = new Table(columnWidths);

            // Headers
            table.addHeaderCell("Description");
            table.addHeaderCell("Qty");
            table.addHeaderCell("Unit Price");
            table.addHeaderCell("Amount");

            // Items
            for (InvoiceLineItem item : lineItems) {
                table.addCell(item.getDescription());
                table.addCell(item.getQuantity().toString());
                table.addCell("$" + item.getUnitPrice().toString());
                table.addCell("$" + item.getAmount().toString());
            }

            document.add(table);

            // Add totals
            document.add(new Paragraph("\n"));
            document.add(new Paragraph("Subtotal: $" + invoice.getSubtotal())
                    .setTextAlignment(TextAlignment.RIGHT));
            document.add(new Paragraph("Tax: $" + invoice.getTaxAmount())
                    .setTextAlignment(TextAlignment.RIGHT));
            document.add(new Paragraph("Total: $" + invoice.getAmountDue())
                    .setBold()
                    .setTextAlignment(TextAlignment.RIGHT));

            document.close();

            log.info("PDF generated successfully: {}", fileName);
            return fileName;

        } catch (Exception e) {
            log.error("Failed to generate PDF", e);
            throw new RuntimeException("Failed to generate invoice PDF", e);
        }
    }
}