package io.github.simoniusss.leafbound;

public class PdfTest extends android.test.AndroidTestCase {
    public void testRendersDownloadedPdf() throws Exception {
        android.graphics.pdf.PdfDocument pdf = new android.graphics.pdf.PdfDocument();
        var page =
                pdf.startPage(
                        new android.graphics.pdf.PdfDocument.PageInfo.Builder(300, 400, 1)
                                .create());
        page.getCanvas().drawColor(android.graphics.Color.BLUE);
        pdf.finishPage(page);
        java.io.File file =
                new java.io.File(getContext().getCacheDir(), "test.pdf");
        try (var stream = new java.io.FileOutputStream(file)) {
            pdf.writeTo(stream);
        }
        pdf.close();
        try (Document document = new Document(file, true)) {
            assertEquals(1, document.count);
            assertEquals(android.graphics.Color.BLUE, document.render(0).getPixel(10, 10));
        }
    }
}
