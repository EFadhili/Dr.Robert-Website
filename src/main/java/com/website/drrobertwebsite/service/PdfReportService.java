package com.website.drrobertwebsite.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.website.drrobertwebsite.dto.AssessmentReportDto;
import com.website.drrobertwebsite.dto.AttemptResultResponse;
import com.website.drrobertwebsite.entity.TestAttempt;
import org.springframework.stereotype.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Compiles one or more scored assessment reports into a structured,
 * branded PDF document. Used by the email service as an attachment for
 * both single-test submissions and completed bundles.
 * <p>
 * Uses OpenPDF (a fork of iText 2.x) -- the package namespace is
 * {@code com.lowagie.text} for historical reasons, not because iText is
 * still the underlying library.
 */
@Service
public class PdfReportService {

    // Palette matching the site and email templates
    private static final Color ROYAL_DEEP   = new Color(0x14, 0x1c, 0x54);
    private static final Color ROYAL_MID    = new Color(0x1e, 0x2d, 0x8a);
    private static final Color GOLD         = new Color(0xd4, 0xaf, 0x37);
    private static final Color SLATE_DARK   = new Color(0x0f, 0x17, 0x2a);
    private static final Color SLATE_MUTED  = new Color(0x64, 0x74, 0x8b);
    private static final Color SLATE_LIGHT  = new Color(0xf1, 0xf5, 0xf9);
    private static final Color ROYAL_SOFT   = new Color(0xef, 0xf4, 0xff);
    private final Semaphore pdfSemaphore;

    public PdfReportService(@Value("${app.pdf.max-concurrent:3}") int maxConcurrent) {
        this.pdfSemaphore = new Semaphore(maxConcurrent);
    }



    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm")
                    .withZone(ZoneId.systemDefault());

    /** Single-test report. */
    public byte[] buildSingleReport(TestAttempt attempt, AssessmentReportDto report) {
        return buildDocument(attempt, List.of(report),
                "Individual Assessment Report");
    }

    /** Bundle report. All tests in one multi-page document. */
    public byte[] buildBundleReport(TestAttempt primaryAttempt,
                                    List<AssessmentReportDto> reports) {
        return buildDocument(primaryAttempt, reports,
                "Complete Talent GPS System · Full Bundle Report");
    }

    // -----------------------------------------------------------------
    // Internal
    // -----------------------------------------------------------------

    private byte[] buildDocument(TestAttempt attempt,
                                 List<AssessmentReportDto> reports,
                                 String documentTitle) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 48, 48, 54, 54);

        boolean acquired = false;
        try {
            // Wait up to 15 seconds for a free slot to generate the PDF
            acquired = pdfSemaphore.tryAcquire(15, TimeUnit.SECONDS);
            if (!acquired) {
                throw new IllegalStateException("Server is currently busy generating reports. Please try again later.");
            }

            PdfWriter.getInstance(doc, out);
            doc.open();

            addCover(doc, attempt, documentTitle, reports);
            for (int i = 0; i < reports.size(); i++) {
                doc.newPage();
                addReportPage(doc, reports.get(i), i + 1, reports.size());
            }
            addFooterNotice(doc);

            doc.close();
            return out.toByteArray();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("PDF generation interrupted", e);
        } catch (DocumentException e) {
            throw new IllegalStateException("Failed to build PDF report", e);
        } finally {
            // ALWAYS release the permit so other threads can generate their PDFs
            if (acquired) {
                pdfSemaphore.release();
            }
        }
    }

    private void addCover(Document doc, TestAttempt attempt,
                          String documentTitle,
                          List<AssessmentReportDto> reports) throws DocumentException {

        // Top spacer
        Paragraph spacer = new Paragraph(" ");
        spacer.setSpacingAfter(60);
        doc.add(spacer);

        // Gold rule
        Paragraph rule = new Paragraph();
        rule.add(new Chunk(" ",
                FontFactory.getFont(FontFactory.HELVETICA, 2, Font.BOLD, GOLD)));
        doc.add(rule);

        // Title block
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA, 26,
                Font.BOLD, ROYAL_MID);
        Paragraph title = new Paragraph("THE TALENT GPS", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingBefore(30);
        title.setSpacingAfter(4);
        doc.add(title);

        Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 13,
                Font.NORMAL, SLATE_MUTED);
        Paragraph subtitle = new Paragraph(documentTitle, subtitleFont);
        subtitle.setAlignment(Element.ALIGN_CENTER);
        subtitle.setSpacingAfter(40);
        doc.add(subtitle);

        // Recipient card
        PdfPTable card = new PdfPTable(1);
        card.setWidthPercentage(80);
        card.setHorizontalAlignment(Element.ALIGN_CENTER);

        PdfPCell cardCell = new PdfPCell();
        cardCell.setBackgroundColor(ROYAL_SOFT);
        cardCell.setBorder(Rectangle.LEFT);
        cardCell.setBorderWidthLeft(4f);
        cardCell.setBorderColorLeft(GOLD);
        cardCell.setPadding(20);

        Font labelFont = FontFactory.getFont(FontFactory.HELVETICA, 9,
                Font.BOLD, ROYAL_MID);
        Font valueFont = FontFactory.getFont(FontFactory.HELVETICA, 12,
                Font.BOLD, SLATE_DARK);

        Paragraph cardContent = new Paragraph();
        cardContent.add(new Chunk("PREPARED FOR\n", labelFont));
        cardContent.add(new Chunk(attempt.getTakerName() + "\n", valueFont));
        cardContent.add(new Chunk("\nASSESSMENTS INCLUDED\n", labelFont));
        for (int i = 0; i < reports.size(); i++) {
            cardContent.add(new Chunk("· " + reports.get(i).testName() + "\n",
                    FontFactory.getFont(FontFactory.HELVETICA, 11,
                            Font.NORMAL, SLATE_DARK)));
        }
        cardContent.add(new Chunk("\nGENERATED\n", labelFont));
        cardContent.add(new Chunk(DATE_FMT.format(Instant.now()), valueFont));
        cardCell.addElement(cardContent);
        card.addCell(cardCell);

        doc.add(card);
    }

    private void addReportPage(Document doc, AssessmentReportDto report,
                               int pageNumber, int totalReports) throws DocumentException {

        Font h1 = FontFactory.getFont(FontFactory.HELVETICA, 18,
                Font.BOLD, ROYAL_MID);
        Font h2 = FontFactory.getFont(FontFactory.HELVETICA, 11,
                Font.BOLD, SLATE_MUTED);
        Font body = FontFactory.getFont(FontFactory.HELVETICA, 11,
                Font.NORMAL, SLATE_DARK);

        // Page marker
        Paragraph marker = new Paragraph(
                "Assessment " + pageNumber + " of " + totalReports, h2);
        marker.setSpacingAfter(6);
        doc.add(marker);

        // Title
        Paragraph title = new Paragraph(report.testName(), h1);
        title.setSpacingAfter(4);
        doc.add(title);

        // Gold rule below title
        Paragraph rule = new Paragraph(" ");
        rule.setSpacingAfter(18);
        doc.add(rule);

        // Headline card (only if we have one)
        String headline = firstNonNull(
                report.hollandCode(),
                report.dominantTemperament(),
                report.assignedPathwayStream());
        if (headline != null) {
            PdfPTable headlineCard = new PdfPTable(1);
            headlineCard.setWidthPercentage(100);
            headlineCard.setSpacingAfter(20);

            PdfPCell cell = new PdfPCell();
            cell.setBackgroundColor(ROYAL_SOFT);
            cell.setBorder(Rectangle.LEFT);
            cell.setBorderWidthLeft(4f);
            cell.setBorderColorLeft(GOLD);
            cell.setPadding(16);

            Paragraph p = new Paragraph();
            p.add(new Chunk("HEADLINE\n",
                    FontFactory.getFont(FontFactory.HELVETICA, 9,
                            Font.BOLD, ROYAL_MID)));
            p.add(new Chunk(headline,
                    FontFactory.getFont(FontFactory.HELVETICA, 16,
                            Font.BOLD, SLATE_DARK)));
            cell.addElement(p);
            headlineCard.addCell(cell);
            doc.add(headlineCard);
        }

        // Dimension table
        if (report.dimensions() != null && !report.dimensions().isEmpty()) {
            Paragraph dimHeader = new Paragraph("DIMENSION BREAKDOWN", h2);
            dimHeader.setSpacingAfter(10);
            doc.add(dimHeader);

            PdfPTable table = new PdfPTable(3);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{3f, 1.2f, 1f});
            table.setSpacingAfter(18);

            addTableHeader(table, "Dimension");
            addTableHeader(table, "Score");
            addTableHeader(table, "Percent");

            for (AttemptResultResponse.DimensionResultDto d : report.dimensions()) {    table.addCell(bodyCell(d.dimension(), SLATE_DARK, false));
                table.addCell(bodyCell(d.rawScore() + " / " + d.maxPossible(),
                        SLATE_MUTED, true));
                table.addCell(bodyCell(
                        (d.percentage() == null ? "0" : d.percentage().toPlainString()) + "%",
                        ROYAL_MID, false));
            }
            doc.add(table);
        }

        // Pathway routing, if present
        if (report.assignedPathwayStream() != null
                && !report.assignedPathwayStream().isBlank()) {
            Paragraph pathwayLabel = new Paragraph("ASSIGNED PATHWAY", h2);
            pathwayLabel.setSpacingAfter(6);
            doc.add(pathwayLabel);
            doc.add(new Paragraph(report.assignedPathwayStream(), body));
        }
    }

    private void addFooterNotice(Document doc) throws DocumentException {
        Font small = FontFactory.getFont(FontFactory.HELVETICA, 9,
                Font.ITALIC, SLATE_MUTED);
        Paragraph note = new Paragraph(
                "This report is confidential. It was compiled automatically by "
                        + "The Talent GPS System and is intended solely for the named "
                        + "recipient. Percentages and pathway assignments are derived from "
                        + "published scoring frameworks; they do not constitute a clinical "
                        + "diagnosis. For interpretation, book a session with Dr. Robert Wafula", small);
        note.setSpacingBefore(40);
        doc.add(note);
    }

    private PdfPCell bodyCell(String text, Color color, boolean rightAlign) {
        PdfPCell cell = new PdfPCell(new Phrase(text,
                FontFactory.getFont(FontFactory.HELVETICA, 10,
                        Font.NORMAL, color)));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(new Color(0xe2, 0xe8, 0xf0));
        cell.setPadding(8);
        if (rightAlign) cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        return cell;
    }

    private void addTableHeader(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text,
                FontFactory.getFont(FontFactory.HELVETICA, 10,
                        Font.BOLD, ROYAL_MID)));
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderWidthBottom(1.5f);
        cell.setBorderColor(ROYAL_MID);
        cell.setPadding(8);
        table.addCell(cell);
    }

    private String firstNonNull(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }
}